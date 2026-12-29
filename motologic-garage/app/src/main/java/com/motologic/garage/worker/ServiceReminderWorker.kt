package com.motologic.garage.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.motologic.garage.MainActivity
import com.motologic.garage.R
import com.motologic.garage.data.local.GarageDatabase
import com.motologic.garage.data.local.GaragePreferences
import com.motologic.garage.data.local.toDomain
import com.motologic.garage.domain.ServiceReminderEvaluator
import kotlinx.coroutines.flow.first

class ServiceReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val isManualTest = inputData.getBoolean(KEY_MANUAL_TEST, false)
        val preferences = GaragePreferences(applicationContext).preferencesFlow.first()

        if (!isManualTest && !preferences.reminderEnabled) {
            return Result.success()
        }

        val dao = GarageDatabase.getInstance(applicationContext).garageDao()
        val vehicles = dao.getAllVehiclesOnce().map { it.toDomain() }
        val components = dao.getAllComponentsOnce().map { it.toDomain() }

        val summary = ServiceReminderEvaluator.evaluate(
            vehicles = vehicles,
            components = components,
            thresholdPercent = preferences.reminderThresholdPercent,
        )

        if (summary.hasDueComponents || isManualTest) {
            showReminderNotification(
                title = summary.notificationTitle,
                body = summary.notificationBody,
            )
        }

        return Result.success()
    }

    private fun showReminderNotification(
        title: String,
        body: String,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureNotificationChannel()

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            applicationContext,
            NOTIFICATION_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "motologic_service_reminder"
        private const val CHANNEL_NAME = "Pengingat Servis MotoLogic"
        private const val CHANNEL_DESCRIPTION = "Notifikasi berkala saat kesehatan komponen motor mendekati jadwal servis."
        private const val NOTIFICATION_ID = 20261
        private const val NOTIFICATION_REQUEST_CODE = 20262
        const val KEY_MANUAL_TEST = "manual_test_mode"
    }
}
