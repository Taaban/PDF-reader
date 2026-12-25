package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntity
import com.example.data.local.HighlightEntity
import com.example.data.local.HighlightTone
import com.example.data.local.PageColorFilterMode
import com.example.data.local.ReaderMode
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReflowFontChoice
import com.example.data.local.ReflowMarginWidth
import com.example.data.local.ReflowSurfaceTint
import com.example.ui.components.FolioCard
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.StepperRow
import com.example.ui.theme.EspressoBackground
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.MonoDarkBackground
import com.example.ui.theme.MonoLightBackground
import com.example.ui.theme.ParchmentBackground
import com.example.ui.theme.SoftStonePageBg
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderDisplaySheet(
    readerMode: ReaderMode,
    currentPage: Int,
    totalPages: Int,
    preferences: ReaderPreferences,
    onJumpToPage: (Int) -> Unit,
    onStartCustomBreak: (Int) -> Unit,
    onSwitchReaderMode: (ReaderMode) -> Unit,
    onColorFilterSelected: (PageColorFilterMode) -> Unit,
    onVerticalScrollChanged: (Boolean) -> Unit,
    onScanZoomLevelChanged: (Float) -> Unit,
    onFocusZoomBlurChanged: (Boolean) -> Unit,
    onReplayFocusZoomGuide: () -> Unit,
    onReflowFontSelected: (ReflowFontChoice) -> Unit,
    onReflowFontSizeChanged: (Float) -> Unit,
    onReflowLineHeightChanged: (Float) -> Unit,
    onReflowMarginSelected: (ReflowMarginWidth) -> Unit,
    onReflowTintSelected: (ReflowSurfaceTint) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var jumpInput by remember(currentPage) { mutableStateOf(currentPage.toString()) }
    var customBreakMinutes by remember { mutableIntStateOf(5) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            FolioEyebrow(text = "Reader controls")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Reading style & custom tools",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Quick Mode Toggle right inside sheet too
            FolioEyebrow(text = "Reading mode (saved for this PDF)")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReaderMode.entries.forEach { mode ->
                    FilterChip(
                        selected = readerMode == mode,
                        onClick = { onSwitchReaderMode(mode) },
                        label = { Text(mode.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = FolioTheme.extendedColors.hairline)
            Spacer(modifier = Modifier.height(16.dp))

            if (readerMode == ReaderMode.PAGE || readerMode == ReaderMode.SCAN_ZOOM) {
                if (readerMode == ReaderMode.SCAN_ZOOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        FolioEyebrow(text = "Focus Zoom magnification")
                        Text(
                            text = "${(preferences.scanZoomLevel * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                        )
                    }
                    Slider(
                        value = preferences.scanZoomLevel,
                        onValueChange = onScanZoomLevelChanged,
                        valueRange = 1.0f..2.6f,
                        modifier = Modifier.testTag("scan_zoom_slider")
                    )
                    Text(
                        text = "Zooms toward the top of scanned or image-based pages so text matches mobile reading size. You can also pinch directly on the page or tap the % badge while reading.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Blur upcoming section",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = "Softly blurs lines below your active reading frame",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.focusZoomBlurUpcoming,
                            onCheckedChange = onFocusZoomBlurChanged,
                            modifier = Modifier.testTag("focus_zoom_blur_switch")
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onReplayFocusZoomGuide,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("replay_focus_guide_button")
                    ) {
                        Text("Replay Focus Zoom visual guide")
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                FolioEyebrow(text = "PDF page tone & invert")
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PageColorFilterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.pageColorFilter == mode,
                            onClick = { onColorFilterSelected(mode) },
                            label = { Text(mode.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("filter_chip_${mode.name.lowercase()}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Warm Invert tunes PDFs to soft espresso & cream. Dark Invert uses neutral grey & white.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vertical continuous scroll",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "Off uses crisp horizontal page swiping",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.continuousVerticalScroll,
                        onCheckedChange = onVerticalScrollChanged,
                        modifier = Modifier.testTag("vertical_scroll_switch")
                    )
                }
            } else {
                FolioEyebrow(text = "Reflow typeface")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReflowFontChoice.entries.forEach { font ->
                        FilterChip(
                            selected = preferences.reflowFont == font,
                            onClick = { onReflowFontSelected(font) },
                            label = { Text(font.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FolioEyebrow(text = "Font size")
                    Text(
                        text = "${preferences.reflowFontSizeSp.roundToInt()} sp",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                    )
                }
                Slider(
                    value = preferences.reflowFontSizeSp,
                    onValueChange = onReflowFontSizeChanged,
                    valueRange = 14f..26f,
                    modifier = Modifier.testTag("reflow_font_size_slider")
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    FolioEyebrow(text = "Line spacing")
                    Text(
                        text = String.format("%.1f×", preferences.reflowLineHeightMultiplier),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                    )
                }
                Slider(
                    value = preferences.reflowLineHeightMultiplier,
                    onValueChange = onReflowLineHeightChanged,
                    valueRange = 1.3f..2.0f,
                    modifier = Modifier.testTag("reflow_line_spacing_slider")
                )

                Spacer(modifier = Modifier.height(10.dp))
                FolioEyebrow(text = "Page margins")
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReflowMarginWidth.entries.forEach { margin ->
                        FilterChip(
                            selected = preferences.reflowMarginWidth == margin,
                            onClick = { onReflowMarginSelected(margin) },
                            label = { Text(margin.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                FolioEyebrow(text = "Reflow paper surface")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReflowSurfaceTint.entries.forEach { tint ->
                        val swatchColor = when (tint) {
                            ReflowSurfaceTint.AUTO -> MaterialTheme.colorScheme.surface
                            ReflowSurfaceTint.PARCHMENT -> ParchmentBackground
                            ReflowSurfaceTint.PURE_GREY -> MonoLightBackground
                            ReflowSurfaceTint.STONE -> SoftStonePageBg
                            ReflowSurfaceTint.GRAPHITE -> MonoDarkBackground
                            ReflowSurfaceTint.NIGHT -> EspressoBackground
                        }
                        val selected = preferences.reflowSurfaceTint == tint
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onReflowTintSelected(tint) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else FolioTheme.extendedColors.hairline,
                                        shape = CircleShape
                                    )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tint.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = FolioTheme.extendedColors.hairline)
            Spacer(modifier = Modifier.height(16.dp))

            // Custom Jump to Page
            FolioEyebrow(text = "Jump to custom page")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = jumpInput,
                    onValueChange = { jumpInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Page (1–$totalPages)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("custom_jump_page_input")
                )
                Button(
                    onClick = {
                        val target = jumpInput.toIntOrNull() ?: currentPage
                        onJumpToPage(target.coerceIn(1, totalPages))
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("custom_jump_page_button")
                ) {
                    Text("Go to page")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            FolioEyebrow(text = "Start custom break timer")
            Spacer(modifier = Modifier.height(8.dp))
            StepperRow(
                label = "Duration",
                valueText = "$customBreakMinutes min",
                onDecrement = { customBreakMinutes = (customBreakMinutes - 1).coerceAtLeast(1) },
                onIncrement = { customBreakMinutes = (customBreakMinutes + 1).coerceAtMost(45) }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onStartCustomBreak(customBreakMinutes)
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_custom_break_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Coffee,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start ${customBreakMinutes}-minute break")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedNotesSheet(
    currentPage: Int,
    bookmarks: List<BookmarkEntity>,
    highlights: List<HighlightEntity>,
    onJumpToPage: (Int) -> Unit,
    onSaveBookmarkNote: (page: Int, note: String) -> Unit,
    onDeleteBookmark: (BookmarkEntity) -> Unit,
    onDeleteHighlight: (HighlightEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentBookmark = bookmarks.firstOrNull { it.pageNumber == currentPage }
    var noteDraft by remember(currentBookmark) { mutableStateOf(currentBookmark?.note ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            FolioEyebrow(text = "Saved from this PDF")
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Bookmarks & highlights",
                style = MaterialTheme.typography.headlineMedium
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Note for page $currentPage") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onSaveBookmarkNote(currentPage, noteDraft) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("save_bookmark_note_button")
                ) {
                    Text("Save note")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (bookmarks.isEmpty() && highlights.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tap the Bookmark button or tap any paragraph in Reflow Mode to save a highlight.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (bookmarks.isNotEmpty()) {
                        item { FolioEyebrow(text = "Bookmarks") }
                        items(bookmarks, key = { "bm_${it.id}" }) { bm ->
                            FolioCard(
                                contentPadding = 12.dp,
                                onClick = {
                                    onJumpToPage(bm.pageNumber)
                                    onDismiss()
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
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
                                    IconButton(onClick = { onDeleteBookmark(bm) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete bookmark",
                                            modifier = Modifier.size(18.dp)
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
                                containerColor = FolioTheme.extendedColors.highlightColor(tone),
                                contentPadding = 12.dp,
                                onClick = {
                                    onJumpToPage(hl.pageNumber)
                                    onDismiss()
                                }
                            ) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        FolioEyebrow(text = "Page ${hl.pageNumber}")
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = hl.textSnippet,
                                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (hl.note.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = hl.note,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteHighlight(hl) }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete highlight",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HighlightPickerDialog(
    snippet: String,
    onConfirm: (tone: HighlightTone, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTone by remember { mutableStateOf(HighlightTone.HONEY) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.background,
        title = {
            Text(
                text = "Save highlight",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FolioTheme.extendedColors.highlightColor(selectedTone),
                    border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline)
                ) {
                    Text(
                        text = snippet,
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HighlightTone.entries.forEach { tone ->
                        FilterChip(
                            selected = selectedTone == tone,
                            onClick = { selectedTone = tone },
                            label = { Text(tone.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FolioTheme.extendedColors.highlightColor(tone)
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Optional margin note") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedTone, note) }) {
                Text("Save highlight")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun BreakIntermissionOverlay(
    state: BreakTimerState,
    onTogglePause: () -> Unit,
    onExtendOneMinute: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state.isFinished) {
        if (state.isFinished) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val progress = if (state.totalSeconds > 0) {
        state.remainingSeconds.toFloat() / state.totalSeconds.toFloat()
    } else 0f
    val minutes = state.remainingSeconds / 60
    val seconds = state.remainingSeconds % 60
    val timeText = String.format("%d:%02d", minutes, seconds)

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val ringColor = if (state.isFinished) FolioTheme.extendedColors.sage else MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .testTag("break_intermission_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.Coffee,
                contentDescription = null,
                tint = FolioTheme.extendedColors.sage,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            FolioEyebrow(text = if (state.isFinished) "Break complete" else "Study break")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (state.isFinished) "Ready when you are" else "Pause & rest your eyes",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = state.reasonText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(36.dp))

            Box(
                modifier = Modifier.size(188.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 5.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontSize = 42.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(36.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!state.isFinished) {
                    OutlinedButton(
                        onClick = onTogglePause,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("break_pause_resume_button")
                    ) {
                        Icon(
                            imageVector = if (state.isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (state.isPaused) "Resume timer" else "Pause timer")
                    }
                }
                OutlinedButton(
                    onClick = onExtendOneMinute,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("break_extend_button")
                ) {
                    Text("+1 min")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .height(50.dp)
                    .width(210.dp)
                    .testTag("break_keep_reading_button")
            ) {
                Text(
                    text = if (state.isFinished) "Resume reading" else "Skip break",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
