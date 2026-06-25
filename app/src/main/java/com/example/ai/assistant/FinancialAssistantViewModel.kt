package com.example.ai.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatMessage
import com.example.ai.ChatRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AssistantUiState(
    val input: String = "",
    val isSending: Boolean = false,
    val error: String? = null
)

class FinancialAssistantViewModel(
    val chatHistoryManager: ChatHistoryManager,
    private val assistantService: FinancialAssistantService
) : ViewModel() {

    val messages: StateFlow<List<AiChatMessage>> = chatHistoryManager.messages

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    fun updateInput(text: String) {
        _uiState.value = _uiState.value.copy(input = text, error = null)
    }

    fun clearChat() {
        chatHistoryManager.clearHistory()
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun submitPrompt(prompt: String) {
        sendMessage(prompt, clearInput = false)
    }

    fun sendMessage(question: String = _uiState.value.input, clearInput: Boolean = true) {
        val prompt = question.trim()
        if (prompt.isBlank()) return

        if (clearInput) {
            _uiState.value = _uiState.value.copy(input = "")
        }

        chatHistoryManager.addMessage(
            AiChatMessage(role = ChatRole.USER, content = prompt)
        )

        _uiState.value = _uiState.value.copy(isSending = true, error = null)

        viewModelScope.launch {
            try {
                // Pass the history up to the current question so context is available
                // We exclude the just-added user message from history because answerQuestion appends it in the system prompts logic, or we let the service do it.
                // Wait, FinancialAssistantService.kt does: messages.add(currentQuestion) and takes history. So we should pass history without the current question.
                val historyToPass = chatHistoryManager.messages.value.dropLast(1)
                
                val response = assistantService.answerQuestion(prompt, historyToPass)
                
                chatHistoryManager.addMessage(
                    AiChatMessage(
                        role = ChatRole.ASSISTANT,
                        content = response.text,
                        cached = response.cached
                    )
                )
                
                _uiState.value = _uiState.value.copy(isSending = false, error = null)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSending = false,
                    error = "I couldn't reach my financial brain right now. Please check your connection and try again."
                )
            }
        }
    }
}

class FinancialAssistantViewModelFactory(
    private val chatHistoryManager: ChatHistoryManager,
    private val assistantService: FinancialAssistantService
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FinancialAssistantViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FinancialAssistantViewModel(chatHistoryManager, assistantService) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
