package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.Stepper
import com.splashmobileproductions.scorekeep.ui.components.formatPoints
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle

/** Five Hundred: choose the bidder and contract, then how many tricks the bidder took. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FiveHundredSheet(
    profile: GameProfile,
    participants: List<Participant>,
    round: Int,
    dealer: Int?,
    onSave: (bidder: Int, contract: Scoring.Contract500, tricks: Map<Int, Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = rememberHaptic()
    val firstBidder = dealer?.let { (it + 1).mod(participants.size) } ?: participants.first().seat
    var bidder by remember { mutableIntStateOf(firstBidder) }
    var level by remember { mutableIntStateOf(6) }
    var suit by remember { mutableStateOf(Scoring.Suit500.SPADES) }
    var bidderTricks by remember { mutableIntStateOf(6) }
    val defenderTricks = remember { mutableStateMapOf<Int, Int>() }

    val contract = Scoring.Contract500(level, suit)
    val defenders = participants.filter { it.seat != bidder }
    // With two sides the defenders simply took the rest; with three, each defender is counted.
    val tricks: Map<Int, Int> = buildMap {
        put(bidder, bidderTricks)
        if (defenders.size == 1) {
            put(defenders.first().seat, 10 - bidderTricks)
        } else {
            var remaining = 10 - bidderTricks
            defenders.forEachIndexed { i, d ->
                val v = if (i == defenders.lastIndex) remaining else (defenderTricks[d.seat] ?: remaining).coerceIn(0, remaining)
                put(d.seat, v)
                remaining -= v
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            SheetHeader(
                title = "${profile.roundName} $round",
                subtitle = dealer?.let { d -> "${participants.first { it.seat == d }.name} deals" },
                saveEnabled = true,
                onSave = { haptic(true); onSave(bidder, contract, tricks) },
            )

            SheetLabel("Who won the bid?")
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                participants.forEach { p ->
                    FilterChip(
                        selected = bidder == p.seat,
                        onClick = { bidder = p.seat; defenderTricks.clear() },
                        label = { Text(p.name) },
                        leadingIcon = { PlayerDot(p.colorIndex) },
                    )
                }
            }

            SheetLabel("Contract")
            FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Scoring.Suit500.entries.forEach { s ->
                    FilterChip(
                        selected = suit == s,
                        onClick = {
                            suit = s
                            if (s.isMisere) bidderTricks = 0 else if (bidderTricks < level) bidderTricks = level
                        },
                        label = { Text(s.symbol, fontSize = if (s.isMisere || s == Scoring.Suit500.NO_TRUMP) 14.sp else 20.sp) },
                    )
                }
            }
            if (!suit.isMisere) {
                FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (6..10).forEach { l ->
                        FilterChip(
                            selected = level == l,
                            onClick = { level = l; bidderTricks = l },
                            label = { Text("$l", fontWeight = FontWeight.SemiBold) },
                        )
                    }
                }
            }
            Text(
                "${contract.label} is worth ${contract.value}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )

            val bidderName = participants.first { it.seat == bidder }.name
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tricks won by $bidderName", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Stepper(bidderTricks, { bidderTricks = it; defenderTricks.clear() }, 0..10)
            }
            if (defenders.size > 1) {
                defenders.dropLast(1).forEach { d ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tricks won by ${d.name}", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Stepper(tricks[d.seat] ?: 0, { defenderTricks[d.seat] = it }, 0..(10 - bidderTricks))
                    }
                }
                val last = defenders.last()
                Text(
                    "${last.name} took ${tricks[last.seat]}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 24.dp))
            val bidderPoints = Scoring.score500Bidder(contract, bidderTricks)
            participants.forEach { p ->
                val pts = if (p.seat == bidder) bidderPoints else Scoring.score500Defender(tricks[p.seat] ?: 0)
                Row(Modifier.padding(horizontal = 24.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    PlayerDot(p.colorIndex)
                    Spacer(Modifier.width(8.dp))
                    Text(p.name, modifier = Modifier.weight(1f))
                    Text(
                        formatPoints(pts, signed = true),
                        style = ScoreTextStyle.copy(fontSize = 18.sp),
                        color = if (pts < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

