package com.example.data

import com.example.data.db.AyeshaDatabase
import com.example.data.db.CallHistoryEntity
import com.example.data.db.ChatMessageEntity
import com.example.data.db.CustomCharacterEntity
import com.example.data.db.GirlRelationEntity
import com.example.data.db.MemoryEntity
import com.example.persona.AyeshaMode
import com.example.persona.GirlProfiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class AyeshaRepository(
    private val db: AyeshaDatabase,
    private val settingsRepository: SettingsRepository,
    private val keystoreManager: KeystoreManager
) {
    val allMemories: Flow<List<MemoryEntity>> = db.memoryDao().observeAllMemories()
    val customCharacters: Flow<List<CustomCharacterEntity>> =
        db.customCharacterDao().observeAllCharacters()
    val callHistory: Flow<List<CallHistoryEntity>> = db.callHistoryDao().observeAllHistory()
    val girlRelations: Flow<List<GirlRelationEntity>> = db.girlRelationDao().observeAll()

    fun observeMemoriesForCharacter(characterId: String): Flow<List<MemoryEntity>> =
        db.memoryDao().observeMemoriesForCharacter(characterId)

    suspend fun getMemoriesForCharacter(characterId: String): List<MemoryEntity> =
        db.memoryDao().getMemoriesForCharacter(characterId)

    suspend fun saveMemory(characterId: String, factKey: String, factValue: String): Boolean {
        val cleanKey = factKey.trim()
        val cleanVal = factValue.trim()
        if (cleanKey.isEmpty() || cleanVal.isEmpty()) return false
        if (SensitiveDataFilter.isSensitiveMemoryAttempt(cleanKey, cleanVal)) {
            return false
        }
        db.memoryDao().upsertMemory(
            MemoryEntity(
                characterId = characterId,
                factKey = cleanKey,
                factValue = cleanVal,
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun updateMemory(memory: MemoryEntity, newValue: String): Boolean {
        if (SensitiveDataFilter.isSensitiveMemoryAttempt(memory.factKey, newValue)) {
            return false
        }
        db.memoryDao().upsertMemory(
            memory.copy(factValue = newValue.trim(), updatedAt = System.currentTimeMillis())
        )
        return true
    }

    suspend fun deleteMemoryByKey(characterId: String, factKey: String): Boolean {
        return db.memoryDao().deleteByKey(characterId, factKey.trim()) > 0
    }

    suspend fun deleteMemoryById(id: Long) {
        db.memoryDao().deleteById(id)
    }

    suspend fun deleteAllMemories() {
        db.memoryDao().deleteAll()
    }

    suspend fun getCustomCharacter(id: String): CustomCharacterEntity? =
        db.customCharacterDao().getById(id)

    suspend fun saveCustomCharacter(character: CustomCharacterEntity) {
        db.customCharacterDao().upsert(character)
    }

    suspend fun deleteCustomCharacter(id: String) {
        db.customCharacterDao().deleteById(id)
        db.memoryDao().deleteAllForCharacter(id)
    }

    fun observeChatMessages(profileId: String): Flow<List<ChatMessageEntity>> =
        db.chatMessageDao().observeMessagesForProfile(profileId)

    suspend fun getRecentChatMessages(profileId: String, limit: Int = 20): List<ChatMessageEntity> =
        db.chatMessageDao().getRecentMessagesDesc(profileId, limit).reversed()

    suspend fun appendChatMessage(
        profileId: String,
        sender: String,
        text: String,
        source: String = ChatMessageEntity.SOURCE_TEXT
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        db.chatMessageDao().insert(
            ChatMessageEntity(
                profileId = profileId,
                sender = sender,
                text = clean,
                source = source,
                timestamp = now
            )
        )
        val existing = getOrCreateRelation(profileId)
        db.girlRelationDao().upsert(
            existing.copy(
                lastMessagePreview = clean.take(120),
                lastMessageTime = now
            )
        )
    }

    suspend fun clearChatForProfile(profileId: String) {
        db.chatMessageDao().deleteForProfile(profileId)
        val existing = getOrCreateRelation(profileId)
        db.girlRelationDao().upsert(
            existing.copy(
                lastMessagePreview = "",
                lastMessageTime = 0L
            )
        )
    }

    suspend fun getOrCreateRelation(profileId: String): GirlRelationEntity {
        val existing = db.girlRelationDao().getById(profileId)
        if (existing != null) return existing
        val profile = GirlProfiles.findById(profileId)
        val activeModeId = AyeshaMode.fromId(settingsRepository.settings.first().selectedModeId).id
        val created = GirlRelationEntity(
            profileId = profileId,
            modeId = activeModeId,
            bondPoints = 0,
            dateScenarioId = "cozy_room",
            lastMessagePreview = profile.openingMessageBn,
            lastMessageTime = 0L
        )
        db.girlRelationDao().upsert(created)
        return created
    }

    suspend fun updateRelation(relation: GirlRelationEntity) {
        db.girlRelationDao().upsert(relation)
    }

    suspend fun updateAllGirlModes(modeId: String) {
        db.girlRelationDao().updateAllModes(modeId)
    }

    suspend fun addBondPointsForProfile(profileId: String, delta: Int) {
        if (delta <= 0) return
        val existing = getOrCreateRelation(profileId)
        db.girlRelationDao().upsert(
            existing.copy(bondPoints = (existing.bondPoints + delta).coerceAtMost(9999))
        )
    }

    suspend fun insertCallHistory(
        callType: String,
        durationSeconds: Long,
        modeName: String,
        characterName: String
    ) {
        db.callHistoryDao().insert(
            CallHistoryEntity(
                timestamp = System.currentTimeMillis(),
                callType = callType,
                durationSeconds = durationSeconds,
                modeName = modeName,
                characterName = characterName,
                actionsJson = "[]"
            )
        )
    }

    suspend fun deleteCallHistory(id: Long) {
        db.callHistoryDao().deleteById(id)
    }

    suspend fun deleteAllCallHistory() {
        db.callHistoryDao().deleteAll()
    }

    suspend fun deleteAllAppData() {
        keystoreManager.clearApiKey()
        db.memoryDao().deleteAll()
        db.customCharacterDao().deleteAll()
        db.callHistoryDao().deleteAll()
        db.chatMessageDao().deleteAll()
        db.girlRelationDao().deleteAll()
        settingsRepository.resetAll()
    }
}
