package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.model.Expression
import com.splashmobileproductions.scorekeep.model.GameProfile
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.ui.components.Keypad
import com.splashmobileproductions.scorekeep.ui.components.PlayerDot
import com.splashmobileproductions.scorekeep.ui.components.applyKey
import com.splashmobileproductions.scorekeep.ui.components.rememberHaptic
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle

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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberFullSheetState()) {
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
                    StatusLine("$total of $roundTotal points" + if (total == roundTotal) " ✓" else "", isGood = total == roundTotal)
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
            if (profile.quickValues.isNotEmpty()) {
                // One tap fills the selected row and moves on, e.g. darts 60/100/180.
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    items(profile.quickValues) { value ->
                        SuggestionChip(
                            onClick = {
                                haptic(false)
                                val seat = participants.getOrNull(focusIndex)?.seat ?: return@SuggestionChip
                                texts[seat] = value.toString()
                                moonShooter = null
                                if (!lastRow) focusIndex++
                            },
                            label = { Text(value.toString(), style = ScoreTextStyle.copy(fontSize = 16.sp)) },
                        )
                    }
                }
            }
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

