package com.yansheng.lyrico.wear.audio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedCover(
    val jpegBytes: ByteArray,
    val width: Int,
    val height: Int,
    val mimeType: String = "image/jpeg"
)

data class DecodedCoverPreview(
    val bitmap: Bitmap,
    val originalWidth: Int,
    val originalHeight: Int
)

object CoverPreviewDecoder {
    /**
     * Decode artwork bytes with inSampleSize downsampling for Wear OS memory safety.
     */
    fun decode(rawBytes: ByteArray, maxDimension: Int = 320): DecodedCoverPreview? {
        if (rawBytes.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val origW = bounds.outWidth
            val origH = bounds.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sample = 1
            while (max(origW / sample, origH / sample) > maxDimension) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) ?: return null
            DecodedCoverPreview(bitmap = bmp, originalWidth = origW, originalHeight = origH)
        } catch (_: Throwable) {
            null
        }
    }
}

interface CoverCompressor {
    fun compressToJpeg(rawBytes: ByteArray, maxDimension: Int = 500, quality: Int = 85): CompressedCover?
}

/**
 * Android Bitmap-based cover compressor (zero AWT/Swing dependency, OOM-safe with inSampleSize).
 */
class AndroidCoverCompressor : CoverCompressor {
    override fun compressToJpeg(rawBytes: ByteArray, maxDimension: Int, quality: Int): CompressedCover? {
        if (rawBytes.isEmpty()) return null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) return null

            var sampleSize = 1
            while (max(srcW / sampleSize, srcH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts) ?: return null
            val targetBitmap = try {
                val maxSide = max(decoded.width, decoded.height)
                if (maxSide > maxDimension) {
                    val scale = maxDimension.toFloat() / maxSide.toFloat()
                    val dstW = max(1, (decoded.width * scale).roundToInt())
                    val dstH = max(1, (decoded.height * scale).roundToInt())
                    Bitmap.createScaledBitmap(decoded, dstW, dstH, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                } else {
                    decoded
                }
            } catch (t: Throwable) {
                decoded.recycle()
                throw t
            }

            try {
                val out = ByteArrayOutputStream()
                targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), out)
                CompressedCover(
                    jpegBytes = out.toByteArray(),
                    width = targetBitmap.width,
                    height = targetBitmap.height
                )
            } finally {
                targetBitmap.recycle()
            }
        } catch (_: Throwable) {
            null
        }
    }
}

/**
 * Passthrough compressor for JVM unit tests (no Android Bitmap runtime required).
 */
class PassthroughCoverCompressor : CoverCompressor {
    override fun compressToJpeg(rawBytes: ByteArray, maxDimension: Int, quality: Int): CompressedCover? {
        if (rawBytes.isEmpty()) return null
        return CompressedCover(jpegBytes = rawBytes, width = 500, height = 500)
    }
}
