package com.splashmobileproductions.scorekeep.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.splashmobileproductions.scorekeep.AppContainer
import com.splashmobileproductions.scorekeep.appContainer
import com.splashmobileproductions.scorekeep.data.ThemeMode
import com.splashmobileproductions.scorekeep.ui.components.LocalSettings
import com.splashmobileproductions.scorekeep.ui.components.SectionHeader
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val settings = container.settings
    val players = container.games.observePlayers().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setKeepScreenOn(v: Boolean) = viewModelScope.launch { settings.setKeepScreenOn(v) }
    fun setHaptics(v: Boolean) = viewModelScope.launch { settings.setHaptics(v) }
    fun setDynamicColor(v: Boolean) = viewModelScope.launch { settings.setDynamicColor(v) }
    fun setTheme(v: ThemeMode) = viewModelScope.launch { settings.setThemeMode(v) }
    fun deletePlayer(id: Long) = viewModelScope.launch { container.games.deletePlayer(id) }
    fun deleteAllGames() = viewModelScope.launch { container.games.deleteAll() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel { SettingsViewModel(context.appContainer) }
    val settings = LocalSettings.current
    val players by vm.players.collectAsStateWithLifecycle()
    var confirmDeleteAll by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { SectionHeader("While scoring") }
            item {
                SwitchItem("Keep screen on", "Stops the screen from sleeping on the scoreboard", settings.keepScreenOn, vm::setKeepScreenOn)
            }
            item { SwitchItem("Haptic feedback", "A light buzz when you tap scores", settings.haptics, vm::setHaptics) }

            item { SectionHeader("Appearance") }
            items(ThemeMode.entries) { mode ->
                ListItem(
                    selected = settings.themeMode == mode,
                    onClick = { vm.setTheme(mode) },
                    leadingContent = { RadioButton(selected = settings.themeMode == mode, onClick = null) },
                    colors = plainColors(),
                ) { Text(mode.label) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                item { SwitchItem("Use wallpaper colors", "Match the app to your device's color theme", settings.dynamicColor, vm::setDynamicColor) }
            }

            item { SectionHeader("Saved players") }
            if (players.isEmpty()) {
                item {
                    ListItem(
                        supportingContent = { Text("Names you use in games are remembered here for quick picking.") },
                    ) { Text("No saved players yet") }
                }
            }
            items(players, key = { it.id }) { player ->
                ListItem(
                    supportingContent = { Text("${player.timesPlayed} game${if (player.timesPlayed == 1) "" else "s"}") },
                    trailingContent = {
                        IconButton(onClick = { vm.deletePlayer(player.id) }) { Icon(Icons.Outlined.Delete, contentDescription = "Forget ${player.name}") }
                    },
                ) { Text(player.name) }
            }

            item { SectionHeader("Data") }
            item {
                ListItem(
                    onClick = { confirmDeleteAll = true },
                    supportingContent = { Text("Profiles and saved players are kept") },
                ) { Text("Delete all games", color = MaterialTheme.colorScheme.error) }
            }
            item {
                val version = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
                }
                ListItem(supportingContent = { Text("© 2011–2026 Tony Murray") }) { Text("Score Keep $version") }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all games?") },
            text = { Text("Every game and score will be permanently removed.") },
            confirmButton = { TextButton(onClick = { vm.deleteAllGames(); confirmDeleteAll = false }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SwitchItem(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        checked = checked,
        onCheckedChange = onChange,
        supportingContent = { Text(subtitle) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = plainColors(),
    ) { Text(title) }
}

/** Selection is shown by the radio button or switch, so the row itself stays plain. */
@Composable
private fun plainColors() = ListItemDefaults.colors(
    selectedContainerColor = MaterialTheme.colorScheme.surface,
    selectedContentColor = MaterialTheme.colorScheme.onSurface,
    selectedLeadingContentColor = MaterialTheme.colorScheme.primary,
    selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

