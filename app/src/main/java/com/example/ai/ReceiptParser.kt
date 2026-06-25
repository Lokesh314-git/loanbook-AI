package com.example.ai

import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

class ReceiptParser {

    private val ignoredLineKeywords = listOf(
        "total",
        "cash",
        "gst",
        "bill no",
        "bill number",
        "receipt no",
        "receipt number",
        "invoice no",
        "invoice number",
        "subtotal",
        "sub total",
        "change",
        "balance",
        "tax",
        "grand total",
        "amount due",
        "amount payable"
    )

    fun parse(rawText: String): ReceiptParsedFields {
        val normalized = normalizeReceiptText(rawText)
        if (normalized.isBlank()) return ReceiptParsedFields()

        val lines = normalized.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()
        val digitFriendly = fixCommonOcrDigitConfusions(normalized)

        val merchantName = extractMerchantName(lines)
        val personName = extractPersonName(lines, digitFriendly, merchantName)
        val phoneNumber = extractPhoneNumber(digitFriendly)
        val amount = extractAmount(digitFriendly)
        val currency = extractCurrency(normalized, amount)
        val dateText = extractDateText(digitFriendly)
        val timeText = extractTimeText(digitFriendly)
        val description = extractDescription(lines, merchantName)
        val paymentMethod = extractPaymentMethod(digitFriendly)
        val loanType = inferLoanType(normalized)
        val loanSourceType = inferLoanSourceType(normalized, merchantName, paymentMethod)
        val loanNumber = extractLoanNumber(digitFriendly)

        val confidenceScore = computeConfidenceScore(
            normalizedText = normalized,
            merchantName = merchantName,
            personName = personName,
            phoneNumber = phoneNumber,
            amount = amount,
            currency = currency,
            dateText = dateText,
            timeText = timeText,
            description = description,
            paymentMethod = paymentMethod
        )

        return ReceiptParsedFields(
            personName = personName,
            phoneNumber = phoneNumber,
            amount = amount,
            currency = currency,
            dateText = dateText,
            timeText = timeText,
            merchantName = merchantName,
            description = description,
            paymentMethod = paymentMethod,
            loanType = loanType,
            loanSourceType = loanSourceType,
            loanNumber = loanNumber,
            confidenceScore = confidenceScore
        )
    }

    fun extractLoanDateMillis(dateText: String): Long? {
        if (dateText.isBlank()) return null
        val patterns = listOf(
            "dd/MM/yyyy",
            "d/M/yyyy",
            "dd-MM-yyyy",
            "d-M-yyyy",
            "yyyy-MM-dd",
            "dd.MM.yyyy",
            "d.M.yyyy",
            "dd/MM/yy",
            "d/M/yy",
            "dd-MM-yy",
            "d-M-yy"
        )
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.getDefault()).apply {
                    isLenient = false
                }
                return format.parse(dateText.trim())?.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun extractMerchantName(lines: List<String>): String {
        return lines.take(6).firstOrNull { isMerchantCandidate(it) }.orEmpty()
    }

    private fun extractPersonName(lines: List<String>, normalized: String, merchantName: String): String {
        val labelPatterns = listOf(
            Regex("""(?i)(?:customer|customer name|name|borrower|billed to|sold to|ship to|to)\D{0,20}([A-Z][A-Za-z .'-]{2,})"""),
            Regex("""(?i)(?:person|payee|recipient)\D{0,20}([A-Z][A-Za-z .'-]{2,})""")
        )
        for (pattern in labelPatterns) {
            pattern.find(normalized)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let { return it }
        }

        return lines.firstOrNull { line ->
            line != merchantName &&
                line.any(Char::isLetter) &&
                line.length in 3..40 &&
                ignoredLineKeywords.none { keyword -> line.contains(keyword, ignoreCase = true) } &&
                !line.contains(Regex("""\d{6,}"""))
        }.orEmpty()
    }

