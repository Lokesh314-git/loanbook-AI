package com.example.ai

import java.util.Locale

class LoanDataMapper(
    private val parser: ReceiptParser = ReceiptParser()
) {

    fun toDraft(
        parsed: ReceiptParsedFields,
        rawText: String,
        aiResult: ReceiptAiResult? = null
    ): ReceiptDraft {
        val merged = merge(parsed, aiResult)
        val loanDateMillis = parser.extractLoanDateMillis(merged.dateText) ?: System.currentTimeMillis()
        val lenderName = firstNonBlank(merged.merchantName, merged.shopName, merged.personName)
        val customerName = firstNonBlank(merged.personName, merged.customerName)
        val loanType = normalizeLoanType(firstNonBlank(merged.loanType, parsed.loanType))
        val loanSourceType = normalizeLoanSourceType(firstNonBlank(merged.loanSourceType, parsed.loanSourceType, merged.paymentMethod))
        val loanName = buildLoanName(lenderName, customerName, loanType)
        val amount = normalizeAmount(firstNonBlank(merged.amount, parsed.amount))
        val interestRate = normalizeAmount(merged.interestRate)
        val notes = buildNotes(
            merchantName = lenderName,
            personName = customerName,
            phoneNumber = firstNonBlank(merged.phoneNumber, parsed.phoneNumber),
            currency = firstNonBlank(merged.currency, parsed.currency),
            dateText = merged.dateText,
            timeText = merged.timeText,
            paymentMethod = firstNonBlank(merged.paymentMethod, parsed.paymentMethod),
            description = firstNonBlank(merged.description, parsed.description),
            loanNumber = firstNonBlank(merged.loanNumber, parsed.loanNumber),
            rawText = rawText
        )

        return ReceiptDraft(
            loanName = loanName,
            loanType = loanType,
            lenderName = lenderName,
            loanSourceType = loanSourceType,
            amount = amount,
            interestRate = interestRate,
            loanDateMillis = loanDateMillis,
            customerName = customerName,
            personName = firstNonBlank(merged.personName, parsed.personName),
            phoneNumber = firstNonBlank(merged.phoneNumber, parsed.phoneNumber),
            currency = firstNonBlank(merged.currency, parsed.currency),
            receiptTimeText = firstNonBlank(merged.timeText, parsed.timeText),
            merchantName = lenderName,
            description = firstNonBlank(merged.description, parsed.description),
            paymentMethod = firstNonBlank(merged.paymentMethod, parsed.paymentMethod),
            loanNumber = firstNonBlank(merged.loanNumber, parsed.loanNumber),
            suggestedCategory = firstNonBlank(merged.suggestedCategory, parsed.loanType, loanType),
            confidenceScore = parsed.confidenceScore,
            notes = notes,
            rawText = rawText
        )
    }

    fun merge(existing: ReceiptDraft, parsed: ReceiptParsedFields? = null, aiResult: ReceiptAiResult? = null): ReceiptDraft {
        val merged = merge(parsed ?: ReceiptParsedFields(), aiResult)
        val loanDateMillis = parser.extractLoanDateMillis(merged.dateText) ?: existing.loanDateMillis
        val lenderName = firstNonBlank(existing.merchantName, merged.merchantName, merged.shopName, existing.lenderName)
        val customerName = firstNonBlank(existing.personName, merged.personName, merged.customerName, existing.customerName)
        val loanType = normalizeLoanType(firstNonBlank(existing.loanType, merged.loanType))
        val loanSourceType = normalizeLoanSourceType(firstNonBlank(existing.loanSourceType, merged.loanSourceType, merged.paymentMethod))

        return existing.copy(
            loanName = firstNonBlank(existing.loanName, buildLoanName(lenderName, customerName, loanType)),
            loanType = loanType,
            lenderName = lenderName,
            loanSourceType = loanSourceType,
            amount = firstNonBlank(existing.amount, merged.amount),
            interestRate = firstNonBlank(existing.interestRate, merged.interestRate),
            loanDateMillis = loanDateMillis,
            customerName = customerName,
            personName = firstNonBlank(existing.personName, merged.personName),
            phoneNumber = firstNonBlank(existing.phoneNumber, merged.phoneNumber),
            currency = firstNonBlank(existing.currency, merged.currency),
            receiptTimeText = firstNonBlank(existing.receiptTimeText, merged.timeText),
            merchantName = lenderName,
            description = firstNonBlank(existing.description, merged.description),
            paymentMethod = firstNonBlank(existing.paymentMethod, merged.paymentMethod),
            loanNumber = firstNonBlank(existing.loanNumber, merged.loanNumber),
            suggestedCategory = firstNonBlank(existing.suggestedCategory, merged.suggestedCategory, loanType),
            confidenceScore = maxOf(existing.confidenceScore, merged.confidenceScore),
            notes = firstNonBlank(existing.notes, buildNotes(
                merchantName = lenderName,
                personName = customerName,
                phoneNumber = firstNonBlank(existing.phoneNumber, merged.phoneNumber),
                currency = firstNonBlank(existing.currency, merged.currency),
                dateText = merged.dateText,
                timeText = firstNonBlank(existing.receiptTimeText, merged.timeText),
                paymentMethod = firstNonBlank(existing.paymentMethod, merged.paymentMethod),
                description = firstNonBlank(existing.description, merged.description),
                loanNumber = firstNonBlank(existing.loanNumber, merged.loanNumber),
                rawText = existing.rawText
            )),
            rawText = firstNonBlank(existing.rawText, merged.rawText)
        )
    }

    private fun merge(parsed: ReceiptParsedFields, aiResult: ReceiptAiResult?): MergedReceiptData {
        return MergedReceiptData(
            loanType = firstNonBlank(aiResult?.loanType, parsed.loanType),
            shopName = firstNonBlank(aiResult?.shopName, aiResult?.merchantName, parsed.merchantName),
            merchantName = firstNonBlank(aiResult?.merchantName, aiResult?.shopName, parsed.merchantName),
            personName = firstNonBlank(aiResult?.personName, aiResult?.customerName, parsed.personName),
            customerName = firstNonBlank(aiResult?.customerName, aiResult?.personName, parsed.personName),
            phoneNumber = firstNonBlank(aiResult?.phoneNumber, parsed.phoneNumber),
            amount = firstNonBlank(aiResult?.amount, parsed.amount),
            currency = firstNonBlank(aiResult?.currency, parsed.currency),
            interestRate = firstNonBlank(aiResult?.interestRate),
            dateText = firstNonBlank(aiResult?.date, parsed.dateText),
            timeText = firstNonBlank(aiResult?.time, parsed.timeText),
            loanNumber = firstNonBlank(aiResult?.loanNumber, parsed.loanNumber),
            description = firstNonBlank(aiResult?.description, parsed.description),
            paymentMethod = firstNonBlank(aiResult?.paymentMethod, parsed.paymentMethod),
            suggestedCategory = firstNonBlank(aiResult?.suggestedCategory, parsed.loanType),
            loanSourceType = firstNonBlank(aiResult?.loanSourceType, parsed.loanSourceType),
            confidenceScore = parsed.confidenceScore,
            rawText = ""
        )
    }

    private fun buildLoanName(lenderName: String, customerName: String, loanType: String): String {
        return when {
            lenderName.isNotBlank() && customerName.isNotBlank() -> "$lenderName - $customerName"
            lenderName.isNotBlank() -> "$lenderName Loan"
            customerName.isNotBlank() -> "$customerName Loan"
            loanType.isNotBlank() && loanType != "OTHER" -> "$loanType Loan"
            else -> "Loan Receipt"
        }
    }

    private fun buildNotes(
        merchantName: String,
        personName: String,
        phoneNumber: String,
        currency: String,
        dateText: String,
        timeText: String,
        paymentMethod: String,
        description: String,
        loanNumber: String,
        rawText: String
    ): String {
        return buildString {
            appendLine("OCR receipt reviewed by LoanBook AI")
            if (merchantName.isNotBlank()) appendLine("Merchant: $merchantName")
            if (personName.isNotBlank()) appendLine("Person: $personName")
            if (phoneNumber.isNotBlank()) appendLine("Phone: $phoneNumber")
            if (currency.isNotBlank()) appendLine("Currency: $currency")
            if (dateText.isNotBlank()) appendLine("Date: $dateText")
            if (timeText.isNotBlank()) appendLine("Time: $timeText")
            if (paymentMethod.isNotBlank()) appendLine("Payment Method: $paymentMethod")
            if (loanNumber.isNotBlank()) appendLine("Reference: $loanNumber")
            if (description.isNotBlank()) appendLine("Description: $description")
            if (rawText.isNotBlank()) {
                appendLine()
                append(rawText)
            }
        }.trim()
    }

    private fun normalizeAmount(value: String): String {
        if (value.isBlank()) return ""
        val cleaned = value.replace(",", "").trim()
        return Regex("""\d+(?:\.\d+)?""").find(cleaned)?.value.orEmpty()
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
            else -> "OTHER"
        }
    }

    private fun normalizeLoanSourceType(value: String): String {
        val cleaned = value.trim()
        return when {
            cleaned.equals("bank", ignoreCase = true) -> "Bank"
            cleaned.equals("jewellery shop", ignoreCase = true) -> "Jewellery Shop"
            cleaned.equals("pawn shop", ignoreCase = true) -> "Pawn Shop"
            cleaned.equals("finance company", ignoreCase = true) -> "Finance Company"
            cleaned.equals("friend/relative", ignoreCase = true) -> "Friend/Relative"
            cleaned.isNotBlank() -> cleaned
            else -> "Other"
        }
    }

    private fun firstNonBlank(vararg values: String?): String {
        for (value in values) {
            val candidate = value?.trim().orEmpty()
            if (candidate.isNotBlank()) return candidate
        }
        return ""
    }

    private data class MergedReceiptData(
        val loanType: String,
        val shopName: String,
        val merchantName: String,
        val personName: String,
        val customerName: String,
        val phoneNumber: String,
        val amount: String,
        val currency: String,
        val interestRate: String,
        val dateText: String,
        val timeText: String,
        val loanNumber: String,
        val description: String,
        val paymentMethod: String,
        val suggestedCategory: String,
        val loanSourceType: String,
        val confidenceScore: Float,
        val rawText: String
    )
}
