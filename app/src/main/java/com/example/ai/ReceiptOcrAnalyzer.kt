package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.util.concurrent.ConcurrentHashMap

class ReceiptOcrAnalyzer : Closeable {

    private val imageProcessor = ReceiptImageProcessor()
    private val ocrService = OCRService()
    private val receiptParser = ReceiptParser()
    private val ocrValidator = OCRValidator()
    private val cache = ConcurrentHashMap<String, ReceiptScanResult>()
    private val mutex = Mutex()

    suspend fun analyze(context: Context, uri: Uri): ReceiptScanResult = withContext(Dispatchers.IO) {
        val frame = imageProcessor.process(context, uri)
        analyzeFrame(frame)
    }

    suspend fun analyze(bitmap: Bitmap): ReceiptScanResult = withContext(Dispatchers.IO) {
        val frame = imageProcessor.process(bitmap)
        analyzeFrame(frame)
    }

    private suspend fun analyzeFrame(frame: ReceiptImageFrame): ReceiptScanResult {
        return mutex.withLock {
            cache[frame.cacheKey]?.let { return@withLock it.copy(cached = true) }

            val enhancedText = ocrService.recognizeBest(frame.enhancedBitmap)
            val originalText = ocrService.recognizeBest(frame.originalBitmap)
            val ocrText = if (originalText.score > enhancedText.score) originalText else enhancedText
            val cleanedText = normalizeReceiptText(ocrText.rawText)
            val parsedFields = receiptParser.parse(cleanedText)
            val validation = ocrValidator.validate(cleanedText, parsedFields, frame.imageQuality)
            val result = ReceiptScanResult(
                originalBitmap = frame.originalBitmap,
                enhancedBitmap = frame.enhancedBitmap,
                rawText = cleanedText,
                structuredText = ocrText.structuredLines.joinToString("\n").trim(),
                parsedFields = parsedFields,
                imageQuality = frame.imageQuality,
                validation = validation,
                cacheKey = frame.cacheKey,
                cached = false,
                selectedRotationDegrees = ocrText.selectedRotationDegrees
            )

            cache[frame.cacheKey] = result
            result
        }
    }

    override fun close() {
        ocrService.close()
    }
}
