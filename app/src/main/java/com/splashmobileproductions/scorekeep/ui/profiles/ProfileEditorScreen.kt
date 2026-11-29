package com.splashmobileproductions.scorekeep.ui.profiles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.model.BidRules
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.HandSequence
import com.splashmobileproductions.scorekeep.model.QuickAction
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.model.WinCondition
import com.splashmobileproductions.scorekeep.ui.components.OptionalNumberField
import com.splashmobileproductions.scorekeep.ui.components.SectionHeader
import com.splashmobileproductions.scorekeep.ui.components.Stepper
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import kotlinx.coroutines.launch

class ProfileEditorViewModel(private val container: AppContainer, profileId: String?) : ViewModel() {
    var draft by mutableStateOf<GameProfile?>(null)
        private set
    var isCopy by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch {
            val existing = profileId?.let { container.profiles.get(it) }
            draft = when {
                existing == null -> GameProfile(id = "", name = "", emoji = "🎲")
                existing.builtIn -> {
                    isCopy = true
                    existing.copy(id = "", name = "My ${existing.name}", builtIn = false)
                }
                else -> existing
            }
        }
    }

    fun update(transform: (GameProfile) -> GameProfile) {
        draft = draft?.let(transform)
    }

    fun save(onSaved: () -> Unit) {
        val profile = draft ?: return
        viewModelScope.launch {
            container.profiles.save(
                profile.copy(
                    name = profile.name.trim(),
                    roundName = profile.roundName.trim().ifEmpty { "Round" },
                    emoji = profile.emoji.trim().ifEmpty { "🎲" },
                    periodName = profile.periodName?.trim()?.ifEmpty { "Period" },
                )
            )
            onSaved()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileEditorScreen(profileId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val vm: ProfileEditorViewModel = viewModel(key = "profile-$profileId") { ProfileEditorViewModel(context.appContainer, profileId) }
    val draft = vm.draft

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            profileId == null -> "New profile"
                            vm.isCopy -> "Customize"
                            else -> "Edit profile"
                        }
                    )
                },
                navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    Button(
                        onClick = { vm.save(onDone) },
                        enabled = draft != null && draft.name.isNotBlank(),
                        modifier = Modifier.padding(end = 8.dp),
                    ) { Text("Save") }
                },
            )
        },
    ) { padding ->
        if (draft == null) return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            item { BasicsSection(draft, vm::update) }
            item { ModeSection(draft, vm::update) }
            item { PlayersSection(draft, vm::update) }
            item { WinningSection(draft, vm::update) }
            when (draft.mode) {
                ScoringMode.COUNTER -> item { CounterSection(draft, vm::update) }
                ScoringMode.ROUNDS -> item { SheetSection(draft, vm::update) }
                ScoringMode.BID_TRICKS -> item { BidSection(draft, vm::update) }
                ScoringMode.FIVE_HUNDRED -> Unit
            }
        }
    }
}

private typealias Update = ((GameProfile) -> GameProfile) -> Unit

