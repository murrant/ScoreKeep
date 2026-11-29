package com.splashmobileproductions.scorekeep.ui.newgame

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NewGameViewModel(private val container: AppContainer) : ViewModel() {
    val profiles = container.profiles.allProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val recentProfileIds = container.games.observeRecentProfileIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentPlayers = container.games.observePlayers()
        .map { list -> list.map { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun create(profile: GameProfile, title: String, participants: List<Participant>, firstDealer: Int, onCreated: (Long) -> Unit) {
        viewModelScope.launch { onCreated(container.games.createGame(profile, title, participants, firstDealer)) }
    }
}

/** Pick a game profile, then set up who's playing. */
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
    val recentProfileIds by vm.recentProfileIds.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf(initialProfileId) }
    val selected = profiles?.firstOrNull { it.id == selectedId }

    // Going back from setup returns to the picker unless we were sent straight to setup.
    val backToPicker = selectedId != null && initialProfileId == null
    BackHandler(enabled = backToPicker) { selectedId = null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selected == null) "Choose a game" else "Who's playing?") },
                navigationIcon = {
                    IconButton(onClick = { if (backToPicker) selectedId = null else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val all = profiles ?: return@Box
            if (selected == null) {
                ProfilePicker(
                    profiles = all,
                    recentIds = recentProfileIds,
                    query = query,
                    onQueryChange = { query = it },
                    onPick = { selectedId = it.id },
                    onCreateProfile = onCreateProfile,
                )
            } else {
                GameSetup(
                    profile = selected,
                    recentPlayers = recentPlayers,
                    onChangeProfile = { selectedId = null },
                    onStart = { profile, title, participants, dealer ->
                        vm.create(profile, title, participants, dealer, onGameCreated)
                    },
                )
            }
        }
    }
}
