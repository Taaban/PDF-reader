package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.AppThemeMode
import com.example.data.local.BreakTriggerType
import com.example.ui.components.FolioCard
import com.example.ui.components.FolioEmptyState
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.FolioPill
import com.example.ui.components.FolioProgressBar
import com.example.ui.theme.FolioTheme
import com.example.ui.viewmodel.FolioMainUiState
import com.example.ui.viewmodel.TodaySessionItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TodayScreen(
    state: FolioMainUiState,
    onImportPdf: () -> Unit,
    onLoadSample: () -> Unit,
    onOpenReader: (bookId: Long, startPage: Int, sessionId: Long) -> Unit,
    onOpenBookDetail: (bookId: Long) -> Unit,
    onToggleSessionDone: (TodaySessionItem) -> Unit,
    onQuickToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateLabel = remember {
        SimpleDateFormat("EEEE · MMM d", Locale.getDefault()).format(Date())
    }
    val goalProgress = (state.stats.todayPagesRead.toFloat() / state.preferences.dailyPageGoal.coerceAtLeast(1))
        .coerceIn(0f, 1f)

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        FolioEyebrow(text = dateLabel)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Today",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isDark = FolioTheme.extendedColors.isDark
                        OutlinedButton(
                            onClick = onQuickToggleTheme,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("today_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (isDark) "Switch to light theme" else "Switch to dark theme",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isDark) "Light" else "Dark",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = onImportPdf,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .testTag("today_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Import PDF",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Add PDF",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            if (state.isImporting) {
                item {
                    FolioCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Preparing your PDF…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (state.books.isEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    FolioEmptyState(
                        title = "A quiet place to study",
                        subtitle = "Import a PDF to divide it into calm daily sessions with optional breaks and smooth reflow reading.",
                        primaryLabel = "Import PDF",
                        onPrimaryClick = onImportPdf,
                        secondaryLabel = "Try with a sample study guide",
                        onSecondaryClick = onLoadSample,
                        primaryTestTag = "empty_import_pdf_button",
                        secondaryTestTag = "empty_sample_pdf_button"
                    )
                }
            } else {
                // Daily Goal & Streak Summary Strip
                item {
                    DailySummaryStrip(
                        pagesReadToday = state.stats.todayPagesRead,
                        dailyGoal = state.preferences.dailyPageGoal,
                        goalProgress = goalProgress,
                        streakDays = state.stats.currentStreakDays,
                        minutesToday = state.stats.todayMinutesRead
                    )
                }

                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FolioEyebrow(text = "Scheduled sessions")
                        Text(
                            text = "${state.todaySessions.count { !it.session.isRestDay && it.session.isCompleted }} / ${state.todaySessions.count { !it.session.isRestDay }} done",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(state.todaySessions, key = { "${it.book.id}_${it.session.id}" }) { item ->
                    TodaySessionCard(
                        item = item,
                        onOpenReader = {
                            val targetPage = if (item.book.currentPage in item.session.startPage..item.session.endPage) {
                                item.book.currentPage
                            } else {
                                item.session.startPage
                            }
                            onOpenReader(item.book.id, targetPage, item.session.id)
                        },
                        onOpenDetail = { onOpenBookDetail(item.book.id) },
                        onToggleDone = { onToggleSessionDone(item) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(72.dp))
                }
            }
        }
    }
}

@Composable
private fun DailySummaryStrip(
    pagesReadToday: Int,
    dailyGoal: Int,
    goalProgress: Float,
    streakDays: Int,
    minutesToday: Int
) {
    val isDark = FolioTheme.extendedColors.isDark
    val heroBg = if (isDark) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary
    val heroInk = if (isDark) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onPrimary
    val heroSubInk = heroInk.copy(alpha = 0.72f)
    val trackColor = heroInk.copy(alpha = 0.16f)
    val fillColor = if (goalProgress >= 1f) FolioTheme.extendedColors.sage else heroInk

    FolioCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = heroBg,
        contentPadding = 20.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 6.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = fillColor,
                        startAngle = -90f,
                        sweepAngle = 360f * goalProgress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = "${(goalProgress * 100).toInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold
                    ),
                    color = heroInk
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DAILY FOCUS GOAL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = heroSubInk
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$pagesReadToday / $dailyGoal pages",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = heroInk
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(heroInk.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = heroInk
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (streakDays == 1) "1d streak" else "${streakDays}d streak",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = heroInk
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(heroInk.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = heroInk
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${minutesToday}m today",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Medium
                            ),
                            color = heroInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaySessionCard(
    item: TodaySessionItem,
    onOpenReader: () -> Unit,
    onOpenDetail: () -> Unit,
    onToggleDone: () -> Unit
) {
    val book = item.book
    val session = item.session
    val sliceProgress = if (session.isRestDay) 0f else {
        (session.completedPages.toFloat() / session.totalPagesInSession.coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    FolioCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("today_session_card_${book.id}"),
        onClick = onOpenDetail
    ) {
        if (session.isRestDay) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(FolioTheme.extendedColors.sageSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Coffee,
                        contentDescription = null,
                        tint = FolioTheme.extendedColors.sage,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FolioEyebrow(text = "Rest day")
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Scheduled pause — tap to read ahead if you wish.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FolioEyebrow(
                        text = "Session ${session.sessionNumber} · Pages ${session.startPage}–${session.endPage}",
                        color = if (session.isCompleted) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.testTag("toggle_session_done_${session.id}")
                ) {
                    Icon(
                        imageVector = if (session.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.Circle,
                        contentDescription = if (session.isCompleted) "Mark session incomplete" else "Mark session complete",
                        tint = if (session.isCompleted) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FolioPill(text = "${session.totalPagesInSession} pages")
                if (book.breakEnabled) {
                    val trigger = if (book.breakTriggerType == BreakTriggerType.PAGES.name) {
                        "every ${book.breakEveryPages}p"
                    } else {
                        "every ${book.breakEveryMinutes}m"
                    }
                    FolioPill(text = "${book.breakDurationMinutes}m break $trigger")
                }
                FolioPill(text = "p. ${book.currentPage}/${book.totalPages}")
            }

            Spacer(modifier = Modifier.height(14.dp))
            FolioProgressBar(
                progress = if (session.isCompleted) 1f else sliceProgress,
                fillColor = if (session.isCompleted) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (session.isCompleted) {
                        "Session complete"
                    } else {
                        val remaining = (session.totalPagesInSession - session.completedPages).coerceAtLeast(0)
                        "$remaining pages left in slice"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onOpenReader,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (session.isCompleted) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                        contentColor = if (session.isCompleted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("continue_session_button_${book.id}")
                ) {
                    Text(
                        text = if (session.isCompleted) "Review" else "Read now",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