    private fun extractPhoneNumber(text: String): String {
        val match = Regex("""(?<!\d)(?:\+?91[\s-]?)?([6-9]\d{9})(?!\d)""").find(text)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    private fun extractAmount(text: String): String {
        val priorityPatterns = listOf(
            Regex("""(?i)(?:grand\s*total|net\s*payable|amount\s*due|amount\s*payable|bill\s*amount|invoice\s*amount|final\s*amount)\D{0,24}([\u20B9$]?\s*\d[\d,]*(?:\.\d+)?)"""),
            Regex("""(?i)(?:total\s*amount|amount|principal|borrowed|paid|value|balance)\D{0,24}([\u20B9$]?\s*\d[\d,]*(?:\.\d+)?)""")
        )
        for (pattern in priorityPatterns) {
            pattern.find(text)?.groupValues?.getOrNull(1)?.let { candidate ->
                parseAmount(candidate)?.let { return it }
            }
        }

        val candidates = Regex("""[\u20B9$]?\s*\d[\d,]*(?:\.\d+)?""")
            .findAll(text)
            .mapNotNull { match ->
                parseAmount(match.value)?.let { value ->
                    value.toDoubleOrNull()?.let { numeric -> numeric to value }
                }
            }
            .toList()

        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun extractCurrency(text: String, amount: String): String {
        return when {
            text.contains('\u20B9') || text.contains("rs.", ignoreCase = true) || text.contains("rs ", ignoreCase = true) || text.contains("inr", ignoreCase = true) -> "INR"
            text.contains("$") -> "USD"
            amount.isNotBlank() -> "INR"
            else -> "INR"
        }
    }

    private fun extractDateText(text: String): String {
        val patterns = listOf(
            Regex("""\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b"""),
            Regex("""\b\d{4}-\d{1,2}-\d{1,2}\b"""),
            Regex("""\b\d{1,2}\.\d{1,2}\.\d{2,4}\b""")
        )
        for (pattern in patterns) {
            pattern.find(text)?.value?.let { return normalizeDateToken(it) }
        }
        return ""
    }

    private fun extractTimeText(text: String): String {
        return Regex("""\b\d{1,2}:\d{2}(?:\s?[APap][Mm])?\b""")
            .find(text)?.value.orEmpty()
    }

    private fun extractDescription(lines: List<String>, merchantName: String): String {
        val descriptionLines = lines.filter { line ->
            line != merchantName &&
                line.any(Char::isLetter) &&
                ignoredLineKeywords.none { keyword -> line.contains(keyword, ignoreCase = true) } &&
                !line.contains(Regex("""\b\d{10}\b""")) &&
                !line.contains(Regex("""\b\d{1,2}[/-]\d{1,2}[/-]\d{2,4}\b""")) &&
                !line.contains(Regex("""[\u20B9$]\s*\d"""))
        }
        return descriptionLines.take(3).joinToString(" ").trim()
    }

    private fun extractPaymentMethod(text: String): String {
        return when {
            text.contains("upi", ignoreCase = true) -> "UPI"
            text.contains("google pay", ignoreCase = true) || text.contains("gpay", ignoreCase = true) -> "Google Pay"
            text.contains("phonepe", ignoreCase = true) -> "PhonePe"
            text.contains("paytm", ignoreCase = true) -> "Paytm"
            text.contains("cash", ignoreCase = true) -> "Cash"
            text.contains("debit", ignoreCase = true) || text.contains("card", ignoreCase = true) -> "Card"
            text.contains("net banking", ignoreCase = true) || text.contains("bank transfer", ignoreCase = true) -> "Bank Transfer"
            text.contains("imps", ignoreCase = true) -> "IMPS"
            text.contains("neft", ignoreCase = true) -> "NEFT"
            text.contains("rtgs", ignoreCase = true) -> "RTGS"
            else -> ""
        }
    }

    private fun extractLoanNumber(text: String): String {
        val patterns = listOf(
            Regex("""(?i)(?:loan\s*no|loan\s*number|receipt\s*no|bill\s*no|ref\s*no|reference\s*no|invoice\s*no|account\s*no)\D{0,18}([A-Za-z0-9-]+)"""),
            Regex("""(?i)\b(?:inv|rcpt|txn|txnno|bill)\s*[:#-]?\s*([A-Za-z0-9-]+)\b""")
        )
        for (pattern in patterns) {
            pattern.find(text)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return ""
    }

    private fun inferLoanType(text: String): String {
        val lower = text.lowercase(Locale.US)
        return when {
            lower.contains("gold") || lower.contains("ornament") || lower.contains("jewellery") -> "GOLD"
            lower.contains("vehicle") || lower.contains("bike") || lower.contains("car") -> "VEHICLE"
            lower.contains("education") || lower.contains("student") -> "EDUCATION"
            lower.contains("business") || lower.contains("enterprise") -> "BUSINESS"
            lower.contains("personal") -> "PERSONAL"
            else -> "OTHER"
        }
    }

    private fun inferLoanSourceType(text: String, merchantName: String, paymentMethod: String): String {
        val haystack = listOf(text, merchantName, paymentMethod).joinToString(" ").lowercase(Locale.US)
        return when {
            haystack.contains("bank") -> "Bank"
            haystack.contains("jewellery") || haystack.contains("jewel") || haystack.contains("gold") -> "Jewellery Shop"
            haystack.contains("pawn") -> "Pawn Shop"
            haystack.contains("finance") -> "Finance Company"
            haystack.contains("friend") || haystack.contains("relative") -> "Friend/Relative"
            else -> "Other"
        }
    }

    private fun computeConfidenceScore(
        normalizedText: String,
        merchantName: String,
        personName: String,
        phoneNumber: String,
        amount: String,
        currency: String,
        dateText: String,
        timeText: String,
        description: String,
        paymentMethod: String
    ): Float {
        val hits = listOf(
            merchantName.isNotBlank(),
            personName.isNotBlank(),
            phoneNumber.isNotBlank(),
            amount.isNotBlank(),
            currency.isNotBlank(),
            dateText.isNotBlank(),
            timeText.isNotBlank(),
            description.isNotBlank(),
            paymentMethod.isNotBlank()
        ).count { it }

        val textScore = when {
            normalizedText.lines().count { it.isNotBlank() } > 15 -> 1f
            normalizedText.lines().count { it.isNotBlank() } > 8 -> 0.85f
            normalizedText.length > 150 -> 0.7f
            else -> 0.45f
        }

        return ((hits / 9f) * 0.65f + textScore * 0.35f).coerceIn(0f, 1f)
    }

    private fun parseAmount(candidate: String): String? {
        val cleaned = candidate
            .replace(",", "")
            .replace("\u20B9", "")
            .replace("$", "")
            .replace("Rs.", "", ignoreCase = true)
            .replace("Rs", "", ignoreCase = true)
            .trim()
        return Regex("""\d+(?:\.\d+)?""").find(cleaned)?.value
    }

    private fun normalizeDateToken(token: String): String {
        val normalized = token.replace('.', '/').replace('-', '/')
        val parts = normalized.split("/")
        return when (parts.size) {
            3 -> {
                val first = parts[0]
                val second = parts[1]
                val third = parts[2]
                when {
                    third.length == 4 -> listOf(first.padStart(2, '0'), second.padStart(2, '0'), third).joinToString("/")
                    first.length == 4 -> listOf(third.padStart(2, '0'), second.padStart(2, '0'), first).joinToString("/")
                    else -> normalized
                }
            }
            else -> normalized
        }
    }

    private fun isMerchantCandidate(line: String): Boolean {
        val normalized = line.trim()
        if (normalized.length < 3) return false
        if (!normalized.any(Char::isLetter)) return false
        if (ignoredLineKeywords.any { keyword -> normalized.contains(keyword, ignoreCase = true) }) return false
        if (normalized.contains(Regex("""\d{10,}"""))) return false

        val letters = normalized.count(Char::isLetter)
        val uppercaseLetters = normalized.count { it.isUpperCase() }
        return letters >= 3 && uppercaseLetters < letters * 0.85
    }
}

