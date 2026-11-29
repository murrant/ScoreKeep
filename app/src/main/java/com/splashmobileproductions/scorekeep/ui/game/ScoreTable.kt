package com.splashmobileproductions.scorekeep.ui.game

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.splashmobileproductions.scorekeep.data.GameDetail
import com.splashmobileproductions.scorekeep.model.RoundRow
import com.splashmobileproductions.scorekeep.model.Scoring
import com.splashmobileproductions.scorekeep.model.ScoringMode
import com.splashmobileproductions.scorekeep.ui.theme.ScoreTextStyle
import com.splashmobileproductions.scorekeep.ui.theme.playerColor

private val LabelWidth = 52.dp
private val ScrollColumnWidth = 92.dp

/**
 * The score sheet: a sticky header with names and running totals, then one row per round.
 * Columns share the width for up to five players and scroll sideways beyond that.
 */
@Composable
fun ScoreTable(
    detail: GameDetail,
    onRowClick: ((RoundRow) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val rows = Scoring.roundRows(detail.profile, detail.participants.map { it.seat }, detail.entries)
    val listState = rememberLazyListState()
    LaunchedEffect(rows.size) {
        if (rows.isNotEmpty()) listState.animateScrollToItem(rows.lastIndex)
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val n = detail.participants.size
        val scroll = LabelWidth + ScrollColumnWidth * n > maxWidth && n > 5
        val tableModifier = if (scroll) {
            Modifier.horizontalScroll(rememberScrollState()).width(LabelWidth + ScrollColumnWidth * n + 16.dp)
        } else {
            Modifier.fillMaxWidth()
        }
        Column(tableModifier.padding(horizontal = 8.dp)) {
            TableHeader(detail, scroll)
            HorizontalDivider()
            if (rows.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No ${detail.profile.roundName.lowercase()}s yet",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            LazyColumn(state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
                items(rows, key = { it.round }) { row ->
                    TableRow(detail, row, scroll, onRowClick)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun RowScope.Cell(scroll: Boolean, content: @Composable () -> Unit) {
    Box(
        if (scroll) Modifier.width(ScrollColumnWidth) else Modifier.weight(1f),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun TableHeader(detail: GameDetail, scroll: Boolean) {
    val status = detail.status
    val dealer = if (!status.isOver) detail.dealerFor(status.currentRound) ?: -1 else -1
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
        Box(Modifier.width(LabelWidth))
        detail.participants.forEach { p ->
            Cell(scroll) {
                val colors = playerColor(p.colorIndex)
                val highlight = p.seat in (if (status.isOver) status.winners else status.leaders)
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (p.seat == dealer) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("D", fontSize = 10.sp, color = MaterialTheme.colorScheme.onTertiary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            p.name,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (p.members.isNotEmpty()) {
                        Text(
                            p.members.joinToString(" & "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (highlight) colors.accent else colors.container,
                        contentColor = if (highlight) MaterialTheme.colorScheme.surface else colors.onContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (highlight && status.isOver) {
                                Icon(Icons.Outlined.EmojiEvents, contentDescription = "Winner", modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                (status.totals[p.seat] ?: 0).toString(),
                                style = ScoreTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Black),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TableRow(detail: GameDetail, row: RoundRow, scroll: Boolean, onRowClick: ((RoundRow) -> Unit)?) {
    val bidMode = detail.profile.mode == ScoringMode.BID_TRICKS
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (onRowClick != null) Modifier.clickable { onRowClick(row) } else Modifier)
            .then(if (!row.complete) Modifier.background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)) else Modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(LabelWidth), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(row.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            row.detail?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        detail.participants.forEach { p ->
            Cell(scroll) {
                val cell = row.cells[p.seat]
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when {
                        cell == null -> Text("–", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        bidMode && cell.tricks == null -> {
                            val nil = detail.profile.bidRules?.let { Scoring.isNil(it, cell.bid ?: -1) } == true
                            Text(
                                (if (nil) "nil" else "bid ${cell.bid}") + if (cell.nilBid) " + nil" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        else -> {
                            val negative = cell.points < 0
                            Text(
                                cell.points.toString(),
                                style = ScoreTextStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                                color = if (negative) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            )
                            if (bidMode && cell.bid != null) {
                                val rules = detail.profile.bidRules
                                val tricks = cell.tricks ?: 0
                                val bid = cell.bid
                                val nil = rules != null && Scoring.isNil(rules, bid)
                                val made = when {
                                    nil -> tricks == 0
                                    rules?.exactRequired != false -> tricks == bid
                                    else -> tricks >= bid
                                }
                                val summary = buildString {
                                    append(if (nil) "nil" else "$bid bid").append(" · ").append(tricks).append(" won")
                                    if (cell.nilBid) append(" · nil ").append(if (cell.nilMade != false) "✓" else "✗")
                                }
                                Text(
                                    summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (made) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    if (cell != null && cell.note.isNotBlank()) {
                        Text(
                            cell.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
