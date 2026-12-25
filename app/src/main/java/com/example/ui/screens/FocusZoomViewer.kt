package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.SwipeLeft
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PageColorFilterMode
import com.example.pdf.DetectedRegion
import com.example.pdf.OcrStatus
import com.example.pdf.PageLayoutMap
import com.example.pdf.RenderedPdfPage
import com.example.pdf.SmartJumpEngine
import com.example.ui.components.PageColorFilters
import com.example.ui.theme.FolioTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

private val CameraGlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
internal const val FOCUS_ZOOM_MIN = 1.00f
internal const val FOCUS_ZOOM_MAX = 2.60f
internal const val FOCUS_TOP_RATIO = 0.20f
internal const val FOCUS_HEIGHT_RATIO = 0.20f

private data class SavedReadingCamera(
    val cameraX: Float,
    val cameraY: Float,
    val zoom: Float
)

private data class FocusStepContext(
    val currentPage: Int,
    val safeMin: Int,
    val safeMax: Int,
    val isSessionScoped: Boolean,
    val activeLayout: PageLayoutMap,
    val safeActiveLine: Int,
    val focusLineCount: Int,
    val zoomedPageHeightPx: Float,
    val lineTopPadPx: Float,
    val minWindowPx: Float,
    val maxWindowPx: Float,
    val maxPanX: Float,
    val maxCameraY: Float,
    val viewingFigure: Boolean,
    val selectionMode: Boolean,
    val hasPrevPage: Boolean,
    val hasNextPage: Boolean
)

/**
 * Intelligent Two-Tier OCR Focus Zoom viewer for scanned / image-based PDFs.
 *
 * - Uses fast Start/Middle/End sampled OCR by default (`Smart OCR`) to calibrate real text
 *   size, line spacing, empty spaces, and pictures/diagrams while keeping page display instant.
 * - Dynamically jumps **1, 2, 3, 4+ lines** based on current zoom window when scrolling past
 *   the right edge, skipping blank gaps and graphics automatically.
 * - Surfaces a quiet **"Skipped figure · View"** chip when bypassing a diagram so users can
 *   inspect it full-width and tap **"Resume text"** to return seamlessly.
 * - Toggling **Full OCR** unlocks 100% full-page line boxes plus inline selectable text with
 *   Copy and Highlight-to-Folio actions.
 */
