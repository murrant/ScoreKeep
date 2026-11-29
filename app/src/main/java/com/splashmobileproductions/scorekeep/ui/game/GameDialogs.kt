package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.model.Expression
import com.splashmobileproductions.scorekeep.model.Participant
import com.splashmobileproductions.scorekeep.ui.components.Keypad
import com.splashmobileproductions.scorekeep.ui.components.applyKey
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle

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

/** Edit a player's name, or a team's name and members. */
@Composable
fun ParticipantDialog(participant: Participant, isTeam: Boolean, onConfirm: (Participant) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(participant.name) }
    var members by remember { mutableStateOf(participant.members.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isTeam) "Edit team" else "Rename player") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isTeam) "Team name" else "Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                if (isTeam) {
                    OutlinedTextField(
                        value = members,
                        onValueChange = { members = it },
                        label = { Text("Players") },
                        placeholder = { Text("e.g. Alice, Bob") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val list = members.split(',', '&').map(String::trim).filter(String::isNotEmpty)
                    onConfirm(participant.copy(name = name.trim(), members = list))
                    onDismiss()
                },
                enabled = name.isNotBlank(),
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
