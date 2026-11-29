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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.splashmobileproductions.scorekeep.model.BidRules
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.ScoreEntry
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.Stepper
import com.splashmobileproductions.scorekeep.ui.components.formatPoints
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic

/**
 * Bid & tricks entry. With no bids recorded yet, collects bids in bidding order (left of the
 * dealer first). Once bids exist, collects tricks taken, pre-filled with each bid so usually
 * only the players who missed need touching.
 *
 * When the rules allow nil, a bid of 0 is a nil. Teams can also mark that one partner bid nil
 * alongside the team's bid, and say whether it was made.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BidTricksSheet(
    profile: GameProfile,
    participants: List<Participant>,
    round: Int,
    dealer: Int?,
    existing: List<ScoreEntry>,
    priorBags: Map<Int, Int>,
    onSave: (entries: List<ScoreEntry>) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val rules = profile.bidRules ?: return
    val handSize = Scoring.handSize(rules, round)
    val haptic = rememberHaptic()
    val bySeat = existing.associateBy { it.seat }
    val hasBids = existing.any { it.bid != null }
    val hasTricks = existing.any { it.tricks != null }
    val partnerNilAllowed = rules.nilBonus > 0 && profile.isTeamGame

    var biddingPhase by remember { mutableStateOf(!hasBids) }
    val bids = remember { mutableStateMapOf<Int, Int>().apply { participants.forEach { put(it.seat, bySeat[it.seat]?.bid ?: 0) } } }
    val tricks = remember {
        mutableStateMapOf<Int, Int>().apply {
            participants.forEach { p -> put(p.seat, bySeat[p.seat]?.let { it.tricks ?: it.bid } ?: 0) }
        }
    }
    val nilBid = remember { mutableStateMapOf<Int, Boolean>().apply { existing.forEach { put(it.seat, it.nilBid) } } }
    val nilMade = remember { mutableStateMapOf<Int, Boolean>().apply { existing.forEach { e -> e.nilMade?.let { put(e.seat, it) } } } }

    // Bidding starts to the dealer's left and ends with the dealer.
    val ordered = if (dealer == null) participants else {
        val start = participants.indexOfFirst { it.seat == dealer } + 1
        participants.drop(start) + participants.take(start)
    }

    fun entries(withTricks: Boolean) = participants.map { p ->
        val partnerNil = nilBid[p.seat] == true
        ScoreEntry(
            seat = p.seat,
            round = round,
            points = 0,
            bid = bids[p.seat] ?: 0,
            tricks = if (withTricks) tricks[p.seat] ?: 0 else null,
            nilBid = partnerNil,
            nilMade = if (withTricks && partnerNil) nilMade[p.seat] ?: true else null,
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberFullSheetState()) {
        Column(Modifier.navigationBarsPadding()) {
            val subtitle = buildString {
                append(if (handSize == 1) "1 card" else "$handSize cards")
                dealer?.let { d -> participants.firstOrNull { it.seat == d }?.let { append(" · ").append(it.name).append(" deals") } }
            }
            if (biddingPhase) {
                val bidSum = bids.values.sum()
                val dealerBlocked = !rules.bidsMayEqualTricks && bidSum == handSize
                SheetHeader(
                    title = "${profile.roundName} $round bids",
                    subtitle = subtitle,
                    saveEnabled = !dealerBlocked,
                    onSave = {
                        haptic(true)
                        // Editing a finished hand continues on to tricks.
                        if (hasTricks) biddingPhase = false else onSave(entries(withTricks = false))
                    },
                    saveLabel = if (hasTricks) "Next" else "Save bids",
                )
                val status = when {
                    bidSum > handSize -> "Overbid by ${bidSum - handSize}"
                    bidSum < handSize -> "Underbid by ${handSize - bidSum}"
                    else -> "Bids equal tricks"
                }
                StatusLine(
                    "Total bids $bidSum of $handSize · $status" + if (dealerBlocked) " — dealer must change" else "",
                    isError = dealerBlocked,
                )
            } else {
                val trickSum = tricks.values.sum()
                SheetHeader(
                    title = "${profile.roundName} $round tricks",
                    subtitle = subtitle,
                    saveEnabled = true,
                    onSave = { haptic(true); onSave(entries(withTricks = true)) },
                )
                StatusLine(
                    "Tricks taken $trickSum of $handSize" + if (trickSum == handSize) " ✓" else " — check counts",
                    isError = trickSum != handSize,
                    isGood = trickSum == handSize,
                )
            }

            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                ordered.forEach { p ->
                    BidRow(
                        participant = p,
                        rules = rules,
                        biddingPhase = biddingPhase,
                        isDealer = p.seat == dealer,
                        handSize = handSize,
                        bid = bids[p.seat] ?: 0,
                        tricks = tricks[p.seat] ?: 0,
                        partnerNilAllowed = partnerNilAllowed,
                        partnerNil = nilBid[p.seat] == true,
                        partnerNilMade = nilMade[p.seat] ?: true,
                        priorBags = priorBags[p.seat] ?: 0,
                        onBid = { bids[p.seat] = it },
                        onTricks = { tricks[p.seat] = it },
                        onPartnerNil = { nilBid[p.seat] = it },
                        onPartnerNilMade = { nilMade[p.seat] = it },
                    )
                }
                Row(Modifier.padding(horizontal = 12.dp)) {
                    if (!biddingPhase) TextButton(onClick = { biddingPhase = true }) { Text("Change bids") }
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) { Text("Delete ${profile.roundName.lowercase()}", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun BidRow(
    participant: Participant,
    rules: BidRules,
    biddingPhase: Boolean,
    isDealer: Boolean,
    handSize: Int,
    bid: Int,
    tricks: Int,
    partnerNilAllowed: Boolean,
    partnerNil: Boolean,
    partnerNilMade: Boolean,
    priorBags: Int,
    onBid: (Int) -> Unit,
    onTricks: (Int) -> Unit,
    onPartnerNil: (Boolean) -> Unit,
    onPartnerNilMade: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PlayerDot(participant.colorIndex, size = 14.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(participant.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val nil = Scoring.isNil(rules, bid)
                val sub = if (biddingPhase) {
                    listOfNotNull(if (isDealer) "Dealer" else null, if (nil) "Nil" else null).joinToString(" · ").ifEmpty { null }
                } else {
                    val result = Scoring.scoreBid(rules, bid, tricks, priorBags, if (partnerNil) partnerNilMade else null)
                    "${if (nil) "Nil" else "Bid $bid"} → ${formatPoints(result.points, signed = true)}"
                }
                if (sub != null) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (biddingPhase) Stepper(bid, onBid, 0..handSize)
            else Stepper(tricks, onTricks, 0..handSize, label = "won")
        }
        if (partnerNilAllowed) {
            Row(
                Modifier.padding(start = 26.dp, top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (biddingPhase) {
                    FilterChip(
                        selected = partnerNil,
                        onClick = { onPartnerNil(!partnerNil) },
                        label = { Text("Partner bid nil") },
                    )
                } else if (partnerNil) {
                    Text("Partner's nil", style = MaterialTheme.typography.labelLarge)
                    FilterChip(selected = partnerNilMade, onClick = { onPartnerNilMade(true) }, label = { Text("Made") })
                    FilterChip(selected = !partnerNilMade, onClick = { onPartnerNilMade(false) }, label = { Text("Set") })
                }
            }
        }
    }
}
