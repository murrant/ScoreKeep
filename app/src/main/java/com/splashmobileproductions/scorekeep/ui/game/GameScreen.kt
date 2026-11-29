package com.splashmobileproductions.scorekeep.ui.game

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Undo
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.data.GameDetail
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.ui.components.ConfirmDialog
import com.splashmobileproductions.scorekeep.ui.components.KeepScreenOn
import kotlinx.coroutines.flow.collectLatest

private sealed interface Dialog {
    data object NewRound : Dialog
    data class EditRound(val round: Int) : Dialog
    data class Amount(val participant: Participant) : Dialog
    data class EditParticipant(val participant: Participant) : Dialog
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

    LaunchedEffect(vm) {
        // collectLatest replaces the current snackbar instead of queueing behind it.
        vm.messages.collectLatest { msg ->
            val result = snackbar.showSnackbar(
                message = msg.text,
                actionLabel = msg.actionLabel,
                duration = if (msg.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) msg.action?.invoke()
        }
    }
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
                            onRename = { dialog = Dialog.EditParticipant(it) },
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
            is Dialog.EditParticipant -> ParticipantDialog(
                participant = d.participant,
                isTeam = detail.profile.isTeamGame,
                onConfirm = vm::updateParticipant,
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
    val dealer = detail.dealerFor(round)

    when {
        profile.mode == ScoringMode.BID_TRICKS -> {
            val rules = profile.bidRules ?: return
            BidTricksSheet(
                profile = profile,
                participants = detail.participants,
                round = round,
                dealer = dealer,
                existing = roundEntries,
                priorBags = Scoring.bagsBefore(rules, detail.entries, round),
                onSave = { vm.saveBidRound(round, it); onDismiss() },
                onDelete = if (roundEntries.isNotEmpty()) ({ vm.deleteRound(round); onDismiss() }) else null,
                onDismiss = onDismiss,
            )
        }
        profile.mode == ScoringMode.FIVE_HUNDRED && !isEdit -> FiveHundredSheet(
            profile = profile,
            participants = detail.participants,
            round = round,
            dealer = dealer,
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
