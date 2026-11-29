package com.splashmobileproductions.scorekeep.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.data.GameDetail
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.ScoreEntry
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.ui.components.formatPoints
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GameViewModel(private val container: AppContainer, private val gameId: Long) : ViewModel() {
    private val repo = container.games

    /** [GameState.Missing] once the game has been deleted. */
    val game: StateFlow<GameState> = repo.observeGame(gameId)
        .map { if (it == null) GameState.Missing else GameState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GameState.Loading)

    /** Recent change per seat, shown briefly on the counter tiles ("+3"). */
    private val _recentDeltas = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val recentDeltas: StateFlow<Map<Int, Int>> = _recentDeltas.asStateFlow()
    private val deltaJobs = mutableMapOf<Int, Job>()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private val current: GameDetail? get() = (game.value as? GameState.Loaded)?.detail

    // ---- Counter ----

    fun addPoints(seat: Int, points: Int) {
        val g = current ?: return
        if (points == 0) return
        val (applied, bust) = Scoring.applyBust(g.profile, g.status.totals[seat] ?: 0, points)
        viewModelScope.launch {
            repo.addScores(
                gameId,
                listOf(ScoreEntry(seat = seat, round = g.currentPeriod, points = applied, note = if (bust) "Bust" else "")),
            )
        }
        if (bust) {
            _messages.trySend(UiMessage("Bust! ${g.participants.first { it.seat == seat }.name} stays at ${g.status.totals[seat]}"))
            return
        }
        _recentDeltas.update { it + (seat to (it[seat] ?: 0) + points) }
        deltaJobs[seat]?.cancel()
        deltaJobs[seat] = viewModelScope.launch {
            delay(1_800)
            _recentDeltas.update { it - seat }
        }
    }

    fun setPeriod(period: Int) = viewModelScope.launch { repo.setPeriod(gameId, period.coerceAtLeast(1)) }

    // ---- Score sheet ----

    /** Saves a whole round. [round] may be an existing round being edited. */
    fun saveRound(round: Int, points: Map<Int, Int>, notes: Map<Int, String> = emptyMap()) {
        val g = current ?: return
        val others = g.entries.filter { it.round != round }
        val totalsBefore = Scoring.totals(g.profile, g.participants.map { it.seat }, others)
        val busts = mutableListOf<String>()
        val entries = g.participants.map { p ->
            val raw = points[p.seat] ?: 0
            val (applied, bust) = Scoring.applyBust(g.profile, totalsBefore[p.seat] ?: 0, raw)
            if (bust) busts += p.name
            ScoreEntry(
                seat = p.seat,
                round = round,
                points = applied,
                note = listOfNotNull(notes[p.seat], if (bust) "Bust ($raw)" else null).joinToString(" · "),
            )
        }
        viewModelScope.launch { repo.replaceRound(gameId, round, entries) }
        if (busts.isNotEmpty()) _messages.trySend(UiMessage("Bust: ${busts.joinToString()}"))
    }

    fun deleteRound(round: Int) {
        val g = current ?: return
        viewModelScope.launch {
            val removed = repo.removeRound(gameId, round, g.profile)
            _messages.send(
                UiMessage("Deleted ${g.profile.roundName.lowercase()} $round", "Undo") { restore(removed, g) }
            )
        }
    }

    // ---- Bid & tricks ----

    /** Saves bids (tricks null) or a finished hand; points are calculated by the repository. */
    fun saveBidRound(round: Int, entries: List<ScoreEntry>) {
        val g = current ?: return
        viewModelScope.launch { repo.saveBidRound(gameId, round, g.profile, entries) }
    }

    // ---- 500 ----

    fun save500(round: Int, bidder: Int, contract: Scoring.Contract500, tricks: Map<Int, Int>) {
        val g = current ?: return
        val bidderTricks = tricks[bidder] ?: 0
        val bidderPoints = Scoring.score500Bidder(contract, bidderTricks)
        val made = bidderPoints > 0
        val entries = g.participants.map { p ->
            if (p.seat == bidder) {
                ScoreEntry(seat = p.seat, round = round, points = bidderPoints, note = "${contract.label} ${if (made) "made" else "set"}")
            } else {
                ScoreEntry(seat = p.seat, round = round, points = Scoring.score500Defender(tricks[p.seat] ?: 0))
            }
        }
        viewModelScope.launch { repo.replaceRound(gameId, round, entries) }
    }

    // ---- Game actions ----

    fun undo() {
        val g = current ?: return
        viewModelScope.launch {
            val removed = repo.undoLast(gameId, g.profile)
            if (removed.isEmpty()) {
                _messages.send(UiMessage("Nothing to undo"))
                return@launch
            }
            val text = if (g.profile.mode == ScoringMode.COUNTER) {
                val e = removed.first()
                val name = g.participants.firstOrNull { it.seat == e.seat }?.name ?: ""
                if (e.points == 0) "Removed bust for $name" else "Removed ${formatPoints(e.points, signed = true)} from $name"
            } else {
                "Removed ${g.profile.roundName.lowercase()} ${removed.first().round}"
            }
            _messages.send(UiMessage(text, "Redo") { restore(removed, g) })
        }
    }

    private fun restore(entries: List<ScoreEntry>, g: GameDetail) {
        viewModelScope.launch { repo.restore(gameId, entries, g.profile) }
    }

    fun setEnded(ended: Boolean) = viewModelScope.launch { repo.setEnded(gameId, ended) }
    fun rename(title: String) = viewModelScope.launch { repo.rename(gameId, title.trim()) }
    fun updateParticipant(participant: Participant) = viewModelScope.launch { repo.updateParticipant(gameId, participant) }
    fun resetScores() = viewModelScope.launch { repo.resetScores(gameId) }

    fun rematch(onCreated: (Long) -> Unit) = viewModelScope.launch {
        repo.rematch(gameId)?.let(onCreated)
    }

    fun delete(onDeleted: () -> Unit) = viewModelScope.launch {
        repo.delete(gameId)
        onDeleted()
    }

    fun shareText(): String {
        val g = current ?: return ""
        val s = g.status
        return buildString {
            append(g.profile.emoji).append(' ').append(g.title)
            if (g.title != g.profile.name) append(" (").append(g.profile.name).append(')')
            append('\n')
            g.participants.sortedBy { s.places[it.seat] }.forEach { p ->
                append(s.places[p.seat]).append(". ").append(p.fullName).append(" — ").append(s.totals[p.seat]).append('\n')
            }
            if (s.roundsPlayed > 0) append("After ${s.roundsPlayed} ${g.profile.roundName.lowercase()}${if (s.roundsPlayed == 1) "" else "s"}\n")
            if (s.isOver && s.winners.isNotEmpty()) {
                append("🏆 ").append(g.participants.filter { it.seat in s.winners }.joinToString(" & ") { it.fullName }).append(" won!\n")
            }
            append("Kept with Score Keep")
        }
    }
}

/** A snackbar message with an optional action such as Undo or Redo. */
data class UiMessage(val text: String, val actionLabel: String? = null, val action: (() -> Unit)? = null)

sealed interface GameState {
    data object Loading : GameState
    data object Missing : GameState
    data class Loaded(val detail: GameDetail) : GameState
}
