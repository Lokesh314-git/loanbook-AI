package com.example.ai.assistant

import com.example.ai.AiChatMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ChatHistoryManager(
    private val memoryService: FinancialMemoryService
) {
    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    init {
        loadHistory()
    }

    private fun loadHistory() {
        val history = memoryService.loadHistory()
        if (history.isEmpty()) {
            // Welcome message if history is empty
            _messages.value = listOf(
                AiChatMessage(
                    role = com.example.ai.ChatRole.ASSISTANT,
                    content = "Hi! I'm your LoanBook Financial Assistant 👋\nI can help you understand personal finance, budgeting, and how loans work. What would you like to learn today?"
                )
            )
        } else {
            _messages.value = history
        }
    }

    fun addMessage(message: AiChatMessage) {
        val currentList = _messages.value.toMutableList()
        currentList.add(message)
        _messages.value = currentList
        memoryService.saveHistory(currentList)
    }

    fun clearHistory() {
        memoryService.clearHistory()
        loadHistory() // Will restore the welcome message
    }
}
