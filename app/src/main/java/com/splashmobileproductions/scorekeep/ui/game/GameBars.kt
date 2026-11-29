package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.data.GameDetail
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic

/** Bottom bar for score sheet games: what's next, or the result once the game is over. */
@Composable
internal fun RoundActionBar(detail: GameDetail, onAddRound: () -> Unit, onRematch: () -> Unit, onResume: () -> Unit) {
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
            val dealer = detail.dealerFor(round)?.let { seat -> detail.participants.firstOrNull { it.seat == seat } }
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

/** Celebrates the winner and offers a rematch. */
@Composable
internal fun WinnerBanner(detail: GameDetail, onRematch: () -> Unit, onResume: () -> Unit, modifier: Modifier = Modifier) {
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
                winners.flatMap { it.members }.takeIf { it.isNotEmpty() }?.let { people ->
                    Text("Congrats ${people.joinToString(" & ")}!", style = MaterialTheme.typography.bodyMedium)
                }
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
