package com.motologic.garage.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object ServiceReminderScheduler {

    private const val PERIODIC_WORK_NAME = "motologic_service_reminder_periodic"
    private const val REPEAT_INTERVAL_HOURS = 12L

    fun syncPeriodicReminder(
        context: Context,
        enabled: Boolean,
    ) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (enabled) {
            val request = PeriodicWorkRequestBuilder<ServiceReminderWorker>(
                REPEAT_INTERVAL_HOURS,
                TimeUnit.HOURS,
            ).build()

            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
        }
    }

    fun triggerImmediateTest(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val request = OneTimeWorkRequestBuilder<ServiceReminderWorker>()
            .setInputData(workDataOf(ServiceReminderWorker.KEY_MANUAL_TEST to true))
            .build()
        workManager.enqueue(request)
    }
}
