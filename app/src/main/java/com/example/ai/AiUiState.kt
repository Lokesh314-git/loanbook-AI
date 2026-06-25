package com.example.ai

import android.graphics.Bitmap
import java.util.UUID

enum class ChatRole {
    USER,
    ASSISTANT
}

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: ChatRole,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val cached: Boolean = false
)

data class AiQuickPrompt(
    val label: String,
    val prompt: String
)

data class SummaryUiState(
    val isLoading: Boolean = true,
    val summary: UserFinancialSummary? = null,
    val error: String? = null
)

data class ChatUiState(
    val messages: List<AiChatMessage> = listOf(
        AiChatMessage(
            role = ChatRole.ASSISTANT,
            content = "LoanBook AI only analyzes your own financial records. Ask me about loans, interest, overdue items, or repayment priorities."
        )
    ),
    val input: String = "",
    val isSending: Boolean = false,
    val error: String? = null
)

data class ReceiptDraft(
    val loanName: String = "",
    val loanType: String = "GOLD",
    val lenderName: String = "",
    val loanSourceType: String = "Other",
    val amount: String = "",
    val interestRate: String = "",
    val loanDateMillis: Long = System.currentTimeMillis(),
    val customerName: String = "",
    val personName: String = "",
    val phoneNumber: String = "",
    val currency: String = "INR",
    val receiptTimeText: String = "",
    val merchantName: String = "",
    val description: String = "",
    val paymentMethod: String = "",
    val loanNumber: String = "",
    val suggestedCategory: String = "Other",
    val confidenceScore: Float = 0f,
    val notes: String = "",
    val rawText: String = ""
)

data class ReceiptParsedFields(
    val personName: String = "",
    val phoneNumber: String = "",
    val amount: String = "",
    val currency: String = "INR",
    val dateText: String = "",
    val timeText: String = "",
    val merchantName: String = "",
    val description: String = "",
    val paymentMethod: String = "",
    val loanType: String = "OTHER",
    val loanSourceType: String = "Other",
    val loanNumber: String = "",
    val confidenceScore: Float = 0f
)

data class ReceiptImageQuality(
    val blurVariance: Double = 0.0,
    val brightness: Double = 0.0,
    val contrast: Double = 0.0,
    val lowQuality: Boolean = false,
    val message: String? = null
)

data class OCRValidationResult(
    val confidenceScore: Float = 0f,
    val missingFields: List<String> = emptyList(),
    val isLowQuality: Boolean = false,
    val message: String? = null
)

data class ReceiptUiState(
    val rawText: String = "",
    val structuredText: String = "",
    val draft: ReceiptDraft = ReceiptDraft(),
    val originalBitmap: Bitmap? = null,
    val enhancedBitmap: Bitmap? = null,
    val imageQuality: ReceiptImageQuality = ReceiptImageQuality(),
    val validation: OCRValidationResult = OCRValidationResult(),
    val isProcessing: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)
