package com.splashmobileproductions.scorekeep.ui.game

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.data.GameDetail
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.ui.components.KeepScreenOn
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic

private sealed interface Dialog {
    data object NewRound : Dialog
    data class EditRound(val round: Int) : Dialog
    data class Amount(val participant: Participant) : Dialog
    data class RenamePlayer(val participant: Participant) : Dialog
    data object RenameGame : Dialog
    data object ConfirmReset : Dialog
    data object ConfirmDelete : Dialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(gameId: Long, onBack: () -> Unit, onOpenGame: (Long) -> Unit) {
    val context = LocalContext.current
    val vm: GameViewModel = viewModel(key = "game-$gameId") { GameViewModel(context.appContainer, gameId) }
    val state by vm.game.collectAsStateWithLifecycle()
    val deltas by vm.recentDeltas.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    var showTable by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(state) { if (state is GameState.Missing) onBack() }
    KeepScreenOn()

    val detail = (state as? GameState.Loaded)?.detail

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    if (detail != null) {
                        Column {
                            Text(detail.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = subtitle(detail)
                            if (sub.isNotEmpty()) {
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    if (detail == null) return@TopAppBar
                    IconButton(onClick = vm::undo, enabled = detail.entries.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                    }
                    if (detail.profile.mode == ScoringMode.COUNTER) {
                        IconButton(onClick = { showTable = !showTable }) {
                            Icon(
                                if (showTable) Icons.Outlined.GridView else Icons.Outlined.TableChart,
                                contentDescription = if (showTable) "Show scoreboard" else "Show score history",
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Share results") },
                                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                                onClick = {
                                    menuOpen = false
                                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, vm.shareText())
                                    context.startActivity(Intent.createChooser(send, "Share results"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Rename game") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menuOpen = false; dialog = Dialog.RenameGame },
                            )
                            if (!detail.status.isOver) {
                                DropdownMenuItem(
                                    text = { Text("End game") },
                                    leadingIcon = { Icon(Icons.Outlined.Flag, null) },
                                    onClick = { menuOpen = false; vm.setEnded(true) },
                                )
                            } else if (detail.manuallyEnded) {
                                DropdownMenuItem(
                                    text = { Text("Resume game") },
                                    leadingIcon = { Icon(Icons.Outlined.PlayArrow, null) },
                                    onClick = { menuOpen = false; vm.setEnded(false) },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Rematch") },
                                leadingIcon = { Icon(Icons.Outlined.Replay, null) },
                                onClick = { menuOpen = false; vm.rematch(onOpenGame) },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Reset scores") },
                                leadingIcon = { Icon(Icons.Outlined.RestartAlt, null) },
                                onClick = { menuOpen = false; dialog = Dialog.ConfirmReset },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete game") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                onClick = { menuOpen = false; dialog = Dialog.ConfirmDelete },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (detail != null && detail.profile.mode != ScoringMode.COUNTER) {
                RoundActionBar(detail, onAddRound = { dialog = Dialog.NewRound }, onRematch = { vm.rematch(onOpenGame) }, onResume = { vm.setEnded(false) })
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            if (detail == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
                return@Box
            }
            when (detail.profile.mode) {
                ScoringMode.COUNTER -> Column(Modifier.fillMaxSize()) {
                    AnimatedVisibility(visible = detail.status.isOver) {
                        WinnerBanner(detail, onRematch = { vm.rematch(onOpenGame) }, onResume = { vm.setEnded(false) }, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                    PeriodBar(detail, onPeriodChange = vm::setPeriod)
                    if (showTable) {
                        ScoreTable(detail, onRowClick = null, modifier = Modifier.weight(1f))
                    } else {
                        CounterBoard(
                            detail = detail,
                            recentDeltas = deltas,
                            onAdd = vm::addPoints,
                            onCustom = { dialog = Dialog.Amount(it) },
                            onRename = { dialog = Dialog.RenamePlayer(it) },
                            modifier = Modifier.weight(1f).navigationBarsPadding(),
                        )
                    }
                }
                else -> ScoreTable(detail, onRowClick = { row -> dialog = Dialog.EditRound(row.round) })
            }
        }
    }

    if (detail != null) {
        EntryDialogs(detail, dialog, vm, onDismiss = { dialog = null })
    }
    if (detail != null) {
        when (val d = dialog) {
            is Dialog.Amount -> AmountDialog(d.participant, onAdd = { vm.addPoints(d.participant.seat, it) }, onDismiss = { dialog = null })
            is Dialog.RenamePlayer -> TextInputDialog(
                title = "Rename ${detail.profile.participantLabel.lowercase()}",
                initial = d.participant.name,
                onConfirm = { vm.renameParticipant(d.participant.seat, it) },
                onDismiss = { dialog = null },
            )
            Dialog.RenameGame -> TextInputDialog("Rename game", detail.title, onConfirm = vm::rename, onDismiss = { dialog = null }, label = "Game name")
            Dialog.ConfirmReset -> ConfirmDialog(
                title = "Reset scores?",
                body = "All scores in this game will be cleared. Players stay the same.",
                confirm = "Reset",
                onConfirm = { vm.resetScores() },
                onDismiss = { dialog = null },
            )
            Dialog.ConfirmDelete -> ConfirmDialog(
                title = "Delete game?",
                body = "\"${detail.title}\" and all of its scores will be removed.",
                confirm = "Delete",
                onConfirm = { vm.delete(onBack) },
                onDismiss = { dialog = null },
            )
            else -> Unit
        }
    }
}

private fun subtitle(detail: GameDetail): String {
    val p = detail.profile
    val s = detail.status
    val parts = if (detail.title == p.name) mutableListOf() else mutableListOf(p.name)
    when (p.mode) {
        ScoringMode.COUNTER -> {
            p.targetScore?.let { parts += "to $it" + if (p.winBy > 1) ", win by ${p.winBy}" else "" }
        }
        else -> {
            if (!s.isOver) {
                parts += "${p.roundName} ${s.currentRound}" + (s.totalRounds?.let { " of $it" } ?: "")
            } else {
                parts += "Final"
            }
            p.targetScore?.takeIf { !p.countDown }?.let { parts += "to $it" }
        }
    }
    return parts.joinToString(" · ")
}

/** Opens the right entry sheet for the game's scoring mode. */
@Composable
private fun EntryDialogs(detail: GameDetail, dialog: Dialog?, vm: GameViewModel, onDismiss: () -> Unit) {
    val profile = detail.profile
    val seats = detail.participants.map { it.seat }
    val round = when (dialog) {
        Dialog.NewRound -> detail.status.currentRound
        is Dialog.EditRound -> dialog.round
        else -> return
    }
    val isEdit = dialog is Dialog.EditRound
    val roundEntries = detail.entries.filter { it.round == round }
    val dealer = if (profile.trackDealer) Scoring.dealerFor(round, seats.size) else null

    when {
        profile.mode == ScoringMode.BID_TRICKS -> {
            val rules = profile.bidRules ?: return
            val bids = roundEntries.filter { it.bid != null }.associate { it.seat to it.bid!! }.takeIf { it.isNotEmpty() }
            val tricks = roundEntries.filter { it.tricks != null }.associate { it.seat to it.tricks!! }.takeIf { it.isNotEmpty() }
            BidTricksSheet(
                profile = profile,
                participants = detail.participants,
                round = round,
                existingBids = bids,
                existingTricks = tricks,
                priorBags = Scoring.bagsBefore(rules, detail.entries, round),
                onSaveBids = { vm.saveBids(round, it); onDismiss() },
                onSaveTricks = { b, t -> vm.saveTricks(round, b, t); onDismiss() },
                onDelete = if (roundEntries.isNotEmpty()) ({ vm.deleteRound(round); onDismiss() }) else null,
                onDismiss = onDismiss,
            )
        }
        profile.mode == ScoringMode.FIVE_HUNDRED && !isEdit -> FiveHundredSheet(
            profile = profile,
            participants = detail.participants,
            round = round,
            onSave = { bidder, contract, tricks -> vm.save500(round, bidder, contract, tricks); onDismiss() },
            onDismiss = onDismiss,
        )
        else -> {
            val others = detail.entries.filter { it.round < round }
            RoundEntrySheet(
                profile = profile,
                participants = detail.participants,
                round = round,
                dealerSeat = dealer,
                initial = if (isEdit) roundEntries.groupBy { it.seat }.mapValues { (_, l) -> l.sumOf { it.points } } else emptyMap(),
                totalsBefore = Scoring.totals(profile, seats, others),
                onSave = { points, notes -> vm.saveRound(round, points, notes); onDismiss() },
                onDelete = if (isEdit) ({ vm.deleteRound(round); onDismiss() }) else null,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun RoundActionBar(detail: GameDetail, onAddRound: () -> Unit, onRematch: () -> Unit, onResume: () -> Unit) {
    val profile = detail.profile
    val status = detail.status
    val haptic = rememberHaptic()
    Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
        Column(Modifier.navigationBarsPadding().padding(16.dp)) {
            if (status.isOver) {
                WinnerBanner(detail, onRematch, onResume)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onAddRound, modifier = Modifier.fillMaxWidth()) {
                    Text("Add another ${profile.roundName.lowercase()}")
                }
                return@Column
            }
            val round = status.currentRound
            val dealer = if (profile.trackDealer) detail.participants.getOrNull(Scoring.dealerFor(round, detail.participants.size)) else null
            val pendingBids = profile.mode == ScoringMode.BID_TRICKS && detail.entries.any { it.round == round }
            val info = buildList {
                profile.bidRules?.takeIf { profile.mode == ScoringMode.BID_TRICKS }?.let {
                    val n = Scoring.handSize(it, round)
                    add(if (n == 1) "1 card" else "$n cards")
                }
                dealer?.let { add("${it.name} deals") }
                if (pendingBids) {
                    val bids = detail.entries.filter { it.round == round }.sumOf { it.bid ?: 0 }
                    add("$bids bid")
                }
            }
            if (info.isNotEmpty()) {
                Text(
                    info.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            val label = when (profile.mode) {
                ScoringMode.BID_TRICKS -> if (pendingBids) "Enter tricks for ${profile.roundName.lowercase()} $round" else "Enter bids for ${profile.roundName.lowercase()} $round"
                else -> "Score ${profile.roundName.lowercase()} $round"
            }
            Button(
                onClick = { haptic(false); onAddRound() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(label, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun WinnerBanner(detail: GameDetail, onRematch: () -> Unit, onResume: () -> Unit, modifier: Modifier = Modifier) {
    val status = detail.status
    val winners = detail.participants.filter { it.seat in status.winners }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("🏆", fontSize = 36.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        winners.isEmpty() -> "Game over"
                        winners.size == 1 -> "${winners.first().name} won!"
                        else -> "Tie: ${winners.joinToString(" & ") { it.name }}"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                val ordered = detail.participants.sortedBy { status.places[it.seat] }
                Text(
                    ordered.joinToString(" · ") { "${it.name} ${status.totals[it.seat]}" },
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.End) {
            if (detail.manuallyEnded) TextButton(onClick = onResume) { Text("Keep playing") }
            Button(onClick = onRematch) {
                Icon(Icons.Outlined.Replay, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Rematch")
            }
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
