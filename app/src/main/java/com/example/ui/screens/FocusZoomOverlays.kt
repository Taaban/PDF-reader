package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOff
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pdf.OcrStatus
import com.example.ui.theme.FolioTheme
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun OcrStatusBadge(
    status: OcrStatus,
    modifier: Modifier = Modifier
) {
    val isBusy = status == OcrStatus.SAMPLING || status == OcrStatus.SCANNING_FULL
    val isStrong = status == OcrStatus.FULL_READY
    val label = when (status) {
        OcrStatus.SAMPLING -> "Sampling…"
        OcrStatus.SMART_READY -> "Smart OCR"
        OcrStatus.SCANNING_FULL -> "Scanning…"
        OcrStatus.FULL_READY -> "Full OCR"
        OcrStatus.IMAGE_ONLY -> "Image page"
        OcrStatus.FALLBACK -> "Layout scan"
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isStrong) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        border = BorderStroke(
            0.75.dp,
            if (isStrong) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            else FolioTheme.extendedColors.hairline
        ),
        modifier = modifier.testTag("focus_ocr_status_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(10.dp),
                    strokeWidth = 1.6.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(
                            when (status) {
                                OcrStatus.FULL_READY, OcrStatus.SMART_READY -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                            }
                        )
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (isStrong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun SkippedFigureChip(
    isViewingImage: Boolean,
    label: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isViewingImage) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
        shadowElevation = 6.dp,
        border = if (isViewingImage) null else BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag("focus_skipped_figure_chip")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = if (isViewingImage) 14.dp else 4.dp)
        ) {
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(999.dp),
                color = if (isViewingImage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = if (isViewingImage) Icons.AutoMirrored.Outlined.KeyboardArrowLeft else Icons.Outlined.Image,
                        contentDescription = if (isViewingImage) "Resume text" else "View skipped figure",
                        tint = if (isViewingImage) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isViewingImage) "Resume text" else "Skipped ${label.lowercase()} · View",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isViewingImage) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                }
            }
            if (!isViewingImage) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss figure chip",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun OcrTextSelectionBar(
    selectedCount: Int,
    totalSelectableLines: Int,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onHighlight: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.98f),
        shadowElevation = 8.dp,
        border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("focus_ocr_selection_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (selectedCount > 0) "$selectedCount line${if (selectedCount == 1) "" else "s"} selected"
                        else "Tap lines on page to select",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (totalSelectableLines > 0) "Full OCR · $totalSelectableLines lines recognized"
                        else "No selectable text found on this page",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onDone,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("focus_ocr_selection_done")
                ) {
                    Text("Done", fontWeight = FontWeight.SemiBold)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FocusToolButton(
                    icon = Icons.Outlined.SelectAll,
                    label = "All",
                    active = selectedCount > 0 && selectedCount == totalSelectableLines,
                    enabled = totalSelectableLines > 0,
                    onClick = onSelectAll,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_ocr_select_all")
                )
                FocusToolButton(
                    icon = Icons.Outlined.ContentCopy,
                    label = "Copy",
                    active = selectedCount > 0,
                    enabled = selectedCount > 0,
                    onClick = onCopy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_ocr_copy")
                )
                FocusToolButton(
                    icon = Icons.Outlined.BorderColor,
                    label = "Highlight",
                    active = selectedCount > 0,
                    enabled = selectedCount > 0,
                    onClick = onHighlight,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_ocr_highlight")
                )
            }
        }
    }
}

