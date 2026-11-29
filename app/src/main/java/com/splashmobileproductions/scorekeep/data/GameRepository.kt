package com.splashmobileproductions.scorekeep.data

import androidx.room.withTransaction
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.GameStatus
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.ScoreEntry
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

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
    val firstDealer: Int,
) {
    /** Seat dealing [round], or null when the profile doesn't track the deal. */
    fun dealerFor(round: Int): Int? =
        if (profile.trackDealer) Scoring.dealerFor(round, participants.size, firstDealer) else null
}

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
            firstDealer = g.firstDealer,
        )
    }

    /**
     * Creates a game from [profile] (already adjusted for this game) and remembers the people
     * playing. Only [Participant.name] and [Participant.members] are used; seats follow list order.
     */
    suspend fun createGame(profile: GameProfile, title: String, participants: List<Participant>, firstDealer: Int = 0): Long {
        val names = participants.map { it.name }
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
                    firstDealer = firstDealer.coerceIn(0, (names.size - 1).coerceAtLeast(0)),
                )
            )
            games.insertParticipants(participants.mapIndexed { seat, p -> p.copy(seat = seat, colorIndex = seat).toEntity(id) })
            // Only remember real people, not "Us"/"Home" defaults or "Player 2" placeholders.
            val generic = (profile.defaultParticipants + profile.participantDefaults(names.size)).map { it.lowercase() }.toSet()
            val people = if (profile.isTeamGame) participants.flatMap { it.members } else names
            people.map { it.trim() }
                .filter { it.isNotEmpty() && it.lowercase() !in generic }
                .distinctBy { it.lowercase() }
                .forEach { rememberPlayer(it, now) }
            id
        }
    }

    /** Starts a fresh game with the same profile and players; the first deal passes to the left. */
    suspend fun rematch(gameId: Long): Long? {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val g = games.getGame(gameId) ?: return@withTransaction null
            val ps = games.getParticipants(gameId)
            val nextDealer = if (ps.isEmpty()) 0 else (g.firstDealer + 1).mod(ps.size)
            val id = games.insertGame(
                g.copy(id = 0, createdAt = now, updatedAt = now, currentPeriod = 1, endedAt = null, firstDealer = nextDealer)
            )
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

    /** Removes a round and returns what was removed so it can be restored. */
    suspend fun removeRound(gameId: Long, round: Int, profile: GameProfile): List<ScoreEntry> {
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val removed = games.getRound(gameId, round).map { it.toModel() }
            if (profile.mode == ScoringMode.COUNTER) games.deleteRound(gameId, round)
            else games.removeRound(gameId, round, now)
            if (profile.mode == ScoringMode.BID_TRICKS) recomputeBids(gameId, profile)
            games.touch(gameId, now)
            removed
        }
    }

    /** Puts back entries removed by [removeRound] or [undoLast]. */
    suspend fun restore(gameId: Long, entries: List<ScoreEntry>, profile: GameProfile) {
        if (entries.isEmpty()) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (profile.mode != ScoringMode.COUNTER) {
                // Rounds were renumbered when this one was removed; make room again.
                games.openRoundGap(gameId, entries.first().round)
            }
            games.insertScores(entries.map { it.copy(id = 0).toEntity(gameId, now) })
            if (profile.mode == ScoringMode.BID_TRICKS) recomputeBids(gameId, profile)
            games.touch(gameId, now)
        }
    }

    /**
     * Saves a bid & tricks round. Entries carry bids, and tricks once the hand is played;
     * points are recalculated for the whole game afterwards.
     */
    suspend fun saveBidRound(gameId: Long, round: Int, profile: GameProfile, entries: List<ScoreEntry>) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            games.deleteRound(gameId, round)
            games.insertScores(entries.map { it.copy(id = 0, round = round, points = 0).toEntity(gameId, now) })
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

    /**
     * Removes the most recent score (counter) or the latest round (everything else) and returns
     * what was removed, so it can be redone. Empty when there was nothing to undo.
     */
    suspend fun undoLast(gameId: Long, profile: GameProfile): List<ScoreEntry> {
        if (profile.mode == ScoringMode.COUNTER) {
            val last = games.lastScore(gameId) ?: return emptyList()
            games.deleteScore(last.id)
            games.touch(gameId, System.currentTimeMillis())
            return listOf(last.toModel())
        }
        // Score sheet games add a whole round at a time, so undo the latest round.
        val round = games.lastRound(gameId) ?: return emptyList()
        return removeRound(gameId, round, profile)
    }

    suspend fun setPeriod(gameId: Long, period: Int) = games.setPeriod(gameId, period, System.currentTimeMillis())
    suspend fun setEnded(gameId: Long, ended: Boolean) {
        val now = System.currentTimeMillis()
        games.setEnded(gameId, if (ended) now else null, now)
    }

    suspend fun rename(gameId: Long, title: String) = games.renameGame(gameId, title, System.currentTimeMillis())
    suspend fun updateParticipant(gameId: Long, participant: Participant) {
        val e = participant.toEntity(gameId)
        games.updateParticipant(gameId, e.seat, e.name, e.members)
        val now = System.currentTimeMillis()
        // Add newly named team members to the roster without counting an extra game.
        participant.members.map(String::trim).filter(String::isNotEmpty).forEach { name ->
            if (players.findByName(name) == null) players.insert(PlayerEntity(name = name, lastUsed = now))
        }
        games.touch(gameId, now)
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

    /** Profile ids of recently played games, most recent first. */
    fun observeRecentProfileIds(): Flow<List<String>> =
        games.observeGames().map { list -> list.map { it.profileId }.distinct() }

    fun observePlayers(): Flow<List<PlayerEntity>> = players.observePlayers()
    suspend fun deletePlayer(id: Long) = players.delete(id)
}
