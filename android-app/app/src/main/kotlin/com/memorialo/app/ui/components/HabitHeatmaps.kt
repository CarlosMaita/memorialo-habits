package com.memorialo.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.memorialo.app.domain.DailyLogStatus
import com.memorialo.app.domain.HabitDailyLog
import com.memorialo.app.domain.WeekdayAverage
import com.memorialo.app.domain.WeeklyTrendBar
import com.memorialo.app.ui.theme.MemorialoColors
import java.time.LocalDate

@Composable
fun Consolidation21DaysGrid(
    startedOn: LocalDate,
    logs: List<HabitDailyLog>,
    modifier: Modifier = Modifier,
) {
    val logByDate = logs.associateBy { it.logDate }
    val isDark = isSystemInDarkTheme()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp),
        ) {
            val cols = 7
            val rows = 3
            val gap = 8.dp.toPx()
            val cellW = (size.width - gap * (cols - 1)) / cols
            val cellH = (size.height - gap * (rows - 1)) / rows
            val cellSide = minOf(cellW, cellH)
            val totalW = cellSide * cols + gap * (cols - 1)
            val startX = (size.width - totalW) / 2f

            for (idx in 0 until 21) {
                val r = idx / cols
                val c = idx % cols
                val x = startX + c * (cellSide + gap)
                val y = r * (cellSide + gap)
                val date = startedOn.plusDays(idx.toLong())
                val log = logByDate[date]
                val isFrozen = log?.status == DailyLogStatus.FROZEN
                val fill = MemorialoColors.colorForLevel(log?.intensityLevel ?: 0, isFrozen, isDark)

                drawRoundRect(
                    color = fill,
                    topLeft = Offset(x, y),
                    size = Size(cellSide, cellSide),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                )

                if (isFrozen) {
                    drawRoundRect(
                        color = MemorialoColors.FrozenBorder,
                        topLeft = Offset(x, y),
                        size = Size(cellSide, cellSide),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }
        }
    }
}

@Composable
fun GitHubYearHeatmap(
    startedOn: LocalDate,
    today: LocalDate,
    logs: List<HabitDailyLog>,
    modifier: Modifier = Modifier,
) {
    val logByDate = logs.associateBy { it.logDate }
    val isDark = isSystemInDarkTheme()
    val endDate = today
    val startDate = endDate.minusWeeks(51).with(java.time.DayOfWeek.MONDAY)
    val totalDays = java.time.temporal.ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1
    val weeks = ((totalDays + 6) / 7).coerceAtLeast(52)
    val consolidationEnd = startedOn.plusDays(20)

    val scrollState = rememberScrollState(initial = Int.MAX_VALUE)
    val cellSizeDp = 12.dp
    val gapDp = 3.dp
    val canvasWidth = (cellSizeDp + gapDp) * weeks

    Box(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(vertical = 4.dp),
    ) {
        Canvas(
            modifier = Modifier
                .width(canvasWidth)
                .height((cellSizeDp + gapDp) * 7),
        ) {
            val cellPx = cellSizeDp.toPx()
            val gapPx = gapDp.toPx()
            val radius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())

            for (w in 0 until weeks) {
                for (d in 0 until 7) {
                    val date = startDate.plusDays((w * 7 + d).toLong())
                    if (date.isAfter(endDate)) continue

                    val log = logByDate[date]
                    val isFrozen = log?.status == DailyLogStatus.FROZEN
                    val fill = MemorialoColors.colorForLevel(log?.intensityLevel ?: 0, isFrozen, isDark)
                    val x = w * (cellPx + gapPx)
                    val y = d * (cellPx + gapPx)

                    drawRoundRect(
                        color = fill,
                        topLeft = Offset(x, y),
                        size = Size(cellPx, cellPx),
                        cornerRadius = radius,
                    )

                    if (!date.isBefore(startedOn) && !date.isAfter(consolidationEnd)) {
                        drawRoundRect(
                            color = MemorialoColors.GoldConsolidation,
                            topLeft = Offset(x, y),
                            size = Size(cellPx, cellPx),
                            cornerRadius = radius,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WeekdayBarChart(
    averages: List<WeekdayAverage>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp),
        ) {
            if (averages.isEmpty()) return@Canvas
            val count = averages.size
            val gap = 10.dp.toPx()
            val barWidth = (size.width - gap * (count - 1)) / count
            averages.forEachIndexed { idx, item ->
                val ratio = item.averageRatio.coerceIn(0f, 1.2f) / 1.2f
                val barHeight = (size.height * ratio).coerceAtLeast(4.dp.toPx())
                val x = idx * (barWidth + gap)
                val y = size.height - barHeight
                drawRoundRect(
                    color = if (item.averageRatio >= 0.95f) MemorialoColors.Heat4 else MemorialoColors.Heat3,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            averages.forEach { item ->
                Text(
                    text = item.dayOfWeek.getDisplayName(
                        java.time.format.TextStyle.SHORT,
                        java.util.Locale.getDefault(),
                    ).take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun WeeklyTrendChart(
    bars: List<WeeklyTrendBar>,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
        ) {
            if (bars.isEmpty()) return@Canvas
            val count = bars.size
            val gap = 8.dp.toPx()
            val barWidth = (size.width - gap * (count - 1)) / count
            val targetY = size.height * (1f - (1f / 1.25f))

            drawLine(
                color = Color(0xFF9CA3AF),
                start = Offset(0f, targetY),
                end = Offset(size.width, targetY),
                strokeWidth = 1.dp.toPx(),
            )

            bars.forEachIndexed { idx, bar ->
                val ratio = (bar.completionRatio.coerceIn(0f, 1.25f)) / 1.25f
                val barH = (size.height * ratio).coerceAtLeast(4.dp.toPx())
                val x = idx * (barWidth + gap)
                val y = size.height - barH
                drawRoundRect(
                    color = if (bar.completionRatio >= 1f) MemorialoColors.Heat4 else MemorialoColors.Heat2,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.weekLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
