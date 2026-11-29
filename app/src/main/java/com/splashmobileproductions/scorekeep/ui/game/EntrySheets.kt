package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.model.Expression
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.ui.components.Keypad
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.Stepper
import com.splashmobileproductions.scorekeep.ui.components.applyKey
import com.splashmobileproductions.scorekeep.ui.components.formatPoints
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle

/** Header shared by the entry sheets: title, subtitle and a save button. */
@Composable
private fun SheetHeader(title: String, subtitle: String?, saveEnabled: Boolean, onSave: () -> Unit, saveLabel: String = "Save") {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClick = onSave, enabled = saveEnabled) { Text(saveLabel) }
    }
}

/**
 * Enter one round on a score sheet. A built-in keypad fills the selected row; "Next" moves down
 * the list so a whole round can be entered without touching anything else.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoundEntrySheet(
    profile: GameProfile,
    participants: List<Participant>,
    round: Int,
    dealerSeat: Int?,
    initial: Map<Int, Int>,
    totalsBefore: Map<Int, Int>,
    onSave: (Map<Int, Int>, Map<Int, String>) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val texts = remember { mutableStateMapOf<Int, String>().apply { initial.forEach { (k, v) -> put(k, v.toString()) } } }
    var focusIndex by remember { mutableIntStateOf(0) }
    var moonShooter by remember { mutableStateOf<Int?>(null) }
    val haptic = rememberHaptic()

    val values: Map<Int, Int?> = participants.associate { it.seat to texts[it.seat]?.let(Expression::evaluate) }
    val invalid = participants.filter { p -> !texts[p.seat].isNullOrBlank() && values[p.seat] == null }.map { it.seat }.toSet()

    // Auto-fill: when the round always totals the same, the last empty row gets the remainder.
    val roundTotal = profile.roundTotal
    val empties = participants.filter { texts[it.seat].isNullOrBlank() }
    val assigned = values.values.filterNotNull().sum()
    val autoFillSeat = if (roundTotal != null && empties.size == 1 && participants.size > 1) empties.first().seat else null
    val autoFillValue = autoFillSeat?.let { roundTotal!! - assigned }

    fun finalValues(): Map<Int, Int> = participants.associate { p ->
        p.seat to (values[p.seat] ?: if (p.seat == autoFillSeat) autoFillValue!! else 0)
    }

    val anyEntered = texts.values.any { it.isNotBlank() }
    val canSave = anyEntered && invalid.isEmpty()
    val save = {
        haptic(true)
        val notes = moonShooter?.let { mapOf(it to "Shot the moon 🌙") } ?: emptyMap()
        onSave(finalValues(), notes)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.navigationBarsPadding()) {
            val dealerName = dealerSeat?.let { s -> participants.firstOrNull { it.seat == s }?.name }
            SheetHeader(
                title = "${profile.roundName} $round",
                subtitle = dealerName?.let { "$it deals" },
                saveEnabled = canSave,
                onSave = save,
            )

            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                participants.forEachIndexed { index, p ->
                    val selected = index == focusIndex
                    val text = texts[p.seat].orEmpty()
                    val value = values[p.seat]
                    Surface(
                        onClick = { focusIndex = index },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            PlayerDot(p.colorIndex, size = 14.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val hint = when {
                                    p.seat in invalid -> "Check this number"
                                    profile.countDown -> {
                                        val before = totalsBefore[p.seat] ?: profile.startingScore
                                        val v = value ?: 0
                                        if (profile.bustBelowZero && before - v < 0) "Bust — stays at $before" else "${before - v} left"
                                    }
                                    text.any { it in "+-*" } && text.length > 1 && value != null -> "= $value"
                                    else -> null
                                }
                                if (hint != null) {
                                    Text(
                                        hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (p.seat in invalid || hint.startsWith("Bust")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            val display = when {
                                text.isNotEmpty() -> text
                                p.seat == autoFillSeat -> autoFillValue.toString()
                                else -> "0"
                            }
                            Text(
                                display,
                                style = ScoreTextStyle.copy(fontSize = 26.sp),
                                color = if (text.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }

                if (roundTotal != null && moonShooter == null) {
                    val total = assigned + (autoFillValue ?: 0)
                    Text(
                        "$total of $roundTotal points" + if (total == roundTotal) " ✓" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (total == roundTotal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                    )
                }
                if (profile.shootTheMoon && roundTotal != null) {
                    Text(
                        "Shot the moon",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 24.dp, top = 8.dp),
                    )
                    FlowRow(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        participants.forEach { p ->
                            FilterChip(
                                selected = moonShooter == p.seat,
                                onClick = {
                                    haptic(false)
                                    if (moonShooter == p.seat) {
                                        moonShooter = null
                                        texts.clear()
                                    } else {
                                        moonShooter = p.seat
                                        participants.forEach { o -> texts[o.seat] = if (o.seat == p.seat) "0" else roundTotal.toString() }
                                    }
                                },
                                label = { Text("🌙 ${p.name}") },
                            )
                        }
                    }
                }
                if (onDelete != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.padding(start = 12.dp)) {
                        Text("Delete ${profile.roundName.lowercase()}", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            HorizontalDivider(Modifier.padding(top = 8.dp))
            val lastRow = focusIndex >= participants.lastIndex
            Keypad(
                onKey = { key ->
                    val seat = participants.getOrNull(focusIndex)?.seat ?: return@Keypad
                    texts[seat] = applyKey(texts[seat].orEmpty(), key)
                    moonShooter = null
                },
                modifier = Modifier.padding(16.dp),
                trailing = {
                    Button(
                        onClick = { if (lastRow) { if (canSave) save() } else focusIndex++ },
                        enabled = !lastRow || canSave,
                        modifier = Modifier.fillMaxSize(),
                        shape = MaterialTheme.shapes.medium,
                    ) { Text(if (lastRow) "Save" else "Next", fontSize = 18.sp) }
                },
            )
        }
    }
}

/**
 * Bid & tricks entry. With no bids recorded yet, collects bids in bidding order (left of the
 * dealer first). Once bids exist, collects tricks taken, pre-filled with each bid so usually
 * only the players who missed need touching.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BidTricksSheet(
    profile: GameProfile,
    participants: List<Participant>,
    round: Int,
    existingBids: Map<Int, Int>?,
    existingTricks: Map<Int, Int>?,
    priorBags: Map<Int, Int>,
    onSaveBids: (Map<Int, Int>) -> Unit,
    onSaveTricks: (Map<Int, Int>, Map<Int, Int>) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val rules = profile.bidRules ?: return
    val handSize = Scoring.handSize(rules, round)
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val haptic = rememberHaptic()
    var biddingPhase by remember { mutableStateOf(existingBids == null) }
    val bids = remember { mutableStateMapOf<Int, Int>().apply { participants.forEach { put(it.seat, existingBids?.get(it.seat) ?: 0) } } }
    val tricks = remember {
        mutableStateMapOf<Int, Int>().apply {
            participants.forEach { put(it.seat, existingTricks?.get(it.seat) ?: existingBids?.get(it.seat) ?: 0) }
        }
    }

    val dealer = if (profile.trackDealer) Scoring.dealerFor(round, participants.size) else null
    // Bidding starts to the dealer's left and ends with the dealer.
    val ordered = if (dealer == null) participants else {
        val start = participants.indexOfFirst { it.seat == dealer } + 1
        participants.drop(start) + participants.take(start)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.navigationBarsPadding()) {
            val bidSum = bids.values.sum()
            val trickSum = tricks.values.sum()
            val subtitle = buildString {
                append(if (handSize == 1) "1 card" else "$handSize cards")
                dealer?.let { d -> append(" · ").append(participants.first { it.seat == d }.name).append(" deals") }
            }
            if (biddingPhase) {
                val dealerBlocked = !rules.bidsMayEqualTricks && bidSum == handSize
                SheetHeader(
                    title = "${profile.roundName} $round bids",
                    subtitle = subtitle,
                    saveEnabled = !dealerBlocked,
                    onSave = {
                        haptic(true)
                        if (existingTricks != null) {
                            // Editing a finished hand: keep going to tricks.
                            biddingPhase = false
                        } else {
                            onSaveBids(bids.toMap())
                        }
                    },
                    saveLabel = if (existingTricks != null) "Next" else "Save bids",
                )
                val status = when {
                    bidSum > handSize -> "Overbid by ${bidSum - handSize}"
                    bidSum < handSize -> "Underbid by ${handSize - bidSum}"
                    else -> "Bids equal tricks"
                }
                Text(
                    "Total bids $bidSum of $handSize · $status" + if (dealerBlocked) " — dealer must change" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (dealerBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            } else {
                SheetHeader(
                    title = "${profile.roundName} $round tricks",
                    subtitle = subtitle,
                    saveEnabled = true,
                    onSave = { haptic(true); onSaveTricks(bids.toMap(), tricks.toMap()) },
                )
                Text(
                    "Tricks taken $trickSum of $handSize" + if (trickSum == handSize) " ✓" else " — check counts",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (trickSum == handSize) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }

            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
                ordered.forEach { p ->
                    Row(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerDot(p.colorIndex, size = 14.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = if (biddingPhase) {
                                if (p.seat == dealer) "Dealer" else null
                            } else {
                                val bid = bids[p.seat] ?: 0
                                val result = Scoring.scoreBid(rules, bid, tricks[p.seat] ?: 0, priorBags[p.seat] ?: 0)
                                "Bid $bid → ${formatPoints(result.points, signed = true)}"
                            }
                            if (sub != null) {
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (biddingPhase) {
                            Stepper(bids[p.seat] ?: 0, { bids[p.seat] = it }, 0..handSize)
                        } else {
                            Stepper(tricks[p.seat] ?: 0, { tricks[p.seat] = it }, 0..handSize, label = "won")
                        }
                    }
                }
                Row(Modifier.padding(horizontal = 12.dp)) {
                    if (!biddingPhase) {
                        TextButton(onClick = { biddingPhase = true }) { Text("Change bids") }
                    }
                    if (onDelete != null) {
                        TextButton(onClick = onDelete) { Text("Delete ${profile.roundName.lowercase()}", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Five Hundred: choose the bidder and contract, then how many tricks the bidder took. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FiveHundredSheet(
    profile: GameProfile,
    participants: List<Participant>,
    round: Int,
    onSave: (bidder: Int, contract: Scoring.Contract500, tricks: Map<Int, Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val haptic = rememberHaptic()
    val dealer = if (profile.trackDealer) Scoring.dealerFor(round, participants.size) else null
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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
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

@Composable
private fun SheetLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 24.dp, top = 12.dp, bottom = 4.dp))
}

/** Keypad dialog for adding an arbitrary amount on a counter tile. */
@Composable
fun AmountDialog(participant: Participant, onAdd: (Int) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val value = Expression.evaluate(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(participant.name) },
        text = {
            Column {
                Text(
                    text.ifEmpty { "0" } + if (value != null && text.any { it in "+-*" } && text.length > 1) "  = $value" else "",
                    style = ScoreTextStyle.copy(fontSize = 32.sp),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
                Keypad(
                    onKey = { text = applyKey(text, it) },
                    trailing = {
                        Button(
                            onClick = { value?.let(onAdd); onDismiss() },
                            enabled = value != null && value != 0,
                            modifier = Modifier.fillMaxSize(),
                            shape = MaterialTheme.shapes.medium,
                        ) { Text(if ((value ?: 0) < 0) "Subtract" else "Add", fontSize = 18.sp) }
                    },
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun TextInputDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit, label: String = "Name") {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text); onDismiss() }, enabled = text.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
