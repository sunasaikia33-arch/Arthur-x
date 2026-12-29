package com.example.data.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiImageGenProvider"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val IMAGE_TIMEOUT_MS = 60_000L

/**
 * Runtime image generator powered by Firebase AI Logic (gemini-nano-banana-2.1).
 * Surfaces authentic errors (never substitutes procedural or bundled fallback art).
 */
class GeminiImageGenProvider : ImageGenProvider {

    private val model: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    override suspend fun generateImage(prompt: String): ImageGenResult {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return ImageGenResult.Error("Enter a description for the image you want to create.")
        }
        return try {
            val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                val response = model.generateContent(cleanPrompt)
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                    ?.image
            }
            if (bitmap != null) {
                ImageGenResult.Success(bitmap, IMAGE_MODEL)
            } else {
                ImageGenResult.Error("No image was returned by the model. Try a different prompt.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            ImageGenResult.Error("Image generation timed out after 60 seconds. Please retry.")
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Image generation quota exceeded", e)
            ImageGenResult.Error("Image generation quota reached. Please try again later or check your Firebase Blaze plan.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            ImageGenResult.Error(e.localizedMessage ?: "Image generation failed.")
        }
    }
}
