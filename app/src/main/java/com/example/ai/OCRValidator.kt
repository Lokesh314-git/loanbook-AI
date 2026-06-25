package com.example.ai

class OCRValidator {

    fun validate(
        rawText: String,
        parsedFields: ReceiptParsedFields,
        imageQuality: ReceiptImageQuality
    ): OCRValidationResult {
        val missingFields = buildList {
            if (parsedFields.amount.isBlank()) add("amount")
            if (parsedFields.dateText.isBlank()) add("date")
            if (parsedFields.merchantName.isBlank()) add("merchant name")
        }

        val imageConfidence = when {
            imageQuality.lowQuality -> 0.2f
            imageQuality.contrast < 25.0 -> 0.45f
            imageQuality.contrast < 35.0 -> 0.6f
            else -> 0.8f
        }

        val textConfidence = when {
            rawText.isBlank() -> 0f
            rawText.lines().count { it.isNotBlank() } > 15 -> 0.9f
            rawText.lines().count { it.isNotBlank() } > 8 -> 0.75f
            rawText.length > 120 -> 0.7f
            else -> 0.45f
        }

        val fieldConfidence = listOf(
            parsedFields.amount.isNotBlank(),
            parsedFields.dateText.isNotBlank(),
            parsedFields.merchantName.isNotBlank(),
            parsedFields.personName.isNotBlank(),
            parsedFields.phoneNumber.isNotBlank(),
            parsedFields.paymentMethod.isNotBlank()
        ).count { it }.toFloat() / 6f

        val confidenceScore = (imageConfidence * 0.35f) + (textConfidence * 0.35f) + (fieldConfidence * 0.3f)
        val lowQuality = imageQuality.lowQuality
        val message = when {
            imageQuality.lowQuality -> imageQuality.message ?: "Image quality is too low. Please retake the photo."
            rawText.isBlank() -> "No readable text was found in the receipt."
            confidenceScore < 0.45f -> "OCR confidence is low. Please review and correct the fields manually."
            missingFields.size >= 3 -> "Some fields were not detected. Please review and correct them manually."
            else -> null
        }

        return OCRValidationResult(
            confidenceScore = confidenceScore,
            missingFields = missingFields,
            isLowQuality = lowQuality,
            message = message
        )
    }
}
