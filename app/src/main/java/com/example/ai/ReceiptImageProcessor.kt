package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

class ReceiptImageProcessor {

    companion object {
        private const val MAX_EDGE = 2200
        private const val MIN_EDGE = 1400
        private const val QUALITY_SAMPLE_EDGE = 256
        private const val BORDER_PADDING_PX = 12
    }

    suspend fun process(context: Context, uri: Uri): ReceiptImageFrame = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalArgumentException("Unsupported image format.")
        val rotation = readExifRotation(bytes)
        val decoded = decodeBitmap(bytes)
        val original = if (rotation != 0) rotateBitmap(decoded, rotation.toFloat()) else decoded
        buildFrame(original, bytes)
    }

    suspend fun process(bitmap: Bitmap): ReceiptImageFrame = withContext(Dispatchers.IO) {
        val original = bitmap.copy(Bitmap.Config.ARGB_8888, false)
        val bytes = original.toByteArray()
        buildFrame(original, bytes)
    }

    private fun buildFrame(original: Bitmap, cacheBytes: ByteArray): ReceiptImageFrame {
        val normalizedOriginal = scaleDownIfNeeded(original, MAX_EDGE)
        val cropped = cropBorders(normalizedOriginal)
        val resizedForOcr = scaleWithinBounds(cropped, minEdge = MIN_EDGE, maxEdge = MAX_EDGE)
        val enhanced = enhanceForOcr(resizedForOcr)
        val quality = assessQuality(normalizedOriginal)
        return ReceiptImageFrame(
            originalBitmap = normalizedOriginal,
            enhancedBitmap = enhanced,
            cacheKey = "${sha256Hex(cacheBytes)}:${normalizedOriginal.width}x${normalizedOriginal.height}",
            imageQuality = quality
        )
    }

    private fun decodeBitmap(bytes: ByteArray): Bitmap {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)

        val sampleSize = calculateInSampleSize(options.outWidth, options.outHeight, MAX_EDGE)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
            ?: throw IllegalArgumentException("Unsupported image format.")
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sampleSize = 1
        var currentWidth = width
        var currentHeight = height
        while (currentWidth > maxEdge || currentHeight > maxEdge) {
            sampleSize *= 2
            currentWidth /= 2
            currentHeight /= 2
        }
        return max(1, sampleSize)
    }

    private fun readExifRotation(bytes: ByteArray): Int {
        return try {
            ByteArrayInputStream(bytes).use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun cropBorders(bitmap: Bitmap): Bitmap {
        if (bitmap.width < 120 || bitmap.height < 120) return bitmap

        val sample = scaleDownIfNeeded(bitmap, QUALITY_SAMPLE_EDGE)
        val width = sample.width
        val height = sample.height
        val pixels = IntArray(width * height)
        sample.getPixels(pixels, 0, width, 0, 0, width, height)
        val gray = pixels.map { luminance(it) }

        val background = backgroundLuminance(gray, width, height)
        val threshold = max(18, (background * 0.12).roundToInt())

        val top = findTopBound(gray, width, height, background, threshold)
        val bottom = findBottomBound(gray, width, height, background, threshold)
        val left = findLeftBound(gray, width, height, background, threshold)
        val right = findRightBound(gray, width, height, background, threshold)

        val leftPx = ((left.toDouble() / width) * bitmap.width).roundToInt().coerceAtLeast(0)
        val topPx = ((top.toDouble() / height) * bitmap.height).roundToInt().coerceAtLeast(0)
        val rightPx = ((right.toDouble() / width) * bitmap.width).roundToInt().coerceAtMost(bitmap.width - 1)
        val bottomPx = ((bottom.toDouble() / height) * bitmap.height).roundToInt().coerceAtMost(bitmap.height - 1)

        val cropWidth = rightPx - leftPx + 1
        val cropHeight = bottomPx - topPx + 1
        val shouldCrop = cropWidth in 1 until bitmap.width && cropHeight in 1 until bitmap.height

        if (!shouldCrop) return bitmap

        val paddedLeft = (leftPx - BORDER_PADDING_PX).coerceAtLeast(0)
        val paddedTop = (topPx - BORDER_PADDING_PX).coerceAtLeast(0)
        val paddedRight = (rightPx + BORDER_PADDING_PX).coerceAtMost(bitmap.width - 1)
        val paddedBottom = (bottomPx + BORDER_PADDING_PX).coerceAtMost(bitmap.height - 1)
        val paddedWidth = paddedRight - paddedLeft + 1
        val paddedHeight = paddedBottom - paddedTop + 1

        if (paddedWidth <= 0 || paddedHeight <= 0) return bitmap
        if (paddedWidth >= bitmap.width && paddedHeight >= bitmap.height) return bitmap

        return Bitmap.createBitmap(bitmap, paddedLeft, paddedTop, paddedWidth, paddedHeight)
    }

    private fun findTopBound(gray: List<Int>, width: Int, height: Int, background: Int, threshold: Int): Int {
        for (y in 0 until height) {
            if (rowHasContent(gray, width, y, background, threshold)) return y
        }
        return 0
    }

    private fun findBottomBound(gray: List<Int>, width: Int, height: Int, background: Int, threshold: Int): Int {
        for (y in height - 1 downTo 0) {
            if (rowHasContent(gray, width, y, background, threshold)) return y
        }
        return height - 1
    }

    private fun findLeftBound(gray: List<Int>, width: Int, height: Int, background: Int, threshold: Int): Int {
        for (x in 0 until width) {
            if (columnHasContent(gray, width, height, x, background, threshold)) return x
        }
        return 0
    }

    private fun findRightBound(gray: List<Int>, width: Int, height: Int, background: Int, threshold: Int): Int {
        for (x in width - 1 downTo 0) {
            if (columnHasContent(gray, width, height, x, background, threshold)) return x
        }
        return width - 1
    }

    private fun rowHasContent(gray: List<Int>, width: Int, row: Int, background: Int, threshold: Int): Boolean {
        var contentPixels = 0
        val offset = row * width
        for (x in 0 until width) {
            val value = gray[offset + x]
            if (abs(value - background) > threshold || value < background - threshold) {
                contentPixels++
            }
        }
        return contentPixels > width / 50
    }

    private fun columnHasContent(gray: List<Int>, width: Int, height: Int, column: Int, background: Int, threshold: Int): Boolean {
        var contentPixels = 0
        for (y in 0 until height) {
            val value = gray[y * width + column]
            if (abs(value - background) > threshold || value < background - threshold) {
                contentPixels++
            }
        }
        return contentPixels > height / 50
    }

    private fun backgroundLuminance(gray: List<Int>, width: Int, height: Int): Int {
        val sampleSize = max(4, minOf(16, width / 4, height / 4))
        val samples = listOf(
            sampleRegionAverage(gray, width, 0, 0, sampleSize, sampleSize),
            sampleRegionAverage(gray, width, width - sampleSize, 0, sampleSize, sampleSize),
            sampleRegionAverage(gray, width, 0, height - sampleSize, sampleSize, sampleSize),
            sampleRegionAverage(gray, width, width - sampleSize, height - sampleSize, sampleSize, sampleSize)
        )
        return samples.average().roundToInt().coerceIn(0, 255)
    }

    private fun sampleRegionAverage(
        gray: List<Int>,
        width: Int,
        startX: Int,
        startY: Int,
        sampleWidth: Int,
        sampleHeight: Int
    ): Int {
        var sum = 0
        var count = 0
        val endX = (startX + sampleWidth).coerceAtMost(width)
        val endY = (startY + sampleHeight).coerceAtMost(gray.size / width)
        for (y in startY until endY) {
            for (x in startX until endX) {
                sum += gray[y * width + x]
                count++
            }
        }
        return if (count == 0) 255 else sum / count
    }

    private fun enhanceForOcr(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val gray = pixels.map { luminance(it) }

        val brightness = gray.average()
        val contrast = standardDeviation(gray, brightness)
        val boostBrightness = when {
            brightness < 100.0 -> 28
            brightness < 130.0 -> 18
            else -> 8
        }
        val contrastFactor = when {
            contrast < 35.0 -> 1.45
            contrast < 50.0 -> 1.25
            else -> 1.12
        }

        val blurred = boxBlur(gray, width, height)
        val adjusted = IntArray(blurred.size)
        for (i in blurred.indices) {
            val contrasted = (((blurred[i] - 128) * contrastFactor) + 128 + boostBrightness).roundToInt()
            adjusted[i] = contrasted.coerceIn(0, 255)
        }

        val sharpened = sharpen(adjusted, width, height)
        return grayToBitmap(sharpened, width, height)
    }

    private fun boxBlur(gray: List<Int>, width: Int, height: Int): IntArray {
        val result = IntArray(gray.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var sum = 0
                var count = 0
                for (dy in -1..1) {
                    val yy = y + dy
                    if (yy !in 0 until height) continue
                    for (dx in -1..1) {
                        val xx = x + dx
                        if (xx !in 0 until width) continue
                        sum += gray[yy * width + xx]
                        count++
                    }
                }
                result[y * width + x] = if (count == 0) gray[y * width + x] else (sum / count).coerceIn(0, 255)
            }
        }
        return result
    }

    private fun sharpen(gray: IntArray, width: Int, height: Int): IntArray {
        val result = gray.copyOf()
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val center = gray[y * width + x] * 9
                val neighbors =
                    gray[(y - 1) * width + (x - 1)] +
                    gray[(y - 1) * width + x] +
                    gray[(y - 1) * width + (x + 1)] +
                    gray[y * width + (x - 1)] +
                    gray[y * width + (x + 1)] +
                    gray[(y + 1) * width + (x - 1)] +
                    gray[(y + 1) * width + x] +
                    gray[(y + 1) * width + (x + 1)]
                result[y * width + x] = (center - neighbors).coerceIn(0, 255)
            }
        }
        return result
    }

    private fun grayToBitmap(gray: IntArray, width: Int, height: Int): Bitmap {
        val pixels = IntArray(gray.size) { index ->
            val value = gray[index].coerceIn(0, 255)
            0xFF000000.toInt() or (value shl 16) or (value shl 8) or value
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { output ->
            output.setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxEdge || largest <= 0) return bitmap
        val ratio = maxEdge.toFloat() / largest.toFloat()
        val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun scaleWithinBounds(bitmap: Bitmap, minEdge: Int, maxEdge: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= 0) return bitmap
        val targetLargest = when {
            largest < minEdge -> minEdge
            largest > maxEdge -> maxEdge
            else -> largest
        }
        if (targetLargest == largest) return bitmap
        val ratio = targetLargest.toFloat() / largest.toFloat()
        val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun assessQuality(bitmap: Bitmap): ReceiptImageQuality {
        val sample = scaleDownIfNeeded(bitmap, QUALITY_SAMPLE_EDGE)
        val width = sample.width
        val height = sample.height
        val pixels = IntArray(width * height)
        sample.getPixels(pixels, 0, width, 0, 0, width, height)
        val gray = pixels.map { luminance(it) }

        val brightness = gray.average()
        val contrast = standardDeviation(gray, brightness)
        val blurVariance = laplacianVariance(gray, width, height)
        val lowQuality = blurVariance < 95.0 || contrast < 24.0 || width < 180 || height < 180
        return ReceiptImageQuality(
            blurVariance = blurVariance,
            brightness = brightness,
            contrast = contrast,
            lowQuality = lowQuality,
            message = if (lowQuality) "Image quality is too low. Please retake the photo." else null
        )
    }

    private fun laplacianVariance(gray: List<Int>, width: Int, height: Int): Double {
        if (width < 3 || height < 3) return 0.0
        val values = DoubleArray((width - 2) * (height - 2))
        var index = 0
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val center = gray[y * width + x] * 4
                val laplacian = center -
                    gray[(y - 1) * width + x] -
                    gray[(y + 1) * width + x] -
                    gray[y * width + (x - 1)] -
                    gray[y * width + (x + 1)]
                values[index++] = laplacian.toDouble()
            }
        }
        val mean = values.average()
        val variance = values.sumOf { value ->
            val delta = value - mean
            delta * delta
        } / values.size.coerceAtLeast(1).toDouble()
        return variance
    }

    private fun standardDeviation(values: List<Int>, mean: Double): Double {
        if (values.isEmpty()) return 0.0
        val variance = values.sumOf { value ->
            val delta = value - mean
            delta * delta
        } / values.size.toDouble()
        return kotlin.math.sqrt(variance)
    }

    private fun luminance(color: Int): Int {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return ((r * 299 + g * 587 + b * 114) / 1000).coerceIn(0, 255)
    }

    private fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun Bitmap.toByteArray(): ByteArray {
        val output = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.PNG, 100, output)
        return output.toByteArray()
    }
}

