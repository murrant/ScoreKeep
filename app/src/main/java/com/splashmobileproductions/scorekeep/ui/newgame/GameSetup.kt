package com.splashmobileproductions.scorekeep.ui.newgame

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.model.WinCondition
import com.splashmobileproductions.scorekeep.ui.components.OptionalNumberField
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.SectionHeader
import com.splashmobileproductions.scorekeep.ui.components.Stepper

/** Second step of a new game: who's playing, who deals, and per-game options. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GameSetup(
    profile: GameProfile,
    recentPlayers: List<String>,
    onChangeProfile: () -> Unit,
    onStart: (profile: GameProfile, title: String, participants: List<Participant>, firstDealer: Int) -> Unit,
) {
    val state = rememberSetupState(profile)
    var title by rememberSaveable(profile.id) { mutableStateOf("") }
    var target by rememberSaveable(profile.id) { mutableStateOf(profile.targetScore) }
    var rounds by rememberSaveable(profile.id) { mutableStateOf(profile.maxRounds) }
    var handSize by rememberSaveable(profile.id) { mutableIntStateOf(profile.bidRules?.maxHandSize ?: 7) }
    var starting by rememberSaveable(profile.id) { mutableIntStateOf(profile.startingScore) }
    val focusManager = LocalFocusManager.current
    val label = profile.participantLabel

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            item { ProfileHeader(profile, onChangeProfile) }

            item { SectionHeader("${label}s (${state.size})") }
            itemsIndexed(state.drafts, key = { index, _ -> index }) { index, draft ->
                ParticipantRow(
                    index = index,
                    draft = draft,
                    placeholder = state.placeholders[index],
                    showMembers = profile.isTeamGame,
                    deals = profile.trackDealer && index == state.dealerIndex,
                    canRemove = state.canRemove,
                    showRemove = !state.fixedCount,
                    canMoveUp = index > 0,
                    focus = state.focusIndex == index,
                    onFocused = { state.focusIndex = -1 },
                    onChange = { state.update(index, it) },
                    onRemove = { state.remove(index) },
                    onMoveUp = { state.moveUp(index) },
                    onNext = {
                        when {
                            profile.isTeamGame -> focusManager.moveFocus(FocusDirection.Down)
                            index < state.size - 1 -> focusManager.moveFocus(FocusDirection.Down)
                            state.canAdd && !state.fixedCount -> state.add()
                            else -> focusManager.clearFocus()
                        }
                    },
                )
            }
            if (!state.fixedCount) item {
                OutlinedButton(
                    onClick = { state.add() },
                    enabled = state.canAdd,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add ${label.lowercase()}")
                }
            }

            if (profile.trackDealer && state.size > 1) item {
                SectionHeader("Deals first")
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.drafts.indices.forEach { i ->
                        FilterChip(
                            selected = state.dealerIndex == i,
                            onClick = { state.chooseDealer(i) },
                            label = { Text(state.displayName(i)) },
                            leadingIcon = { PlayerDot(i) },
                        )
                    }
                }
            }

            if (recentPlayers.isNotEmpty()) item {
                SectionHeader(if (profile.isTeamGame) "Add people to teams" else "Recent players")
                FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    recentPlayers.take(16).forEach { person ->
                        FilterChip(
                            selected = state.contains(person),
                            onClick = { state.togglePerson(person) },
                            label = { Text(person) },
                        )
                    }
                }
            }

            item { SectionHeader("Options") }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Game name") },
                        placeholder = { Text(profile.name) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (profile.countDown) {
                        OptionalNumberField(
                            value = starting,
                            onValueChange = { starting = it ?: profile.startingScore },
                            label = "Starting score",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        OptionalNumberField(
                            value = target,
                            onValueChange = { target = it },
                            label = if (profile.winCondition == WinCondition.LOWEST) "Game ends at" else "Play to",
                            placeholder = "No limit",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (profile.mode == ScoringMode.ROUNDS) {
                        OptionalNumberField(
                            value = rounds,
                            onValueChange = { rounds = it },
                            label = "Number of ${profile.roundName.lowercase()}s",
                            placeholder = "No limit",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    profile.bidRules?.takeIf { profile.mode == ScoringMode.BID_TRICKS }?.let { rules ->
                        HandSizeRow(profile, rules, players = state.size, handSize = handSize, onChange = { handSize = it })
                    }
                }
            }
        }

        Surface(tonalElevation = 3.dp) {
            Button(
                onClick = {
                    val adjusted = profile.copy(
                        targetScore = if (profile.countDown) profile.targetScore else target,
                        maxRounds = if (profile.mode == ScoringMode.ROUNDS) rounds else profile.maxRounds,
                        startingScore = starting,
                        bidRules = profile.bidRules?.copy(maxHandSize = handSize),
                    )
                    onStart(adjusted, title.trim(), state.toParticipants(), state.dealerIndex)
                },
                enabled = state.size >= profile.minParticipants,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(56.dp),
            ) {
                Text("Start game", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ProfileHeader(profile: GameProfile, onChangeProfile: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(profile.emoji, fontSize = 32.sp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(profile.name, style = MaterialTheme.typography.titleMedium)
                Text(profile.description.ifBlank { profile.mode.description }, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onChangeProfile) { Text("Change") }
        }
    }
}

@Composable
private fun HandSizeRow(
    profile: GameProfile,
    rules: com.splashmobileproductions.scorekeep.model.BidRules,
    players: Int,
    handSize: Int,
    onChange: (Int) -> Unit,
) {
    val cap = rules.deckSize / maxOf(players, 1)
    val effective = minOf(handSize, cap)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Most cards in a hand", style = MaterialTheme.typography.bodyLarge)
            val length = Scoring.sequenceLength(rules.copy(maxHandSize = effective))
            val who = "${profile.participantLabel.lowercase()}s"
            Text(
                if (length != null) "$length ${profile.roundName.lowercase()}s · up to $cap with $players $who"
                else "Up to $cap with $players $who",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Stepper(value = effective, onValueChange = onChange, range = 1..maxOf(cap, 1))
    }
}

@Composable
private fun ParticipantRow(
    index: Int,
    draft: ParticipantDraft,
    placeholder: String,
    showMembers: Boolean,
    deals: Boolean,
    canRemove: Boolean,
    showRemove: Boolean,
    canMoveUp: Boolean,
    focus: Boolean,
    onFocused: () -> Unit,
    onChange: (ParticipantDraft) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onNext: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focus) {
        if (focus) {
            focusRequester.requestFocus()
            onFocused()
        }
    }
    Row(
        Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        PlayerDot(index, size = 16.dp, modifier = Modifier.padding(top = 20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            OutlinedTextField(
                value = draft.name,
                onValueChange = { onChange(draft.copy(name = it)) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                supportingText = if (deals) ({ Text("Deals first") }) else null,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { onNext() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            if (showMembers) {
                OutlinedTextField(
                    value = draft.members,
                    onValueChange = { onChange(draft.copy(members = it)) },
                    placeholder = { Text("Players (optional)") },
                    leadingIcon = { Icon(Icons.Outlined.Group, contentDescription = "Team members") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { onNext() }),
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
        IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.padding(top = 4.dp)) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up")
        }
        if (showRemove) {
            IconButton(onClick = onRemove, enabled = canRemove, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Filled.Close, contentDescription = "Remove")
            }
        }
    }
}
