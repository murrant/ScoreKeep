package com.splashmobileproductions.scorekeep.ui.newgame

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.ui.components.SectionHeader

/** True when every word of [query] appears in the profile's name, description or style. */
private fun GameProfile.matches(query: String): Boolean {
    val keywords = when (mode) {
        ScoringMode.COUNTER -> "tap tally points sports"
        ScoringMode.ROUNDS -> "rounds sheet"
        ScoringMode.BID_TRICKS -> "bid tricks cards"
        ScoringMode.FIVE_HUNDRED -> "bid tricks cards trump contract"
    }
    val haystack = "$name $description ${mode.label} $participantLabel $keywords".lowercase()
    return query.lowercase().split(' ').filter { it.isNotBlank() }.all { it in haystack }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfilePicker(
    profiles: List<GameProfile>,
    recentIds: List<String>,
    query: String,
    onQueryChange: (String) -> Unit,
    onPick: (GameProfile) -> Unit,
    onCreateProfile: () -> Unit,
) {
    val searching = query.isNotBlank()
    val visible = if (searching) profiles.filter { it.matches(query) } else profiles
    val byId = profiles.associateBy { it.id }
    val recent = if (searching) emptyList() else recentIds.mapNotNull { byId[it] }.take(4)
    val custom = visible.filter { !it.builtIn }
    val builtIn = visible.filter { it.builtIn }
    val focusManager = LocalFocusManager.current

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search games") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (searching) {
                { IconButton(onClick = { onQueryChange("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") } }
            } else null,
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                // Enter on a single result starts it.
                if (visible.size == 1) onPick(visible.first()) else focusManager.clearFocus()
            }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.navigationBarsPadding().imePadding(),
        ) {
            if (recent.isNotEmpty()) {
                item(key = "recent", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        SectionHeader("Recent", Modifier.padding(start = 0.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            recent.forEach { profile ->
                                AssistChip(
                                    onClick = { onPick(profile) },
                                    label = { Text(profile.name) },
                                    leadingIcon = { Text(profile.emoji, fontSize = 18.sp) },
                                )
                            }
                        }
                    }
                }
            }
            if (custom.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Your profiles", Modifier.padding(start = 0.dp)) }
                items(custom, key = { it.id }) { ProfileCard(it) { onPick(it) } }
            }
            if (builtIn.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader(if (searching) "Games" else "All games", Modifier.padding(start = 0.dp)) }
                items(builtIn, key = { it.id }) { ProfileCard(it) { onPick(it) } }
            }
            if (searching && visible.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "No games match \"$query\". Create a profile for it?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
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
