package com.example.ai

import android.util.Log
import com.example.data.AiCacheDao
import com.example.data.AiCacheEntity
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import retrofit2.Response
import java.util.Calendar
import java.util.Locale

class AiRepository(
    private val cacheDao: AiCacheDao
) {
    companion object {
        private const val TAG = "AiRepository"
        private const val MODE_CHAT = "chat"
        private const val MODE_RECEIPT = "receipt"
        private const val PRIMARY_MODEL = "deepseek/deepseek-r1"
        private const val FALLBACK_MODEL = "qwen/qwen-2.5-72b-instruct"
        private const val OPENROUTER_CHAT_COMPLETIONS_URL = "https://openrouter.ai/api/v1/chat/completions"
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
    }

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val summaryAdapter = moshi.adapter(UserFinancialSummary::class.java)
    private val receiptAdapter = moshi.adapter(ReceiptAiResult::class.java)

    private val openRouterApi by lazy { OpenRouterServiceFactory.create() }

    private data class PaymentRecord(
        val loanId: Long,
        val loanName: String,
        val amount: Double,
        val paymentDate: Long,
        val paymentType: String
    )

    private fun requireUid(): String {
        return FirebaseAuth.getInstance().currentUser?.uid
            ?: throw IllegalStateException("FirebaseAuth currentUser is null; AI features require a signed-in user.")
    }

    private fun normalizeKey(value: String): String {
        return value.trim()
            .lowercase(Locale.US)
            .replace("\\s+".toRegex(), " ")
    }

    private fun sha256(value: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun cacheKey(mode: String, questionKey: String, fingerprint: String): String {
        return "$mode|$questionKey|$fingerprint"
    }

    private fun DocumentSnapshot.getLongCompat(field: String): Long {
        val value = get(field)
        return when (value) {
            is Long -> value
            is Int -> value.toLong()
            is Double -> value.toLong()
            is Number -> value.toLong()
            else -> getLong(field) ?: 0L
        }
    }

    private fun DocumentSnapshot.getDoubleCompat(field: String): Double {
        val value = get(field)
        return when (value) {
            is Double -> value
            is Float -> value.toDouble()
            is Long -> value.toDouble()
            is Int -> value.toDouble()
            is Number -> value.toDouble()
            else -> getDouble(field) ?: 0.0
        }
    }

    private fun buildLoanSnapshot(snapshot: DocumentSnapshot, defaultStatus: String): FinancialLoanSnapshot? {
        val id = snapshot.getLongCompat("id").takeIf { it > 0L } ?: snapshot.id.toLongOrNull() ?: return null
        val amount = snapshot.getDoubleCompat("amount")
        val interestRate = snapshot.getDoubleCompat("interestRate")
        val monthlyInterest = snapshot.getDoubleCompat("monthlyInterest").takeIf { it > 0.0 }
            ?: (amount * interestRate / 100.0)
        val remainingPrincipal = snapshot.getDoubleCompat("remainingPrincipal")
            .takeIf { it > 0.0 }
            ?: amount
        val dueDate = snapshot.getLongCompat("dueDate")
        val now = System.currentTimeMillis()
        val daysUntilDue = if (dueDate > 0L) {
            ((dueDate - now) / MILLIS_PER_DAY)
        } else {
            0L
        }
        val status = (snapshot.getString("status") ?: defaultStatus)
            .trim()
            .ifBlank { defaultStatus }
            .uppercase(Locale.US)
        return FinancialLoanSnapshot(
            id = id,
            name = snapshot.getString("name") ?: "",
            lenderName = snapshot.getString("lenderName") ?: "",
            type = snapshot.getString("type") ?: "",
            status = status,
            amount = amount,
            remainingPrincipal = remainingPrincipal,
            interestRate = interestRate,
            monthlyInterest = monthlyInterest,
            dueDate = dueDate,
            daysUntilDue = daysUntilDue,
            overdue = status != "ARCHIVED" && dueDate > 0L && dueDate < now,
            loanSourceType = snapshot.getString("loanSourceType") ?: "",
            interestFrequency = snapshot.getString("interestFrequency") ?: ""
        )
    }

    private fun buildPaymentRecord(snapshot: DocumentSnapshot): PaymentRecord? {
        val loanId = snapshot.getLongCompat("loanId").takeIf { it > 0L } ?: return null
        return PaymentRecord(
            loanId = loanId,
            loanName = snapshot.getString("loanName") ?: "",
            amount = snapshot.getDoubleCompat("amount"),
            paymentDate = snapshot.getLongCompat("paymentDate"),
            paymentType = (snapshot.getString("paymentType") ?: "INTEREST").trim().ifBlank { "INTEREST" }
        )
    }

    private fun isCurrentYear(timestamp: Long, now: Long = System.currentTimeMillis()): Boolean {
        val current = Calendar.getInstance().apply { timeInMillis = now }
        val other = Calendar.getInstance().apply { timeInMillis = timestamp }
        return current.get(Calendar.YEAR) == other.get(Calendar.YEAR)
    }

    private fun startOfYear(now: Long = System.currentTimeMillis()): Long {
        return Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun summarizeGoalTarget(snapshot: DocumentSnapshot): Pair<Double, Double> {
        val target = snapshot.getDoubleCompat("targetAmount")
        val saved = snapshot.getDoubleCompat("currentSaved")
        return target to saved
    }

    private fun buildSystemPrompt(): String {
        return """
            You are LoanBook AI.
            The following data belongs only to the current user.
            Use only the provided summary.
            If a value is missing, say you do not know rather than inventing one.
            Keep the answer short, clear, and financially useful.
            Do not mention any other user or any raw database details.
        """.trimIndent()
    }

    private fun buildReceiptSystemPrompt(): String {
        return """
            You are LoanBook Receipt Analyzer.
            Extract structured receipt fields from the OCR text.
            Clean noisy OCR text, correct common mistakes like O->0, l->1, S->5, and B->8 when appropriate.
            Return strict JSON only with exactly these keys:
            loanType, shopName, merchantName, personName, phoneNumber, amount, currency, interestRate, date, time, customerName, loanNumber, description, paymentMethod, suggestedCategory, loanSourceType.
            Use null for missing fields.
            Do not add markdown, explanations, or code fences.
        """.trimIndent()
    }

    private fun buildChatUserPrompt(summaryJson: String, question: String): String {
        return """
            Summary:
            $summaryJson

            Question:
            $question
        """.trimIndent()
    }

    private fun buildReceiptUserPrompt(rawText: String): String {
        return """
            Receipt Text:
            $rawText
        """.trimIndent()
    }

    private fun summaryToJson(summary: UserFinancialSummary): String {
        return summaryAdapter.toJson(summary)
    }

    private fun normalizeTextForCache(text: String): String {
        return normalizeKey(text).take(240)
    }

    private fun extractJsonObject(text: String): String? {
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1)
        }
        return null
    }

    private fun isRetryable(throwable: Throwable): Boolean {
        return when (throwable) {
            is OpenRouterRequestException -> throwable.statusCode in setOf(408, 429, 500, 502, 503, 504)
            is java.io.IOException -> true
            else -> false
        }
    }

    private suspend fun <T> awaitTask(
        label: String,
        taskProvider: () -> com.google.android.gms.tasks.Task<T>
    ): T {
        return try {
            Tasks.await(taskProvider())
        } catch (e: Exception) {
            Log.e(TAG, label, e)
            throw e
        }
    }

    suspend fun loadCurrentUserSummary(): UserFinancialSummary {
        return withContext(Dispatchers.IO) {
            val uid = requireUid()
            val db = FirebaseFirestore.getInstance()
            val userDoc = db.collection("users").document(uid)

            val profileSnap = awaitTask("Firestore profile summary fetch failed for uid=$uid") {
                userDoc.get()
            }
            val loansSnap = awaitTask("Firestore loan summary fetch failed for uid=$uid") {
                userDoc.collection("loans").get()
            }
            val archivedSnap = awaitTask("Firestore archived loan summary fetch failed for uid=$uid") {
                userDoc.collection("archived_loans").get()
            }
            val paymentsSnap = awaitTask("Firestore payment summary fetch failed for uid=$uid") {
                userDoc.collection("payments").get()
            }
            val goalsSnap = awaitTask("Firestore goal summary fetch failed for uid=$uid") {
                userDoc.collection("goals").get()
            }

            val activeLoanSnapshots = loansSnap.documents.mapNotNull { buildLoanSnapshot(it, "ACTIVE") }
            val archivedLoanSnapshots = archivedSnap.documents.mapNotNull { buildLoanSnapshot(it, "ARCHIVED") }

            val combinedLoans = LinkedHashMap<Long, FinancialLoanSnapshot>()
            activeLoanSnapshots.forEach { combinedLoans[it.id] = it }
            archivedLoanSnapshots.forEach { archived ->
                val existing = combinedLoans[archived.id]
                if (existing == null) {
                    combinedLoans[archived.id] = archived
                } else if (existing.status != "ARCHIVED") {
                    combinedLoans[archived.id] = existing.copy(
                        status = if (archived.status == "ARCHIVED") "ARCHIVED" else existing.status,
                        overdue = false
                    )
                }
            }

            val allLoans = combinedLoans.values
                .sortedWith(
                    compareByDescending<FinancialLoanSnapshot> { if (it.status != "ARCHIVED") 1 else 0 }
                        .thenByDescending { it.monthlyInterest }
                        .thenByDescending { it.remainingPrincipal }
                )

            val now = System.currentTimeMillis()
            val paymentRecords = paymentsSnap.documents.mapNotNull { buildPaymentRecord(it) }
            val allTimePrincipalPaidByLoan = paymentRecords
                .groupBy { it.loanId }
                .mapValues { (_, records) ->
                    records.filter { it.paymentType.equals("PRINCIPAL", ignoreCase = true) }.sumOf { it.amount }
                }

            val currentYearPayments = paymentRecords.filter { isCurrentYear(it.paymentDate, now) }
            val paymentTotalsByLoan = currentYearPayments
                .groupBy { it.loanId }
                .map { (loanId, records) ->
                    val loanName = allLoans.firstOrNull { it.id == loanId }?.name
                        ?: records.firstOrNull()?.loanName
                        ?: ""
                    LoanPaymentYearSummary(
                        loanId = loanId,
                        loanName = loanName,
                        interestPaidThisYear = records.filter { it.paymentType.equals("INTEREST", ignoreCase = true) }.sumOf { it.amount },
                        principalPaidThisYear = records.filter { it.paymentType.equals("PRINCIPAL", ignoreCase = true) }.sumOf { it.amount },
                        settlementPaidThisYear = records.filter { it.paymentType.equals("SETTLEMENT", ignoreCase = true) }.sumOf { it.amount },
                        lastPaymentDate = records.maxOfOrNull { it.paymentDate } ?: 0L
                    )
                }
                .sortedByDescending { it.interestPaidThisYear + it.principalPaidThisYear + it.settlementPaidThisYear }

            val goalTotals = goalsSnap.documents.map { summarizeGoalTarget(it) }
            val goalTargetsTotal = goalTotals.sumOf { it.first }
            val goalSavedTotal = goalTotals.sumOf { it.second }

            val activeLoans = allLoans.filter { it.status != "ARCHIVED" }
            val archivedLoans = allLoans.filter { it.status == "ARCHIVED" }

            val totalBorrowedActive = activeLoans.sumOf { it.amount }
            val totalBorrowedAll = allLoans.sumOf { it.amount }
            val monthlyInterestBurden = activeLoans.sumOf { it.monthlyInterest }
            val totalInterestPaidThisYear = paymentTotalsByLoan.sumOf { it.interestPaidThisYear }
            val totalPrincipalPaidThisYear = paymentTotalsByLoan.sumOf { it.principalPaidThisYear }
            val outstandingPrincipal = activeLoans.sumOf { it.remainingPrincipal }
            val overdueLoansCount = activeLoans.count { it.overdue }
            val upcomingDueLoansCount = activeLoans.count { !it.overdue && it.dueDate > 0L && it.daysUntilDue in 0L..30L }
            val highestInterestLoanName = activeLoans.maxByOrNull { it.monthlyInterest }?.name.orEmpty()
            val highestPrincipalLoanName = activeLoans.maxByOrNull { it.remainingPrincipal }?.name.orEmpty()
            val recommendedLoanToCloseFirst = activeLoans
                .sortedWith(
                    compareByDescending<FinancialLoanSnapshot> { if (it.overdue) 1 else 0 }
                        .thenByDescending { it.monthlyInterest }
                        .thenByDescending { it.remainingPrincipal }
                )
                .firstOrNull()
                ?.name
                .orEmpty()

            UserFinancialSummary(
                uid = uid,
                displayName = profileSnap.getString("name") ?: "",
                email = profileSnap.getString("email") ?: "",
                activeLoansCount = activeLoans.size,
                archivedLoansCount = archivedLoans.size,
                goalsCount = goalsSnap.size(),
                totalBorrowedActive = totalBorrowedActive,
                totalBorrowedAll = totalBorrowedAll,
                monthlyInterestBurden = monthlyInterestBurden,
                totalInterestPaidThisYear = totalInterestPaidThisYear,
                totalPrincipalPaidThisYear = totalPrincipalPaidThisYear,
                outstandingPrincipal = outstandingPrincipal,
                overdueLoansCount = overdueLoansCount,
                upcomingDueLoansCount = upcomingDueLoansCount,
                highestInterestLoanName = highestInterestLoanName,
                highestPrincipalLoanName = highestPrincipalLoanName,
                recommendedLoanToCloseFirst = recommendedLoanToCloseFirst,
                goalTargetsTotal = goalTargetsTotal,
                goalSavedTotal = goalSavedTotal,
                loanSnapshots = allLoans,
                paymentTotalsByLoan = paymentTotalsByLoan
            )
        }
    }

    private suspend fun completeChatRequest(
        model: String,
        messages: List<OpenRouterMessage>,
        temperature: Double,
        maxTokens: Int
    ): AiTextResponse {
        Log.d(TAG, "OpenRouter request url=$OPENROUTER_CHAT_COMPLETIONS_URL model=$model")

        val httpResponse: Response<OpenRouterChatResponse> = openRouterApi.createChatCompletion(
            OpenRouterChatRequest(
                model = model,
                messages = messages,
                temperature = temperature,
                maxTokens = maxTokens,
                stream = false
            )
        )

        Log.d(TAG, "OpenRouter response status=${httpResponse.code()} message=${httpResponse.message()} model=$model")

        if (!httpResponse.isSuccessful) {
            val errorBody = httpResponse.errorBody()?.string().orEmpty()
            Log.e(
                TAG,
                "OpenRouter error status=${httpResponse.code()} model=$model body=$errorBody"
            )
            throw OpenRouterRequestException(
                model = model,
                statusCode = httpResponse.code(),
                responseBody = errorBody
            )
        }

        val response = httpResponse.body()
            ?: throw IllegalStateException("OpenRouter returned an empty response body.")

        val text = response.choices.firstOrNull()?.message?.content?.trim().orEmpty()
        if (text.isBlank()) {
            throw IllegalStateException("OpenRouter returned an empty response.")
        }
        return AiTextResponse(
            text = text,
            modelName = model,
            cached = false
        )
    }

    private suspend fun completeWithFallback(
        messages: List<OpenRouterMessage>,
        temperature: Double,
        maxTokens: Int
    ): AiTextResponse {
        val models = listOf(PRIMARY_MODEL, FALLBACK_MODEL)
        var lastError: Throwable? = null

        for (model in models) {
            for (attempt in 0 until 2) {
                try {
                    return completeChatRequest(model, messages, temperature, maxTokens)
                } catch (e: Throwable) {
                    lastError = e
                    if (!isRetryable(e) || attempt == 1) {
                        break
                    }
                    Log.w(TAG, "Retrying OpenRouter model $model after transient failure", e)
                    delay(700L * (attempt + 1))
                }
            }
            Log.w(TAG, "Model $model failed; trying fallback if available", lastError)
        }

        throw (lastError ?: IllegalStateException("OpenRouter request failed."))
    }

    suspend fun answerQuestion(
        question: String,
        summaryOverride: UserFinancialSummary? = null
    ): AiTextResponse {
        return withContext(Dispatchers.IO) {
            val uid = requireUid()
            val questionKey = normalizeTextForCache(question)

            try {
                val summary = summaryOverride ?: loadCurrentUserSummary()
                val summaryJson = summaryToJson(summary)
                val fingerprint = sha256(summaryJson)
                val exactKey = cacheKey(MODE_CHAT, questionKey, fingerprint)

                cacheDao.getByKey(exactKey)?.let { cached ->
                    return@withContext AiTextResponse(
                        text = cached.responseText,
                        modelName = cached.modelName,
                        cached = true
                    )
                }

                val messages = listOf(
                    OpenRouterMessage("system", buildSystemPrompt()),
                    OpenRouterMessage("user", buildChatUserPrompt(summaryJson, question))
                )
                val result = completeWithFallback(messages, temperature = 0.2, maxTokens = 600)

                cacheDao.upsert(
                    AiCacheEntity(
                        cacheKey = exactKey,
                        userUid = uid,
                        mode = MODE_CHAT,
                        questionKey = questionKey,
                        summaryFingerprint = fingerprint,
                        responseText = result.text,
                        modelName = result.modelName,
                        createdAt = System.currentTimeMillis()
                    )
                )
                result
            } catch (summaryError: Exception) {
                Log.w(TAG, "Unable to refresh Firestore summary for AI chat; using cached answer if available.", summaryError)
                cacheDao.getLatestByQuestion(uid, MODE_CHAT, questionKey)?.let { cached ->
                    return@withContext AiTextResponse(
                        text = cached.responseText,
                        modelName = cached.modelName,
                        cached = true
                    )
                }
                throw summaryError
            }
        }
    }

    suspend fun analyzeReceipt(rawText: String): ReceiptAnalysisResponse {
        return withContext(Dispatchers.IO) {
            val uid = requireUid()
            val normalized = normalizeTextForCache(rawText)
            val fingerprint = sha256(rawText)
            val exactKey = cacheKey(MODE_RECEIPT, normalized, fingerprint)

            cacheDao.getByKey(exactKey)?.let { cached ->
                val cachedJson = extractJsonObject(cached.responseText)
                    ?: throw IllegalStateException("Cached receipt analysis is invalid.")
                val cachedResult = receiptAdapter.fromJson(cachedJson)
                    ?: throw IllegalStateException("Cached receipt analysis could not be parsed.")
                return@withContext ReceiptAnalysisResponse(
                    result = cachedResult,
                    modelName = cached.modelName,
                    cached = true
                )
            }

            val messages = listOf(
                OpenRouterMessage("system", buildReceiptSystemPrompt()),
                OpenRouterMessage("user", buildReceiptUserPrompt(rawText.take(5000)))
            )

            try {
                val response = completeWithFallback(messages, temperature = 0.0, maxTokens = 350)
                Log.d(TAG, "Receipt AI raw response model=${response.modelName} body=${response.text}")
                val jsonCandidate = extractJsonObject(response.text)
                    ?: throw IllegalStateException("Receipt analysis did not return JSON.")
                val parsed = receiptAdapter.fromJson(jsonCandidate)
                    ?: throw IllegalStateException("Receipt JSON could not be parsed.")

                cacheDao.upsert(
                    AiCacheEntity(
                        cacheKey = exactKey,
                        userUid = uid,
                        mode = MODE_RECEIPT,
                        questionKey = normalized,
                        summaryFingerprint = fingerprint,
                        responseText = jsonCandidate,
                        modelName = response.modelName,
                        createdAt = System.currentTimeMillis()
                    )
                )

                ReceiptAnalysisResponse(
                    result = parsed,
                    modelName = response.modelName,
                    cached = false
                )
            } catch (aiError: Exception) {
                Log.e(TAG, "Receipt AI analysis failed", aiError)
                cacheDao.getLatestByQuestion(uid, MODE_RECEIPT, normalized)?.let { cached ->
                    val cachedJson = extractJsonObject(cached.responseText)
                        ?: throw aiError
                    val cachedResult = receiptAdapter.fromJson(cachedJson)
                        ?: throw aiError
                    return@withContext ReceiptAnalysisResponse(
                        result = cachedResult,
                        modelName = cached.modelName,
                        cached = true
                    )
                }
                throw aiError
            }
        }
    }
}
