package com.splashmobileproductions.scorekeep.ui.newgame

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.model.WinCondition
import com.splashmobileproductions.scorekeep.ui.components.OptionalNumberField
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.SectionHeader
import com.splashmobileproductions.scorekeep.ui.components.Stepper
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NewGameViewModel(private val container: AppContainer) : ViewModel() {
    val profiles = container.profiles.allProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentPlayers = container.games.observePlayers()
        .map { list -> list.map { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(profile: GameProfile, title: String, names: List<String>, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(container.games.createGame(profile, title, names)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameScreen(
    initialProfileId: String?,
    onBack: () -> Unit,
    onCreateProfile: () -> Unit,
    onGameCreated: (Long) -> Unit,
) {
    val context = LocalContext.current
    val vm: NewGameViewModel = viewModel { NewGameViewModel(context.appContainer) }
    val profiles by vm.profiles.collectAsStateWithLifecycle()
    val recentPlayers by vm.recentPlayers.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf(initialProfileId) }
    val selected = profiles?.firstOrNull { it.id == selectedId }

    // Going back from setup returns to the picker unless we were sent straight to setup.
    BackHandler(enabled = selectedId != null && initialProfileId == null) { selectedId = null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selected == null) "Choose a game" else "Who's playing?") },
                navigationIcon = {
                    IconButton(onClick = { if (selectedId != null && initialProfileId == null) selectedId = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                profiles == null -> Unit
                selected == null -> ProfilePicker(
                    profiles = profiles.orEmpty(),
                    onPick = { selectedId = it.id },
                    onCreateProfile = onCreateProfile,
                )
                else -> GameSetup(
                    profile = selected,
                    recentPlayers = recentPlayers,
                    onChangeProfile = { selectedId = null },
                    onStart = { profile, title, names -> vm.create(profile, title, names, onGameCreated) },
                )
            }
        }
    }
}

@Composable
private fun ProfilePicker(profiles: List<GameProfile>, onPick: (GameProfile) -> Unit, onCreateProfile: () -> Unit) {
    val custom = profiles.filter { !it.builtIn }
    val builtIn = profiles.filter { it.builtIn }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 160.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.navigationBarsPadding(),
    ) {
        if (custom.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Your profiles", Modifier.padding(start = 0.dp)) }
            items(custom, key = { it.id }) { ProfileCard(it) { onPick(it) } }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Games", Modifier.padding(start = 0.dp)) }
        items(builtIn, key = { it.id }) { ProfileCard(it) { onPick(it) } }
        item(key = "create") {
            OutlinedCard(onClick = onCreateProfile, modifier = Modifier.heightIn(min = 132.dp)) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Text("Create your own", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun ProfileCard(profile: GameProfile, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 132.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.CenterStart) { Text(profile.emoji, fontSize = 30.sp) }
            Spacer(Modifier.height(8.dp))
            Text(profile.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                profile.description.ifBlank { profile.mode.label },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameSetup(
    profile: GameProfile,
    recentPlayers: List<String>,
    onChangeProfile: () -> Unit,
    onStart: (GameProfile, String, List<String>) -> Unit,
) {
    val initialCount = maxOf(profile.minParticipants, profile.defaultParticipants.size, minOf(2, profile.maxParticipants))
    val names = rememberSaveable(profile.id, saver = listSaver<SnapshotStateList<String>, String>(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        List(initialCount) { i -> profile.defaultParticipants.getOrNull(i) ?: "" }.toMutableStateList()
    }
    var title by rememberSaveable(profile.id) { mutableStateOf("") }
    var target by rememberSaveable(profile.id) { mutableStateOf(profile.targetScore) }
    var rounds by rememberSaveable(profile.id) { mutableStateOf(profile.maxRounds) }
    var handSize by rememberSaveable(profile.id) { mutableStateOf(profile.bidRules?.maxHandSize ?: 7) }
    var starting by rememberSaveable(profile.id) { mutableStateOf(profile.startingScore) }
    var requestFocusIndex by rememberSaveable { mutableStateOf(-1) }

    val placeholders = profile.participantDefaults(names.size)
    val canAdd = names.size < profile.maxParticipants
    val fixedCount = profile.minParticipants == profile.maxParticipants
    val focusManager = LocalFocusManager.current

    fun addName(name: String = "") {
        if (!canAdd) return
        names.add(name)
        if (name.isEmpty()) requestFocusIndex = names.lastIndex
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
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

            item { SectionHeader("${profile.participantLabel}s (${names.size})") }
            itemsIndexed(names, key = { index, _ -> index }) { index, name ->
                ParticipantRow(
                    index = index,
                    name = name,
                    placeholder = placeholders[index],
                    deals = profile.trackDealer && index == 0,
                    canRemove = names.size > profile.minParticipants,
                    showRemove = !fixedCount,
                    canMoveUp = index > 0,
                    focus = requestFocusIndex == index,
                    onFocused = { requestFocusIndex = -1 },
                    onChange = { names[index] = it },
                    onRemove = { names.removeAt(index) },
                    onMoveUp = { names.add(index - 1, names.removeAt(index)) },
                    onDone = {
                        when {
                            index < names.lastIndex -> focusManager.moveFocus(FocusDirection.Down)
                            canAdd && !fixedCount -> addName()
                            else -> focusManager.clearFocus()
                        }
                    },
                )
            }
            if (!fixedCount) item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    OutlinedButton(onClick = { addName() }, enabled = canAdd) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add ${profile.participantLabel.lowercase()}")
                    }
                }
            }

            if (recentPlayers.isNotEmpty()) {
                item {
                    SectionHeader("Recent players")
                    FlowRow(
                        Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        recentPlayers.take(16).forEach { player ->
                            val idx = names.indexOfFirst { it.equals(player, ignoreCase = true) }
                            FilterChip(
                                selected = idx >= 0,
                                onClick = {
                                    if (idx >= 0) {
                                        if (names.size > profile.minParticipants) names.removeAt(idx) else names[idx] = ""
                                    } else {
                                        // Fill the first blank slot, otherwise add a new one.
                                        val blank = names.indexOfFirst { it.isBlank() }
                                        if (blank >= 0) names[blank] = player else addName(player)
                                    }
                                },
                                label = { Text(player) },
                            )
                        }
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
                        val cap = rules.deckSize / maxOf(names.size, 1)
                        val effective = minOf(handSize, cap)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Most cards in a hand", style = MaterialTheme.typography.bodyLarge)
                                val length = Scoring.sequenceLength(rules.copy(maxHandSize = effective))
                                Text(
                                    if (length != null) "$length ${profile.roundName.lowercase()}s · up to $cap with ${names.size} players"
                                    else "Up to $cap with ${names.size} players",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Stepper(value = effective, onValueChange = { handSize = it }, range = 1..maxOf(cap, 1))
                        }
                    }
                }
            }
        }

        Surface(tonalElevation = 3.dp) {
            Button(
                onClick = {
                    val finalNames = names.mapIndexed { i, n -> n.trim().ifEmpty { placeholders[i] } }
                    val adjusted = profile.copy(
                        targetScore = if (profile.countDown) profile.targetScore else target,
                        maxRounds = if (profile.mode == ScoringMode.ROUNDS) rounds else profile.maxRounds,
                        startingScore = starting,
                        bidRules = profile.bidRules?.copy(maxHandSize = handSize),
                    )
                    onStart(adjusted, title.trim(), finalNames)
                },
                enabled = names.size >= profile.minParticipants,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp)
                    .height(56.dp),
            ) {
                Text("Start game", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun ParticipantRow(
    index: Int,
    name: String,
    placeholder: String,
    deals: Boolean,
    canRemove: Boolean,
    showRemove: Boolean,
    canMoveUp: Boolean,
    focus: Boolean,
    onFocused: () -> Unit,
    onChange: (String) -> Unit,
    onRemove: () -> Unit,
    onMoveUp: () -> Unit,
    onDone: () -> Unit,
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
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerDot(index, size = 16.dp)
        Spacer(Modifier.width(12.dp))
        OutlinedTextField(
            value = name,
            onValueChange = onChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            supportingText = if (deals) ({ Text("Deals first") }) else null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
        )
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Move up")
        }
        if (showRemove) {
            IconButton(onClick = onRemove, enabled = canRemove) {
                Icon(Icons.Filled.Close, contentDescription = "Remove")
            }
        }
    }
}
