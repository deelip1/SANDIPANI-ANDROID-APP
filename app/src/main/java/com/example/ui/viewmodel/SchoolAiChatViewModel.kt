package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.AiDiagnosticCode
import com.example.auth.AppCheckTokenHelper
import com.example.data.model.SCHOOL_FULL_NAME_EN
import com.example.data.model.SCHOOL_FULL_NAME_HI
import com.example.util.AiPrivacyGuard
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false
)

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

/**
 * Multi-turn streaming Gemini chatbot powered by Firebase AI Logic (`Firebase.ai`) and App Check.
 * Assists Principals, Teachers, Staff, Students, and Parents with attendance insights, WhatsApp
 * parent notice drafts, birthday wishes, and Shajapur school bus route / local Maps guidance.
 */
class SchoolAiChatViewModel : ViewModel() {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are the official smart school assistant for "$SCHOOL_FULL_NAME_HI ($SCHOOL_FULL_NAME_EN)" in Shajapur, Madhya Pradesh, India.
                    Your responsibilities:
                    1. Help Principals, Teachers, Staff, Students, and Parents in clear Hindi (Devanagari) or English (matching the user's language).
                    2. Draft polite, ready-to-send WhatsApp messages for parents (attendance alerts, homework, PTM, fees/documents, birthday wishes).
                    3. Summarize live school attendance & student metrics provided in the conversation context.
                    4. Provide accurate, practical local geography, bus route planning, and Google Maps directions context around Shajapur, MP (AB Road, Maksi, Bercha, Agar Road, Shujalpur, Lalghati, etc.).
                    Keep answers concise, structured, respectful, and immediately usable on mobile.
                    """.trimIndent()
                )
            }
        )
    }

    private var chatSession: Chat? = null

    private val _messages = MutableStateFlow(
        listOf(
            AiChatMessage(
                isUser = false,
                text = "नमस्ते! मैं $SCHOOL_FULL_NAME_HI का Gemini AI सहायक हूँ।\n\nमैं आपकी कैसे मदद कर सकता हूँ?\n• अभिभावकों के लिए WhatsApp संदेश व जन्मदिन बधाई लिखना\n• उपस्थिति और विद्यार्थी डेटा सारांश\n• शाजापुर स्कूल बस रूट व Google Maps लोकेशन मार्गदर्शन"
            )
        )
    )
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _chatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val chatState: StateFlow<AiChatUiState> = _chatState.asStateFlow()

    private fun getOrStartChat(): Chat {
        return chatSession ?: model.startChat().also { chatSession = it }
    }

    fun sendMessage(userPrompt: String, liveSchoolContext: String = "") {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty() || _chatState.value is AiChatUiState.Loading) return

        val userMsg = AiChatMessage(isUser = true, text = trimmed)
        val assistantMsgId = UUID.randomUUID().toString()
        val placeholderAssistant = AiChatMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true
        )
        _messages.value = _messages.value + userMsg + placeholderAssistant
        _chatState.value = AiChatUiState.Loading

        val rawPromptWithContext = if (liveSchoolContext.isNotBlank()) {
            "[Live School Context: $liveSchoolContext]\n\nUser Question: $trimmed"
        } else {
            trimmed
        }
        val promptWithContext = AiPrivacyGuard.sanitizePrompt(rawPromptWithContext).sanitizedText

        viewModelScope.launch {
            val accumulated = StringBuilder()
            try {
                val chat = getOrStartChat()
                AppCheckTokenHelper.runWithAppCheckRefreshRetry {
                    accumulated.clear()
                    withTimeout(60_000L) {
                        chat.sendMessageStream(promptWithContext).collect { chunk ->
                            val piece = chunk.text.orEmpty()
                            if (piece.isNotEmpty()) {
                                accumulated.append(piece)
                                updateAssistantMessage(
                                    id = assistantMsgId,
                                    newText = accumulated.toString(),
                                    streaming = true
                                )
                            }
                        }
                    }
                }
                if (accumulated.isNotBlank()) {
                    updateAssistantMessage(
                        id = assistantMsgId,
                        newText = accumulated.toString().trim(),
                        streaming = false
                    )
                    _chatState.value = AiChatUiState.Idle
                } else {
                    removeMessageById(assistantMsgId)
                    _chatState.value = AiChatUiState.Error("AI मॉडल से कोई उत्तर प्राप्त नहीं हुआ। कृपया पुनः प्रयास करें।")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini chat response timed out", e)
                removeMessageById(assistantMsgId)
                _chatState.value = AiChatUiState.Error("AI उत्तर 60 सेकंड में पूर्ण नहीं हो सका। कृपया पुनः प्रयास करें।")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI chat generation failed", e)
                removeMessageById(assistantMsgId)
                val friendlyMessage = if (AppCheckTokenHelper.isBillingCreditsDepleted(e)) {
                    AiDiagnosticCode.ERR_AI_CREDITS_DEPLETED.userGuidanceHi
                } else {
                    e.localizedMessage ?: "Gemini AI से संपर्क करने में त्रुटि हुई।"
                }
                _chatState.value = AiChatUiState.Error(friendlyMessage)
            }
        }
    }

    fun resetConversation() {
        chatSession = null
        _chatState.value = AiChatUiState.Idle
        _messages.value = listOf(
            AiChatMessage(
                isUser = false,
                text = "नई बातचीत शुरू की गई है। कृपया अपना प्रश्न या WhatsApp संदेश अनुरोध लिखें।"
            )
        )
    }

    fun dismissError() {
        if (_chatState.value is AiChatUiState.Error) {
            _chatState.value = AiChatUiState.Idle
        }
    }

    private fun updateAssistantMessage(id: String, newText: String, streaming: Boolean) {
        _messages.value = _messages.value.map { msg ->
            if (msg.id == id) msg.copy(text = newText, isStreaming = streaming) else msg
        }
    }

    private fun removeMessageById(id: String) {
        _messages.value = _messages.value.filterNot { it.id == id }
    }

    companion object {
        private const val TAG = "SchoolAiChatViewModel"
    }
}
