package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.PageColorFilterMode
import com.example.ui.theme.FolioTheme
import kotlin.math.roundToInt

/**
 * Modern elevated editorial card with soft shadow depth and subtle rim border.
 */
@Composable
fun FolioCard(
    modifier: Modifier = Modifier,
    containerColor: Color = FolioTheme.extendedColors.cardBackground,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    val isDark = FolioTheme.extendedColors.isDark
    Surface(
        modifier = modifier
            .clip(shape)
            .then(clickModifier),
        shape = shape,
        color = containerColor,
        shadowElevation = if (isDark) 0.dp else 1.5.dp,
        border = BorderStroke(
            width = if (isDark) 0.9.dp else 0.75.dp,
            color = FolioTheme.extendedColors.hairline.copy(alpha = if (isDark) 0.95f else 0.85f)
        ),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun FolioEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier
    )
}

@Composable
fun FolioProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 2.5.dp,
    trackColor: Color = FolioTheme.extendedColors.hairline.copy(alpha = 0.7f),
    fillColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(percent = 50))
            .background(trackColor)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(fillColor)
            )
        }
    }
}

/**
 * Minimalist slim hairline scrubber used in the Reader bottom bar.
 * Keeps drag feedback local and commits page navigation smoothly on release to prevent
 * thrashing PDF rendering while scrubbing.
 */
@Composable
fun FolioSlenderScrubber(
    currentPage: Int,
    totalPages: Int,
    onPagePreview: (Int) -> Unit,
    onPageCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minPage: Int = 1
) {
    val safeMin = minPage.coerceAtLeast(1)
    val safeTotal = totalPages.coerceAtLeast(safeMin)
    val span = (safeTotal - safeMin).coerceAtLeast(1)
    var dragValue by remember(currentPage, safeMin, safeTotal) {
        mutableFloatStateOf(currentPage.coerceIn(safeMin, safeTotal).toFloat())
    }
    var isDragging by remember { mutableStateOf(false) }
    val activeValue = if (isDragging) dragValue else currentPage.coerceIn(safeMin, safeTotal).toFloat()
    val fraction = ((activeValue - safeMin.toFloat()) / span.toFloat()).coerceIn(0f, 1f)

    val trackColor = FolioTheme.extendedColors.hairline
    val activeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    val thumbColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val y = size.height / 2f
            val strokePx = 2.dp.toPx()
            val thumbRadius = if (isDragging) 6.5.dp.toPx() else 4.5.dp.toPx()
            val usableW = (size.width - thumbRadius * 2f).coerceAtLeast(1f)
            val thumbX = thumbRadius + usableW * fraction

            drawLine(
                color = trackColor,
                start = Offset(thumbRadius, y),
                end = Offset(size.width - thumbRadius, y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = activeColor,
                start = Offset(thumbRadius, y),
                end = Offset(thumbX, y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = thumbColor,
                radius = thumbRadius,
                center = Offset(thumbX, y)
            )
        }
        Slider(
            value = activeValue.coerceIn(safeMin.toFloat(), safeTotal.toFloat()),
            onValueChange = {
                isDragging = true
                dragValue = it
                onPagePreview(it.toInt().coerceIn(safeMin, safeTotal))
            },
            onValueChangeFinished = {
                isDragging = false
                onPageCommit(dragValue.roundToInt().coerceIn(safeMin, safeTotal))
            },
            valueRange = safeMin.toFloat()..safeTotal.toFloat(),
            enabled = safeTotal > safeMin,
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )
    }
}

@Composable
fun FolioEmptyState(
    title: String,
    subtitle: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    showIllustration: Boolean = true,
    primaryTestTag: String = "empty_primary_button",
    secondaryTestTag: String = "empty_secondary_button"
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_study_1798178819234)
    } else null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (showIllustration) {
            AsyncImage(
                model = R.drawable.img_empty_study_1798178819234,
                contentDescription = "Open book beside a warm ceramic teacup and eucalyptus leaf",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(20.dp))
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onPrimaryClick,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 280.dp)
                .height(48.dp)
                .testTag(primaryTestTag)
        ) {
            Text(
                text = primaryLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
        if (secondaryLabel != null && onSecondaryClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSecondaryClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 280.dp)
                    .height(48.dp)
                    .testTag(secondaryTestTag)
            ) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun FolioPill(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = backgroundColor,
        border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Calibrated low-contrast ColorMatrix filters for normal PDF pages.
 * Warm Invert maps stark white -> soft espresso (#1E1C19) and pure black -> muted cream (#DCD4C6).
 * Dark Invert (Mono) maps stark white -> clean graphite (#1B1C1F) and pure black -> light grey (#DFDFE4).
 */
object PageColorFilters {
    fun forMode(mode: PageColorFilterMode): ColorFilter? = when (mode) {
        PageColorFilterMode.NORMAL -> null
        PageColorFilterMode.WARM_INVERT -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.75f, 0f, 0f, 0f, 222f,
                    0f, -0.73f, 0f, 0f, 214f,
                    0f, 0f, -0.68f, 0f, 198f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        PageColorFilterMode.MONO_INVERT -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.78f, 0f, 0f, 0f, 226f,
                    0f, -0.78f, 0f, 0f, 226f,
                    0f, 0f, -0.76f, 0f, 228f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        PageColorFilterMode.SEPIA_DIM -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.92f, 0.04f, 0f, 0f, 6f,
                    0.02f, 0.88f, 0.02f, 0f, 4f,
                    0f, 0.04f, 0.78f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}
