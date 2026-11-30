package com.example.live

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * Converts CameraX frames into ~768x768 JPEGs,
 * strictly throttled to at most 1 frame per second.
 */
class VideoFrameEncoder {

    private val lastFrameSentAtMs = AtomicLong(0L)

    fun resetThrottle() {
        lastFrameSentAtMs.set(0L)
    }

    fun processCameraProxy(imageProxy: ImageProxy, onJpegReady: (ByteArray) -> Unit) {
        try {
            val now = System.currentTimeMillis()
            if (now - lastFrameSentAtMs.get() < MIN_FRAME_INTERVAL_MS) return

            val jpeg = imageProxyToJpeg(imageProxy) ?: return
            if (lastFrameSentAtMs.compareAndSet(lastFrameSentAtMs.get(), now) ||
                now - lastFrameSentAtMs.get() >= MIN_FRAME_INTERVAL_MS
            ) {
                lastFrameSentAtMs.set(now)
                onJpegReady(jpeg)
            }
        } catch (_: Exception) {
        } finally {
            imageProxy.close()
        }
    }

    private fun imageProxyToJpeg(imageProxy: ImageProxy): ByteArray? {
        val yuvBytes = yuv420ToNv21(imageProxy) ?: return null
        val yuvImage = YuvImage(
            yuvBytes,
            ImageFormat.NV21,
            imageProxy.width,
            imageProxy.height,
            null
        )
        val rawOut = ByteArrayOutputStream(32 * 1024)
        yuvImage.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 82, rawOut)
        val maxDim = maxOf(imageProxy.width, imageProxy.height)
        var sample = 1
        while (maxDim / (sample * 2) >= MAX_FRAME_DIM) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
            inSampleSize = sample
        }
        val decoded = BitmapFactory.decodeByteArray(rawOut.toByteArray(), 0, rawOut.size(), opts)
            ?: return null

        val rotation = imageProxy.imageInfo.rotationDegrees
        val rotated = if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                .also { if (it !== decoded) decoded.recycle() }
        } else {
            decoded
        }

        return scaleAndCompressBitmap(rotated)
    }

    fun scaleAndCompressBitmap(source: Bitmap): ByteArray {
        val maxDim = MAX_FRAME_DIM
        val width = source.width
        val height = source.height
        val target = if (maxOf(width, height) > maxDim) {
            val scale = maxDim.toFloat() / maxOf(width, height).toFloat()
            Bitmap.createScaledBitmap(
                source,
                (width * scale).toInt().coerceAtLeast(1),
                (height * scale).toInt().coerceAtLeast(1),
                true
            ).also { if (it !== source) source.recycle() }
        } else {
            source
        }

        val out = ByteArrayOutputStream(32 * 1024)
        target.compress(Bitmap.CompressFormat.JPEG, 72, out)
        target.recycle()
        return out.toByteArray()
    }

    private fun yuv420ToNv21(image: ImageProxy): ByteArray? {
        if (image.planes.size < 3) return null
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val width = image.width
        val height = image.height
        val nv21 = ByteArray(width * height * 3 / 2)

        val yRowStride = yPlane.rowStride
        var pos = 0
        for (row in 0 until height) {
            yBuffer.position(row * yRowStride)
            yBuffer.get(nv21, pos, width)
            pos += width
        }

        val uvRowStride = vPlane.rowStride
        val uvPixelStride = vPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride
        val chromaHeight = height / 2
        val chromaWidth = width / 2

        for (row in 0 until chromaHeight) {
            for (col in 0 until chromaWidth) {
                val vIdx = row * uvRowStride + col * uvPixelStride
                val uIdx = row * uRowStride + col * uPixelStride
                nv21[pos++] = vBuffer.get(vIdx)
                nv21[pos++] = uBuffer.get(uIdx)
            }
        }
        return nv21
    }

    companion object {
        const val MIN_FRAME_INTERVAL_MS = 1000L
        const val MAX_FRAME_DIM = 768
    }
}