@Composable
fun FocusZoomViewer(
    totalPages: Int,
    currentPage: Int,
    minPage: Int = 1,
    maxPage: Int = totalPages,
    isSessionScoped: Boolean = false,
    onReachSessionEnd: () -> Unit = {},
    defaultAspectRatio: Float,
    renderedPages: Map<Int, RenderedPdfPage>,
    pageLayouts: Map<Int, PageLayoutMap>,
    fullOcrPages: Set<Int>,
    colorFilterMode: PageColorFilterMode,
    zoomLevel: Float,
    blurUpcoming: Boolean,
    focusLineCount: Int = 3,
    surfaceBackground: Color,
    chromeVisible: Boolean,
    guideActive: Boolean,
    onRequestGuide: () -> Unit,
    onToggleFullOcr: () -> Unit,
    onSaveHighlight: (page: Int, snippet: String) -> Unit,
    onZoomLevelChanged: (Float) -> Unit,
    onToggleBlurUpcoming: (Boolean) -> Unit,
    onFocusLineCountChanged: (Int) -> Unit = {},
    onPageChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
    onHideChrome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val safeTotal = totalPages.coerceAtLeast(1)
    val safeMin = minPage.coerceIn(1, safeTotal)
    val safeMax = maxPage.coerceIn(safeMin, safeTotal)
    val colorFilter = remember(colorFilterMode) { PageColorFilters.forMode(colorFilterMode) }
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current

    var liveZoom by remember { mutableFloatStateOf(zoomLevel.coerceIn(FOCUS_ZOOM_MIN, FOCUS_ZOOM_MAX)) }
    LaunchedEffect(zoomLevel) {
        if (abs(liveZoom - zoomLevel) > 0.01f) {
            liveZoom = zoomLevel.coerceIn(FOCUS_ZOOM_MIN, FOCUS_ZOOM_MAX)
        }
    }

    var showZoomDrawer by remember { mutableStateOf(false) }
    var cameraGlideJob by remember { mutableStateOf<Job?>(null) }
    var pageTurnJob by remember { mutableStateOf<Job?>(null) }
    var pendingPageEnterAnimation by remember { mutableStateOf(false) }
    var pendingStartAtBottom by remember { mutableStateOf(false) }
    // Stable across page turns so gestures/coroutines can never close over orphaned state objects.
    var stateForPage by remember { mutableIntStateOf(currentPage) }
    var activeLineIndex by remember { mutableIntStateOf(0) }
    var anchoredLineCenterYNorm by remember { mutableFloatStateOf(-1f) }
    var underlineReady by remember { mutableStateOf(false) }

    // Skipped-figure View / Resume state
    var skippedGraphicChip by remember { mutableStateOf<DetectedRegion?>(null) }
    var chipDismissJob by remember { mutableStateOf<Job?>(null) }
    var viewingFigure by remember { mutableStateOf(false) }
    var savedCameraBeforeFigure by remember { mutableStateOf<SavedReadingCamera?>(null) }

    // Inline Full-OCR text selection state
    var selectionMode by remember { mutableStateOf(false) }
    var selectedLineIndices by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var lastTappedLineIdx by remember { mutableStateOf<Int?>(null) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var feedbackJob by remember { mutableStateOf<Job?>(null) }

    fun showToast(message: String) {
        actionFeedback = message
        feedbackJob?.cancel()
        feedbackJob = coroutineScope.launch {
            delay(2000)
            actionFeedback = null
        }
    }

    LaunchedEffect(chromeVisible, guideActive) {
        if (!chromeVisible || guideActive) showZoomDrawer = false
    }

    LaunchedEffect(currentPage) {
        selectionMode = false
        selectedLineIndices = emptySet()
        lastTappedLineIdx = null
        viewingFigure = false
        savedCameraBeforeFigure = null
        skippedGraphicChip = null
    }

    val currentRendered = renderedPages[currentPage]
    val fallbackLayout = remember(currentPage, currentRendered) {
        PageLayoutMap.fromFallbackBands(
            pageNumber = currentPage,
            bands = currentRendered?.detectedLines.orEmpty(),
            status = OcrStatus.SAMPLING
        )
    }
    val activeLayout = pageLayouts[currentPage] ?: fallbackLayout
    var anchoredForTierStatus by remember { mutableStateOf(activeLayout.status) }
    var lastHandledFocusLineCount by remember { mutableIntStateOf(focusLineCount) }
    val fullOcrEnabled = currentPage in fullOcrPages

    // Automatically exit selection mode if Full OCR is turned off
    LaunchedEffect(fullOcrEnabled, activeLayout.hasSelectableText) {
        if (selectionMode && (!fullOcrEnabled || !activeLayout.hasSelectableText)) {
            selectionMode = false
            selectedLineIndices = emptySet()
        }
    }

    val cameraY = remember { Animatable(0f) }
    val cameraX = remember { Animatable(0f) }
    val underlineBottom = remember { Animatable(0f) }
    val underlineLeft = remember { Animatable(0.05f) }
    val underlineWidth = remember { Animatable(0.90f) }
    val cameraScaleImpulse = remember { Animatable(1f) }
    val pageAlpha = remember { Animatable(1f) }
    val pageSweepY = remember { Animatable(0f) }

    var overscrollLeftPx by remember { mutableFloatStateOf(0f) }
    var overscrollRightPx by remember { mutableFloatStateOf(0f) }
    var overscrollResetJob by remember { mutableStateOf<Job?>(null) }
    var lastEdgeStepAtMs by remember { mutableLongStateOf(0L) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBackground)
    ) {
        val viewportWidthPx = with(density) { maxWidth.toPx().coerceAtLeast(240f) }
        val viewportHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(360f) }
        val edgeAdvanceThresholdPx = with(density) { 56.dp.toPx() }
        val lineTopPadPx = with(density) { 10.dp.toPx() }

        val focusTopPx = viewportHeightPx * FOCUS_TOP_RATIO
        val minWindowPx = with(density) { 46.dp.toPx() }
        val maxWindowPx = (viewportHeightPx * 0.44f).coerceAtLeast(minWindowPx)

        val currentAspect = (currentRendered?.aspectRatio ?: defaultAspectRatio).coerceAtLeast(0.3f)
        val basePageHeightPx = viewportWidthPx / currentAspect
        val effectiveScale = liveZoom * cameraScaleImpulse.value
        val zoomedPageHeightPx = basePageHeightPx * liveZoom
        val maxPanX = ((viewportWidthPx * liveZoom - viewportWidthPx) * 0.5f).coerceAtLeast(0f)

        val effectiveActiveLineIndex = when {
            stateForPage == currentPage -> activeLineIndex
            pendingStartAtBottom -> activeLayout.textLines.lastIndex.coerceAtLeast(0)
            else -> 0
        }
        val safeActiveLine = if (activeLayout.totalLines > 0) {
            effectiveActiveLineIndex.coerceIn(0, activeLayout.textLines.lastIndex)
        } else 0

        val focusFrame = remember(activeLayout, safeActiveLine, focusLineCount, zoomedPageHeightPx, lineTopPadPx, minWindowPx, maxWindowPx) {
            SmartJumpEngine.computeFocusWindow(
                layout = activeLayout,
                activeLineIndex = safeActiveLine,
                focusLineCount = focusLineCount,
                zoomedPageHeightPx = zoomedPageHeightPx,
                topPadPx = lineTopPadPx,
                minWindowPx = minWindowPx,
                maxWindowPx = maxWindowPx
            )
        }

        val animatedFocusHeightPx by animateFloatAsState(
            targetValue = focusFrame.windowHeightPx,
            animationSpec = tween(durationMillis = 250, easing = CameraGlideEasing),
            label = "focus_window_height"
        )
        val focusHeightPx = animatedFocusHeightPx
        val focusBottomPx = focusTopPx + focusHeightPx

        val lastLineBottomPx = activeLayout.textLines.lastOrNull()?.bottomNorm?.let { it * zoomedPageHeightPx } ?: zoomedPageHeightPx
        val lastLineTopPx = activeLayout.textLines.lastOrNull()?.topNorm?.let { it * zoomedPageHeightPx } ?: 0f
        // Use target windowHeightPx (not per-frame animatedFocusHeightPx) so LaunchedEffects never
        // fire 60x/sec and cancel ongoing camera glides mid-animation.
        val targetFocusHeightPx = focusFrame.windowHeightPx
        val maxCameraY = maxOf(
            (zoomedPageHeightPx - targetFocusHeightPx).coerceAtLeast(0f),
            (lastLineTopPx - lineTopPadPx).coerceAtLeast(0f),
            (lastLineBottomPx + lineTopPadPx - targetFocusHeightPx).coerceAtLeast(0f)
        )

        // Exact 1-line peek strip height matched to the very next unread line right below the sharp window
        val minPeekPx = with(density) { 28.dp.toPx() }
        val maxPeekPx = with(density) { 68.dp.toPx() }
        val extraPeekPadPx = with(density) { 10.dp.toPx() }
        val peekLinePx = remember(cameraY.value, activeLayout, focusFrame.windowEndLine, focusHeightPx, zoomedPageHeightPx, minPeekPx, maxPeekPx, extraPeekPadPx) {
            SmartJumpEngine.peekLineHeightPx(
                layout = activeLayout,
                windowEndLine = focusFrame.windowEndLine,
                cameraY = cameraY.value,
                focusHeightPx = focusHeightPx,
                zoomedPageHeightPx = zoomedPageHeightPx,
                minPeekPx = minPeekPx,
                maxPeekPx = maxPeekPx,
                extraPadPx = extraPeekPadPx
            )
        }

        val totalLines = activeLayout.totalLines
        val isAtSessionEnd = isSessionScoped && currentPage >= safeMax
        val hasNextOnPage = totalLines > 0 && safeActiveLine < activeLayout.textLines.lastIndex
        val hasNextPage = currentPage < safeMax || isSessionScoped
        val hasPrevOnPage = totalLines > 0 && safeActiveLine > 0
        val hasPrevPage = currentPage > safeMin
        val hasPrevSection = safeActiveLine > 0 || hasPrevPage
        val hasNextSection = (totalLines > 0 && safeActiveLine < activeLayout.textLines.lastIndex) || hasNextPage

        fun computeMaxCameraYForWindow(windowHeightPx: Float): Float = maxOf(
            (zoomedPageHeightPx - windowHeightPx).coerceAtLeast(0f),
            (lastLineTopPx - lineTopPadPx).coerceAtLeast(0f),
            (lastLineBottomPx + lineTopPadPx - windowHeightPx).coerceAtLeast(0f)
        )

        suspend fun snapUnderlineToLine(line: DetectedRegion?) {
            if (line != null) {
                underlineBottom.snapTo(line.bottomNorm)
                underlineLeft.snapTo(line.leftNorm)
                underlineWidth.snapTo(line.widthNorm.coerceAtLeast(0.08f))
                underlineReady = true
            } else {
                underlineReady = false
            }
        }

        fun launchSynchronizedRecenter(targetIdx: Int) {
            val reanchoredFrame = SmartJumpEngine.computeFocusWindow(
                layout = activeLayout,
                activeLineIndex = targetIdx,
                focusLineCount = focusLineCount,
                zoomedPageHeightPx = zoomedPageHeightPx,
                topPadPx = lineTopPadPx,
                minWindowPx = minWindowPx,
                maxWindowPx = maxWindowPx
            )
            val targetMaxCameraY = computeMaxCameraYForWindow(reanchoredFrame.windowHeightPx)
            val targetY = reanchoredFrame.targetCameraY.coerceIn(0f, targetMaxCameraY)
            val targetLine = activeLayout.textLines.getOrNull(targetIdx)
            val dist = abs(targetY - cameraY.value)
            val durationMs = (200 + (dist / viewportHeightPx * 140f).toInt()).coerceIn(200, 340)
            cameraGlideJob?.cancel()
            cameraGlideJob = coroutineScope.launch {
                if (targetLine != null) {
                    if (!underlineReady) {
                        snapUnderlineToLine(targetLine)
                    } else {
                        launch {
                            underlineBottom.animateTo(
                                targetValue = targetLine.bottomNorm,
                                animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                            )
                        }
                        launch {
                            underlineLeft.animateTo(
                                targetValue = targetLine.leftNorm,
                                animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                            )
                        }
                        launch {
                            underlineWidth.animateTo(
                                targetValue = targetLine.widthNorm.coerceAtLeast(0.08f),
                                animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                            )
                        }
                    }
                }
                cameraY.animateTo(
                    targetValue = targetY,
                    animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                )
            }
        }

        // Re-center cleanly ONLY when the user changes focus line count.
        LaunchedEffect(currentPage, focusLineCount) {
            if (stateForPage != currentPage) return@LaunchedEffect
            if (focusLineCount == lastHandledFocusLineCount) return@LaunchedEffect
            lastHandledFocusLineCount = focusLineCount
            if (!viewingFigure && !selectionMode && activeLayout.textLines.isNotEmpty() && pageTurnJob?.isActive != true) {
                val targetIdx = activeLineIndex.coerceIn(0, activeLayout.textLines.lastIndex)
                anchoredLineCenterYNorm = activeLayout.textLines[targetIdx].centerYNorm
                launchSynchronizedRecenter(targetIdx)
            }
        }

        // Re-anchor activeLineIndex ONLY on an actual OCR status transition on the SAME page,
        // never on page mount/switches, so refined line counts never jump focus or underline.
        LaunchedEffect(currentPage, activeLayout.status) {
            if (stateForPage != currentPage) return@LaunchedEffect
            if (activeLayout.status == anchoredForTierStatus) return@LaunchedEffect
            if (viewingFigure || selectionMode || activeLayout.textLines.isEmpty() || pageTurnJob?.isActive == true) return@LaunchedEffect
            var targetIdx = activeLineIndex.coerceIn(0, activeLayout.textLines.lastIndex)
            val isRefinedStatus = activeLayout.status == OcrStatus.SMART_READY ||
                activeLayout.status == OcrStatus.FULL_READY ||
                activeLayout.status == OcrStatus.FALLBACK
            if (isRefinedStatus && activeLineIndex > 0) {
                targetIdx = if (anchoredLineCenterYNorm >= 0f) {
                    activeLayout.textLines.indices.minByOrNull { idx ->
                        abs(activeLayout.textLines[idx].centerYNorm - anchoredLineCenterYNorm)
                    } ?: targetIdx
                } else {
                    SmartJumpEngine.closestLineIndexForCameraY(
                        layout = activeLayout,
                        cameraY = cameraY.value,
                        focusHeightPx = targetFocusHeightPx,
                        zoomedPageHeightPx = zoomedPageHeightPx
                    )
                }
                activeLineIndex = targetIdx
            }
            anchoredLineCenterYNorm = activeLayout.textLines[targetIdx].centerYNorm
            anchoredForTierStatus = activeLayout.status
            launchSynchronizedRecenter(targetIdx)
        }

        // Snap camera & underline immediately when the page's very first lines arrive after mount.
        LaunchedEffect(currentPage, activeLayout.textLines.isNotEmpty()) {
            if (stateForPage != currentPage) return@LaunchedEffect
            if (!underlineReady && !viewingFigure && !selectionMode && activeLayout.textLines.isNotEmpty() && pageTurnJob?.isActive != true) {
                val targetIdx = activeLineIndex.coerceIn(0, activeLayout.textLines.lastIndex)
                val firstFrame = SmartJumpEngine.computeFocusWindow(
                    layout = activeLayout,
                    activeLineIndex = targetIdx,
                    focusLineCount = focusLineCount,
                    zoomedPageHeightPx = zoomedPageHeightPx,
                    topPadPx = lineTopPadPx,
                    minWindowPx = minWindowPx,
                    maxWindowPx = maxWindowPx
                )
                val targetY = firstFrame.targetCameraY.coerceIn(0f, computeMaxCameraYForWindow(firstFrame.windowHeightPx))
                anchoredLineCenterYNorm = activeLayout.textLines[targetIdx].centerYNorm
                anchoredForTierStatus = activeLayout.status
                cameraY.snapTo(targetY)
                snapUnderlineToLine(activeLayout.textLines[targetIdx])
            }
        }

        // Ensure underline snaps back to the exact active line when returning from figure/selection view.
        LaunchedEffect(viewingFigure, selectionMode) {
            if (!viewingFigure && !selectionMode && activeLayout.textLines.isNotEmpty()) {
                val targetIdx = activeLineIndex.coerceIn(0, activeLayout.textLines.lastIndex)
                snapUnderlineToLine(activeLayout.textLines[targetIdx])
            }
        }

        LaunchedEffect(maxCameraY, maxPanX) {
            if (!viewingFigure && cameraGlideJob?.isActive != true && pageTurnJob?.isActive != true) {
                cameraY.snapTo(cameraY.value.coerceIn(0f, maxCameraY))
                if (cameraX.value == 0f && maxPanX > 0f) {
                    cameraX.snapTo(maxPanX)
                } else {
                    cameraX.snapTo(cameraX.value.coerceIn(-maxPanX, maxPanX))
                }
            }
        }

        LaunchedEffect(currentPage) {
            pageTurnJob?.cancel()
            pageTurnJob = null
            cameraGlideJob?.cancel()
            cameraGlideJob = null
            overscrollLeftPx = 0f
            overscrollRightPx = 0f

            val startAtBottom = pendingStartAtBottom
            val shouldSweepIn = pendingPageEnterAnimation
            pendingStartAtBottom = false
            pendingPageEnterAnimation = false

            val initialIdx = if (startAtBottom) activeLayout.textLines.lastIndex.coerceAtLeast(0) else 0
            activeLineIndex = initialIdx
            val initialLine = activeLayout.textLines.getOrNull(initialIdx)
            anchoredLineCenterYNorm = initialLine?.centerYNorm ?: -1f
            anchoredForTierStatus = activeLayout.status
            lastHandledFocusLineCount = focusLineCount
            stateForPage = currentPage
            val initialFrame = SmartJumpEngine.computeFocusWindow(
                layout = activeLayout,
                activeLineIndex = initialIdx,
                focusLineCount = focusLineCount,
                zoomedPageHeightPx = zoomedPageHeightPx,
                topPadPx = lineTopPadPx,
                minWindowPx = minWindowPx,
                maxWindowPx = maxWindowPx
            )
            val targetY = initialFrame.targetCameraY.coerceIn(0f, computeMaxCameraYForWindow(initialFrame.windowHeightPx))
            val targetX = if (startAtBottom) -maxPanX else maxPanX
            cameraX.snapTo(targetX)
            cameraY.snapTo(targetY)
            snapUnderlineToLine(initialLine)

            if (shouldSweepIn) {
                try {
                    pageSweepY.snapTo(if (startAtBottom) -64f else 64f)
                    cameraScaleImpulse.snapTo(0.974f)
                    pageAlpha.snapTo(0.22f)
                    val a = launch { pageAlpha.animateTo(1f, tween(240, easing = FastOutSlowInEasing)) }
                    val s = launch { pageSweepY.animateTo(0f, tween(340, easing = CameraGlideEasing)) }
                    val c = launch { cameraScaleImpulse.animateTo(1f, tween(340, easing = CameraGlideEasing)) }
                    a.join()
                    s.join()
                    c.join()
                } finally {
                    withContext(NonCancellable) {
                        pageAlpha.snapTo(1f)
                        pageSweepY.snapTo(0f)
                        cameraScaleImpulse.snapTo(1f)
                    }
                }
            } else {
                pageAlpha.snapTo(1f)
                pageSweepY.snapTo(0f)
                cameraScaleImpulse.snapTo(1f)
            }
        }

        fun commitZoom(newZoom: Float) {
            val clamped = newZoom.coerceIn(FOCUS_ZOOM_MIN, FOCUS_ZOOM_MAX)
            val prevMaxPanX = maxPanX
            liveZoom = clamped
            onZoomLevelChanged(clamped)
            val nextMaxPanX = ((viewportWidthPx * clamped - viewportWidthPx) * 0.5f).coerceAtLeast(0f)
            if (abs(cameraX.value - prevMaxPanX) < 20f || prevMaxPanX == 0f) {
                coroutineScope.launch { cameraX.snapTo(nextMaxPanX) }
            }
        }

        fun showSkippedChip(graphic: DetectedRegion) {
            skippedGraphicChip = graphic
            chipDismissJob?.cancel()
            chipDismissJob = coroutineScope.launch {
                delay(6500)
                if (!viewingFigure) skippedGraphicChip = null
            }
        }

        val stepContext = FocusStepContext(
            currentPage = currentPage,
            safeMin = safeMin,
            safeMax = safeMax,
            isSessionScoped = isSessionScoped,
            activeLayout = activeLayout,
            safeActiveLine = safeActiveLine,
            focusLineCount = focusLineCount,
            zoomedPageHeightPx = zoomedPageHeightPx,
            lineTopPadPx = lineTopPadPx,
            minWindowPx = minWindowPx,
            maxWindowPx = maxWindowPx,
            maxPanX = maxPanX,
            maxCameraY = maxCameraY,
            viewingFigure = viewingFigure,
            selectionMode = selectionMode,
            hasPrevPage = hasPrevPage,
            hasNextPage = hasNextPage
        )
        val latestStepContext by rememberUpdatedState(stepContext)
        val latestCurrentPage by rememberUpdatedState(currentPage)
        val latestViewportHeightPx by rememberUpdatedState(viewportHeightPx)

        fun glideToY(
            targetY: Float,
            alignX: Float,
            targetLine: DetectedRegion?,
            skippedGraphic: DetectedRegion?,
            ctxMaxPanX: Float = maxPanX,
            ctxMaxCameraY: Float = maxCameraY,
            ctxViewingFigure: Boolean = viewingFigure
        ) {
            val safeViewportH = latestViewportHeightPx.coerceAtLeast(360f)
            val dist = abs(targetY - cameraY.value)
            val durationMs = (200 + (dist / safeViewportH * 140f).toInt()).coerceIn(200, 340)
            cameraGlideJob?.cancel()
            cameraGlideJob = coroutineScope.launch {
                launch {
                    cameraScaleImpulse.animateTo(0.988f, tween(70, easing = FastOutSlowInEasing))
                    cameraScaleImpulse.animateTo(1f, tween((durationMs - 60).coerceAtLeast(100), easing = CameraGlideEasing))
                }
                launch {
                    cameraX.animateTo(
                        targetValue = alignX.coerceIn(-ctxMaxPanX, ctxMaxPanX),
                        animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                    )
                }
                if (targetLine != null) {
                    if (!underlineReady) {
                        snapUnderlineToLine(targetLine)
                    } else {
                        launch {
                            underlineBottom.animateTo(
                                targetValue = targetLine.bottomNorm,
                                animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                            )
                        }
                        launch {
                            underlineLeft.animateTo(
                                targetValue = targetLine.leftNorm,
                                animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                            )
                        }
                        launch {
                            underlineWidth.animateTo(
                                targetValue = targetLine.widthNorm.coerceAtLeast(0.08f),
                                animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                            )
                        }
                    }
                }
                cameraY.animateTo(
                    targetValue = targetY.coerceIn(0f, ctxMaxCameraY),
                    animationSpec = tween(durationMillis = durationMs, easing = CameraGlideEasing)
                )
            }
            if (skippedGraphic != null) {
                showSkippedChip(skippedGraphic)
            } else if (!ctxViewingFigure) {
                skippedGraphicChip = null
            }
        }

        fun animateToPage(targetPage: Int, startAtBottom: Boolean) {
            if (pageTurnJob?.isActive == true) return
            val expectedFromPage = latestCurrentPage
            cameraGlideJob?.cancel()
            overscrollLeftPx = 0f
            overscrollRightPx = 0f
            pendingStartAtBottom = startAtBottom
            pendingPageEnterAnimation = true
            val sweepOut = if (startAtBottom) 56f else -56f
            pageTurnJob = coroutineScope.launch {
                var requestedChange = false
                try {
                    val s = launch { pageSweepY.animateTo(sweepOut, tween(150, easing = FastOutSlowInEasing)) }
                    val c = launch { cameraScaleImpulse.animateTo(0.97f, tween(150, easing = FastOutSlowInEasing)) }
                    pageAlpha.animateTo(0.55f, tween(150, easing = FastOutSlowInEasing))
                    s.join()
                    c.join()
                    requestedChange = true
                    onPageChanged(targetPage)
                    // Safety restore if parent keeps currentPage unchanged
                    delay(220)
                    if (latestCurrentPage == expectedFromPage) {
                        pendingStartAtBottom = false
                        pendingPageEnterAnimation = false
                        pageSweepY.snapTo(0f)
                        cameraScaleImpulse.snapTo(1f)
                        pageAlpha.animateTo(1f, tween(140, easing = FastOutSlowInEasing))
                    }
                } finally {
                    withContext(NonCancellable) {
                        if (!requestedChange || latestCurrentPage == expectedFromPage) {
                            pendingStartAtBottom = false
                            pendingPageEnterAnimation = false
                            pageSweepY.snapTo(0f)
                            cameraScaleImpulse.snapTo(1f)
                            pageAlpha.snapTo(1f)
                        }
                    }
                    pageTurnJob = null
                }
            }
        }

        /**
         * Single shared entry point used identically by both the Prev/Next line buttons
         * and the edge-swipe gesture so they always share exact state and behavior.
         */
        fun triggerLineStep(forward: Boolean) {
            val ctx = latestStepContext
            if (ctx.viewingFigure || ctx.selectionMode || pageTurnJob?.isActive == true) return
            overscrollLeftPx = 0f
            overscrollRightPx = 0f

            // Never prematurely skip a page while initial OCR sampling has produced 0 lines yet
            if (ctx.activeLayout.totalLines == 0 && ctx.activeLayout.status == OcrStatus.SAMPLING) {
                return
            }

            if (forward) {
                val decision = SmartJumpEngine.stepForward(
                    layout = ctx.activeLayout,
                    currentActiveLine = ctx.safeActiveLine,
                    focusLineCount = ctx.focusLineCount,
                    zoomedPageHeightPx = ctx.zoomedPageHeightPx,
                    topPadPx = ctx.lineTopPadPx,
                    minWindowPx = ctx.minWindowPx,
                    maxWindowPx = ctx.maxWindowPx
                )
                if (!decision.reachedPageEnd) {
                    val targetLine = ctx.activeLayout.textLines.getOrNull(decision.activeLineIndex)
                    val ctxLastBottom = ctx.activeLayout.textLines.lastOrNull()?.bottomNorm?.let { it * ctx.zoomedPageHeightPx } ?: ctx.zoomedPageHeightPx
                    val ctxLastTop = ctx.activeLayout.textLines.lastOrNull()?.topNorm?.let { it * ctx.zoomedPageHeightPx } ?: 0f
                    val nextMaxCameraY = maxOf(
                        (ctx.zoomedPageHeightPx - decision.windowHeightPx).coerceAtLeast(0f),
                        (ctxLastTop - ctx.lineTopPadPx).coerceAtLeast(0f),
                        (ctxLastBottom + ctx.lineTopPadPx - decision.windowHeightPx).coerceAtLeast(0f)
                    )
                    activeLineIndex = decision.activeLineIndex
                    anchoredLineCenterYNorm = targetLine?.centerYNorm ?: -1f
                    glideToY(
                        targetY = decision.targetCameraY,
                        alignX = ctx.maxPanX,
                        targetLine = targetLine,
                        skippedGraphic = decision.skippedGraphic,
                        ctxMaxPanX = ctx.maxPanX,
                        ctxMaxCameraY = nextMaxCameraY,
                        ctxViewingFigure = ctx.viewingFigure
                    )
                } else if (ctx.currentPage < ctx.safeMax) {
                    animateToPage(targetPage = ctx.currentPage + 1, startAtBottom = false)
                } else if (ctx.isSessionScoped) {
                    onReachSessionEnd()
                }
            } else {
                val decision = SmartJumpEngine.stepBackward(
                    layout = ctx.activeLayout,
                    currentActiveLine = ctx.safeActiveLine,
                    focusLineCount = ctx.focusLineCount,
                    zoomedPageHeightPx = ctx.zoomedPageHeightPx,
                    topPadPx = ctx.lineTopPadPx,
                    minWindowPx = ctx.minWindowPx,
                    maxWindowPx = ctx.maxWindowPx
                )
                if (!decision.reachedPageStart) {
                    val targetLine = ctx.activeLayout.textLines.getOrNull(decision.activeLineIndex)
                    val ctxLastBottom = ctx.activeLayout.textLines.lastOrNull()?.bottomNorm?.let { it * ctx.zoomedPageHeightPx } ?: ctx.zoomedPageHeightPx
                    val ctxLastTop = ctx.activeLayout.textLines.lastOrNull()?.topNorm?.let { it * ctx.zoomedPageHeightPx } ?: 0f
                    val nextMaxCameraY = maxOf(
                        (ctx.zoomedPageHeightPx - decision.windowHeightPx).coerceAtLeast(0f),
                        (ctxLastTop - ctx.lineTopPadPx).coerceAtLeast(0f),
                        (ctxLastBottom + ctx.lineTopPadPx - decision.windowHeightPx).coerceAtLeast(0f)
                    )
                    activeLineIndex = decision.activeLineIndex
                    anchoredLineCenterYNorm = targetLine?.centerYNorm ?: -1f
                    glideToY(
                        targetY = decision.targetCameraY,
                        alignX = -ctx.maxPanX,
                        targetLine = targetLine,
                        skippedGraphic = decision.skippedGraphic,
                        ctxMaxPanX = ctx.maxPanX,
                        ctxMaxCameraY = nextMaxCameraY,
                        ctxViewingFigure = ctx.viewingFigure
                    )
                } else if (ctx.hasPrevPage) {
                    animateToPage(
                        targetPage = (ctx.currentPage - 1).coerceAtLeast(ctx.safeMin),
                        startAtBottom = true
                    )
                }
            }
        }

        fun skipPrevPage() {
            if (viewingFigure || selectionMode || !hasPrevPage || pageTurnJob?.isActive == true) return
            animateToPage(targetPage = (currentPage - 1).coerceAtLeast(safeMin), startAtBottom = false)
        }

        fun skipNextPage() {
            if (viewingFigure || selectionMode || pageTurnJob?.isActive == true) return
            overscrollLeftPx = 0f
            overscrollRightPx = 0f
            if (currentPage < safeMax) {
                animateToPage(targetPage = currentPage + 1, startAtBottom = false)
            } else if (isSessionScoped) {
                onReachSessionEnd()
            }
        }

        fun skipNextSection() {
            if (viewingFigure || selectionMode || pageTurnJob?.isActive == true) return
            overscrollLeftPx = 0f
            overscrollRightPx = 0f
            val decision = SmartJumpEngine.skipToNextSection(
                layout = activeLayout,
                currentActiveLine = safeActiveLine,
                focusLineCount = focusLineCount,
                zoomedPageHeightPx = zoomedPageHeightPx,
                topPadPx = lineTopPadPx,
                minWindowPx = minWindowPx,
                maxWindowPx = maxWindowPx
            )
            if (decision != null) {
                val targetLine = activeLayout.textLines.getOrNull(decision.activeLineIndex)
                activeLineIndex = decision.activeLineIndex
                anchoredLineCenterYNorm = targetLine?.centerYNorm ?: -1f
                glideToY(
                    targetY = decision.targetCameraY,
                    alignX = maxPanX,
                    targetLine = targetLine,
                    skippedGraphic = decision.skippedGraphic,
                    ctxMaxCameraY = computeMaxCameraYForWindow(decision.windowHeightPx)
                )
            } else if (currentPage < safeMax || isSessionScoped) {
                skipNextPage()
            }
        }

        fun skipPrevSection() {
            if (viewingFigure || selectionMode || pageTurnJob?.isActive == true) return
            overscrollLeftPx = 0f
            overscrollRightPx = 0f
            val decision = SmartJumpEngine.skipToPrevSection(
                layout = activeLayout,
                currentActiveLine = safeActiveLine,
                focusLineCount = focusLineCount,
                zoomedPageHeightPx = zoomedPageHeightPx,
                topPadPx = lineTopPadPx,
                minWindowPx = minWindowPx,
                maxWindowPx = maxWindowPx
            )
            if (decision != null) {
                val targetLine = activeLayout.textLines.getOrNull(decision.activeLineIndex)
                activeLineIndex = decision.activeLineIndex
                anchoredLineCenterYNorm = targetLine?.centerYNorm ?: -1f
                glideToY(
                    targetY = decision.targetCameraY,
                    alignX = maxPanX,
                    targetLine = targetLine,
                    skippedGraphic = decision.skippedGraphic,
                    ctxMaxCameraY = computeMaxCameraYForWindow(decision.windowHeightPx)
                )
            } else if (hasPrevPage) {
                skipPrevPage()
            }
        }

        fun openSkippedGraphic(graphic: DetectedRegion) {
            savedCameraBeforeFigure = SavedReadingCamera(cameraX.value, cameraY.value, liveZoom)
            chipDismissJob?.cancel()
            viewingFigure = true
            liveZoom = 1.0f
            val centeredY = (graphic.centerYNorm * basePageHeightPx - viewportHeightPx * 0.28f)
                .coerceIn(0f, (basePageHeightPx - focusHeightPx).coerceAtLeast(0f))
            coroutineScope.launch {
                launch { cameraX.animateTo(0f, tween(340, easing = CameraGlideEasing)) }
                cameraY.animateTo(centeredY, tween(340, easing = CameraGlideEasing))
            }
        }

        fun resumeFromGraphic() {
            val saved = savedCameraBeforeFigure ?: run {
                viewingFigure = false
                return
            }
            viewingFigure = false
            skippedGraphicChip = null
            liveZoom = saved.zoom.coerceIn(FOCUS_ZOOM_MIN, FOCUS_ZOOM_MAX)
            coroutineScope.launch {
                launch { cameraX.animateTo(saved.cameraX, tween(340, easing = CameraGlideEasing)) }
                cameraY.animateTo(saved.cameraY, tween(340, easing = CameraGlideEasing))
            }
            savedCameraBeforeFigure = null
        }

        val pageTopPx = focusTopPx - cameraY.value + pageSweepY.value
        val viewportWidthDp = maxWidth
        val basePageHeightDp = with(density) { basePageHeightPx.toDp() }
        val focusTopDp = with(density) { focusTopPx.toDp() }
        val focusHeightDp = with(density) { focusHeightPx.toDp() }
        val focusBottomDp = with(density) { focusBottomPx.toDp() }
        val peekLineDp = with(density) { peekLinePx.toDp() }
        val deepBlurTopPx = focusBottomPx + peekLinePx
        val deepBlurTopDp = with(density) { deepBlurTopPx.toDp() }
        val deepBlurHeightDp = with(density) { (viewportHeightPx - deepBlurTopPx).coerceAtLeast(0f).toDp() }

        val effectiveBlurActive = blurUpcoming && !viewingFigure && !selectionMode

        fun handleSelectionTap(tapX: Float, tapY: Float, isRangeSelect: Boolean) {
            val xNorm = ((tapX - viewportWidthPx * 0.5f - cameraX.value) / (viewportWidthPx * effectiveScale)) + 0.5f
            val yNorm = (tapY - pageTopPx) / (basePageHeightPx * effectiveScale)
            val hitIdx = activeLayout.textLines.indexOfFirst { line ->
                line.text.isNotBlank() &&
                    yNorm in (line.topNorm - 0.008f)..(line.bottomNorm + 0.008f) &&
                    xNorm in (line.leftNorm - 0.03f)..(line.rightNorm + 0.03f)
            }.takeIf { it >= 0 }
                ?: activeLayout.textLines.indices
                    .filter { activeLayout.textLines[it].text.isNotBlank() }
                    .minByOrNull { idx -> abs(activeLayout.textLines[idx].centerYNorm - yNorm) }
                    ?.takeIf { abs(activeLayout.textLines[it].centerYNorm - yNorm) <= 0.04f }
                ?: return

            if (isRangeSelect && lastTappedLineIdx != null) {
                val a = minOf(lastTappedLineIdx!!, hitIdx)
                val b = maxOf(lastTappedLineIdx!!, hitIdx)
                selectedLineIndices = selectedLineIndices + (a..b).filter {
                    activeLayout.textLines[it].text.isNotBlank()
                }
            } else {
                selectedLineIndices = if (hitIdx in selectedLineIndices) {
                    selectedLineIndices - hitIdx
                } else {
                    selectedLineIndices + hitIdx
                }
            }
            lastTappedLineIdx = hitIdx
        }

        val selectedText = remember(selectedLineIndices, activeLayout.textLines) {
            selectedLineIndices.sorted()
                .mapNotNull { activeLayout.textLines.getOrNull(it)?.text?.takeIf(String::isNotBlank) }
                .joinToString("\n")
        }

        // Keep gesture detectors alive across camera frames, zoom changes, and OCR updates
        val latestGuideActive by rememberUpdatedState(guideActive)
        val latestViewingFigure by rememberUpdatedState(viewingFigure)
        val latestSelectionMode by rememberUpdatedState(selectionMode)
        val latestMaxPanX by rememberUpdatedState(maxPanX)
        val latestHasNextOnPage by rememberUpdatedState(hasNextOnPage)
        val latestHasNextPage by rememberUpdatedState(hasNextPage)
        val latestHasPrevOnPage by rememberUpdatedState(hasPrevOnPage)
        val latestHasPrevPage by rememberUpdatedState(hasPrevPage)
        val latestCommitZoom by rememberUpdatedState(::commitZoom)
        val latestOnHideChrome by rememberUpdatedState(onHideChrome)
        val latestOnToggleChrome by rememberUpdatedState(onToggleChrome)
        val latestOnZoomLevelChanged by rememberUpdatedState(onZoomLevelChanged)
        val latestHandleSelectionTap by rememberUpdatedState(::handleSelectionTap)
        val latestActiveLayout by rememberUpdatedState(activeLayout)
        val latestTriggerLineStep by rememberUpdatedState(::triggerLineStep)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var pastTouchSlop = false
                        var edgeStepFired = false
                        var dragAccumX = 0f
                        var dragAccumY = 0f
                        var zoomAccum = 1f
                        var gestureCameraX = cameraX.value
                        overscrollLeftPx = 0f
                        overscrollRightPx = 0f
                        overscrollResetJob?.cancel()

                        do {
                            val event = awaitPointerEvent()
                            val canceled = event.changes.any { it.isConsumed }
                            if (canceled || latestGuideActive || pageTurnJob?.isActive == true) {
                                gestureCameraX = cameraX.value
                                continue
                            }

                            val pressedChanges = event.changes.filter { it.pressed }
                            if (pressedChanges.isEmpty()) break

                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()

                            if (!pastTouchSlop) {
                                zoomAccum *= zoomChange
                                dragAccumX += panChange.x
                                dragAccumY += panChange.y
                                val touchSlop = viewConfiguration.touchSlop
                                val zoomMotion = abs(1f - zoomAccum) * 100f
                                if ((pressedChanges.size >= 2 && (abs(zoomChange - 1f) > 0.01f || zoomMotion > touchSlop)) ||
                                    abs(dragAccumX) > touchSlop ||
                                    abs(dragAccumY) > touchSlop
                                ) {
                                    pastTouchSlop = true
                                    gestureCameraX = cameraX.value
                                }
                            }

                            if (pastTouchSlop) {
                                if (pressedChanges.size >= 2 && abs(zoomChange - 1f) > 0.012f && !latestViewingFigure) {
                                    val next = (liveZoom * zoomChange).coerceIn(FOCUS_ZOOM_MIN, FOCUS_ZOOM_MAX)
                                    liveZoom = next
                                    latestOnZoomLevelChanged(next)
                                }

                                // Vertical scroll is disabled: single-finger horizontal pan + one-shot edge advance
                                if (!edgeStepFired && pressedChanges.size == 1 && abs(panChange.x) > 0.5f) {
                                    if (!latestSelectionMode) latestOnHideChrome()

                                    val curMaxPanX = latestMaxPanX
                                    val desiredX = gestureCameraX + panChange.x
                                    val nextX = desiredX.coerceIn(-curMaxPanX, curMaxPanX)
                                    gestureCameraX = nextX

                                    val overflowRight = if (curMaxPanX <= 1f) {
                                        (-panChange.x).coerceAtLeast(0f)
                                    } else {
                                        (-curMaxPanX - desiredX).coerceAtLeast(0f)
                                    }
                                    val overflowLeft = if (curMaxPanX <= 1f) {
                                        panChange.x.coerceAtLeast(0f)
                                    } else {
                                        (desiredX - curMaxPanX).coerceAtLeast(0f)
                                    }

                                    var triggered = false
                                    if (!latestViewingFigure && !latestSelectionMode) {
                                        val now = SystemClock.uptimeMillis()
                                        val cooldownReady = (now - lastEdgeStepAtMs) >= 380L
                                        val maxEventOverflow = edgeAdvanceThresholdPx * 0.65f

                                        if (panChange.x < 0f && overflowRight > 0f) {
                                            overscrollRightPx = 0f
                                            overscrollLeftPx += overflowRight.coerceAtMost(maxEventOverflow)
                                            if (cooldownReady &&
                                                overscrollLeftPx >= edgeAdvanceThresholdPx &&
                                                (latestHasNextOnPage || latestHasNextPage)
                                            ) {
                                                edgeStepFired = true
                                                triggered = true
                                                lastEdgeStepAtMs = now
                                                overscrollLeftPx = 0f
                                                overscrollRightPx = 0f
                                                latestTriggerLineStep(true)
                                            }
                                        } else if (panChange.x > 0f && overflowLeft > 0f) {
                                            overscrollLeftPx = 0f
                                            overscrollRightPx += overflowLeft.coerceAtMost(maxEventOverflow)
                                            if (cooldownReady &&
                                                overscrollRightPx >= edgeAdvanceThresholdPx &&
                                                (latestHasPrevOnPage || latestHasPrevPage)
                                            ) {
                                                edgeStepFired = true
                                                triggered = true
                                                lastEdgeStepAtMs = now
                                                overscrollLeftPx = 0f
                                                overscrollRightPx = 0f
                                                latestTriggerLineStep(false)
                                            }
                                        } else if (overflowRight == 0f && overflowLeft == 0f) {
                                            overscrollLeftPx = 0f
                                            overscrollRightPx = 0f
                                        }
                                    }

                                    if (!triggered) {
                                        coroutineScope.launch {
                                            cameraX.snapTo(nextX)
                                        }
                                    }
                                }

                                if (pressedChanges.size >= 2 || abs(panChange.x) > 0.5f) {
                                    event.changes.forEach { change ->
                                        if (change.positionChanged()) change.consume()
                                    }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        overscrollLeftPx = 0f
                        overscrollRightPx = 0f
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { offset ->
                            if (latestGuideActive) return@detectTapGestures
                            if (latestSelectionMode) {
                                latestHandleSelectionTap(offset.x, offset.y, false)
                            } else {
                                latestOnToggleChrome()
                            }
                        },
                        onLongPress = { offset ->
                            if (latestGuideActive) return@detectTapGestures
                            if (latestSelectionMode) {
                                latestHandleSelectionTap(offset.x, offset.y, true)
                            } else if (latestActiveLayout.hasSelectableText) {
                                selectionMode = true
                                latestHandleSelectionTap(offset.x, offset.y, false)
                            }
                        },
                        onDoubleTap = {
                            if (latestGuideActive || latestViewingFigure || latestSelectionMode) return@detectTapGestures
                            val next = when {
                                liveZoom < 1.45f -> 1.55f
                                liveZoom < 1.85f -> 2.00f
                                else -> 1.0f
                            }
                            latestCommitZoom(next)
                        }
                    )
                }
        ) {
            // 1. Sharp Base PDF Page Layer + Inline OCR Selection Wash (exact GPU transform sync)
            if (currentRendered != null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                            .size(width = viewportWidthDp, height = basePageHeightDp)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                scaleX = effectiveScale
                                scaleY = effectiveScale
                                translationX = cameraX.value
                                translationY = pageTopPx
                                alpha = pageAlpha.value
                            }
                    ) {
                        Image(
                            bitmap = currentRendered.imageBitmap,
                            contentDescription = "Focus Zoom PDF page $currentPage",
                            colorFilter = colorFilter,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Minimalist underline driven by the exact same cameraGlideJob coroutine as
                        // cameraY/cameraX so focus and underline always stay in lockstep on every frame.
                        if (!viewingFigure && !selectionMode && stateForPage == currentPage && underlineReady && activeLayout.textLines.isNotEmpty()) {
                            val underlineGapPx = with(density) { 1.5.dp.toPx() }
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        translationX = viewportWidthPx * underlineLeft.value
                                        translationY = basePageHeightPx * underlineBottom.value + underlineGapPx
                                    }
                                    .size(
                                        width = viewportWidthDp * underlineWidth.value.coerceAtLeast(0.08f),
                                        height = 2.4.dp
                                    )
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
                                    .testTag("focus_active_line_underline")
                            )
                        }

                        if (selectionMode && activeLayout.hasSelectableText) {
                            val washSelected = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                            val washUnselected = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                            activeLayout.textLines.forEachIndexed { idx, line ->
                                if (line.text.isNotBlank()) {
                                    val isSelected = idx in selectedLineIndices
                                    Box(
                                        modifier = Modifier
                                            .offset(
                                                x = viewportWidthDp * line.leftNorm,
                                                y = basePageHeightDp * line.topNorm
                                            )
                                            .size(
                                                width = (viewportWidthDp * line.widthNorm).coerceAtLeast(4.dp),
                                                height = (basePageHeightDp * line.heightNorm).coerceAtLeast(6.dp)
                                            )
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(if (isSelected) washSelected else washUnselected)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Rendering page $currentPage…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Softly Blurred & Frosted TOP (Passed) Zone
            if (effectiveBlurActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(focusTopDp)
                        .align(Alignment.TopCenter)
                        .clipToBounds()
                ) {
                    if (currentRendered != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(radius = 8.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Image(
                                bitmap = currentRendered.imageBitmap,
                                contentDescription = null,
                                colorFilter = colorFilter,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                    .size(width = viewportWidthDp, height = basePageHeightDp)
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                        scaleX = effectiveScale
                                        scaleY = effectiveScale
                                        translationX = cameraX.value
                                        translationY = pageTopPx
                                        alpha = pageAlpha.value
                                    }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        surfaceBackground.copy(alpha = 0.88f),
                                        surfaceBackground.copy(alpha = 0.44f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }

            // 3. Softly Revealed Exact 1-Line Preview Band below active sharp window
            if (effectiveBlurActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(peekLineDp)
                        .offset(y = focusBottomDp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    surfaceBackground.copy(alpha = 0.24f)
                                )
                            )
                        )
                )
            }

            // 4. Deeply Blurred & Frosted BOTTOM Zone below the revealed upcoming line
            if (effectiveBlurActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(deepBlurHeightDp)
                        .offset(y = deepBlurTopDp)
                        .clipToBounds()
                ) {
                    if (currentRendered != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(radius = 16.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Image(
                                bitmap = currentRendered.imageBitmap,
                                contentDescription = null,
                                colorFilter = colorFilter,
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                    .size(width = viewportWidthDp, height = basePageHeightDp)
                                    .graphicsLayer {
                                        transformOrigin = TransformOrigin(0.5f, 0f)
                                        scaleX = effectiveScale
                                        scaleY = effectiveScale
                                        translationX = cameraX.value
                                        translationY = pageTopPx - deepBlurTopPx
                                        alpha = pageAlpha.value
                                    }
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        surfaceBackground.copy(
                                            alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.30f else 0.72f
                                        ),
                                        surfaceBackground.copy(
                                            alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.66f else 0.88f
                                        ),
                                        surfaceBackground.copy(
                                            alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.90f else 0.97f
                                        )
                                    )
                                )
                            )
                    )
                }
            }

            // 5. Quiet Right-Edge Vertical Progress Track
            val lineRatio = if (totalLines > 1) {
                safeActiveLine.toFloat() / (totalLines - 1).coerceAtLeast(1)
            } else 0f
            if (!viewingFigure && !selectionMode && totalLines > 1) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = focusTopDp)
                        .padding(end = 8.dp)
                        .width(3.dp)
                        .height(focusHeightDp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((focusHeightDp * 0.18f).coerceAtLeast(18.dp))
                            .offset(y = (focusHeightDp * 0.82f) * lineRatio.coerceIn(0f, 1f))
                            .clip(RoundedCornerShape(99.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            // 6. Transient Feedback Toast (Copy / Save highlight)
            AnimatedVisibility(
                visible = actionFeedback != null,
                enter = fadeIn(tween(160)) + slideInVertically { -it / 2 },
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 72.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.onBackground,
                    shadowElevation = 6.dp
                ) {
                    Text(
                        text = actionFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }

            // 7. Subtle Skipped-Figure View / Resume Chip
            AnimatedVisibility(
                visible = (skippedGraphicChip != null || viewingFigure) && !selectionMode && !guideActive,
                enter = fadeIn(tween(180)) + slideInVertically { it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(
                        start = 16.dp,
                        bottom = if (chromeVisible) 406.dp else 28.dp
                    )
            ) {
                val graphic = skippedGraphicChip
                SkippedFigureChip(
                    isViewingImage = viewingFigure,
                    label = graphic?.label?.ifBlank { "figure" } ?: "figure",
                    onAction = {
                        if (viewingFigure) {
                            resumeFromGraphic()
                        } else if (graphic != null) {
                            openSkippedGraphic(graphic)
                        }
                    },
                    onDismiss = { skippedGraphicChip = null }
                )
            }

            // 8. Inline Full-OCR Text Selection Action Bar
            AnimatedVisibility(
                visible = selectionMode && !guideActive,
                enter = fadeIn(tween(180)) + slideInVertically { it / 3 },
                exit = fadeOut(tween(150)) + slideOutVertically { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 12.dp, end = 12.dp)
            ) {
                val selectableCount = activeLayout.textLines.count { it.text.isNotBlank() }
                OcrTextSelectionBar(
                    selectedCount = selectedLineIndices.size,
                    totalSelectableLines = selectableCount,
                    onSelectAll = {
                        selectedLineIndices = activeLayout.textLines.indices
                            .filter { activeLayout.textLines[it].text.isNotBlank() }
                            .toSet()
                    },
                    onCopy = {
                        if (selectedText.isNotEmpty()) {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cb?.setPrimaryClip(ClipData.newPlainText("Folio OCR Text", selectedText))
                            showToast("Copied to clipboard")
                        }
                    },
                    onHighlight = {
                        if (selectedText.isNotEmpty()) {
                            onSaveHighlight(currentPage, selectedText)
                            showToast("Saved to highlights")
                            selectionMode = false
                            selectedLineIndices = emptySet()
                        }
                    },
                    onDone = {
                        selectionMode = false
                        selectedLineIndices = emptySet()
                    }
                )
            }

            // 9. Focus Zoom Controls Card (hidden during selection mode & figure inspection)
            AnimatedVisibility(
                visible = chromeVisible && !selectionMode && !viewingFigure,
                enter = fadeIn(tween(180)) + slideInVertically { it / 3 },
                exit = fadeOut(tween(150)) + slideOutVertically { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 184.dp, start = 12.dp, end = 12.dp)
            ) {
                FocusZoomControlsCard(
                    currentPage = currentPage,
                    activeLineIndex = safeActiveLine,
                    focusLineCount = focusLineCount,
                    totalLines = totalLines,
                    hasPrev = hasPrevOnPage || hasPrevPage,
                    hasNext = hasNextOnPage || hasNextPage,
                    hasNextOnPage = hasNextOnPage,
                    hasPrevPage = hasPrevPage,
                    hasNextPage = hasNextPage,
                    hasPrevSection = hasPrevSection,
                    hasNextSection = hasNextSection,
                    isAtSessionEnd = isAtSessionEnd,
                    ocrStatus = activeLayout.status,
                    fullOcrEnabled = fullOcrEnabled,
                    hasSelectableText = activeLayout.hasSelectableText,
                    liveZoom = liveZoom,
                    blurUpcoming = blurUpcoming,
                    showZoomDrawer = showZoomDrawer,
                    guideActive = guideActive,
                    onPrev = { triggerLineStep(forward = false) },
                    onNext = { triggerLineStep(forward = true) },
                    onSkipPrevPage = ::skipPrevPage,
                    onSkipNextPage = ::skipNextPage,
                    onSkipPrevSection = ::skipPrevSection,
                    onSkipNextSection = ::skipNextSection,
                    onToggleZoomDrawer = { showZoomDrawer = !showZoomDrawer },
                    onZoomSliderChange = { liveZoom = it.coerceIn(FOCUS_ZOOM_MIN, FOCUS_ZOOM_MAX) },
                    onCommitZoom = ::commitZoom,
                    onFocusLineCountChanged = onFocusLineCountChanged,
                    onToggleBlurUpcoming = { onToggleBlurUpcoming(!blurUpcoming) },
                    onToggleFullOcr = onToggleFullOcr,
                    onEnterSelectionMode = {
                        selectionMode = true
                        showZoomDrawer = false
                        onHideChrome()
                    },
                    onRequestGuide = onRequestGuide
                )
            }
        }
    }
}

/**
 * Borderless interactive 3-step visual guide rendered ABOVE all Reader chrome so
 * Skip / Next tip buttons can never be covered or trapped behind bottom bars.
 */
@Composable
internal fun FocusZoomVisualGuideOverlay(
    visible: Boolean,
    step: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(180))
    ) {
        val infinite = rememberInfiniteTransition(label = "guide_pulse")
        val swipeShift by infinite.animateFloat(
            initialValue = 10f,
            targetValue = -10f,
            animationSpec = infiniteRepeatable(
                animation = tween(950, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "swipe_shift"
        )
        val scrimColor = Color.Black.copy(alpha = 0.54f)

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("focus_zoom_visual_guide")
        ) {
            val focusTopDp = maxHeight * FOCUS_TOP_RATIO
            val focusHeightDp = maxHeight * FOCUS_HEIGHT_RATIO
            val focusBottomDp = focusTopDp + focusHeightDp

            when (step) {
                0 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(focusTopDp)
                            .background(scrimColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(y = focusBottomDp)
                            .background(scrimColor)
                    )
                }
                1 -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scrimColor.copy(alpha = 0.44f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .offset(y = focusTopDp + (focusHeightDp / 2f) - 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.White,
                            shadowElevation = 6.dp,
                            modifier = Modifier.offset(x = swipeShift.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scrimColor)
                    )
                }
            }

            val cardModifier: Modifier = if (step == 0) {
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp, start = 20.dp, end = 20.dp)
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 72.dp, start = 20.dp, end = 20.dp)
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shadowElevation = 16.dp,
                border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                modifier = cardModifier
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Icon(
                                    imageVector = when (step) {
                                        0 -> Icons.Outlined.CenterFocusStrong
                                        1 -> Icons.Outlined.SwipeLeft
                                        else -> Icons.Outlined.ZoomIn
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(8.dp)
                                        .size(18.dp)
                                )
                            }
                            Text(
                                text = "SMART OCR · ${step + 1}/3",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(3) { idx ->
                                Box(
                                    modifier = Modifier
                                        .height(6.dp)
                                        .width(if (idx == step) 18.dp else 6.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(
                                            if (idx == step) MaterialTheme.colorScheme.primary
                                            else FolioTheme.extendedColors.hairline
                                        )
                                )
                            }
                        }
                    }

                    Text(
                        text = when (step) {
                            0 -> "2 lines in focus, active line underlined"
                            1 -> "One hides, one reveals every swipe"
                            else -> "Tune lines, zoom & Full OCR"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Text(
                        text = when (step) {
                            0 -> "By default, two lines stay sharp with the active line underlined (and the middle line underlined when viewing 3+ lines). One upcoming line peeks below."
                            1 -> "Keep scrolling left at the right edge to move smoothly to the next line without ever skipping bottom lines—only empty sections and diagrams are skipped."
                            else -> "Tap Lines or Zoom to show 1–5 lines in focus, or toggle Full OCR on any page to select, copy, and save highlights."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (step == 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GuideHintChip(
                                icon = Icons.Outlined.TouchApp,
                                text = "Tap = Bars",
                                modifier = Modifier.weight(1f)
                            )
                            GuideHintChip(
                                icon = Icons.Outlined.ZoomIn,
                                text = "2× Tap = Zoom",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("focus_guide_skip")
                        ) {
                            Text(
                                text = "Skip",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onNext,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("focus_guide_next")
                        ) {
                            Text(
                                text = if (step < 2) "Next tip" else "Got it — read",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideHintChip(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}
