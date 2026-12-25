package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.DailyReadingLogEntity
import com.example.ui.components.FolioCard
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.FolioProgressBar
import com.example.ui.theme.FolioTheme
import com.example.ui.viewmodel.FolioMainUiState
import java.util.Calendar

@Composable
fun ProgressScreen(
    state: FolioMainUiState,
    onOpenBookDetail: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val todayEpoch = remember { DateUtils.todayEpochDay() }
    val todayCal = remember(todayEpoch) { DateUtils.epochDayToCalendar(todayEpoch) }
    var displayedYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayedMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDayEpoch by remember { mutableLongStateOf(todayEpoch) }

    val stats = state.stats
    val goal = state.preferences.dailyPageGoal.coerceAtLeast(1)
    val goalProgress = (stats.todayPagesRead.toFloat() / goal).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    FolioEyebrow(text = "Study rhythm")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Progress",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            // Key Stat Tiles
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        label = "Current streak",
                        value = "${stats.currentStreakDays}d",
                        subtitle = "Best ${stats.longestStreakDays}d",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Pages read",
                        value = "${stats.totalPagesReadAllTime}",
                        subtitle = "${stats.totalSessionsCompleted} sessions",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Today's Daily Goal Card
            item {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                val ringColor = FolioTheme.extendedColors.sage
                FolioCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(68.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val stroke = 5.5.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(stroke, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = ringColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f * goalProgress,
                                    useCenter = false,
                                    style = Stroke(stroke, cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "${(goalProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            FolioEyebrow(text = "Daily goal")
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${stats.todayPagesRead} of $goal pages",
                                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (stats.todayPagesRead >= goal) {
                                    "Goal reached — well done."
                                } else {
                                    "${goal - stats.todayPagesRead} pages left today · ${stats.todayMinutesRead}m read"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Monthly Streak Calendar Heatmap
            item {
                StreakCalendarCard(
                    year = displayedYear,
                    monthZeroIndexed = displayedMonth,
                    todayEpoch = todayEpoch,
                    selectedDayEpoch = selectedDayEpoch,
                    dailyGoal = goal,
                    logsByDay = stats.logsByDay,
                    onPreviousMonth = {
                        if (displayedMonth == 0) {
                            displayedMonth = 11
                            displayedYear--
                        } else {
                            displayedMonth--
                        }
                    },
                    onNextMonth = {
                        if (displayedMonth == 11) {
                            displayedMonth = 0
                            displayedYear++
                        } else {
                            displayedMonth++
                        }
                    },
                    onSelectDay = { selectedDayEpoch = it }
                )
            }

            // Last 7 Days Bar Chart
            item {
                WeeklyPagesChartCard(
                    todayEpoch = todayEpoch,
                    dailyGoal = goal,
                    logsByDay = stats.logsByDay
                )
            }

            // Per-Book Progress Breakdown
            if (state.books.isNotEmpty()) {
                item {
                    FolioEyebrow(
                        text = "Active books",
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(state.books, key = { it.id }, contentType = { "book_progress" }) { book ->
                    val bookSessions = remember(state.sessionsByBookId, book.id) {
                        state.sessionsByBookId[book.id].orEmpty().filter { !it.isRestDay }
                    }
                    val finishDay = bookSessions.lastOrNull()?.scheduledEpochDay
                    val progress = (book.currentPage.toFloat() / book.totalPages.coerceAtLeast(1)).coerceIn(0f, 1f)
                    FolioCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 14.dp,
                        onClick = { onOpenBookDetail(book.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = book.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FolioProgressBar(
                            progress = progress,
                            fillColor = if (progress >= 0.99f) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = buildString {
                                append("Page ${book.currentPage}/${book.totalPages}")
                                if (finishDay != null) append(" · Est. finish ${DateUtils.formatShortDate(finishDay)}")
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    FolioCard(modifier = modifier, contentPadding = 16.dp) {
        FolioEyebrow(text = label)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StreakCalendarCard(
    year: Int,
    monthZeroIndexed: Int,
    todayEpoch: Long,
    selectedDayEpoch: Long,
    dailyGoal: Int,
    logsByDay: Map<Long, DailyReadingLogEntity>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Long) -> Unit
) {
    val (firstDayEpoch, daysCount) = remember(year, monthZeroIndexed) {
        DateUtils.daysInMonthAndOffset(year, monthZeroIndexed)
    }
    val startWeekdayIndex = remember(firstDayEpoch) {
        // Sunday = 0 .. Saturday = 6
        DateUtils.epochDayToCalendar(firstDayEpoch).get(Calendar.DAY_OF_WEEK) - 1
    }
    val monthTitle = remember(firstDayEpoch) { DateUtils.monthYearLabel(firstDayEpoch) }
    val selectedLog = logsByDay[selectedDayEpoch]

    FolioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                FolioEyebrow(text = "Streak calendar")
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Row {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Previous month"
                    )
                }
                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier.testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Next month"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach { day ->
                Text(
                    text = day,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val totalCells = startWeekdayIndex + daysCount
        val rows = (totalCells + 6) / 7
        val sage = FolioTheme.extendedColors.sage
        val emptyCellColor = MaterialTheme.colorScheme.surface

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            for (row in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (col in 0 until 7) {
                        val cellIndex = row * 7 + col
                        val dayOfMonth = cellIndex - startWeekdayIndex + 1
                        if (dayOfMonth !in 1..daysCount) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            val epochDay = firstDayEpoch + (dayOfMonth - 1)
                            val log = logsByDay[epochDay]
                            val pages = log?.pagesRead ?: 0
                            val intensity = when {
                                pages <= 0 -> 0f
                                pages >= dailyGoal -> 0.85f
                                pages >= dailyGoal * 0.5f -> 0.55f
                                else -> 0.30f
                            }
                            val bg = if (intensity > 0f) sage.copy(alpha = intensity) else emptyCellColor
                            val isSelected = epochDay == selectedDayEpoch
                            val isToday = epochDay == todayEpoch

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(bg)
                                    .border(
                                        width = if (isSelected) 1.5.dp else if (isToday) 1.dp else 0.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else if (isToday) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            bg
                                        },
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onSelectDay(epochDay) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (intensity >= 0.55f) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onBackground
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (selectedLog != null && (selectedLog.pagesRead > 0 || selectedLog.minutesRead > 0)) {
                "${DateUtils.formatDayLabel(selectedDayEpoch)} · ${selectedLog.pagesRead} pages · ${selectedLog.minutesRead}m · ${selectedLog.sessionsCompleted} sessions"
            } else {
                "${DateUtils.formatDayLabel(selectedDayEpoch)} · No reading logged yet"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WeeklyPagesChartCard(
    todayEpoch: Long,
    dailyGoal: Int,
    logsByDay: Map<Long, DailyReadingLogEntity>
) {
    val last7 = remember(todayEpoch, logsByDay) {
        (6 downTo 0).map { offset ->
            val day = todayEpoch - offset
            val pages = logsByDay[day]?.pagesRead ?: 0
            day to pages
        }
    }
    val maxVal = remember(last7, dailyGoal) {
        maxOf(dailyGoal, last7.maxOfOrNull { it.second } ?: 0, 5)
    }
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    val goalReachedColor = FolioTheme.extendedColors.sage
    val ruleColor = FolioTheme.extendedColors.hairline
    val goalLineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    FolioCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FolioEyebrow(text = "Last 7 days")
            Text(
                text = "${last7.sumOf { it.second }} pages",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        val barReveal by androidx.compose.animation.core.animateFloatAsState(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 650, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "weekly_bar_reveal"
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
        ) {
            val slotW = size.width / last7.size
            val barW = (slotW * 0.50f).coerceAtMost(34.dp.toPx())
            val baselineY = size.height

            // Dashed daily goal line
            val goalRatio = (dailyGoal.toFloat() / maxVal).coerceIn(0f, 1f)
            val goalY = baselineY * (1f - goalRatio)
            drawLine(
                color = goalLineColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            )

            // Baseline rule
            drawLine(
                color = ruleColor,
                start = Offset(0f, baselineY),
                end = Offset(size.width, baselineY),
                strokeWidth = 1.dp.toPx()
            )

            last7.forEachIndexed { idx, (_, pages) ->
                val ratio = (pages.toFloat() / maxVal).coerceIn(0f, 1f)
                val targetH = if (pages > 0) (baselineY * ratio).coerceAtLeast(8.dp.toPx()) else 3.dp.toPx()
                val barH = targetH * barReveal
                val left = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = when {
                        pages <= 0 -> ruleColor
                        pages >= dailyGoal -> goalReachedColor
                        else -> barColor
                    },
                    topLeft = Offset(left, baselineY - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(99.dp.toPx(), 99.dp.toPx())
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            last7.forEach { (day, pages) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = DateUtils.formatWeekdayShort(day),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day == todayEpoch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = pages.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