@Composable
private fun BasicsSection(p: GameProfile, update: Update) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = p.emoji,
                onValueChange = { v -> update { it.copy(emoji = v.take(8)) } },
                label = { Text("Icon") },
                singleLine = true,
                modifier = Modifier.width(88.dp),
            )
            Spacer(Modifier.width(12.dp))
            OutlinedTextField(
                value = p.name,
                onValueChange = { v -> update { it.copy(name = v) } },
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            value = p.description,
            onValueChange = { v -> update { it.copy(description = v) } },
            label = { Text("Description") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ModeSection(p: GameProfile, update: Update) {
    SectionHeader("Scoreboard style")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ScoringMode.entries.forEach { mode ->
            val selected = p.mode == mode
            Card(
                modifier = Modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton) {
                    update {
                        it.copy(
                            mode = mode,
                            bidRules = if (mode == ScoringMode.BID_TRICKS) it.bidRules ?: BidRules() else it.bidRules,
                        )
                    }
                },
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selected, onClick = null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(mode.label, style = MaterialTheme.typography.titleSmall)
                        Text(mode.description, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayersSection(p: GameProfile, update: Update) {
    SectionHeader("Players")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Call them", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Player", "Team").forEach { label ->
                FilterChip(selected = p.participantLabel == label, onClick = { update { it.copy(participantLabel = label) } }, label = { Text(label) })
            }
        }
        LabeledStepper("Fewest", p.minParticipants, 1..p.maxParticipants) { v -> update { it.copy(minParticipants = v) } }
        LabeledStepper("Most", p.maxParticipants, p.minParticipants..20) { v -> update { it.copy(maxParticipants = v) } }
        var defaults by remember { mutableStateOf(p.defaultParticipants.joinToString(", ")) }
        OutlinedTextField(
            value = defaults,
            onValueChange = { v ->
                defaults = v
                update { it.copy(defaultParticipants = v.split(',').map(String::trim).filter(String::isNotEmpty)) }
            },
            label = { Text("Default names") },
            placeholder = { Text("e.g. Home, Away") },
            supportingText = { Text("Comma separated. Pre-filled when starting a game.") },
            modifier = Modifier.fillMaxWidth(),
        )
        SwitchRow("Show who deals", "Rotates the dealer each round", p.trackDealer) { v -> update { it.copy(trackDealer = v) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WinningSection(p: GameProfile, update: Update) {
    SectionHeader("Winning")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchRow("Count down", "Start high and subtract, first to exactly zero wins (darts)", p.countDown) { v ->
            update { it.copy(countDown = v, startingScore = if (v && it.startingScore == 0) 301 else it.startingScore) }
        }
        if (!p.countDown) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                WinCondition.entries.forEachIndexed { i, w ->
                    SegmentedButton(
                        selected = p.winCondition == w,
                        onClick = { update { it.copy(winCondition = w) } },
                        shape = SegmentedButtonDefaults.itemShape(i, WinCondition.entries.size),
                    ) { Text(w.label) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionalNumberField(
                value = p.startingScore,
                onValueChange = { v -> update { it.copy(startingScore = v ?: 0) } },
                label = "Starting score",
                placeholder = "0",
                allowNegative = true,
                modifier = Modifier.weight(1f),
            )
            if (!p.countDown) {
                OptionalNumberField(
                    value = p.targetScore,
                    onValueChange = { v -> update { it.copy(targetScore = v) } },
                    label = if (p.winCondition == WinCondition.LOWEST) "Game ends at" else "Play to",
                    placeholder = "No limit",
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (p.countDown) {
            SwitchRow("Bust below zero", "A turn that goes past zero scores nothing", p.bustBelowZero) { v -> update { it.copy(bustBelowZero = v) } }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionalNumberField(
                    value = p.loseScore,
                    onValueChange = { v -> update { it.copy(loseScore = v) } },
                    label = "Lose at",
                    placeholder = "Never",
                    allowNegative = true,
                    modifier = Modifier.weight(1f),
                )
                if (p.mode != ScoringMode.BID_TRICKS) {
                    OptionalNumberField(
                        value = p.maxRounds,
                        onValueChange = { v -> update { it.copy(maxRounds = v) } },
                        label = "Rounds",
                        placeholder = "No limit",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (p.targetScore != null && p.winCondition == WinCondition.HIGHEST) {
                LabeledStepper("Must win by", p.winBy, 1..10) { v -> update { it.copy(winBy = v) } }
            }
        }
        OutlinedTextField(
            value = p.roundName,
            onValueChange = { v -> update { it.copy(roundName = v.ifBlank { "" }) } },
            label = { Text("A round is called") },
            placeholder = { Text("Round, Hand, Hole, Turn…") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CounterSection(p: GameProfile, update: Update) {
    SectionHeader("Quick buttons")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "The first button is also what a tap on the big score adds.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        p.quickActions.forEachIndexed { index, action ->
            QuickActionRow(
                action = action,
                canRemove = p.quickActions.size > 1,
                onChange = { new -> update { it.copy(quickActions = it.quickActions.toMutableList().also { l -> l[index] = new }) } },
                onRemove = { update { it.copy(quickActions = it.quickActions.filterIndexed { i, _ -> i != index }) } },
            )
        }
        OutlinedButton(
            onClick = { update { it.copy(quickActions = it.quickActions + QuickAction("+1", 1)) } },
            enabled = p.quickActions.size < 8,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Add button")
        }
    }
    SectionHeader("Periods")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchRow("Track periods", "Quarters, halves, innings… scores are broken down by period", p.periodName != null) { v ->
            update { it.copy(periodName = if (v) "Quarter" else null, periodCount = if (v) 4 else 0) }
        }
        if (p.periodName != null) {
            OutlinedTextField(
                value = p.periodName,
                onValueChange = { v -> update { it.copy(periodName = v) } },
                label = { Text("Period name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            LabeledStepper("Regulation periods", p.periodCount, 1..20) { v -> update { it.copy(periodCount = v) } }
        }
    }
}

@Composable
private fun QuickActionRow(action: QuickAction, canRemove: Boolean, onChange: (QuickAction) -> Unit, onRemove: () -> Unit) {
    var pointsText by remember(action.points) { mutableStateOf(action.points.toString()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = action.label,
            onValueChange = { onChange(action.copy(label = it.take(16))) },
            label = { Text("Label") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        OutlinedTextField(
            value = pointsText,
            onValueChange = { v ->
                val filtered = v.filterIndexed { i, c -> c.isDigit() || (i == 0 && c == '-') }.take(5)
                pointsText = filtered
                filtered.toIntOrNull()?.let { onChange(action.copy(points = it)) }
            },
            label = { Text("Points") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.width(96.dp),
        )
        IconButton(onClick = onRemove, enabled = canRemove) { Icon(Icons.Filled.Close, contentDescription = "Remove button") }
    }
}

@Composable
private fun SheetSection(p: GameProfile, update: Update) {
    SectionHeader("Score sheet")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionalNumberField(
            value = p.roundTotal,
            onValueChange = { v -> update { it.copy(roundTotal = v, shootTheMoon = if (v == null) false else it.shootTheMoon) } },
            label = "Points per round",
            placeholder = "Varies",
            supportingText = "When every round adds up to the same total, the last player is filled in for you.",
            modifier = Modifier.fillMaxWidth(),
        )
        if (p.roundTotal != null) {
            SwitchRow("Shoot the moon", "One player takes it all: everyone else gets ${p.roundTotal}", p.shootTheMoon) { v -> update { it.copy(shootTheMoon = v) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BidSection(p: GameProfile, update: Update) {
    val rules = p.bidRules ?: BidRules()
    fun set(transform: (BidRules) -> BidRules) = update { it.copy(bidRules = transform(it.bidRules ?: BidRules())) }

    SectionHeader("Hands")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Cards dealt each hand", style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HandSequence.entries.forEach { s ->
                FilterChip(selected = rules.handSequence == s, onClick = { set { r -> r.copy(handSequence = s) } }, label = { Text(s.label) })
            }
        }
        LabeledStepper(if (rules.handSequence == HandSequence.FIXED) "Cards per hand" else "Most cards", rules.maxHandSize, 1..26) { v -> set { r -> r.copy(maxHandSize = v) } }
        SwitchRow("Bids may equal tricks", "Turn off for \"screw the dealer\": total bids can't match the cards dealt", rules.bidsMayEqualTricks) { v ->
            set { r -> r.copy(bidsMayEqualTricks = v) }
        }
    }
    SectionHeader("Bid scoring")
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchRow("Must bid exactly", "Taking extra tricks counts as missing the bid", rules.exactRequired) { v -> set { r -> r.copy(exactRequired = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionalNumberField(rules.pointsPerBidTrick, { v -> set { r -> r.copy(pointsPerBidTrick = v ?: 0) } }, "Per trick bid", Modifier.weight(1f), placeholder = "0")
            OptionalNumberField(rules.madeBonus, { v -> set { r -> r.copy(madeBonus = v ?: 0) } }, "Bonus for making it", Modifier.weight(1f), placeholder = "0")
        }
        if (!rules.exactRequired) {
            OptionalNumberField(rules.overtrickPoints, { v -> set { r -> r.copy(overtrickPoints = v ?: 0) } }, "Per extra trick", Modifier.fillMaxWidth(), placeholder = "0")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionalNumberField(rules.missPenaltyPerBidTrick, { v -> set { r -> r.copy(missPenaltyPerBidTrick = v ?: 0) } }, "Miss: lose per trick bid", Modifier.weight(1f), placeholder = "0")
            OptionalNumberField(rules.missPenaltyPerTrickOff, { v -> set { r -> r.copy(missPenaltyPerTrickOff = v ?: 0) } }, "Miss: lose per trick off", Modifier.weight(1f), placeholder = "0")
        }
        if (!rules.exactRequired) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionalNumberField(rules.sandbagLimit.takeIf { it > 0 }, { v -> set { r -> r.copy(sandbagLimit = v ?: 0) } }, "Bags limit", Modifier.weight(1f), placeholder = "Off")
                OptionalNumberField(rules.sandbagPenalty, { v -> set { r -> r.copy(sandbagPenalty = v ?: 0) } }, "Bag penalty", Modifier.weight(1f), placeholder = "0")
            }
        }
    }
}

@Composable
private fun LabeledStepper(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Stepper(value, onChange, range)
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = checked, role = Role.Switch) { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}