@Composable
internal fun FocusZoomControlsCard(
    currentPage: Int,
    activeLineIndex: Int,
    focusLineCount: Int,
    totalLines: Int,
    hasPrev: Boolean,
    hasNext: Boolean,
    hasNextOnPage: Boolean,
    hasPrevPage: Boolean,
    hasNextPage: Boolean,
    hasPrevSection: Boolean,
    hasNextSection: Boolean,
    isAtSessionEnd: Boolean = false,
    ocrStatus: OcrStatus,
    fullOcrEnabled: Boolean,
    hasSelectableText: Boolean,
    liveZoom: Float,
    blurUpcoming: Boolean,
    showZoomDrawer: Boolean,
    guideActive: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSkipPrevPage: () -> Unit,
    onSkipNextPage: () -> Unit,
    onSkipPrevSection: () -> Unit,
    onSkipNextSection: () -> Unit,
    onToggleZoomDrawer: () -> Unit,
    onZoomSliderChange: (Float) -> Unit,
    onCommitZoom: (Float) -> Unit,
    onFocusLineCountChanged: (Int) -> Unit,
    onToggleBlurUpcoming: () -> Unit,
    onToggleFullOcr: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onRequestGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.97f),
        shadowElevation = 6.dp,
        border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .testTag("focus_zoom_controls_pill")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = showZoomDrawer && !guideActive,
                enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(120))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                        .testTag("focus_zoom_live_drawer"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zoom level",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${(liveZoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { onCommitZoom(liveZoom - 0.10f) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Zoom out",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Slider(
                            value = liveZoom,
                            onValueChange = onZoomSliderChange,
                            onValueChangeFinished = { onCommitZoom(liveZoom) },
                            valueRange = FOCUS_ZOOM_MIN..FOCUS_ZOOM_MAX,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("focus_zoom_live_slider")
                        )
                        IconButton(
                            onClick = { onCommitZoom(liveZoom + 0.10f) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Zoom in",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1.0f to "Fit", 1.25f to "1.25×", 1.55f to "1.55×", 2.0f to "2×").forEach { (preset, label) ->
                            val selected = abs(liveZoom - preset) < 0.08f
                            Surface(
                                onClick = { onCommitZoom(preset) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else FolioTheme.extendedColors.hairline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lines in focus",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (focusLineCount >= 3) "Middle underlined" else if (focusLineCount == 2) "1 hides · 1 reveals" else "Single line",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..5).forEach { count ->
                            val selected = focusLineCount == count
                            Surface(
                                onClick = { onFocusLineCountChanged(count) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else FolioTheme.extendedColors.hairline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(38.dp)
                                    .testTag("focus_line_count_$count")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 6.dp),
                        color = FolioTheme.extendedColors.hairline
                    )
                }
            }

            // Row 1: Smart Range Navigation + quiet OCR status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = onPrev,
                    enabled = hasPrev,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("focus_zoom_prev_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Previous lines",
                            modifier = Modifier.size(18.dp),
                            tint = if (hasPrev) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                        Text(
                            text = "Prev",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasPrev) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            maxLines = 1
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                ) {
                    val lineText = if (totalLines <= 0) "Image page"
                    else "Line ${activeLineIndex + 1} / $totalLines"
                    Text(
                        text = lineText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when {
                        totalLines <= 0 -> "Swipe for next page"
                        hasNextOnPage -> "$focusLineCount in focus · Swipe left"
                        else -> "End of page $currentPage"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    onClick = onNext,
                    enabled = hasNext,
                    shape = RoundedCornerShape(999.dp),
                    color = if (hasNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .height(42.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("focus_zoom_next_section")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = when {
                                hasNextOnPage -> "Next"
                                isAtSessionEnd -> "Finish"
                                else -> "Next p."
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (hasNext) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Next lines",
                            modifier = Modifier.size(18.dp),
                            tint = if (hasNext) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Row 1b: Quick Skip Pages / Sections strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocusToolButton(
                    icon = Icons.Outlined.SkipPrevious,
                    label = "Prev p.",
                    active = false,
                    enabled = hasPrevPage,
                    onClick = onSkipPrevPage,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_skip_prev_page")
                )
                FocusToolButton(
                    icon = Icons.Outlined.FastRewind,
                    label = "Prev sec",
                    active = false,
                    enabled = hasPrevSection,
                    onClick = onSkipPrevSection,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_skip_prev_section")
                )
                FocusToolButton(
                    icon = Icons.Outlined.FastForward,
                    label = "Next sec",
                    active = false,
                    enabled = hasNextSection,
                    onClick = onSkipNextSection,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_skip_next_section")
                )
                FocusToolButton(
                    icon = Icons.Outlined.SkipNext,
                    label = if (isAtSessionEnd) "Finish" else "Next p.",
                    active = false,
                    enabled = hasNextPage,
                    onClick = onSkipNextPage,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_skip_next_page")
                )
            }

            // Row 2: OCR status pill + Full OCR toggle (+ Select text when ready)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OcrStatusBadge(status = ocrStatus)
                Surface(
                    onClick = onToggleZoomDrawer,
                    shape = RoundedCornerShape(999.dp),
                    color = if (showZoomDrawer) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        0.75.dp,
                        if (showZoomDrawer) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        else FolioTheme.extendedColors.hairline
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .testTag("focus_lines_chip_toggle")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$focusLineCount line${if (focusLineCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (showZoomDrawer) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                if (hasSelectableText) {
                    Surface(
                        onClick = onEnterSelectionMode,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .testTag("focus_ocr_select_text_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TextFields,
                                contentDescription = "Select text",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Select",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                }
                Surface(
                    onClick = onToggleFullOcr,
                    shape = RoundedCornerShape(999.dp),
                    color = if (fullOcrEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        0.75.dp,
                        if (fullOcrEnabled) MaterialTheme.colorScheme.primary else FolioTheme.extendedColors.hairline
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .testTag("focus_full_ocr_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (fullOcrEnabled) Icons.Outlined.DocumentScanner else Icons.Outlined.AutoAwesome,
                            contentDescription = "Toggle Full OCR",
                            tint = if (fullOcrEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (fullOcrEnabled) "Full OCR On" else "Full OCR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (fullOcrEnabled) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (fullOcrEnabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Row 3: Three equal-width reading tools
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocusToolButton(
                    icon = Icons.Outlined.ZoomIn,
                    label = "Zoom ${(liveZoom * 100).roundToInt()}%",
                    active = showZoomDrawer,
                    onClick = onToggleZoomDrawer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_zoom_live_toggle")
                )
                FocusToolButton(
                    icon = if (blurUpcoming) Icons.Outlined.BlurOn else Icons.Outlined.BlurOff,
                    label = if (blurUpcoming) "Blur On" else "Blur Off",
                    active = blurUpcoming,
                    onClick = onToggleBlurUpcoming,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_zoom_blur_toggle")
                )
                FocusToolButton(
                    icon = Icons.Outlined.HelpOutline,
                    label = "Guide",
                    active = false,
                    onClick = onRequestGuide,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("focus_zoom_help_guide")
                )
            }
        }
    }
}

@Composable
internal fun FocusToolButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            0.75.dp,
            if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else FolioTheme.extendedColors.hairline
        ),
        modifier = modifier
            .height(38.dp)
            .minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(15.dp),
                tint = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    active -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SessionCompleteOverlay(
    sessionNumber: Int,
    startPage: Int,
    endPage: Int,
    hasMorePages: Boolean,
    onFinishSession: () -> Unit,
    onKeepReading: () -> Unit,
    onStayOnPage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pageCount = (endPage - startPage + 1).coerceAtLeast(1)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
            .padding(24.dp)
            .testTag("session_complete_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 16.dp,
            border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = FolioTheme.extendedColors.sageSoft
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Session complete",
                        tint = FolioTheme.extendedColors.sage,
                        modifier = Modifier
                            .padding(14.dp)
                            .size(30.dp)
                    )
                }
                Text(
                    text = "Today's learning complete",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "You finished Session $sessionNumber (pages $startPage–$endPage · $pageCount page${if (pageCount == 1) "" else "s"}). Rest here or continue ahead whenever you're ready.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onFinishSession,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("session_complete_finish_button")
                ) {
                    Text(
                        text = "Finish session",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                if (hasMorePages) {
                    OutlinedButton(
                        onClick = onKeepReading,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("session_complete_keep_reading_button")
                    ) {
                        Text(
                            text = "Keep reading",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                TextButton(
                    onClick = onStayOnPage,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("session_complete_stay_button")
                ) {
                    Text(
                        text = "Stay on page $endPage",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
