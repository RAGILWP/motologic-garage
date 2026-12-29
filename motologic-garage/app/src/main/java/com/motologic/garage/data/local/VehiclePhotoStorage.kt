package com.motologic.garage.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Penyimpanan lokal permanen foto kendaraan per `vehicleId` di `filesDir/vehicle_photos/`.
 * Menggunakan [FileProvider] yang aman dan downsampling Bitmap agar hemat memori.
 */
object VehiclePhotoStorage {

    private const val PHOTO_DIR_NAME = "vehicle_photos"

    private fun photoDirectory(context: Context): File {
        val dir = File(context.applicationContext.filesDir, PHOTO_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    private fun safeKey(vehicleId: String): String =
        vehicleId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }

    fun getSavedPhotoFile(context: Context, vehicleId: String): File =
        File(photoDirectory(context), "vehicle_${safeKey(vehicleId)}.jpg")

    fun getSavedPhotoFileIfExists(context: Context, vehicleId: String): File? {
        val file = getSavedPhotoFile(context, vehicleId)
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    fun createPendingCaptureTarget(context: Context, vehicleId: String): Pair<File, Uri> {
        val pendingFile = File(photoDirectory(context), "capture_${safeKey(vehicleId)}.jpg")
        if (pendingFile.exists()) {
            pendingFile.delete()
        }
        val authority = "${context.applicationContext.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context.applicationContext, authority, pendingFile)
        return pendingFile to uri
    }

    fun commitCapturedPhoto(context: Context, vehicleId: String, pendingFile: File): File? {
        if (!pendingFile.exists() || pendingFile.length() <= 0L) {
            pendingFile.delete()
            return null
        }
        val target = getSavedPhotoFile(context, vehicleId)
        return runCatching {
            pendingFile.copyTo(target, overwrite = true)
            pendingFile.delete()
            target
        }.getOrNull()
    }

    fun discardPendingCapture(pendingFile: File?) {
        pendingFile?.let { file ->
            if (file.exists()) {
                runCatching { file.delete() }
            }
        }
    }

    fun decodeSampledBitmap(
        file: File,
        reqWidth: Int = 640,
        reqHeight: Int = 480,
    ): Bitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return runCatching {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, boundsOptions)

            val sampleSize = calculateInSampleSize(
                rawWidth = boundsOptions.outWidth,
                rawHeight = boundsOptions.outHeight,
                reqWidth = reqWidth,
                reqHeight = reqHeight,
            )

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            BitmapFactory.decodeFile(file.absolutePath, decodeOptions)
        }.getOrNull()
    }

    private fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while (
                halfHeight / inSampleSize >= reqHeight &&
                halfWidth / inSampleSize >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
