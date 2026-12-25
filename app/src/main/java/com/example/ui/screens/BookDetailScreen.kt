package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DateUtils
import com.example.data.local.BreakTriggerType
import com.example.data.local.HighlightTone
import com.example.data.local.PaceMode
import com.example.ui.components.FolioCard
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.FolioPill
import com.example.ui.components.FolioProgressBar
import com.example.ui.components.StudyPlanConfig
import com.example.ui.components.StudyPlanSheet
import com.example.ui.theme.FolioTheme
import com.example.ui.viewmodel.FolioMainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookDetailScreen(
    bookId: Long,
    viewModel: FolioMainViewModel,
    onBack: () -> Unit,
    onOpenReader: (bookId: Long, startPage: Int, sessionId: Long) -> Unit
) {
    BackHandler { onBack() }

    val book by viewModel.observeBook(bookId).collectAsStateWithLifecycle(initialValue = null)
    val sessions by viewModel.observeSessionsForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val bookmarks by viewModel.observeBookmarksForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())
    val highlights by viewModel.observeHighlightsForBook(bookId).collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Sessions, 1 = Saved
    var showEditPlanSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val currentBook = book
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("book_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (currentBook != null) {
                        TextButton(
                            onClick = { showEditPlanSheet = true },
                            modifier = Modifier.testTag("edit_plan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditCalendar,
                                contentDescription = "Edit study plan",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Edit plan", style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_book_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove PDF",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        if (currentBook == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Book not found",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        val progress = (currentBook.currentPage.toFloat() / currentBook.totalPages.coerceAtLeast(1))
            .coerceIn(0f, 1f)
        val studySessions = sessions.filter { !it.isRestDay }
        val completedCount = studySessions.count { it.isCompleted }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val savedModeBadge = when (currentBook.lastReaderMode) {
                        "REFLOW" -> "Reflow Mode"
                        "SCAN_ZOOM" -> "Focus Zoom"
                        "PAGE" -> "Page View"
                        else -> null
                    }
                    FolioCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 20.dp
                    ) {
                        FolioEyebrow(text = "${currentBook.totalPages} pages · $completedCount/${studySessions.size} sessions done")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = currentBook.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FolioPill(text = "${currentBook.pagesPerDay} p/day")
                            if (savedModeBadge != null) {
                                FolioPill(
                                    text = savedModeBadge,
                                    backgroundColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            if (currentBook.breakEnabled) {
                                val trig = if (currentBook.breakTriggerType == BreakTriggerType.PAGES.name) {
                                    "q${currentBook.breakEveryPages}p"
                                } else {
                                    "q${currentBook.breakEveryMinutes}m"
                                }
                                FolioPill(text = "${currentBook.breakDurationMinutes}m break $trig")
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        FolioProgressBar(
                            progress = progress,
                            height = 4.dp,
                            fillColor = if (progress >= 0.99f) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "On page ${currentBook.currentPage}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(progress * 100).toInt()}% complete",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { onOpenReader(currentBook.id, currentBook.currentPage, -1L) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("book_detail_continue_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Continue at page ${currentBook.currentPage}",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Sleek rounded pill tab switcher
                    androidx.compose.material3.Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                0 to "Sessions (${sessions.size})",
                                1 to "Saved (${bookmarks.size + highlights.size})"
                            ).forEach { (idx, label) ->
                                val selected = selectedTab == idx
                                androidx.compose.material3.Surface(
                                    onClick = { selectedTab = idx },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag(if (idx == 0) "detail_tab_sessions" else "detail_tab_saved")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium
                                            ),
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selectedTab == 0) {
                    items(sessions, key = { it.id }) { session ->
                        FolioCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = if (session.isRestDay) MaterialTheme.colorScheme.surface else FolioTheme.extendedColors.cardBackground,
                            contentPadding = 14.dp,
                            onClick = if (!session.isRestDay) {
                                { onOpenReader(currentBook.id, session.startPage, session.id) }
                            } else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (session.isRestDay) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(FolioTheme.extendedColors.sageSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Coffee,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = FolioTheme.extendedColors.sage
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Rest day",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = DateUtils.formatDayLabel(session.scheduledEpochDay),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Column(modifier = Modifier.weight(1f)) {
                                        FolioEyebrow(
                                            text = "${DateUtils.formatDayLabel(session.scheduledEpochDay)} · Session ${session.sessionNumber}",
                                            color = if (session.isCompleted) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = "Pages ${session.startPage}–${session.endPage}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleSessionDone(session) }) {
                                        Icon(
                                            imageVector = if (session.isCompleted) Icons.Outlined.CheckCircle else Icons.Outlined.Circle,
                                            contentDescription = if (session.isCompleted) "Completed" else "Mark done",
                                            tint = if (session.isCompleted) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (bookmarks.isEmpty() && highlights.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Bookmarks and highlights from the reader appear here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (bookmarks.isNotEmpty()) {
                        item { FolioEyebrow(text = "Bookmarks", modifier = Modifier.padding(top = 6.dp)) }
                        items(bookmarks, key = { "bm_${it.id}" }) { bm ->
                            FolioCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = 14.dp,
                                onClick = { onOpenReader(currentBook.id, bm.pageNumber, -1L) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkBorder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Page ${bm.pageNumber}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
                                        )
                                        if (bm.note.isNotBlank()) {
                                            Text(
                                                text = bm.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteBookmark(bm) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete bookmark",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (highlights.isNotEmpty()) {
                        item { FolioEyebrow(text = "Highlights", modifier = Modifier.padding(top = 6.dp)) }
                        items(highlights, key = { "hl_${it.id}" }) { hl ->
                            val tone = runCatching { HighlightTone.valueOf(hl.tone) }.getOrDefault(HighlightTone.HONEY)
                            FolioCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = FolioTheme.extendedColors.highlightColor(tone),
                                contentPadding = 14.dp,
                                onClick = { onOpenReader(currentBook.id, hl.pageNumber, -1L) }
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        FolioEyebrow(text = "Page ${hl.pageNumber} · ${tone.label}")
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "\"${hl.textSnippet}\"",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hl.note.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = hl.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteHighlight(hl) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete highlight",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(32.dp)) }
            }
        }
    }

    if (showEditPlanSheet && currentBook != null) {
        StudyPlanSheet(
            initialTitle = currentBook.title,
            totalPages = currentBook.totalPages,
            startPage = currentBook.currentPage,
            heading = "Edit study plan",
            confirmLabel = "Update schedule",
            initialConfig = StudyPlanConfig(
                title = currentBook.title,
                paceMode = runCatching { PaceMode.valueOf(currentBook.paceMode) }.getOrDefault(PaceMode.PAGES_PER_DAY),
                pagesPerDay = currentBook.pagesPerDay,
                targetFinishEpochDay = currentBook.targetFinishEpochDay ?: (DateUtils.todayEpochDay() + 7),
                breakEnabled = currentBook.breakEnabled,
                breakTriggerType = runCatching { BreakTriggerType.valueOf(currentBook.breakTriggerType) }.getOrDefault(BreakTriggerType.PAGES),
                breakEveryPages = currentBook.breakEveryPages,
                breakEveryMinutes = currentBook.breakEveryMinutes,
                breakDurationMinutes = currentBook.breakDurationMinutes,
                skipWeekends = currentBook.skipWeekends,
                customRestDays = com.example.data.SessionScheduler.parseRestDaysCsv(
                    currentBook.restDaysCsv,
                    currentBook.skipWeekends
                )
            ),
            onDismiss = { showEditPlanSheet = false },
            onConfirm = { config ->
                viewModel.updateStudyPlan(currentBook, config)
                showEditPlanSheet = false
            }
        )
    }

    if (showDeleteConfirm && currentBook != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove PDF?") },
            text = { Text("This deletes \"${currentBook.title}\", its study schedule, bookmarks, and highlights from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBook(currentBook)
                        showDeleteConfirm = false
                        onBack()
                    }
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
