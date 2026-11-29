package com.splashmobileproductions.scorekeep.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.withTransaction
import com.splashmobileproductions.scorekeep.model.BuiltInProfiles
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.GameStatus
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.ScoreEntry
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.UUID

val ProfileJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

fun GameProfile.toJson(): String = ProfileJson.encodeToString(GameProfile.serializer(), this)
fun profileFromJson(json: String): GameProfile = ProfileJson.decodeFromString(GameProfile.serializer(), json)

private fun ScoreEntity.toModel() = ScoreEntry(id, seat, round, points, bid, tricks, note)
private fun ParticipantEntity.toModel() = Participant(seat, name, colorIndex)

data class GameSummary(
    val id: Long,
    val title: String,
    val profile: GameProfile,
    val participants: List<Participant>,
    val status: GameStatus,
    val updatedAt: Long,
)

data class GameDetail(
    val id: Long,
    val title: String,
    val profile: GameProfile,
    val participants: List<Participant>,
    val entries: List<ScoreEntry>,
    val status: GameStatus,
    val currentPeriod: Int,
    val manuallyEnded: Boolean,
    val createdAt: Long,
)

class GameRepository(private val db: ScoreKeepDatabase) {
    private val games = db.gameDao()
    private val players = db.playerDao()

    fun observeSummaries(): Flow<List<GameSummary>> = combine(
        games.observeGames(),
        games.observeAllParticipants(),
        games.observeAllScores(),
    ) { gameList, allParticipants, allScores ->
        val participantsByGame = allParticipants.groupBy { it.gameId }
        val scoresByGame = allScores.groupBy { it.gameId }
        gameList.map { g ->
            val profile = profileFromJson(g.profileJson)
            val participants = participantsByGame[g.id].orEmpty().map { it.toModel() }
            val entries = scoresByGame[g.id].orEmpty().map { it.toModel() }
            GameSummary(
                id = g.id,
                title = g.title,
                profile = profile,
                participants = participants,
                status = Scoring.status(profile, participants.map { it.seat }, entries, g.endedAt != null),
                updatedAt = g.updatedAt,
            )
        }
    }

    fun observeGame(id: Long): Flow<GameDetail?> = combine(
        games.observeGame(id),
        games.observeParticipants(id),
        games.observeScores(id),
    ) { g, participantRows, scoreRows ->
        if (g == null) return@combine null
        val profile = profileFromJson(g.profileJson)
        val participants = participantRows.map { it.toModel() }
        val entries = scoreRows.map { it.toModel() }
        GameDetail(
            id = g.id,
            title = g.title,
            profile = profile,
            participants = participants,
            entries = entries,
            status = Scoring.status(profile, participants.map { it.seat }, entries, g.endedAt != null),
            currentPeriod = g.currentPeriod,
            manuallyEnded = g.endedAt != null,
            createdAt = g.createdAt,
        )
    }

    /** Creates a game from [profile] (already adjusted for this game) and remembers player names. */
    suspend fun createGame(profile: GameProfile, title: String, names: List<String>): Long {
        val now = System.currentTimeMillis()
        val snapshot = profile.bidRules?.let { rules ->
            profile.copy(bidRules = rules.copy(maxHandSize = Scoring.maxHand(rules, names.size)))
        } ?: profile
        return db.withTransaction {
            val id = games.insertGame(
                GameEntity(
                    title = title.ifBlank { profile.name },
                    profileId = profile.id,
                    profileJson = snapshot.toJson(),
                    createdAt = now,
                    updatedAt = now,
                )
            )
            games.insertParticipants(names.mapIndexed { seat, name -> ParticipantEntity(id, seat, name.trim(), seat) })
            // Only remember real names, not "Us"/"Home" defaults or "Player 2" placeholders.
            val generic = (profile.defaultParticipants + profile.participantDefaults(names.size)).map { it.lowercase() }.toSet()
            names.map { it.trim() }
                .filter { it.isNotEmpty() && it.lowercase() !in generic }
                .forEach { rememberPlayer(it, now) }
            id
        }
    }

