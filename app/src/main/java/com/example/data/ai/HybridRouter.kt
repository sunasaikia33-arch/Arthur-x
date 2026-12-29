package com.example.data.ai

import android.graphics.Bitmap
import com.example.data.memory.ChatMessageEntity
import com.example.data.memory.MemoryEntry
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.RoutingMode
import kotlinx.coroutines.flow.Flow

/**
 * Clean contract for cloud LLM inference (backed by Firebase AI Logic / Gemini).
 */
interface OnlineProvider {
    fun streamResponse(
        userPrompt: String,
        language: AssistantLanguage,
        history: List<ChatMessageEntity>,
        contextMemories: List<MemoryEntry>
    ): Flow<StreamChunk>
}

/**
 * Clean contract for offline local intents, vector memory recall, and future local SLM weights.
 * TODO: Plug in MediaPipe LLM Inference API or llama.cpp JNI runner once quantized GGUF model
 * weights (e.g., Gemma 3 1B / Qwen 2.5 1.5B int4) are downloaded to app internal storage.
 */
interface OfflineProvider {
    suspend fun handleOffline(
        userPrompt: String,
        language: AssistantLanguage,
        contextMemories: List<MemoryEntry>
    ): OfflineResult
}

/**
 * Clean contract for runtime AI image generation (backed by gemini-nano-banana-2.1).
 */
interface ImageGenProvider {
    suspend fun generateImage(prompt: String): ImageGenResult
}

sealed interface StreamChunk {
    data object Started : StreamChunk
    data class Delta(val text: String, val modelBadge: String) : StreamChunk
    data class Completed(val fullText: String, val modelBadge: String) : StreamChunk
    data class Failed(val errorMessage: String) : StreamChunk
}

sealed interface OfflineResult {
    data class Handled(
        val replyText: String,
        val actionLabel: String? = null,
        val badge: String = "Local Intent"
    ) : OfflineResult

    data class NotLocalIntent(
        val fallbackReply: String,
        val badge: String = "Offline Mode"
    ) : OfflineResult
}

sealed interface ImageGenResult {
    data class Success(val bitmap: Bitmap, val modelName: String) : ImageGenResult
    data class Error(val message: String) : ImageGenResult
}

enum class RouteTarget { ONLINE_GEMINI, OFFLINE_LOCAL }

object HybridRouterPolicy {
    /**
     * Decides whether a prompt should execute locally or via Gemini cloud.
     * Local device intents (alarm, timer, open app, quick math) always fire locally for
     * sub-second response and zero network overhead.
     */
    fun decide(
        prompt: String,
        isOnline: Boolean,
        routingMode: RoutingMode,
        isLocalIntent: Boolean
    ): RouteTarget {
        if (isLocalIntent) return RouteTarget.OFFLINE_LOCAL
        return when (routingMode) {
            RoutingMode.OFFLINE_ONLY -> RouteTarget.OFFLINE_LOCAL
            RoutingMode.CLOUD_ONLY -> if (isOnline) RouteTarget.ONLINE_GEMINI else RouteTarget.OFFLINE_LOCAL
            RoutingMode.AUTO_HYBRID -> if (isOnline) RouteTarget.ONLINE_GEMINI else RouteTarget.OFFLINE_LOCAL
        }
    }
}
