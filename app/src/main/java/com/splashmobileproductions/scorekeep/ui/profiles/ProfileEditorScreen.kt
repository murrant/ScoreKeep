package com.splashmobileproductions.scorekeep.ui.profiles

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.ScoringMode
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
