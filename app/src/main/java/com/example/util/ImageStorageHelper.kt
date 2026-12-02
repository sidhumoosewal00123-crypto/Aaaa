package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

object ImageStorageHelper {

    fun copyUriToInternalStorage(context: Context, uri: Uri, prefix: String, maxDimPx: Int = 720): String? {
        return try {
            val dir = File(context.filesDir, "images").apply { if (!exists()) mkdirs() }
            val fileName = "${prefix}_${System.currentTimeMillis()}.jpg"
            val destFile = File(dir, fileName)

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }

            if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                var sampleSize = 1
                val largest = max(boundsOpts.outWidth, boundsOpts.outHeight)
                while (largest / sampleSize > maxDimPx * 2) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                }
                if (decoded != null) {
                    val scale = (maxDimPx.toFloat() / max(decoded.width, decoded.height)).coerceAtMost(1f)
                    val finalBmp = if (scale < 0.99f) {
                        Bitmap.createScaledBitmap(
                            decoded,
                            (decoded.width * scale).toInt().coerceAtLeast(1),
                            (decoded.height * scale).toInt().coerceAtLeast(1),
                            true
                        ).also { if (it != decoded) decoded.recycle() }
                    } else {
                        decoded
                    }
                    FileOutputStream(destFile).use { out ->
                        finalBmp.compress(Bitmap.CompressFormat.JPEG, 86, out)
                    }
                    finalBmp.recycle()
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destFile).use { output -> input.copyTo(output) }
                }
            }

            if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
        } catch (_: Throwable) {
            null
        }
    }
}
