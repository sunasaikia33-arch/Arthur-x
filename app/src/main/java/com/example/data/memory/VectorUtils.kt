package com.example.data.memory

import android.util.Base64
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight on-device multilingual embedding helper (128-dim L2-normalized hashed feature vector).
 * Works across English, Hindi (Devanagari), and Assamese (Bengali-Assamese) Unicode codepoints
 * with zero external downloads and supports offline cosine similarity recall.
 */
object VectorUtils {
    const val VECTOR_DIM = 128

    fun computeEmbedding(text: String): FloatArray {
        val vec = FloatArray(VECTOR_DIM)
        val normalized = text.lowercase().trim()
        if (normalized.isEmpty()) return vec

        // Split on whitespace & common punctuation while preserving Devanagari/Assamese characters
        val tokens = normalized
            .split(Regex("[\\s,.;:!?()\\[\\]{}\"'`/\\\\|<>@#\$%^&*+=~-]+"))
            .filter { it.length >= 2 }

        for (token in tokens) {
            val h = abs(fnv1aHash(token))
            val bucket = h % VECTOR_DIM
            val sign = if ((h / VECTOR_DIM) % 2 == 0) 1f else -1f
            vec[bucket] += 1.4f * sign

            // Character 3-grams boost morphological & multilingual partial matching
            if (token.length >= 3) {
                for (i in 0..token.length - 3) {
                    val tri = token.substring(i, i + 3)
                    val th = abs(fnv1aHash(tri))
                    val tBucket = th % VECTOR_DIM
                    val tSign = if ((th / VECTOR_DIM) % 2 == 0) 1f else -1f
                    vec[tBucket] += 0.55f * tSign
                }
            }
        }

        // L2 normalize so dot product equals cosine similarity
        var sumSq = 0f
        for (v in vec) sumSq += v * v
        val norm = sqrt(sumSq)
        if (norm > 1e-6f) {
            for (i in vec.indices) vec[i] /= norm
        }
        return vec
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0f
        for (i in a.indices) dot += a[i] * b[i]
        return dot.coerceIn(-1f, 1f)
    }

    fun encode(vec: FloatArray): String {
        val buffer = ByteBuffer.allocate(vec.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (v in vec) buffer.putFloat(v)
        return Base64.encodeToString(buffer.array(), Base64.NO_WRAP)
    }

    fun decode(encoded: String): FloatArray {
        if (encoded.isBlank()) return FloatArray(0)
        return try {
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            FloatArray(bytes.size / 4) { buffer.float }
        } catch (_: IllegalArgumentException) {
            FloatArray(0)
        }
    }

    private fun fnv1aHash(input: String): Int {
        var hash = -0x7ee3623b // 2166136261u
        for (c in input) {
            hash = hash xor c.code
            hash *= 0x01000193 // 16777619
        }
        return hash
    }
}
