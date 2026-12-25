package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateUtils
import com.example.data.local.BookEntity
import com.example.data.local.StudySessionEntity
import com.example.ui.components.FolioCard
import com.example.ui.components.FolioEmptyState
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.FolioPill
import com.example.ui.components.FolioProgressBar
import com.example.ui.theme.FolioTheme
import com.example.ui.viewmodel.FolioMainUiState

@Composable
fun LibraryScreen(
    state: FolioMainUiState,
    onImportPdf: () -> Unit,
    onLoadSample: () -> Unit,
    onOpenBookDetail: (bookId: Long) -> Unit,
    onOpenReader: (bookId: Long, page: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    val filteredBooks = remember(state.books, query) {
        if (query.isBlank()) state.books
        else state.books.filter { it.title.contains(query.trim(), ignoreCase = true) }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    FolioEyebrow(text = "${state.books.size} on device")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            if (state.books.isNotEmpty()) {
                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search your PDFs…") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = FolioTheme.extendedColors.cardBackground,
                            unfocusedContainerColor = FolioTheme.extendedColors.cardBackground,
                            unfocusedBorderColor = FolioTheme.extendedColors.hairline,
                            focusedBorderColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input")
                    )
                }
            }

            if (state.books.isEmpty()) {
                item {
                    FolioEmptyState(
                        title = "Your shelf is empty",
                        subtitle = "Add any PDF document from your device. Every file stays privately stored on this phone.",
                        primaryLabel = "Import PDF",
                        onPrimaryClick = onImportPdf,
                        secondaryLabel = "Try with a sample study guide",
                        onSecondaryClick = onLoadSample,
                        primaryTestTag = "library_empty_import_btn",
                        secondaryTestTag = "library_empty_sample_btn"
                    )
                }
            } else if (filteredBooks.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No PDFs match \"$query\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredBooks, key = { it.id }, contentType = { "book_card" }) { book ->
                    val bookSessions = remember(state.sessionsByBookId, book.id) {
                        state.sessionsByBookId[book.id].orEmpty().filter { !it.isRestDay }
                    }
                    LibraryBookCard(
                        book = book,
                        sessions = bookSessions,
                        onClick = { onOpenBookDetail(book.id) },
                        onQuickRead = { onOpenReader(book.id, book.currentPage) }
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }

        if (state.books.isNotEmpty()) {
            androidx.compose.material3.ExtendedFloatingActionButton(
                onClick = onImportPdf,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(16.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = "Import PDF",
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("library_import_fab")
            )
        }
    }
}

@Composable
private fun LibraryBookCard(
    book: BookEntity,
    sessions: List<StudySessionEntity>,
    onClick: () -> Unit,
    onQuickRead: () -> Unit
) {
    val progress = (book.currentPage.toFloat() / book.totalPages.coerceAtLeast(1)).coerceIn(0f, 1f)
    val doneSessions = sessions.count { it.isCompleted }
    val finishDay = sessions.lastOrNull()?.scheduledEpochDay
    val savedModeLabel = when (book.lastReaderMode) {
        "REFLOW" -> "Reflow"
        "SCAN_ZOOM" -> "Focus Zoom"
        "PAGE" -> "Page"
        else -> null
    }

    FolioCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_book_card_${book.id}"),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Tactile mini book cover tile with spine accent
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (doneSessions == sessions.size && sessions.isNotEmpty())
                            FolioTheme.extendedColors.sage
                        else
                            MaterialTheme.colorScheme.primary
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(4.dp)
                        .height(68.dp)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f))
                )
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FolioPill(text = "${book.pagesPerDay} p/day")
                    if (savedModeLabel != null) {
                        FolioPill(text = savedModeLabel)
                    } else if (finishDay != null) {
                        FolioPill(text = "Ends ${DateUtils.formatShortDate(finishDay)}")
                    }
                    if (book.isSample) {
                        FolioPill(
                            text = "Sample",
                            backgroundColor = FolioTheme.extendedColors.sageSoft,
                            contentColor = FolioTheme.extendedColors.sage
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        FolioProgressBar(
            progress = progress,
            height = 3.5.dp,
            fillColor = if (progress >= 0.99f) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "p.${book.currentPage}/${book.totalPages} · $doneSessions/${sessions.size} sessions · ${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.material3.TextButton(
                onClick = onQuickRead,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.testTag("library_quick_read_${book.id}")
            ) {
                Text(
                    text = "Read",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
