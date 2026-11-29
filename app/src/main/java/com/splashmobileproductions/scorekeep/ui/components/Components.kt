package com.splashmobileproductions.scorekeep.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.data.Settings
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle
import com.splashmobileproductions.scorekeep.ui.theme.playerColor

val LocalSettings = staticCompositionLocalOf { Settings() }

/** Returns a function that gives a light haptic tick, honoring the user's setting. */
@Composable
fun rememberHaptic(): (confirm: Boolean) -> Unit {
    val haptics = LocalHapticFeedback.current
    val enabled = LocalSettings.current.haptics
    return remember(haptics, enabled) {
        { confirm ->
            if (enabled) {
                haptics.performHapticFeedback(if (confirm) HapticFeedbackType.Confirm else HapticFeedbackType.ContextClick)
            }
        }
    }
}

/** Keeps the screen awake while this is in composition, if the user has that enabled. */
@Composable
fun KeepScreenOn() {
    val enabled = LocalSettings.current.keepScreenOn
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
fun PlayerDot(colorIndex: Int, modifier: Modifier = Modifier, size: Dp = 12.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(playerColor(colorIndex).accent)
    )
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
    )
}

fun formatPoints(points: Int, signed: Boolean = false): String =
    if (signed && points > 0) "+$points" else points.toString()

/** A large − value + control for picking small numbers like bids and tricks. */
@Composable
fun Stepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val haptic = rememberHaptic()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
            onClick = { haptic(false); onValueChange((value - 1).coerceIn(range)) },
            enabled = value > range.first,
        ) { Icon(Icons.Filled.Remove, contentDescription = "Decrease") }
        Column(Modifier.widthIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = ScoreTextStyle.copy(fontSize = 24.sp), textAlign = TextAlign.Center)
            if (label != null) Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalIconButton(
            onClick = { haptic(false); onValueChange((value + 1).coerceIn(range)) },
            enabled = value < range.last,
        ) { Icon(Icons.Filled.Add, contentDescription = "Increase") }
    }
}

enum class KeypadKey(val label: String) {
    D1("1"), D2("2"), D3("3"), D4("4"), D5("5"), D6("6"), D7("7"), D8("8"), D9("9"), D0("0"),
    PLUS("+"), MINUS("−"), BACKSPACE("⌫"), SIGN("±"),
}

/** Applies a keypad press to the text of a score field. */
fun applyKey(text: String, key: KeypadKey): String = when (key) {
    KeypadKey.BACKSPACE -> text.dropLast(1)
    KeypadKey.SIGN -> if (text.startsWith("-")) text.drop(1) else "-$text"
    KeypadKey.PLUS -> if (text.isEmpty() || text.last() in "+-") text else "$text+"
    KeypadKey.MINUS -> if (text.isNotEmpty() && text.last() in "+-") text.dropLast(1) + "-" else "$text-"
    else -> if (text.length >= 12) text else text + key.label
}

/**
 * A calculator-style number pad. Lets people type negative numbers and sums like "15+10"
 * without fighting the system keyboard.
 */
@Composable
fun Keypad(
    onKey: (KeypadKey) -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val haptic = rememberHaptic()
    val rows = listOf(
        listOf(KeypadKey.D1, KeypadKey.D2, KeypadKey.D3, KeypadKey.PLUS),
        listOf(KeypadKey.D4, KeypadKey.D5, KeypadKey.D6, KeypadKey.MINUS),
        listOf(KeypadKey.D7, KeypadKey.D8, KeypadKey.D9, KeypadKey.BACKSPACE),
        listOf(KeypadKey.SIGN, KeypadKey.D0, null, null),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { colIndex, key ->
                    when {
                        key != null -> KeypadButton(key, Modifier.weight(1f)) { haptic(false); onKey(key) }
                        rowIndex == 3 && colIndex == 2 -> Box(Modifier.weight(2f).height(52.dp)) { trailing?.invoke() }
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun KeypadButton(key: KeypadKey, modifier: Modifier, onClick: () -> Unit) {
    val isOperator = key == KeypadKey.PLUS || key == KeypadKey.MINUS || key == KeypadKey.BACKSPACE || key == KeypadKey.SIGN
    Surface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = MaterialTheme.shapes.medium,
        color = if (isOperator) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = if (isOperator) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (key == KeypadKey.BACKSPACE) {
                Icon(Icons.AutoMirrored.Outlined.Backspace, contentDescription = "Backspace")
            } else {
                Text(key.label, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** Outlined text field for an optional whole number (blank means "none"). */
@Composable
fun OptionalNumberField(
    value: Int?,
    onValueChange: (Int?) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "None",
    allowNegative: Boolean = false,
    supportingText: String? = null,
) {
    var text by remember(value) { mutableStateOf(value?.toString() ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { new ->
            val filtered = new.filterIndexed { i, c -> c.isDigit() || (allowNegative && c == '-' && i == 0) }.take(7)
            text = filtered
            onValueChange(filtered.toIntOrNull())
        },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
fun EmptyState(emoji: String, title: String, body: String, modifier: Modifier = Modifier, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(96.dp).aspectRatio(1f)) {
            Box(contentAlignment = Alignment.Center) { Text(emoji, fontSize = 44.sp) }
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/** A yes/no dialog for destructive actions. */
@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
