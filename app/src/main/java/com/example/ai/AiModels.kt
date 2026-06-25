package com.example.ai

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class FinancialLoanSnapshot(
    val id: Long = 0L,
    val name: String = "",
    val lenderName: String = "",
    val type: String = "",
    val status: String = "",
    val amount: Double = 0.0,
    val remainingPrincipal: Double = 0.0,
    val interestRate: Double = 0.0,
    val monthlyInterest: Double = 0.0,
    val dueDate: Long = 0L,
    val daysUntilDue: Long = 0L,
    val overdue: Boolean = false,
    val loanSourceType: String = "",
    val interestFrequency: String = ""
)

@JsonClass(generateAdapter = true)
data class LoanPaymentYearSummary(
    val loanId: Long = 0L,
    val loanName: String = "",
    val interestPaidThisYear: Double = 0.0,
    val principalPaidThisYear: Double = 0.0,
    val settlementPaidThisYear: Double = 0.0,
    val lastPaymentDate: Long = 0L
)

@JsonClass(generateAdapter = true)
data class UserFinancialSummary(
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeLoansCount: Int = 0,
    val archivedLoansCount: Int = 0,
    val goalsCount: Int = 0,
    val totalBorrowedActive: Double = 0.0,
    val totalBorrowedAll: Double = 0.0,
    val monthlyInterestBurden: Double = 0.0,
    val totalInterestPaidThisYear: Double = 0.0,
    val totalPrincipalPaidThisYear: Double = 0.0,
    val outstandingPrincipal: Double = 0.0,
    val overdueLoansCount: Int = 0,
    val upcomingDueLoansCount: Int = 0,
    val highestInterestLoanName: String = "",
    val highestPrincipalLoanName: String = "",
    val recommendedLoanToCloseFirst: String = "",
    val goalTargetsTotal: Double = 0.0,
    val goalSavedTotal: Double = 0.0,
    val loanSnapshots: List<FinancialLoanSnapshot> = emptyList(),
    val paymentTotalsByLoan: List<LoanPaymentYearSummary> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ReceiptAiResult(
    val loanType: String? = null,
    val shopName: String? = null,
    val merchantName: String? = null,
    val personName: String? = null,
    val phoneNumber: String? = null,
    val amount: String? = null,
    val currency: String? = null,
    val interestRate: String? = null,
    val date: String? = null,
    val time: String? = null,
    val customerName: String? = null,
    val loanNumber: String? = null,
    val description: String? = null,
    val paymentMethod: String? = null,
    val suggestedCategory: String? = null,
    val loanSourceType: String? = null
)

data class AiTextResponse(
    val text: String,
    val modelName: String,
    val cached: Boolean
)

data class ReceiptAnalysisResponse(
    val result: ReceiptAiResult,
    val modelName: String,
    val cached: Boolean
)

@JsonClass(generateAdapter = true)
data class OpenRouterChatRequest(
    val model: String,
    val messages: List<OpenRouterMessage>,
    val temperature: Double = 0.2,
    @Json(name = "max_tokens")
    val maxTokens: Int = 600,
    val stream: Boolean = false
)

@JsonClass(generateAdapter = true)
data class OpenRouterMessage(
    val role: String,
    val content: String
)

@JsonClass(generateAdapter = true)
data class OpenRouterChatResponse(
    val choices: List<OpenRouterChoice> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenRouterChoice(
    val message: OpenRouterChoiceMessage? = null,
    @Json(name = "finish_reason")
    val finishReason: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenRouterChoiceMessage(
    val role: String? = null,
    val content: String? = null
)
