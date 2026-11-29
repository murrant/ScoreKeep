package com.splashmobileproductions.scorekeep.ui.home

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.data.GameSummary
import com.splashmobileproductions.scorekeep.model.BuiltInProfiles
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.ui.components.EmptyState
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.SectionHeader
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeState(
    val loading: Boolean = true,
    val active: List<GameSummary> = emptyList(),
    val finished: List<GameSummary> = emptyList(),
    val quickStart: List<GameProfile> = emptyList(),
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<HomeState> = combine(
        container.games.observeSummaries(),
        container.profiles.allProfiles,
    ) { games, profiles ->
        // Quick start: profiles used most recently first, then popular defaults.
        val recentIds = games.map { it.profile.id }.distinct()
        val byId = profiles.associateBy { it.id }
        val recent = recentIds.mapNotNull { byId[it] }
        val defaults = listOf(
            BuiltInProfiles.scoreSheet, BuiltInProfiles.counter, BuiltInProfiles.fiveHundred,
            BuiltInProfiles.hearts, BuiltInProfiles.euchre, BuiltInProfiles.basketball,
        )
        HomeState(
            loading = false,
            active = games.filter { !it.status.isOver },
            finished = games.filter { it.status.isOver },
            quickStart = (recent + defaults).distinctBy { it.id }.take(8),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    fun delete(id: Long) = viewModelScope.launch { container.games.delete(id) }

    fun rematch(id: Long, onCreated: (Long) -> Unit) = viewModelScope.launch {
        container.games.rematch(id)?.let(onCreated)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNewGame: (profileId: String?) -> Unit,
    onOpenGame: (Long) -> Unit,
    onProfiles: () -> Unit,
    onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val vm: HomeViewModel = viewModel { HomeViewModel(context.appContainer) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var pendingDelete by remember { mutableStateOf<GameSummary?>(null) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Score Keep") },
                actions = {
                    IconButton(onClick = onProfiles) { Icon(Icons.Outlined.Tune, contentDescription = "Game profiles") }
                    IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Settings") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onNewGame(null) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New game") },
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "quick") {
                SectionHeader("Quick start")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.quickStart) { profile ->
                        AssistChip(
                            onClick = { onNewGame(profile.id) },
                            label = { Text(profile.name) },
                            leadingIcon = { Text(profile.emoji, fontSize = 18.sp) },
                        )
                    }
                }
            }

            if (!state.loading && state.active.isEmpty() && state.finished.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        emoji = "🎲",
                        title = "No games yet",
                        body = "Pick a game above, or tap New game to choose from all the scoring profiles.",
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }

            if (state.active.isNotEmpty()) {
                item(key = "activeHeader") { SectionHeader("In progress") }
                items(state.active, key = { it.id }) { game ->
                    GameCard(
                        game = game,
                        onClick = { onOpenGame(game.id) },
                        onDelete = { pendingDelete = game },
                        onRematch = { vm.rematch(game.id, onOpenGame) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (state.finished.isNotEmpty()) {
                item(key = "finishedHeader") { SectionHeader("Finished") }
                items(state.finished, key = { it.id }) { game ->
                    GameCard(
                        game = game,
                        onClick = { onOpenGame(game.id) },
                        onDelete = { pendingDelete = game },
                        onRematch = { vm.rematch(game.id, onOpenGame) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    pendingDelete?.let { game ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete game?") },
            text = { Text("\"${game.title}\" and all of its scores will be removed.") },
            confirmButton = {
                TextButton(onClick = { vm.delete(game.id); pendingDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GameCard(
    game: GameSummary,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onRematch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val status = game.status
    val ordered = game.participants.sortedBy { status.places[it.seat] ?: Int.MAX_VALUE }
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .combinedClickable(onClick = onClick, onLongClick = { menuOpen = true }),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) { Text(game.profile.emoji, fontSize = 24.sp) }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(game.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val progress = buildString {
                    if (game.profile.name != game.title) append(game.profile.name).append(" · ")
                    if (status.isOver) {
                        append("Final · ")
                    } else if (status.roundsPlayed > 0) {
                        append("${game.profile.roundName} ${status.currentRound}")
                        status.totalRounds?.let { append(" of $it") }
                        append(" · ")
                    }
                    val now = System.currentTimeMillis()
                    if (now - game.updatedAt < DateUtils.MINUTE_IN_MILLIS) append("Just now")
                    else append(DateUtils.getRelativeTimeSpanString(game.updatedAt, now, DateUtils.MINUTE_IN_MILLIS))
                }
                Text(progress, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                if (status.isOver && status.winners.isNotEmpty()) {
                    val names = game.participants.filter { it.seat in status.winners }.joinToString(" & ") { it.name }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("$names won", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                ordered.take(6).forEach { p ->
                    val leader = p.seat in status.leaders
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        PlayerDot(p.colorIndex, size = 10.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            p.name,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (leader) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            (status.totals[p.seat] ?: 0).toString(),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = if (leader) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
                if (ordered.size > 6) {
                    Text("+${ordered.size - 6} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = "More") }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Rematch") },
                        leadingIcon = { Icon(Icons.Outlined.Replay, contentDescription = null) },
                        onClick = { menuOpen = false; onRematch() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}
