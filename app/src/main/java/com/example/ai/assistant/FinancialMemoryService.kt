package com.example.ai.assistant

import android.content.Context
import android.content.SharedPreferences
import com.example.ai.AiChatMessage
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class FinancialMemoryService(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("financial_assistant_prefs", Context.MODE_PRIVATE)
    
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val type = Types.newParameterizedType(List::class.java, AiChatMessage::class.java)
    private val adapter = moshi.adapter<List<AiChatMessage>>(type)

    fun saveHistory(messages: List<AiChatMessage>) {
        val json = adapter.toJson(messages)
        prefs.edit().putString(KEY_HISTORY, json).apply()
    }

    fun loadHistory(): List<AiChatMessage> {
        val json = prefs.getString(KEY_HISTORY, null)
        if (json.isNullOrBlank()) {
            return emptyList()
        }
        return try {
            adapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    companion object {
        private const val KEY_HISTORY = "chat_history"
    }
}
