package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories WHERE characterId = :characterId ORDER BY updatedAt DESC")
    fun observeMemoriesForCharacter(characterId: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE characterId = :characterId ORDER BY updatedAt DESC")
    suspend fun getMemoriesForCharacter(characterId: String): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE characterId = :characterId AND factKey = :factKey")
    suspend fun deleteByKey(characterId: String, factKey: String): Int

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memories WHERE characterId = :characterId")
    suspend fun deleteAllForCharacter(characterId: String)

    @Query("DELETE FROM memories")
    suspend fun deleteAll()
}

@Dao
interface CustomCharacterDao {
    @Query("SELECT * FROM custom_characters ORDER BY createdAt DESC")
    fun observeAllCharacters(): Flow<List<CustomCharacterEntity>>

    @Query("SELECT * FROM custom_characters WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomCharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(character: CustomCharacterEntity)

    @Query("DELETE FROM custom_characters WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM custom_characters")
    suspend fun deleteAll()
}

@Dao
interface CallHistoryDao {
    @Query("SELECT * FROM call_history ORDER BY timestamp DESC")
    fun observeAllHistory(): Flow<List<CallHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CallHistoryEntity): Long

    @Query("DELETE FROM call_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM call_history")
    suspend fun deleteAll()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE profileId = :profileId ORDER BY timestamp ASC, id ASC")
    fun observeMessagesForProfile(profileId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE profileId = :profileId ORDER BY timestamp DESC, id DESC LIMIT :limit")
    suspend fun getRecentMessagesDesc(profileId: String, limit: Int = 24): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: String)

    @Query("DELETE FROM chat_messages")
    suspend fun deleteAll()
}

@Dao
interface GirlRelationDao {
    @Query("SELECT * FROM girl_relations")
    fun observeAll(): Flow<List<GirlRelationEntity>>

    @Query("SELECT * FROM girl_relations WHERE profileId = :profileId LIMIT 1")
    fun observeById(profileId: String): Flow<GirlRelationEntity?>

    @Query("SELECT * FROM girl_relations WHERE profileId = :profileId LIMIT 1")
    suspend fun getById(profileId: String): GirlRelationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(relation: GirlRelationEntity)

    @Query("UPDATE girl_relations SET modeId = :modeId")
    suspend fun updateAllModes(modeId: String)

    @Query("DELETE FROM girl_relations")
    suspend fun deleteAll()
}
