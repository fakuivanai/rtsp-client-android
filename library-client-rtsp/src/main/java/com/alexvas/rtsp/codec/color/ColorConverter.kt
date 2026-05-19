package com.alexvas.rtsp.codec.color

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.Image
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import java.io.ByteArrayOutputStream

/**
 * Convert Image YUV 4:2:0 888 to Bitmap ARGB 8888.
 */
class ColorConverterImageAndroidX: ColorConverterImage() {

    override fun getBitmapFromImage(image: Image): Bitmap {
        val cropRect = image.cropRect ?: Rect(0, 0, image.width, image.height)
        val nv21 = image.toNv21(cropRect)
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, cropRect.width(), cropRect.height(), null)
        val jpegBytes = ByteArrayOutputStream().use { outputStream ->
            check(yuvImage.compressToJpeg(Rect(0, 0, cropRect.width(), cropRect.height()), JPEG_QUALITY, outputStream)) {
                "Failed to compress YUV image to JPEG"
            }
            outputStream.toByteArray()
        }

        return checkNotNull(BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)) {
            "Failed to decode JPEG thumbnail bitmap"
        }
    }

    override fun release() {
    }

    companion object {
        private const val JPEG_QUALITY = 100
    }

}

private fun Image.toNv21(cropRect: Rect): ByteArray {
    require(format == ImageFormat.YUV_420_888) {
        "Unsupported image format: $format"
    }

    val width = cropRect.width()
    val height = cropRect.height()
    val output = ByteArray(width * height * 3 / 2)
    copyLumaPlane(cropRect, output)
    copyChromaPlanes(cropRect, output, width * height)
    return output
}

private fun Image.copyLumaPlane(cropRect: Rect, output: ByteArray) {
    val plane = planes[0]
    val buffer = plane.buffer.duplicate()
    var outputOffset = 0

    for (row in 0 until cropRect.height()) {
        val rowOffset = (cropRect.top + row) * plane.rowStride + cropRect.left * plane.pixelStride
        for (column in 0 until cropRect.width()) {
            output[outputOffset++] = buffer.get(rowOffset + column * plane.pixelStride)
        }
    }
}

private fun Image.copyChromaPlanes(cropRect: Rect, output: ByteArray, outputOffsetStart: Int) {
    val uPlane = planes[1]
    val vPlane = planes[2]
    val uBuffer = uPlane.buffer.duplicate()
    val vBuffer = vPlane.buffer.duplicate()
    val chromaWidth = cropRect.width() / 2
    val chromaHeight = cropRect.height() / 2
    val cropLeft = cropRect.left / 2
    val cropTop = cropRect.top / 2

    var outputOffset = outputOffsetStart
    for (row in 0 until chromaHeight) {
        val uRowOffset = (cropTop + row) * uPlane.rowStride + cropLeft * uPlane.pixelStride
        val vRowOffset = (cropTop + row) * vPlane.rowStride + cropLeft * vPlane.pixelStride
        for (column in 0 until chromaWidth) {
            output[outputOffset++] = vBuffer.get(vRowOffset + column * vPlane.pixelStride)
            output[outputOffset++] = uBuffer.get(uRowOffset + column * uPlane.pixelStride)
        }
    }
}
