package com.splashmobileproductions.scorekeep.ui.newgame

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant

/** One row on the setup screen. [members] is the raw "Alice, Bob" text for teams. */
data class ParticipantDraft(val name: String = "", val members: String = "") {
    val memberList: List<String>
        get() = members.split(',', '&', '\n').map(String::trim).filter(String::isNotEmpty)
}

/**
 * Editable list of players (or teams) for a new game. Keeps the chosen first dealer pointing at
 * the same row when rows are moved or removed.
 */
class SetupState(private val profile: GameProfile, initial: List<ParticipantDraft>, dealer: Int) {
    val drafts = mutableStateListOf<ParticipantDraft>().apply { addAll(initial) }
    var dealerIndex by mutableIntStateOf(dealer)
        private set

    /** Row whose name field should take focus next, or -1. */
    var focusIndex by mutableIntStateOf(-1)

    val size: Int get() = drafts.size
    val canAdd: Boolean get() = drafts.size < profile.maxParticipants
    val canRemove: Boolean get() = drafts.size > profile.minParticipants
    val fixedCount: Boolean get() = profile.minParticipants == profile.maxParticipants
    val placeholders: List<String> get() = profile.participantDefaults(drafts.size)

    fun displayName(index: Int): String = drafts[index].name.trim().ifEmpty { placeholders[index] }

    fun update(index: Int, draft: ParticipantDraft) {
        drafts[index] = draft
    }

    fun add(name: String = "") {
        if (!canAdd) return
        drafts.add(ParticipantDraft(name))
        if (name.isEmpty()) focusIndex = drafts.lastIndex
    }

    fun remove(index: Int) {
        drafts.removeAt(index)
        dealerIndex = when {
            dealerIndex == index -> 0
            dealerIndex > index -> dealerIndex - 1
            else -> dealerIndex
        }
    }

    fun moveUp(index: Int) {
        if (index <= 0) return
        drafts.add(index - 1, drafts.removeAt(index))
        dealerIndex = when (dealerIndex) {
            index -> index - 1
            index - 1 -> index
            else -> dealerIndex
        }
    }

    fun chooseDealer(index: Int) {
        dealerIndex = index.coerceIn(0, drafts.lastIndex)
    }

    /** Whether [person] is already in the game: a player's name, or a member of a team. */
    fun contains(person: String): Boolean = drafts.any { d ->
        if (profile.isTeamGame) d.memberList.any { it.equals(person, ignoreCase = true) }
        else d.name.equals(person, ignoreCase = true)
    }

    /**
     * Recent-player chip tapped. Players fill the first empty row; for teams the person joins
     * the team with the fewest members. Tapping someone already in the game takes them out.
     */
    fun togglePerson(person: String) {
        if (profile.isTeamGame) {
            val on = drafts.indexOfFirst { d -> d.memberList.any { it.equals(person, ignoreCase = true) } }
            if (on >= 0) {
                val d = drafts[on]
                drafts[on] = d.copy(members = d.memberList.filterNot { it.equals(person, ignoreCase = true) }.joinToString(", "))
            } else {
                val target = drafts.indices.minByOrNull { drafts[it].memberList.size } ?: return
                val d = drafts[target]
                drafts[target] = d.copy(members = (d.memberList + person).joinToString(", "))
            }
            return
        }
        val existing = drafts.indexOfFirst { it.name.equals(person, ignoreCase = true) }
        when {
            existing >= 0 && canRemove -> remove(existing)
            existing >= 0 -> drafts[existing] = ParticipantDraft()
            else -> {
                val blank = drafts.indexOfFirst { it.name.isBlank() }
                if (blank >= 0) drafts[blank] = drafts[blank].copy(name = person) else add(person)
            }
        }
    }

    /** Participants to create, with placeholders standing in for blank names. */
    fun toParticipants(): List<Participant> = drafts.mapIndexed { i, d ->
        Participant(seat = i, name = displayName(i), colorIndex = i, members = if (profile.isTeamGame) d.memberList else emptyList())
    }

    companion object {
        fun initialFor(profile: GameProfile): List<ParticipantDraft> {
            val count = maxOf(profile.minParticipants, profile.defaultParticipants.size, minOf(2, profile.maxParticipants))
            return List(count) { i -> ParticipantDraft(profile.defaultParticipants.getOrNull(i) ?: "") }
        }

        fun saver(profile: GameProfile) = listSaver<SetupState, Any>(
            save = { state -> listOf(state.dealerIndex) + state.drafts.flatMap { listOf(it.name, it.members) } },
            restore = { saved ->
                val drafts = saved.drop(1).chunked(2).map { (name, members) -> ParticipantDraft(name as String, members as String) }
                SetupState(profile, drafts, saved.first() as Int)
            },
        )
    }
}

@Composable
fun rememberSetupState(profile: GameProfile): SetupState =
    rememberSaveable(profile.id, saver = SetupState.saver(profile)) {
        SetupState(profile, SetupState.initialFor(profile), dealer = 0)
    }
