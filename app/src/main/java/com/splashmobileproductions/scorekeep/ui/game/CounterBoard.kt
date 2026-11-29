package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.data.GameDetail
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.QuickAction
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.ui.components.formatPoints
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle
import com.splashmobileproductions.scorekeep.ui.theme.playerColor
import kotlin.math.ceil

@Composable
fun PeriodBar(detail: GameDetail, onPeriodChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val profile = detail.profile
    if (profile.periodName == null) return
    val period = detail.currentPeriod
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { onPeriodChange(period - 1) }, enabled = period > 1) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous ${profile.periodName}")
        }
        Text(
            Scoring.periodName(profile, period),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        val next = period + 1
        TextButton(onClick = { onPeriodChange(next) }) {
            Text(if (profile.periodCount in 1..<next) "Overtime" else "Next ${profile.periodName.lowercase()}")
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}

/** Big tap-friendly tiles, one per player. */
@Composable
fun CounterBoard(
    detail: GameDetail,
    recentDeltas: Map<Int, Int>,
    onAdd: (seat: Int, points: Int) -> Unit,
    onCustom: (Participant) -> Unit,
    onRename: (Participant) -> Unit,
    modifier: Modifier = Modifier,
) {
    val participants = detail.participants
    BoxWithConstraints(modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
        val landscape = maxWidth > maxHeight
        val n = participants.size
        val columns = when {
            landscape -> if (n <= 4) n else ceil(n / 2.0).toInt()
            n <= 2 -> 1
            else -> 2
        }.coerceAtLeast(1)
        val rows = ceil(n / columns.toDouble()).toInt().coerceAtLeast(1)
        val spacing = 12.dp
        val minTile = 190.dp
        val fitHeight = (maxHeight - spacing * (rows - 1)) / rows

        if (fitHeight >= minTile) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
                participants.chunked(columns).forEach { rowItems ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        rowItems.forEach { p ->
                            CounterTile(detail, p, recentDeltas[p.seat], onAdd, onCustom, onRename, Modifier.weight(1f).fillMaxSize())
                        }
                        repeat(columns - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(participants, key = { it.seat }) { p ->
                    CounterTile(detail, p, recentDeltas[p.seat], onAdd, onCustom, onRename, Modifier.height(minTile + 40.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterTile(
    detail: GameDetail,
    participant: Participant,
    delta: Int?,
    onAdd: (seat: Int, points: Int) -> Unit,
    onCustom: (Participant) -> Unit,
    onRename: (Participant) -> Unit,
    modifier: Modifier,
) {
    val profile = detail.profile
    val status = detail.status
    val colors = playerColor(participant.colorIndex)
    val total = status.totals[participant.seat] ?: 0
    val haptic = rememberHaptic()
    val primary = profile.quickActions.firstOrNull() ?: QuickAction("+1", 1)
    val winner = status.isOver && participant.seat in status.winners
    val leader = !status.isOver && participant.seat in status.leaders && detail.participants.size > 1

    val density = LocalDensity.current

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = colors.container, contentColor = colors.onContainer),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            // Keep showing the last delta while the badge fades out.
            var shownDelta by remember { mutableIntStateOf(0) }
            if (delta != null) shownDelta = delta
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    Modifier
                        .weight(1f)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClickLabel = "Edit") { onRename(participant) }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            participant.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (winner || leader) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Outlined.EmojiEvents,
                                contentDescription = if (winner) "Winner" else "Leading",
                                tint = if (winner) colors.accent else colors.onContainer.copy(alpha = 0.6f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (participant.members.isNotEmpty()) {
                        Text(
                            participant.members.joinToString(" & "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onContainer.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                AnimatedVisibility(visible = delta != null, enter = fadeIn() + scaleIn(), exit = fadeOut()) {
                    Surface(shape = CircleShape, color = colors.accent, contentColor = if (colors.accent.luminance() > 0.5f) Color.Black else Color.White) {
                        Text(
                            formatPoints(shownDelta, signed = true),
                            style = ScoreTextStyle.copy(fontSize = 16.sp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            // Tapping the big number adds the primary quick action.
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .clickable(enabled = !status.isOver) { haptic(false); onAdd(participant.seat, primary.points) },
                contentAlignment = Alignment.Center,
            ) {
                // Fill the space left after the name and buttons, limited by width for long numbers,
                // so two-player boards get huge numbers and busy tiles never clip.
                val digits = total.toString().length.coerceAtLeast(2)
                val size = minOf(maxHeight * 0.9f, maxWidth / (digits * 0.62f)).coerceIn(24.dp, 180.dp)
                val scoreSize = with(density) { size.toSp() }
                AnimatedContent(
                    targetState = total,
                    transitionSpec = {
                        if (targetState > initialState) {
                            slideInVertically { it / 2 } + fadeIn() togetherWith slideOutVertically { -it / 2 } + fadeOut()
                        } else {
                            slideInVertically { -it / 2 } + fadeIn() togetherWith slideOutVertically { it / 2 } + fadeOut()
                        }
                    },
                    label = "score",
                ) { value ->
                    Text(
                        value.toString(),
                        style = ScoreTextStyle.copy(fontSize = scoreSize, lineHeight = scoreSize, fontWeight = FontWeight.Black),
                        maxLines = 1,
                    )
                }
            }

            profile.targetScore?.takeIf { it > 0 && !profile.countDown }?.let { target ->
                LinearProgressIndicator(
                    progress = { (total.toFloat() / target).coerceIn(0f, 1f) },
                    color = colors.accent,
                    trackColor = colors.onContainer.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }

            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilledTonalIconButton(
                    onClick = { haptic(false); onAdd(participant.seat, -primary.points) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.onContainer.copy(alpha = 0.10f),
                        contentColor = colors.onContainer,
                    ),
                ) { Icon(Icons.Filled.Remove, contentDescription = "Subtract ${primary.points}") }
                profile.quickActions.forEach { action ->
                    QuickButton(
                        action = action,
                        containerColor = colors.onContainer.copy(alpha = 0.10f),
                        contentColor = colors.onContainer,
                        onClick = { haptic(false); onAdd(participant.seat, action.points) },
                        // Long-press takes the same amount back off, for fixing mis-taps.
                        onLongClick = { haptic(true); onAdd(participant.seat, -action.points) },
                    )
                }
                FilledTonalIconButton(
                    onClick = { onCustom(participant) },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = colors.onContainer.copy(alpha = 0.10f),
                        contentColor = colors.onContainer,
                    ),
                ) { Icon(Icons.Outlined.Dialpad, contentDescription = "Enter amount") }
            }
        }
    }
}

/** A pill button that adds [action] on tap and subtracts it on long-press. */
@Composable
private fun QuickButton(
    action: QuickAction,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val signed = formatPoints(action.points, signed = true)
    val label = if (action.label == signed) action.label else "${action.label} $signed"
    Surface(
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onClickLabel = "Add ${action.points}",
                onLongClickLabel = "Subtract ${action.points}",
                role = Role.Button,
            ),
    ) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
        }
    }
}
