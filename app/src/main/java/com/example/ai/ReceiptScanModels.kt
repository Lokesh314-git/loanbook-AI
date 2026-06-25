package com.example.ai

import android.graphics.Bitmap

data class ReceiptImageFrame(
    val originalBitmap: Bitmap,
    val enhancedBitmap: Bitmap,
    val cacheKey: String,
    val imageQuality: ReceiptImageQuality
)

data class ReceiptOcrText(
    val rawText: String,
    val structuredLines: List<String>,
    val selectedRotationDegrees: Int,
    val score: Int
)

data class ReceiptScanResult(
    val originalBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val rawText: String = "",
    val structuredText: String = "",
    val parsedFields: ReceiptParsedFields = ReceiptParsedFields(),
    val imageQuality: ReceiptImageQuality = ReceiptImageQuality(),
    val validation: OCRValidationResult = OCRValidationResult(),
    val cacheKey: String = "",
    val cached: Boolean = false,
    val selectedRotationDegrees: Int = 0
)

