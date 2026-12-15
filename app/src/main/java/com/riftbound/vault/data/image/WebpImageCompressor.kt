package com.riftbound.vault.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import java.io.ByteArrayOutputStream

/**
 * Compresses card artwork into compact lossy WebP (`WEBP_LOSSY` on API 30+, `WEBP` fallback
 * on API 26–29) with 2-pass downsampling so offline storage stays ~20–40 KB per card.
 */
object WebpImageCompressor {

    private const val DEFAULT_MAX_WIDTH_PX = 480
    private const val DEFAULT_QUALITY = 78
    private const val DEFAULT_PASSTHROUGH_MAX_BYTES = 96 * 1024

    fun isWebpBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
    }

    fun compressToCompactWebp(
        rawBytes: ByteArray,
        maxWidthPx: Int = DEFAULT_MAX_WIDTH_PX,
        quality: Int = DEFAULT_QUALITY,
        passthroughMaxBytes: Int = DEFAULT_PASSTHROUGH_MAX_BYTES
    ): ByteArray {
        if (rawBytes.isEmpty()) return rawBytes
        if (isWebpBytes(rawBytes) && rawBytes.size <= passthroughMaxBytes) {
            return rawBytes
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) {
            return rawBytes
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(srcW, maxWidthPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return rawBytes

        var scaled: Bitmap? = null
        return try {
            val targetBitmap = if (decoded.width > maxWidthPx && maxWidthPx > 0) {
                val targetHeight = ((decoded.height.toDouble() / decoded.width.toDouble()) * maxWidthPx)
                    .toInt()
                    .coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, maxWidthPx, targetHeight, true).also {
                    scaled = it
                }
            } else {
                decoded
            }
            compressBitmap(targetBitmap, quality).takeIf { it.isNotEmpty() } ?: rawBytes
        } finally {
            val scaledBitmap = scaled
            if (scaledBitmap != null && scaledBitmap !== decoded) {
                scaledBitmap.recycle()
            }
            decoded.recycle()
        }
    }

    internal fun compressBitmap(
        bitmap: Bitmap,
        quality: Int = DEFAULT_QUALITY
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val ok = bitmap.compress(format, quality.coerceIn(0, 100), out)
        return if (ok) out.toByteArray() else ByteArray(0)
    }

    private fun computeInSampleSize(srcWidth: Int, targetWidth: Int): Int {
        if (targetWidth <= 0 || srcWidth <= targetWidth) return 1
        var sample = 1
        while (srcWidth / (sample * 2) >= targetWidth) {
            sample *= 2
        }
        return sample
    }
}
