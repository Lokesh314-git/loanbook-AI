package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LoanEntity
import com.example.data.LoanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.ConnectException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiViewModel(
    private val loanRepository: LoanRepository,
    private val aiRepository: AiRepository
) : ViewModel() {

    companion object {
        private const val TAG = "AiViewModel"
        private const val DEFAULT_LOAN_DAYS = 30L
    }

    private val _summaryState = MutableStateFlow(SummaryUiState())
    val summaryState: StateFlow<SummaryUiState> = _summaryState.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private val _receiptState = MutableStateFlow(ReceiptUiState())
    val receiptState: StateFlow<ReceiptUiState> = _receiptState.asStateFlow()

    private val receiptParser = ReceiptParser()
    private val receiptDataMapper = LoanDataMapper(receiptParser)

    val quickPrompts = listOf(
        AiQuickPrompt("Total interest paid", "How much interest did I pay this year?"),
        AiQuickPrompt("Most expensive loan", "Which loan costs me the most?"),
        AiQuickPrompt("Highest principal", "Which loan has the highest principal remaining?"),
        AiQuickPrompt("Upcoming dues", "Which loans are overdue or due soon?"),
        AiQuickPrompt("Loan health", "Give me a loan health analysis."),
        AiQuickPrompt("Reduce burden", "What should I do to reduce my interest burden?")
    )

    init {
        refreshSummary()
    }

    fun refreshSummary() {
        viewModelScope.launch {
            _summaryState.value = _summaryState.value.copy(isLoading = true, error = null)
            try {
                val summary = aiRepository.loadCurrentUserSummary()
                _summaryState.value = SummaryUiState(
                    isLoading = false,
                    summary = summary,
                    error = null
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load AI summary", e)
                _summaryState.value = SummaryUiState(
                    isLoading = false,
                    summary = _summaryState.value.summary,
                    error = friendlyMessage(e, "Could not load your current financial summary.")
                )
            }
        }
    }

    fun setReceiptProcessing(isProcessing: Boolean) {
        _receiptState.value = _receiptState.value.copy(
            isProcessing = isProcessing,
            error = null,
            successMessage = null
        )
    }

    fun clearReceiptDraft() {
        _receiptState.value = ReceiptUiState()
    }

    fun setReceiptError(message: String) {
        _receiptState.value = _receiptState.value.copy(
            isProcessing = false,
            isAnalyzing = false,
            isSaving = false,
            error = message,
            successMessage = null
        )
    }

    fun updateChatInput(text: String) {
        _chatState.value = _chatState.value.copy(input = text, error = null)
    }

    fun sendChatQuestion(question: String = _chatState.value.input, clearInput: Boolean = true) {
        val prompt = question.trim()
        if (prompt.isBlank()) return

        viewModelScope.launch {
            _chatState.value = _chatState.value.copy(
                messages = _chatState.value.messages + AiChatMessage(
                    role = ChatRole.USER,
                    content = prompt
                ),
                isSending = true,
                error = null,
                input = if (clearInput) "" else _chatState.value.input
            )

            try {
                val summary = summaryState.value.summary
                val response = aiRepository.answerQuestion(
                    question = prompt,
                    summaryOverride = summary
                )
                _chatState.value = _chatState.value.copy(
                    messages = _chatState.value.messages + AiChatMessage(
                        role = ChatRole.ASSISTANT,
                        content = response.text,
                        cached = response.cached
                    ),
                    isSending = false,
                    error = null
                )
            } catch (e: Exception) {
                Log.e(TAG, "AI chat request failed", e)
                _chatState.value = _chatState.value.copy(
                    isSending = false,
                    error = friendlyMessage(e, "LoanBook AI could not answer right now. Check your connection and API key.")
                )
            }
        }
    }

    fun submitQuickPrompt(prompt: String) {
        sendChatQuestion(prompt, clearInput = false)
    }

    fun onReceiptTextRecognized(rawText: String) {
        val normalizedText = rawText.trim()
        if (normalizedText.isBlank()) {
            _receiptState.value = _receiptState.value.copy(
                isProcessing = false,
                isAnalyzing = false,
                error = "No readable text was found in the receipt.",
                successMessage = null
            )
            return
        }

        onReceiptScanResult(
            ReceiptScanResult(
                rawText = normalizedText,
                structuredText = normalizedText,
                parsedFields = receiptParser.parse(normalizedText)
            )
        )
    }

    fun onReceiptScanResult(scan: ReceiptScanResult) {
        val normalizedText = scan.rawText.trim()
        val initialDraft = receiptDataMapper.toDraft(scan.parsedFields, normalizedText)
        val structuredText = scan.structuredText.trim().ifBlank { normalizedText }
        val imageQuality = scan.imageQuality
        val validation = scan.validation
        val qualityMessage = when {
            imageQuality.lowQuality -> imageQuality.message
            normalizedText.isBlank() -> "No readable text was found in the receipt."
            else -> validation.message
        }

        _receiptState.value = ReceiptUiState(
            rawText = normalizedText,
            structuredText = structuredText,
            draft = initialDraft,
            originalBitmap = scan.originalBitmap,
            enhancedBitmap = scan.enhancedBitmap,
            imageQuality = imageQuality,
            validation = validation,
            isProcessing = false,
            isAnalyzing = normalizedText.isNotBlank() && !imageQuality.lowQuality,
            isSaving = false,
            error = if (qualityMessage != null) {
                qualityMessage
            } else {
                null
            },
            successMessage = null
        )

        if (normalizedText.isBlank() || imageQuality.lowQuality) {
            return
        }

        viewModelScope.launch {
            try {
                val analysis = aiRepository.analyzeReceipt(normalizedText)
                val mergedDraft = receiptDataMapper.toDraft(scan.parsedFields, normalizedText, analysis.result)
                val reviewMessage = when {
                    analysis.cached -> "OCR draft restored from cache. Review the fields before saving."
                    validation.confidenceScore < 0.55f -> "OCR completed with low confidence. Please review and correct the fields before saving."
                    validation.missingFields.isNotEmpty() -> "OCR completed. Some fields were not detected, so please review them."
                    else -> "OCR completed. Review the fields before saving."
                }

                _receiptState.value = _receiptState.value.copy(
                    draft = mergedDraft,
                    isAnalyzing = false,
                    error = null,
                    successMessage = reviewMessage
                )
            } catch (e: Exception) {
                Log.w(TAG, "Receipt AI refinement unavailable, keeping OCR draft", e)
                _receiptState.value = _receiptState.value.copy(
                    isAnalyzing = false,
                    error = null,
                    successMessage = when {
                        validation.confidenceScore < 0.55f -> "OCR completed with low confidence. Please review and correct the fields before saving."
                        validation.missingFields.isNotEmpty() -> "OCR completed. Some fields were not detected, so please review them."
                        else -> "OCR completed. Review the fields before saving."
                    }
                )
            }
        }
    }

    fun updateReceiptDraft(transform: (ReceiptDraft) -> ReceiptDraft) {
        _receiptState.value = _receiptState.value.copy(
            draft = transform(_receiptState.value.draft),
            error = null,
            successMessage = null
        )
    }

    fun saveReceiptDraftAsLoan() {
        val currentState = _receiptState.value
        if (currentState.isProcessing || currentState.isAnalyzing) {
            _receiptState.value = currentState.copy(error = "Please wait for OCR to finish before saving.")
            return
        }
        if (currentState.imageQuality.lowQuality) {
            _receiptState.value = currentState.copy(
                error = currentState.imageQuality.message ?: "Image quality is too low. Please retake the photo."
            )
            return
        }

        val draft = currentState.draft
        val amount = draft.amount.trim().replace(",", "").toDoubleOrNull()
        if (amount == null || amount <= 0.0) {
            _receiptState.value = _receiptState.value.copy(error = "Enter a valid loan amount before saving.")
            return
        }

        val interestRate = draft.interestRate.trim().replace(",", "").removeSuffix("%").toDoubleOrNull() ?: 0.0
        val loanName = draft.loanName.trim().ifBlank { defaultLoanName(draft) }
        val lenderName = draft.lenderName.trim().ifBlank { draft.merchantName.ifBlank { draft.personName.ifBlank { "Unknown Lender" } } }
        val loanSourceType = draft.loanSourceType.trim().ifBlank { inferLoanSourceType(draft) }
        val loanType = normalizeLoanType(draft.loanType)
        val loanDate = draft.loanDateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val dueDate = loanDate + DEFAULT_LOAN_DAYS * 24L * 60L * 60L * 1000L
        val notes = buildReceiptNotes(draft)

        viewModelScope.launch {
            _receiptState.value = _receiptState.value.copy(isSaving = true, error = null, successMessage = null)
            try {
                val loan = LoanEntity(
                    name = loanName,
                    type = loanType,
                    lenderName = lenderName,
                    amount = amount,
                    interestRate = interestRate,
                    loanDate = loanDate,
                    dueDate = dueDate,
                    notes = notes,
                    status = "ACTIVE",
                    loanSourceType = loanSourceType,
                    interestFrequency = "monthly",
                    interestType = "simple",
                    compoundFrequency = "monthly"
                )
                val loanId = loanRepository.createLoan(loan)
                _receiptState.value = ReceiptUiState(
                    rawText = "",
                    structuredText = "",
                    draft = ReceiptDraft(),
                    isProcessing = false,
                    isAnalyzing = false,
                    isSaving = false,
                    error = null,
                    successMessage = "Loan saved successfully as #$loanId."
                )
                refreshSummary()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save receipt draft as loan", e)
                _receiptState.value = _receiptState.value.copy(
                    isSaving = false,
                    error = friendlyMessage(e, "Could not save the loan. Please review the draft and try again.")
                )
            }
        }
    }

    private fun buildReceiptNotes(draft: ReceiptDraft): String {
        return buildString {
            appendLine("OCR receipt reviewed by LoanBook AI")
            if (draft.loanName.isNotBlank()) appendLine("Loan Name: ${draft.loanName}")
            if (draft.loanType.isNotBlank()) appendLine("Loan Type: ${draft.loanType}")
            if (draft.lenderName.isNotBlank()) appendLine("Lender: ${draft.lenderName}")
            if (draft.merchantName.isNotBlank() && draft.merchantName != draft.lenderName) appendLine("Merchant: ${draft.merchantName}")
            if (draft.customerName.isNotBlank()) appendLine("Customer: ${draft.customerName}")
            if (draft.personName.isNotBlank() && draft.personName != draft.customerName) appendLine("Person: ${draft.personName}")
            if (draft.phoneNumber.isNotBlank()) appendLine("Phone: ${draft.phoneNumber}")
            if (draft.amount.isNotBlank()) appendLine("Amount: ${draft.amount}")
            if (draft.currency.isNotBlank()) appendLine("Currency: ${draft.currency}")
            if (draft.receiptTimeText.isNotBlank()) appendLine("Time: ${draft.receiptTimeText}")
            if (draft.loanDateMillis > 0L) appendLine("Date: ${SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(draft.loanDateMillis))}")
            if (draft.loanSourceType.isNotBlank()) appendLine("Source: ${draft.loanSourceType}")
            if (draft.paymentMethod.isNotBlank()) appendLine("Payment Method: ${draft.paymentMethod}")
            if (draft.loanNumber.isNotBlank()) appendLine("Reference: ${draft.loanNumber}")
            if (draft.suggestedCategory.isNotBlank()) appendLine("Suggested Category: ${draft.suggestedCategory}")
            if (draft.confidenceScore > 0f) appendLine("OCR Confidence: ${String.format(Locale.US, "%.0f%%", draft.confidenceScore * 100f)}")
            if (draft.description.isNotBlank()) appendLine("Description: ${draft.description}")
            if (draft.rawText.isNotBlank()) {
                appendLine()
                append(draft.rawText)
            }
        }.trim()
    }

    private fun defaultLoanName(draft: ReceiptDraft): String {
        return when {
            draft.merchantName.isNotBlank() && draft.personName.isNotBlank() -> "${draft.merchantName} - ${draft.personName}"
            draft.merchantName.isNotBlank() -> "${draft.merchantName} Loan"
            draft.personName.isNotBlank() -> "${draft.personName} Loan"
            draft.loanType.isNotBlank() && draft.loanType != "OTHER" -> "${draft.loanType} Loan"
            else -> "Loan Receipt"
        }
    }

    private fun inferLoanSourceType(draft: ReceiptDraft): String {
        val haystack = listOf(draft.rawText, draft.merchantName, draft.paymentMethod).joinToString(" ")
            .lowercase(Locale.US)
        return when {
            haystack.contains("bank") -> "Bank"
            haystack.contains("jewellery") || haystack.contains("jewel") || haystack.contains("gold") -> "Jewellery Shop"
            haystack.contains("pawn") -> "Pawn Shop"
            haystack.contains("finance") -> "Finance Company"
            haystack.contains("friend") || haystack.contains("relative") -> "Friend/Relative"
            else -> "Other"
        }
    }

    private fun normalizeLoanType(type: String): String {
        val cleaned = type.trim().uppercase(Locale.US)
        return when {
            cleaned.contains("GOLD") -> "GOLD"
            cleaned.contains("VEHICLE") -> "VEHICLE"
            cleaned.contains("EDUCATION") -> "EDUCATION"
            cleaned.contains("BUSINESS") -> "BUSINESS"
            cleaned.contains("PERSONAL") -> "PERSONAL"
            cleaned.contains("OTHER") -> "OTHER"
            cleaned.isNotBlank() -> cleaned
            else -> "OTHER"
        }
    }

    private fun friendlyMessage(error: Throwable, fallback: String): String {
        val message = error.message?.trim().orEmpty()
        return when {
            error is UnknownHostException -> "No internet connection. Check your network and try again."
            error is SocketTimeoutException -> "The AI request timed out. Please try again."
            error is ConnectException -> "Unable to reach OpenRouter right now. Check your connection and try again."
            error is OpenRouterRequestException -> when (error.statusCode) {
                401, 403 -> "LoanBook AI could not authenticate with OpenRouter. Check your API key."
                404 -> "OpenRouter returned 404 for model ${error.model}. Check the model slug or availability."
                429 -> "OpenRouter is rate limiting requests. Please try again shortly."
                in 500..599 -> "OpenRouter is having trouble right now. Please try again soon."
                else -> fallback
            }
            message.contains("API key", ignoreCase = true) -> "LoanBook AI is missing its OpenRouter API key. Add it to .env and try again."
            message.contains("currentuser", ignoreCase = true) -> "Please sign in before using LoanBook AI."
            message.isNotBlank() -> message
            else -> fallback
        }
    }
}

class AiViewModelFactory(
    private val loanRepository: LoanRepository,
    private val aiRepository: AiRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AiViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AiViewModel(loanRepository, aiRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
