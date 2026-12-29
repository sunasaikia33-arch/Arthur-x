package com.example.data.memory

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey

enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    PROJECT("Project"),
    NOTE("Note"),
    FACT("Learned Fact"),
    BOOK_HIGHLIGHT("Book Note")
}

@Entity(tableName = "memories")
data class MemoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val category: String = MemoryCategory.NOTE.name,
    val tags: String = "",
    val language: String = "en",
    val isPinned: Boolean = false,
    val embeddingBase64: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Fts4(contentEntity = MemoryEntry::class)
@Entity(tableName = "memories_fts")
data class MemoryFtsEntity(
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "content") val content: String,
    @ColumnInfo(name = "tags") val tags: String
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "user" or "model"
    val content: String,
    val languageCode: String = "en",
    val sourceBadge: String = "Gemini Cloud",
    val referencedMemoryIds: String = "",
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class ScoredMemory(
    val entry: MemoryEntry,
    val score: Float
)
