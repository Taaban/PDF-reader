package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.InvertColors
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.HighlightEntity
import com.example.data.local.HighlightTone
import com.example.data.local.PageColorFilterMode
import com.example.data.local.ReaderMode
import com.example.data.local.ReflowFontChoice
import com.example.data.local.ReflowSurfaceTint
import com.example.pdf.ReflowBlock
import com.example.pdf.ReflowPageContent
import com.example.pdf.RenderedPdfPage
import com.example.ui.components.FolioEyebrow
import com.example.ui.components.FolioProgressBar
import com.example.ui.components.FolioSlenderScrubber
import com.example.ui.components.PageColorFilters
import com.example.ui.theme.EspressoBackground
import com.example.ui.theme.FolioTheme
import com.example.ui.theme.LoraFontFamily
import com.example.ui.theme.MonoDarkBackground
import com.example.ui.theme.MonoDarkInkPrimary
import com.example.ui.theme.MonoLightBackground
import com.example.ui.theme.MonoLightInkPrimary
import com.example.ui.theme.MutedInkPrimary
import com.example.ui.theme.ParchmentBackground
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.SoftCreamPrimary
import com.example.ui.theme.SoftStonePageBg
import com.example.ui.theme.SoftStonePageInk
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var chromeVisible by remember { mutableStateOf(true) }
    var showDisplaySheet by remember { mutableStateOf(false) }
    var showNotesSheet by remember { mutableStateOf(false) }
    var pendingHighlightBlock by remember { mutableStateOf<ReflowBlock?>(null) }
    var scrubPreviewPage by remember(state.currentPage) { mutableIntStateOf(state.currentPage) }
    var focusGuideVisible by remember { mutableStateOf(false) }
    var focusGuideStep by remember { mutableIntStateOf(0) }

    // Auto-launch visual guide once on first visit to Focus Zoom (never trapping Reader chrome)
    LaunchedEffect(state.readerMode, state.isLoading, state.preferences.hasSeenFocusZoomGuide) {
        if (!state.isLoading && state.readerMode == ReaderMode.SCAN_ZOOM && !state.preferences.hasSeenFocusZoomGuide) {
            focusGuideStep = 0
            focusGuideVisible = true
            chromeVisible = false
        }
    }

    val isCurrentBookmarked = remember(state.bookmarks, state.currentPage) {
        state.bookmarks.any { it.pageNumber == state.currentPage }
    }

    val surfaceBg: Color = when {
        (state.readerMode == ReaderMode.PAGE || state.readerMode == ReaderMode.SCAN_ZOOM) &&
            state.preferences.pageColorFilter == PageColorFilterMode.WARM_INVERT -> EspressoBackground
        (state.readerMode == ReaderMode.PAGE || state.readerMode == ReaderMode.SCAN_ZOOM) &&
            state.preferences.pageColorFilter == PageColorFilterMode.MONO_INVERT -> MonoDarkBackground
        state.readerMode == ReaderMode.REFLOW -> when (state.preferences.reflowSurfaceTint) {
            ReflowSurfaceTint.AUTO -> MaterialTheme.colorScheme.background
            ReflowSurfaceTint.PARCHMENT -> ParchmentBackground
            ReflowSurfaceTint.PURE_GREY -> MonoLightBackground
            ReflowSurfaceTint.STONE -> SoftStonePageBg
            ReflowSurfaceTint.GRAPHITE -> MonoDarkBackground
            ReflowSurfaceTint.NIGHT -> EspressoBackground
        }
        else -> MaterialTheme.colorScheme.background
    }

    val reflowInkColor: Color = when (state.preferences.reflowSurfaceTint) {
        ReflowSurfaceTint.AUTO -> MaterialTheme.colorScheme.onBackground
        ReflowSurfaceTint.PARCHMENT -> MutedInkPrimary
        ReflowSurfaceTint.PURE_GREY -> MonoLightInkPrimary
        ReflowSurfaceTint.STONE -> SoftStonePageInk
        ReflowSurfaceTint.GRAPHITE -> MonoDarkInkPrimary
        ReflowSurfaceTint.NIGHT -> SoftCreamPrimary
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceBg)
    ) {
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Opening PDF…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            state.errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.errorMessage ?: "Unable to open PDF",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onBack) { Text("Back to library") }
                    }
                }
            }
            else -> {
                when (state.readerMode) {
                    ReaderMode.PAGE -> {
                        PdfPageViewer(
                            totalPages = state.totalPages,
                            minPage = state.minAccessiblePage,
                            maxPage = state.maxAccessiblePage,
                            isSessionScoped = state.isSessionScoped,
                            onReachSessionEnd = viewModel::requestFinishOrAdvancePastEnd,
                            currentPage = state.currentPage,
                            defaultAspectRatio = state.defaultAspectRatio,
                            renderedPages = state.renderedPages,
                            colorFilterMode = state.preferences.pageColorFilter,
                            verticalScroll = state.preferences.continuousVerticalScroll,
                            onPageChanged = viewModel::onPageChanged,
                            onToggleChrome = { chromeVisible = !chromeVisible },
                            onHideChrome = { if (chromeVisible) chromeVisible = false }
                        )
                    }
                    ReaderMode.SCAN_ZOOM -> {
                        FocusZoomViewer(
                            totalPages = state.totalPages,
                            minPage = state.minAccessiblePage,
                            maxPage = state.maxAccessiblePage,
                            isSessionScoped = state.isSessionScoped,
                            onReachSessionEnd = viewModel::requestFinishOrAdvancePastEnd,
                            currentPage = state.currentPage,
                            defaultAspectRatio = state.defaultAspectRatio,
                            renderedPages = state.renderedPages,
                            pageLayouts = state.pageLayouts,
                            fullOcrPages = state.fullOcrPages,
                            colorFilterMode = state.preferences.pageColorFilter,
                            zoomLevel = state.preferences.scanZoomLevel,
                            blurUpcoming = state.preferences.focusZoomBlurUpcoming,
                            focusLineCount = state.preferences.focusZoomLineCount,
                            surfaceBackground = surfaceBg,
                            chromeVisible = chromeVisible,
                            guideActive = focusGuideVisible,
                            onRequestGuide = {
                                focusGuideStep = 0
                                focusGuideVisible = true
                                chromeVisible = false
                            },
                            onToggleFullOcr = viewModel::toggleFullOcrForCurrentPage,
                            onSaveHighlight = { page, snippet -> viewModel.saveOcrHighlight(page, snippet) },
                            onZoomLevelChanged = viewModel::setScanZoomLevel,
                            onToggleBlurUpcoming = viewModel::setFocusZoomBlurUpcoming,
                            onFocusLineCountChanged = viewModel::setFocusZoomLineCount,
                            onPageChanged = viewModel::onPageChanged,
                            onToggleChrome = { chromeVisible = !chromeVisible },
                            onHideChrome = { if (chromeVisible) chromeVisible = false }
                        )
                    }
                    ReaderMode.REFLOW -> {
                        ReflowReaderViewer(
                            totalPages = state.totalPages,
                            minPage = state.minAccessiblePage,
                            maxPage = state.maxAccessiblePage,
                            isSessionScoped = state.isSessionScoped,
                            hasMorePagesAfterSession = state.hasMorePagesAfterSession,
                            onReachSessionEnd = viewModel::requestFinishOrAdvancePastEnd,
                            onKeepReading = viewModel::keepReadingBeyondSession,
                            currentPage = state.currentPage,
                            reflowPages = state.reflowPages,
                            loadingPages = state.loadingReflowPages,
                            highlights = state.highlights,
                            fontChoice = state.preferences.reflowFont,
                            fontSizeSp = state.preferences.reflowFontSizeSp,
                            lineHeightMultiplier = state.preferences.reflowLineHeightMultiplier,
                            horizontalMarginDp = state.preferences.reflowMarginWidth.horizontalPaddingDp,
                            inkColor = reflowInkColor,
                            onPageChanged = viewModel::onPageChanged,
                            onToggleChrome = { chromeVisible = !chromeVisible },
                            onHideChrome = { if (chromeVisible) chromeVisible = false },
                            onSwitchToPageView = { viewModel.switchReaderMode(ReaderMode.PAGE) },
                            onSwitchToFocusZoom = { viewModel.switchReaderMode(ReaderMode.SCAN_ZOOM) },
                            onParagraphLongPress = { block -> pendingHighlightBlock = block }
                        )
                    }
                }

                // Ultra-thin, quiet ambient progress line when chrome is hidden
                if (!chromeVisible) {
                    val fullProgress = (state.currentPage.toFloat() / state.totalPages.coerceAtLeast(1)).coerceIn(0f, 1f)
                    FolioProgressBar(
                        progress = fullProgress,
                        height = 1.5.dp,
                        trackColor = Color.Transparent,
                        fillColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                    )
                }

                // Gentle Session Complete pill
                AnimatedVisibility(
                    visible = state.sessionJustCompletedBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 68.dp, start = 20.dp, end = 20.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = FolioTheme.extendedColors.sageSoft,
                        border = BorderStroke(1.dp, FolioTheme.extendedColors.sage.copy(alpha = 0.4f)),
                        modifier = Modifier.clickable { viewModel.dismissSessionBanner() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = state.sessionJustCompletedBanner ?: "",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelSmall,
                                color = FolioTheme.extendedColors.sage
                            )
                        }
                    }
                }

                // Floating Pill Top Chrome
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.95f),
                        shadowElevation = 6.dp,
                        border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("reader_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                val sessionBadge = when {
                                    state.isSessionScoped ->
                                        "Today's session · p.${state.minAccessiblePage}–${state.maxAccessiblePage}"
                                    state.activeSession != null ->
                                        "Session ${state.activeSession!!.sessionNumber} · p.${state.activeSession!!.startPage}–${state.activeSession!!.endPage}"
                                    else -> "Full document"
                                }
                                Text(
                                    text = sessionBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Page ${state.currentPage} of ${state.totalPages}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            // Descriptive Bookmark chip on top bar
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isCurrentBookmarked) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    0.75.dp,
                                    if (isCurrentBookmarked) MaterialTheme.colorScheme.primary else FolioTheme.extendedColors.hairline
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { viewModel.toggleCurrentPageBookmark() }
                                    .padding(end = 6.dp)
                                    .testTag("reader_bookmark_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = if (isCurrentBookmarked) "Remove bookmark" else "Bookmark page",
                                        modifier = Modifier.size(16.dp),
                                        tint = if (isCurrentBookmarked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isCurrentBookmarked) "Saved" else "Save",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isCurrentBookmarked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Floating Rounded Bottom Dock with Prominent Reader Mode Toggle
                AnimatedVisibility(
                    visible = chromeVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.96f),
                        shadowElevation = 8.dp,
                        border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            // Subtle page number + ultra-slim hairline scrubber
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val clampedPreview = scrubPreviewPage.coerceIn(
                                    state.minAccessiblePage,
                                    state.maxAccessiblePage
                                )
                                Text(
                                    text = "$clampedPreview",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FolioSlenderScrubber(
                                    currentPage = state.currentPage,
                                    totalPages = state.maxAccessiblePage,
                                    minPage = state.minAccessiblePage,
                                    onPagePreview = { scrubPreviewPage = it },
                                    onPageCommit = { committed ->
                                        scrubPreviewPage = committed
                                        viewModel.onPageChanged(committed)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reader_page_scrubber")
                                )
                                Text(
                                    text = "${state.maxAccessiblePage}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Prominent 3-mode selector pill (Page · Reflow · Focus Zoom) saved per PDF
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(0.75.dp, FolioTheme.extendedColors.hairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    listOf(
                                        Triple(ReaderMode.PAGE, "Page", Icons.Outlined.MenuBook),
                                        Triple(ReaderMode.REFLOW, "Reflow", Icons.Outlined.TextFields),
                                        Triple(ReaderMode.SCAN_ZOOM, "Focus Zoom", Icons.Outlined.CenterFocusStrong)
                                    ).forEach { (mode, label, icon) ->
                                        val selected = state.readerMode == mode
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            modifier = Modifier
                                                .weight(1f)
                                                .minimumInteractiveComponentSize()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(9.dp))
                                                .clickable { viewModel.switchReaderMode(mode) }
                                                .testTag("reader_mode_${mode.name.lowercase()}")
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.Center,
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = icon,
                                                    contentDescription = label,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    }
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Descriptive secondary controls row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isInverted = state.preferences.pageColorFilter == PageColorFilterMode.WARM_INVERT ||
                                    state.preferences.pageColorFilter == PageColorFilterMode.MONO_INVERT
                                BottomDockAction(
                                    icon = Icons.Outlined.InvertColors,
                                    label = when (state.preferences.pageColorFilter) {
                                        PageColorFilterMode.NORMAL -> "Invert"
                                        PageColorFilterMode.WARM_INVERT -> "Warm"
                                        PageColorFilterMode.MONO_INVERT -> "Dark"
                                        PageColorFilterMode.SEPIA_DIM -> "Sepia"
                                    },
                                    active = isInverted || state.preferences.pageColorFilter == PageColorFilterMode.SEPIA_DIM,
                                    onClick = { viewModel.cycleInvertFilter() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reader_invert_toggle")
                                )

                                BottomDockAction(
                                    icon = Icons.Outlined.Coffee,
                                    label = "Break",
                                    active = false,
                                    onClick = { viewModel.startManualBreak() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reader_break_button")
                                )

                                BottomDockAction(
                                    icon = Icons.Outlined.Bookmarks,
                                    label = "Notes",
                                    active = false,
                                    onClick = { showNotesSheet = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reader_notes_button")
                                )

                                BottomDockAction(
                                    icon = Icons.Outlined.Tune,
                                    label = "Style",
                                    active = false,
                                    onClick = { showDisplaySheet = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("reader_display_button")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top-most layer: Focus Zoom visual guide (always above top/bottom chrome)
        FocusZoomVisualGuideOverlay(
            visible = state.readerMode == ReaderMode.SCAN_ZOOM && focusGuideVisible,
            step = focusGuideStep,
            onNext = {
                if (focusGuideStep < 2) {
                    val nextStep = focusGuideStep + 1
                    focusGuideStep = nextStep
                    if (nextStep == 2) chromeVisible = true
                } else {
                    focusGuideVisible = false
                    viewModel.markFocusZoomGuideSeen()
                }
            },
            onSkip = {
                focusGuideVisible = false
                chromeVisible = true
                viewModel.markFocusZoomGuideSeen()
            }
        )

        if (state.sessionCompleteOverlayVisible && state.lockedSession != null) {
            val locked = state.lockedSession!!
            SessionCompleteOverlay(
                sessionNumber = locked.sessionNumber,
                startPage = state.minAccessiblePage,
                endPage = state.maxAccessiblePage,
                hasMorePages = state.hasMorePagesAfterSession,
                onFinishSession = onBack,
                onKeepReading = viewModel::keepReadingBeyondSession,
                onStayOnPage = viewModel::dismissSessionCompleteOverlay,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (state.breakTimer.isVisible) {
            BreakIntermissionOverlay(
                state = state.breakTimer,
                onTogglePause = viewModel::toggleBreakPause,
                onExtendOneMinute = viewModel::extendBreakByOneMinute,
                onDismiss = viewModel::dismissBreakTimer
            )
        }
    }

    if (showDisplaySheet) {
        ReaderDisplaySheet(
            readerMode = state.readerMode,
            currentPage = state.currentPage,
            totalPages = state.totalPages,
            preferences = state.preferences,
            onJumpToPage = viewModel::onPageChanged,
            onStartCustomBreak = { mins -> viewModel.startManualBreak(mins) },
            onSwitchReaderMode = viewModel::switchReaderMode,
            onColorFilterSelected = viewModel::setPageColorFilter,
            onVerticalScrollChanged = viewModel::setContinuousVertical,
            onScanZoomLevelChanged = viewModel::setScanZoomLevel,
            onFocusZoomBlurChanged = viewModel::setFocusZoomBlurUpcoming,
            onReplayFocusZoomGuide = {
                showDisplaySheet = false
                focusGuideStep = 0
                focusGuideVisible = true
                chromeVisible = false
            },
            onReflowFontSelected = viewModel::setReflowFont,
            onReflowFontSizeChanged = viewModel::setReflowFontSize,
            onReflowLineHeightChanged = viewModel::setReflowLineHeight,
            onReflowMarginSelected = viewModel::setReflowMarginWidth,
            onReflowTintSelected = viewModel::setReflowSurfaceTint,
            onDismiss = { showDisplaySheet = false }
        )
    }

    if (showNotesSheet) {
        SavedNotesSheet(
            currentPage = state.currentPage,
            bookmarks = state.bookmarks,
            highlights = state.highlights,
            onJumpToPage = viewModel::onPageChanged,
            onSaveBookmarkNote = viewModel::saveBookmarkNote,
            onDeleteBookmark = viewModel::deleteBookmark,
            onDeleteHighlight = viewModel::deleteHighlight,
            onDismiss = { showNotesSheet = false }
        )
    }

    pendingHighlightBlock?.let { block ->
        HighlightPickerDialog(
            snippet = block.text,
            onConfirm = { tone, note ->
                viewModel.addHighlight(block.pageNumber, block.text, tone, note)
                pendingHighlightBlock = null
            },
            onDismiss = { pendingHighlightBlock = null }
        )
    }
}

@Composable
private fun BottomDockAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp),
            tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun PdfPageViewer(
    totalPages: Int,
    minPage: Int = 1,
    maxPage: Int = totalPages,
    isSessionScoped: Boolean = false,
    onReachSessionEnd: () -> Unit = {},
    currentPage: Int,
    defaultAspectRatio: Float,
    renderedPages: Map<Int, RenderedPdfPage>,
    colorFilterMode: PageColorFilterMode,
    verticalScroll: Boolean,
    onPageChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
    onHideChrome: () -> Unit
) {
    val colorFilter = remember(colorFilterMode) { PageColorFilters.forMode(colorFilterMode) }
    val safeTotal = totalPages.coerceAtLeast(1)
    val safeMin = minPage.coerceIn(1, safeTotal)
    val safeMax = maxPage.coerceIn(safeMin, safeTotal)
    val pageCount = (safeMax - safeMin + 1).coerceAtLeast(1)

    if (verticalScroll) {
        val initialIdx = (currentPage - safeMin).coerceIn(0, pageCount - 1)
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIdx)

        LaunchedEffect(currentPage, safeMin, safeMax) {
            val targetIdx = (currentPage - safeMin).coerceIn(0, pageCount - 1)
            if (listState.firstVisibleItemIndex != targetIdx && !listState.isScrollInProgress) {
                listState.scrollToItem(targetIdx)
            }
        }
        LaunchedEffect(listState) {
            snapshotFlow { listState.isScrollInProgress }
                .distinctUntilChanged()
                .collect { scrolling -> if (scrolling) onHideChrome() }
        }
        LaunchedEffect(listState, safeMin, safeMax) {
            snapshotFlow { (safeMin + listState.firstVisibleItemIndex).coerceIn(safeMin, safeMax) }
                .distinctUntilChanged()
                .collect { page -> onPageChanged(page) }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 64.dp, bottom = 104.dp, start = 8.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(count = pageCount, key = { safeMin + it }, contentType = { "pdf_page" }) { idx ->
                val pageNum = safeMin + idx
                val rendered = renderedPages[pageNum]
                PdfPageSurface(
                    pageNumber = pageNum,
                    rendered = rendered,
                    fallbackAspectRatio = defaultAspectRatio,
                    colorFilter = colorFilter,
                    onTap = onToggleChrome,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (isSessionScoped) {
                item(key = "session_end_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Button(
                            onClick = onReachSessionEnd,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("page_mode_finish_session_button")
                        ) {
                            Text("Finish today's session")
                        }
                    }
                }
            }
        }
    } else {
        val pagerState = rememberPagerState(
            initialPage = (currentPage - safeMin).coerceIn(0, pageCount - 1),
            pageCount = { pageCount }
        )
        LaunchedEffect(currentPage, safeMin, safeMax) {
            val targetIdx = (currentPage - safeMin).coerceIn(0, pageCount - 1)
            if (pagerState.currentPage != targetIdx && !pagerState.isScrollInProgress) {
                pagerState.scrollToPage(targetIdx)
            }
        }
        LaunchedEffect(pagerState) {
            snapshotFlow { pagerState.isScrollInProgress }
                .distinctUntilChanged()
                .collect { scrolling -> if (scrolling) onHideChrome() }
        }
        LaunchedEffect(pagerState, safeMin, safeMax) {
            snapshotFlow { (safeMin + pagerState.settledPage).coerceIn(safeMin, safeMax) }
                .distinctUntilChanged()
                .collect { page -> onPageChanged(page) }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { safeMin + it },
            modifier = Modifier.fillMaxSize()
        ) { pageIndex ->
            val pageNum = safeMin + pageIndex
            val rendered = renderedPages[pageNum]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 64.dp),
                contentAlignment = Alignment.Center
            ) {
                PdfPageSurface(
                    pageNumber = pageNum,
                    rendered = rendered,
                    fallbackAspectRatio = defaultAspectRatio,
                    colorFilter = colorFilter,
                    onTap = onToggleChrome,
                    modifier = Modifier.fillMaxSize()
                )
                if (isSessionScoped && pageNum == safeMax) {
                    Surface(
                        onClick = onReachSessionEnd,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .height(48.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("page_mode_finish_session_chip")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Finish today's session",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageSurface(
    pageNumber: Int,
    rendered: RenderedPdfPage?,
    fallbackAspectRatio: Float,
    colorFilter: ColorFilter?,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember(pageNumber) { mutableFloatStateOf(1f) }
    var offset by remember(pageNumber) { mutableStateOf(Offset.Zero) }
    val aspect = rendered?.aspectRatio ?: fallbackAspectRatio

    Box(
        modifier = modifier
            .then(if (modifier == Modifier) Modifier else Modifier)
            .clip(RoundedCornerShape(6.dp))
            .background(FolioTheme.extendedColors.cardBackground.copy(alpha = 0.25f))
            .pointerInput(pageNumber) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2f
                        }
                    }
                )
            }
            .pointerInput(pageNumber, scale > 1.05f) {
                if (scale > 1.05f) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 3f)
                        scale = nextScale
                        offset = if (nextScale > 1.05f) offset + pan else Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (rendered != null) {
            Image(
                bitmap = rendered.imageBitmap,
                contentDescription = "PDF page $pageNumber",
                colorFilter = colorFilter,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        } else {
            // Exact aspect-ratio placeholder prevents scroll jumping when the page loads
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Page $pageNumber",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                )
            }
        }
    }
}

private sealed interface ReflowRow {
    val key: String
    val pageNumber: Int

    data class PageHeader(val page: Int, val total: Int) : ReflowRow {
        override val key: String = "hdr_$page"
        override val pageNumber: Int = page
    }

    data class Loading(val page: Int) : ReflowRow {
        override val key: String = "load_$page"
        override val pageNumber: Int = page
    }

    data class NoText(val page: Int) : ReflowRow {
        override val key: String = "notext_$page"
        override val pageNumber: Int = page
    }

    data class TextBlock(val block: ReflowBlock, val highlightTone: HighlightTone?) : ReflowRow {
        override val key: String = block.id
        override val pageNumber: Int = block.pageNumber
    }
}

/**
 * Flattened LazyColumn reflow reader: every paragraph is an individual recycled item
 * with stable keys and contentType for zero-jank scrolling.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReflowReaderViewer(
    totalPages: Int,
    minPage: Int = 1,
    maxPage: Int = totalPages,
    isSessionScoped: Boolean = false,
    hasMorePagesAfterSession: Boolean = false,
    onReachSessionEnd: () -> Unit = {},
    onKeepReading: () -> Unit = {},
    currentPage: Int,
    reflowPages: Map<Int, ReflowPageContent>,
    loadingPages: Set<Int>,
    highlights: List<HighlightEntity>,
    fontChoice: ReflowFontChoice,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    horizontalMarginDp: Int,
    inkColor: Color,
    onPageChanged: (Int) -> Unit,
    onToggleChrome: () -> Unit,
    onHideChrome: () -> Unit,
    onSwitchToPageView: () -> Unit,
    onSwitchToFocusZoom: () -> Unit,
    onParagraphLongPress: (ReflowBlock) -> Unit
) {
    val safeTotal = totalPages.coerceAtLeast(1)
    val safeMin = minPage.coerceIn(1, safeTotal)
    val safeMax = maxPage.coerceIn(safeMin, safeTotal)
    val fontFamily = remember(fontChoice) {
        if (fontChoice == ReflowFontChoice.SERIF) LoraFontFamily else PlusJakartaSansFontFamily
    }
    val highlightsMap = remember(highlights) {
        highlights.groupBy { it.pageNumber }
            .mapValues { (_, list) ->
                list.associateBy(
                    keySelector = { it.textSnippet },
                    valueTransform = { hl ->
                        runCatching { HighlightTone.valueOf(hl.tone) }.getOrDefault(HighlightTone.HONEY)
                    }
                )
            }
    }

    // Flatten into lightweight rows so Compose only measures visible paragraphs
    val rows = remember(safeMin, safeMax, safeTotal, reflowPages, loadingPages, highlightsMap) {
        buildList {
            for (pageNum in safeMin..safeMax) {
                add(ReflowRow.PageHeader(pageNum, safeTotal))
                val content = reflowPages[pageNum]
                when {
                    content == null || loadingPages.contains(pageNum) -> add(ReflowRow.Loading(pageNum))
                    !content.hasExtractableText -> add(ReflowRow.NoText(pageNum))
                    else -> {
                        val pageHl = highlightsMap[pageNum].orEmpty()
                        content.blocks.forEach { block ->
                            add(ReflowRow.TextBlock(block, pageHl[block.text.trim()]))
                        }
                    }
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val targetIdx = rows.indexOfFirst { it is ReflowRow.PageHeader && it.page == currentPage }
        if (targetIdx > 0) listState.scrollToItem(targetIdx)
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling -> if (scrolling) onHideChrome() }
    }

    LaunchedEffect(listState, rows) {
        snapshotFlow {
            val idx = listState.firstVisibleItemIndex.coerceIn(0, (rows.size - 1).coerceAtLeast(0))
            rows.getOrNull(idx)?.pageNumber ?: 1
        }
            .distinctUntilChanged()
            .collect { page -> onPageChanged(page) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleChrome
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                top = 76.dp,
                bottom = 128.dp,
                start = horizontalMarginDp.dp,
                end = horizontalMarginDp.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = rows,
                key = { it.key },
                contentType = { row ->
                    when (row) {
                        is ReflowRow.PageHeader -> "header"
                        is ReflowRow.Loading -> "loading"
                        is ReflowRow.NoText -> "no_text"
                        is ReflowRow.TextBlock -> if (row.block.isHeading) "heading" else "body"
                    }
                }
            ) { row ->
                when (row) {
                    is ReflowRow.PageHeader -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = if (row.page == 1) 4.dp else 20.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(0.75.dp)
                                    .background(FolioTheme.extendedColors.hairline)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            FolioEyebrow(
                                text = "Page ${row.page} of ${row.total}",
                                color = inkColor.copy(alpha = 0.48f)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(0.75.dp)
                                    .background(FolioTheme.extendedColors.hairline)
                            )
                        }
                    }
                    is ReflowRow.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Reflowing page ${row.page}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = inkColor.copy(alpha = 0.48f)
                            )
                        }
                    }
                    is ReflowRow.NoText -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, FolioTheme.extendedColors.hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "No embedded text on page ${row.page}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = inkColor
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "This page may be a scanned image or diagram.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = inkColor.copy(alpha = 0.7f),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = onSwitchToFocusZoom) {
                                        Text("Try Focus Zoom")
                                    }
                                    TextButton(onClick = onSwitchToPageView) {
                                        Text("Page View")
                                    }
                                }
                            }
                        }
                    }
                    is ReflowRow.TextBlock -> {
                        val bg = row.highlightTone?.let { FolioTheme.extendedColors.highlightColor(it) }
                            ?: Color.Transparent
                        Text(
                            text = row.block.text,
                            fontFamily = fontFamily,
                            fontSize = if (row.block.isHeading) (fontSizeSp + 4f).sp else fontSizeSp.sp,
                            lineHeight = if (row.block.isHeading) {
                                ((fontSizeSp + 4f) * 1.3f).sp
                            } else {
                                (fontSizeSp * lineHeightMultiplier).sp
                            },
                            fontWeight = if (row.block.isHeading) FontWeight.SemiBold else FontWeight.Normal,
                            color = inkColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onToggleChrome,
                                    onLongClick = { onParagraphLongPress(row.block) }
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (isSessionScoped) {
                item(key = "reflow_session_end_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onReachSessionEnd,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("reflow_finish_session_button")
                        ) {
                            Text("Finish today's session")
                        }
                        if (hasMorePagesAfterSession) {
                            TextButton(
                                onClick = onKeepReading,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("reflow_keep_reading_button")
                            ) {
                                Text("Keep reading")
                            }
                        }
                    }
                }
            } else if (safeMax > safeMin) {
                item(key = "reflow_end_footer") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        TextButton(
                            onClick = {
                                coroutineScope.launch { listState.animateScrollToItem(0) }
                            }
                        ) {
                            Text("Back to page $safeMin")
                        }
                    }
                }
            }
        }
    }
}
