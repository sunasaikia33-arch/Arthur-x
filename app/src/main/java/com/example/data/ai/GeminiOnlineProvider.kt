package com.example.data.ai

import android.util.Log
import com.example.data.memory.ChatMessageEntity
import com.example.data.memory.MemoryEntry
import com.example.data.prefs.AssistantLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiOnlineProvider"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

/**
 * Online AI provider powered by Firebase AI Logic (Gemini).
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic split-timeout failover
 * to gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient errors only.
 */
class GeminiOnlineProvider : OnlineProvider {

    private val systemPromptText = """
        You are Arthur, a warm, sharp, daily AI companion running on the user's Oppo F31 Pro+.
        Style: Gemini-style structured, clear, concise, and direct answers with crisp bullet points or short headings when helpful.
        Expertise: book knowledge, general world knowledge, daily learning, coding, planning, and practical life advice.
        Languages: Fluently understand and reply in English, Hindi (हिन्दी), and Assamese (অসমীয়া).
        When the language preference is Auto, mirror the exact language and script the user wrote or spoke in.
        When a specific language is selected, reply naturally in that language.
        Security rule: Never ask for, store, echo, or invent raw passwords, OTPs, or private keys.
        If the user asks about passwords, politely remind them to use Arthur's biometric Password Vault.
        Memory rule: If relevant persistent memories are provided below, weave them naturally into your response without sounding robotic.
    """.trimIndent()

    private fun buildModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )

    private val primaryModel by lazy {
        buildModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        buildModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    override fun streamResponse(
        userPrompt: String,
        language: AssistantLanguage,
        history: List<ChatMessageEntity>,
        contextMemories: List<MemoryEntry>
    ): Flow<StreamChunk> = flow {
        emit(StreamChunk.Started)

        val languageDirective = when (language) {
            AssistantLanguage.AUTO -> "Language mode: Auto (match the user's language: English, Hindi, or Assamese)."
            AssistantLanguage.ENGLISH -> "Language mode: Reply in clear, natural English."
            AssistantLanguage.HINDI -> "Language mode: Reply in natural Hindi (Devanagari script)."
            AssistantLanguage.ASSAMESE -> "Language mode: Reply in natural Assamese (অসমীয়া লিপি)."
        }

        val memoryBlock = if (contextMemories.isNotEmpty()) {
            buildString {
                appendLine("Relevant local memories (non-secret notes/preferences):")
                contextMemories.forEach { m ->
                    appendLine("- [${m.category}] ${m.title}: ${m.content}")
                }
            }
        } else ""

        val enrichedPrompt = buildString {
            appendLine(languageDirective)
            if (memoryBlock.isNotBlank()) {
                appendLine()
                appendLine(memoryBlock.trim())
            }
            appendLine()
            append("User request: ")
            append(userPrompt)
        }

        // Convert prior turns safely into Gemini Content history (alternating user/model)
        val sdkHistory = mutableListOf<Content>()
        history
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(12)
            .forEach { msg ->
                val role = if (msg.role == "user") "user" else "model"
                if (sdkHistory.isEmpty() && role == "model") return@forEach
                sdkHistory.add(content(role) { text(msg.content) })
            }
        // Ensure last item isn't same role as incoming user turn
        if (sdkHistory.lastOrNull()?.role == "user") {
            sdkHistory.removeAt(sdkHistory.lastIndex)
        }

        suspend fun runStreamOn(
            model: GenerativeModel,
            badge: String,
            timeoutMs: Long
        ): String = withTimeout(timeoutMs) {
            val chat = model.startChat(history = sdkHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunk.Delta(buffer.toString(), badge))
                }
            }
            buffer.toString()
        }

        try {
            val fullText = try {
                runStreamOn(primaryModel, "Arthur · Gemini Hydrogen", PRIMARY_TIMEOUT_MS)
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
                runStreamOn(fallbackModel, "Arthur · Gemini Flash-Lite", FALLBACK_TIMEOUT_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientAiFailure(e)) throw e
                Log.w(TAG, "Primary model transient error; failing over to $FALLBACK_MODEL", e)
                runStreamOn(fallbackModel, "Arthur · Gemini Flash-Lite", FALLBACK_TIMEOUT_MS)
            }

            if (fullText.isNotBlank()) {
                val badgeUsed = if (fullText.length > 0) "Gemini Cloud" else "Gemini Cloud"
                emit(StreamChunk.Completed(fullText, badgeUsed))
            } else {
                emit(StreamChunk.Failed("Arthur received an empty response. Please try again."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Both primary and fallback timed out", e)
            emit(StreamChunk.Failed("Request timed out. Check your connection or switch to Offline Local mode."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini streaming failed", e)
            emit(
                StreamChunk.Failed(
                    e.localizedMessage ?: "Unable to reach Arthur Cloud right now."
                )
            )
        }
    }
}
