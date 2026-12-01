package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memories",
    indices = [Index(value = ["characterId", "factKey"], unique = true)]
)
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val characterId: String,
    val factKey: String,
    val factValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_characters")
data class CustomCharacterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val relationshipRole: String,
    val callUserAs: String,
    val language: String,
    val voiceName: String,
    val interests: String,
    val description: String,
    val funLevel: Float,
    val emotionLevel: Float,
    val seriousnessLevel: Float,
    val talkativenessLevel: Float,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_history")
data class CallHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val callType: String, // "AUDIO" or "VIDEO"
    val durationSeconds: Long,
    val modeName: String,
    val characterName: String,
    val actionsJson: String = "[]"
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["profileId", "timestamp"])]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: String,
    val sender: String, // "USER" or "GIRL"
    val text: String,
    val source: String = SOURCE_TEXT, // "TEXT" or "CALL"
    val timestamp: Long = System.currentTimeMillis()
) {
    companion object {
        const val SENDER_USER = "USER"
        const val SENDER_GIRL = "GIRL"
        const val SOURCE_TEXT = "TEXT"
        const val SOURCE_CALL = "CALL"
    }
}

@Entity(tableName = "girl_relations")
data class GirlRelationEntity(
    @PrimaryKey val profileId: String,
    val modeId: String,
    val bondPoints: Int = 0,
    val dateScenarioId: String = "cozy_room",
    val customName: String = "",
    val customRole: String = "",
    val customCallUserAs: String = "",
    val customDescription: String = "",
    val lastMessagePreview: String = "",
    val lastMessageTime: Long = 0L
)
