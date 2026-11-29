package com.splashmobileproductions.scorekeep.data

import com.splashmobileproductions.scorekeep.model.BuiltInProfiles
import com.splashmobileproductions.scorekeep.model.GameProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class ProfileRepository(private val db: ScoreKeepDatabase) {
    private val dao = db.profileDao()

    val customProfiles: Flow<List<GameProfile>> = dao.observeProfiles().map { rows ->
        rows.mapNotNull { runCatching { profileFromJson(it.json) }.getOrNull() }
    }

    val allProfiles: Flow<List<GameProfile>> = customProfiles.map { custom -> custom + BuiltInProfiles.all }

    suspend fun get(id: String): GameProfile? =
        BuiltInProfiles.find(id) ?: dao.get(id)?.let { runCatching { profileFromJson(it.json) }.getOrNull() }

    suspend fun save(profile: GameProfile): GameProfile {
        val toSave = if (profile.builtIn || profile.id.isBlank()) {
            profile.copy(id = "custom.${UUID.randomUUID()}", builtIn = false)
        } else {
            profile
        }
        dao.upsert(ProfileEntity(toSave.id, toSave.toJson(), System.currentTimeMillis()))
        return toSave
    }

    suspend fun delete(id: String) = dao.delete(id)
}
