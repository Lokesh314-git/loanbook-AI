package com.example.ai.assistant

import android.util.Log
import com.example.ai.AiTextResponse
import com.example.ai.OpenRouterChatRequest
import com.example.ai.OpenRouterMessage
import com.example.ai.OpenRouterServiceFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class FinancialAssistantService {
    companion object {
        private const val TAG = "FinancialAssistantSvc"
        private const val MODEL = "deepseek/deepseek-r1"
        private const val FALLBACK_MODEL = "qwen/qwen-2.5-72b-instruct"
    }

    private val openRouterApi by lazy { OpenRouterServiceFactory.create() }

    private fun buildSystemPrompt(): String {
        return """
            You are the LoanBook Financial Assistant, a friendly and knowledgeable personal finance mentor.
            Your goal is to educate the user about personal finance, loans, interest, budgeting, and savings.
            - Be conversational, friendly, and encouraging.
            - Explain concepts in simple, easy-to-understand language.
            - Provide examples or bullet points to make complex topics clear.
            - Do not answer queries that require accessing the user's private database records (like "Who owes me money?"), politely explain that they should use the "Chat With Your Data" feature for that.
            - Focus your expertise on general financial advice, loan guidance, and investment education.
        """.trimIndent()
    }

    suspend fun answerQuestion(
        currentQuestion: String,
        history: List<com.example.ai.AiChatMessage>
    ): AiTextResponse {
        return withContext(Dispatchers.IO) {
            val messages = mutableListOf<OpenRouterMessage>()
            messages.add(OpenRouterMessage("system", buildSystemPrompt()))

            // Add history (limit to last 10 messages to prevent token bloat)
            val recentHistory = history.takeLast(10)
            for (msg in recentHistory) {
                val role = if (msg.role == com.example.ai.ChatRole.USER) "user" else "assistant"
                messages.add(OpenRouterMessage(role, msg.content))
            }

            // Add the new question
            messages.add(OpenRouterMessage("user", currentQuestion))

            try {
                val response = completeWithFallback(messages)
                AiTextResponse(
                    text = response,
                    modelName = MODEL, // Simplifying for now, might be fallback
                    cached = false
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to get AI response", e)
                throw e
            }
        }
    }

    private suspend fun completeWithFallback(
        messages: List<OpenRouterMessage>
    ): String {
        val models = listOf(MODEL, FALLBACK_MODEL)
        var lastError: Throwable? = null

        for (model in models) {
            try {
                val httpResponse = openRouterApi.createChatCompletion(
                    OpenRouterChatRequest(
                        model = model,
                        messages = messages,
                        temperature = 0.5,
                        maxTokens = 800
                    )
                )

                if (!httpResponse.isSuccessful) {
                    val errorBody = httpResponse.errorBody()?.string().orEmpty()
                    throw RuntimeException("HTTP ${httpResponse.code()}: $errorBody")
                }

                val response = httpResponse.body()
                    ?: throw IllegalStateException("Empty response body")

                val text = response.choices.firstOrNull()?.message?.content?.trim()
                if (!text.isNullOrBlank()) {
                    return text
                } else {
                    throw IllegalStateException("Empty response content")
                }
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Model ${model} failed", e)
            }
        }
        throw lastError ?: IllegalStateException("All models failed")
    }
}
