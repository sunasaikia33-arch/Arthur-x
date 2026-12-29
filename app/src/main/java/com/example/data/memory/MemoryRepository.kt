package com.example.data.memory

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MemoryRepository(
    private val memoryDao: MemoryDao,
    private val chatDao: ChatDao
) {
    val allMemories: Flow<List<MemoryEntry>> = memoryDao.observeAll()
    val allMessages: Flow<List<ChatMessageEntity>> = chatDao.observeMessages()

    suspend fun saveMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        tags: String = "",
        language: String = "en",
        isPinned: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        val cleanTitle = title.trim()
        val cleanContent = content.trim()
        val vector = VectorUtils.computeEmbedding("$cleanTitle $cleanContent $tags")
        val now = System.currentTimeMillis()
        memoryDao.insert(
            MemoryEntry(
                title = cleanTitle,
                content = cleanContent,
                category = category.name,
                tags = tags.trim(),
                language = language,
                isPinned = isPinned,
                embeddingBase64 = VectorUtils.encode(vector),
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateMemory(entry: MemoryEntry) = withContext(Dispatchers.IO) {
        val vector = VectorUtils.computeEmbedding("${entry.title} ${entry.content} ${entry.tags}")
        memoryDao.update(
            entry.copy(
                title = entry.title.trim(),
                content = entry.content.trim(),
                tags = entry.tags.trim(),
                embeddingBase64 = VectorUtils.encode(vector),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun togglePin(id: Long, currentPinned: Boolean) = withContext(Dispatchers.IO) {
        memoryDao.setPinned(id, !currentPinned)
    }

    suspend fun deleteMemory(id: Long) = withContext(Dispatchers.IO) {
        memoryDao.deleteById(id)
    }

    /**
     * Hybrid offline retrieval combining Room FTS4 lexical matches with local cosine similarity
     * across multilingual hashed embeddings. Pinned memories receive a slight relevance boost.
     */
    suspend fun searchHybrid(query: String, maxResults: Int = 8): List<ScoredMemory> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            val all = memoryDao.getAllOnce()
            if (trimmed.isEmpty()) {
                return@withContext all.take(maxResults).map { ScoredMemory(it, 1f) }
            }

            // Parameterized sanitized FTS4 prefix query (never raw concatenated user syntax)
            val safeTokens = trimmed
                .split(Regex("\\s+"))
                .map { it.replace(Regex("[^\\p{L}\\p{N}]"), "") }
                .filter { it.length >= 2 }

            val ftsHits = if (safeTokens.isNotEmpty()) {
                val ftsQuery = safeTokens.joinToString(" OR ") { "$it*" }
                try {
                    memoryDao.searchFts(ftsQuery).map { it.id }.toSet()
                } catch (_: Exception) {
                    emptySet()
                }
            } else {
                emptySet()
            }

            val queryVec = VectorUtils.computeEmbedding(trimmed)
            val lower = trimmed.lowercase()

            all.map { entry ->
                val docVec = VectorUtils.decode(entry.embeddingBase64)
                val cosine = if (docVec.size == VectorUtils.VECTOR_DIM) {
                    VectorUtils.cosineSimilarity(queryVec, docVec).coerceAtLeast(0f)
                } else 0f
                val ftsBoost = if (entry.id in ftsHits) 0.45f else 0f
                val substringBoost = if (
                    entry.title.lowercase().contains(lower) ||
                    entry.content.lowercase().contains(lower) ||
                    entry.tags.lowercase().contains(lower)
                ) 0.35f else 0f
                val pinBoost = if (entry.isPinned) 0.08f else 0f
                ScoredMemory(entry, (cosine + ftsBoost + substringBoost + pinBoost).coerceAtMost(1.5f))
            }
                .filter { it.score >= 0.14f }
                .sortedByDescending { it.score }
                .take(maxResults)
        }

    suspend fun getContextMemories(query: String, limit: Int = 5): List<MemoryEntry> =
        withContext(Dispatchers.IO) {
            val pinned = memoryDao.getPinned()
            val scored = searchHybrid(query, maxResults = limit).map { it.entry }
            (pinned + scored).distinctBy { it.id }.take(limit)
        }

    suspend fun saveChatMessage(
        role: String,
        content: String,
        languageCode: String = "en",
        sourceBadge: String = "Gemini Cloud",
        referencedMemoryIds: List<Long> = emptyList(),
        isError: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        chatDao.insertMessage(
            ChatMessageEntity(
                role = role,
                content = content,
                languageCode = languageCode,
                sourceBadge = sourceBadge,
                referencedMemoryIds = referencedMemoryIds.joinToString(","),
                isError = isError
            )
        )
    }

    suspend fun getRecentChatMessages(limit: Int = 16): List<ChatMessageEntity> =
        withContext(Dispatchers.IO) {
            chatDao.getRecentMessages(limit).reversed()
        }

    suspend fun clearChat() = withContext(Dispatchers.IO) {
        chatDao.clearAll()
    }

    /**
     * Exports all persistent memories to a portable JSON backup format (no vault passwords ever).
     */
    suspend fun exportMemoriesAsJson(): String = withContext(Dispatchers.IO) {
        val entries = memoryDao.getAllOnce()
        val root = JSONObject().apply {
            put("app", "Arthur")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            val array = JSONArray()
            for (e in entries) {
                array.put(
                    JSONObject().apply {
                        put("title", e.title)
                        put("content", e.content)
                        put("category", e.category)
                        put("tags", e.tags)
                        put("language", e.language)
                        put("isPinned", e.isPinned)
                        put("createdAt", e.createdAt)
                        put("updatedAt", e.updatedAt)
                    }
                )
            }
            put("memories", array)
        }
        root.toString(2)
    }

    /**
     * Imports memories from a validated JSON backup string. Returns count imported.
     */
    suspend fun importMemoriesFromJson(jsonString: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(jsonString)
        val array = root.getJSONArray("memories")
        var imported = 0
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val title = obj.optString("title", "").trim()
            val content = obj.optString("content", "").trim()
            if (title.isEmpty() || content.isEmpty()) continue
            val categoryRaw = obj.optString("category", MemoryCategory.NOTE.name)
            val category = MemoryCategory.entries.firstOrNull { it.name == categoryRaw }
                ?: MemoryCategory.NOTE
            saveMemory(
                title = title.take(120),
                content = content.take(4000),
                category = category,
                tags = obj.optString("tags", "").take(200),
                language = obj.optString("language", "en").take(10),
                isPinned = obj.optBoolean("isPinned", false)
            )
            imported++
        }
        imported
    }
}