    /** Starts a fresh game with the same profile and players as [gameId]. */
    suspend fun rematch(gameId: Long): Long? {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val g = games.getGame(gameId) ?: return@withTransaction null
            val ps = games.getParticipants(gameId)
            val id = games.insertGame(g.copy(id = 0, createdAt = now, updatedAt = now, currentPeriod = 1, endedAt = null))
            games.insertParticipants(ps.map { it.copy(gameId = id) })
            id
        }
    }

    private suspend fun rememberPlayer(name: String, now: Long) {
        val existing = players.findByName(name)
        if (existing != null) players.markUsed(existing.id, now)
        else players.insert(PlayerEntity(name = name, lastUsed = now, timesPlayed = 1))
    }

    suspend fun addScores(gameId: Long, entries: List<ScoreEntry>) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            games.insertScores(entries.map { it.toEntity(gameId, now) })
            games.touch(gameId, now)
        }
    }

    suspend fun replaceRound(gameId: Long, round: Int, entries: List<ScoreEntry>) {
        val now = System.currentTimeMillis()
        games.replaceRound(gameId, round, entries.map { it.copy(id = 0, round = round).toEntity(gameId, now) }, now)
    }

    suspend fun removeRound(gameId: Long, round: Int, profile: GameProfile) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (profile.mode == ScoringMode.COUNTER) games.deleteRound(gameId, round)
            else games.removeRound(gameId, round, now)
            if (profile.mode == ScoringMode.BID_TRICKS) recomputeBids(gameId, profile)
            games.touch(gameId, now)
        }
    }

    /** Saves bids and/or tricks for a bid & tricks round, then recalculates the whole game. */
    suspend fun saveBidRound(gameId: Long, round: Int, profile: GameProfile, bids: Map<Int, Int>, tricks: Map<Int, Int>?) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            games.deleteRound(gameId, round)
            games.insertScores(bids.map { (seat, bid) ->
                ScoreEntity(gameId = gameId, seat = seat, round = round, points = 0, bid = bid, tricks = tricks?.get(seat), createdAt = now)
            })
            recomputeBids(gameId, profile)
            games.touch(gameId, now)
        }
    }

    private suspend fun recomputeBids(gameId: Long, profile: GameProfile) {
        val rules = profile.bidRules ?: return
        val rows = games.getScores(gameId)
        val byId = rows.associateBy { it.id }
        val updated = Scoring.recomputeBidEntries(rules, rows.map { it.toModel() })
        games.upsertScores(updated.map { e -> byId.getValue(e.id).copy(points = e.points, note = e.note) })
    }

    /** Removes the most recently added score. Returns false when there was nothing to undo. */
    suspend fun undoLast(gameId: Long, profile: GameProfile): Boolean {
        val last = games.lastScore(gameId) ?: return false
        if (profile.mode == ScoringMode.COUNTER) {
            games.deleteScore(last.id)
            games.touch(gameId, System.currentTimeMillis())
        } else {
            // Score sheet games add a whole round at a time, so undo the whole round.
            removeRound(gameId, last.round, profile)
        }
        return true
    }

    suspend fun setPeriod(gameId: Long, period: Int) = games.setPeriod(gameId, period, System.currentTimeMillis())
    suspend fun setEnded(gameId: Long, ended: Boolean) {
        val now = System.currentTimeMillis()
        games.setEnded(gameId, if (ended) now else null, now)
    }

    suspend fun rename(gameId: Long, title: String) = games.renameGame(gameId, title, System.currentTimeMillis())
    suspend fun renameParticipant(gameId: Long, seat: Int, name: String) {
        games.renameParticipant(gameId, seat, name)
        games.touch(gameId, System.currentTimeMillis())
    }

    suspend fun resetScores(gameId: Long) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            games.deleteScoresForGame(gameId)
            games.setPeriod(gameId, 1, now)
            games.setEnded(gameId, null, now)
        }
    }

    suspend fun delete(gameId: Long) = games.deleteGame(gameId)
    suspend fun deleteAll() = games.deleteAllGames()

    fun observePlayers(): Flow<List<PlayerEntity>> = players.observePlayers()
    suspend fun deletePlayer(id: Long) = players.delete(id)
    suspend fun renamePlayer(id: Long, name: String) = players.rename(id, name)

    private fun ScoreEntry.toEntity(gameId: Long, now: Long) = ScoreEntity(
        id = id, gameId = gameId, seat = seat, round = round, points = points,
        bid = bid, tricks = tricks, note = note, createdAt = now,
    )
}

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

enum class ThemeMode(val label: String) { SYSTEM("System default"), LIGHT("Light"), DARK("Dark") }

data class Settings(
    val keepScreenOn: Boolean = true,
    val haptics: Boolean = true,
    val dynamicColor: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val haptics = booleanPreferencesKey("haptics")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val themeMode = stringPreferencesKey("theme_mode")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            keepScreenOn = p[Keys.keepScreenOn] ?: true,
            haptics = p[Keys.haptics] ?: true,
            dynamicColor = p[Keys.dynamicColor] ?: true,
            themeMode = p[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        )
    }

    suspend fun setKeepScreenOn(value: Boolean) = context.dataStore.edit { it[Keys.keepScreenOn] = value }
    suspend fun setHaptics(value: Boolean) = context.dataStore.edit { it[Keys.haptics] = value }
    suspend fun setDynamicColor(value: Boolean) = context.dataStore.edit { it[Keys.dynamicColor] = value }
    suspend fun setThemeMode(value: ThemeMode) = context.dataStore.edit { it[Keys.themeMode] = value.name }
}
