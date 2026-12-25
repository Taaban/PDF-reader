package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.FolioRepository
import com.example.data.local.BookEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.BreakTriggerType
import com.example.data.local.HighlightEntity
import com.example.data.local.HighlightTone
import com.example.data.local.PageColorFilterMode
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReaderMode
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReflowFontChoice
import com.example.data.local.ReflowMarginWidth
import com.example.data.local.ReflowSurfaceTint
import com.example.data.local.StudySessionEntity
import androidx.compose.ui.graphics.asAndroidBitmap
import com.example.pdf.OcrStatus
import com.example.pdf.PageLayoutAnalyzer
import com.example.pdf.PageLayoutMap
import com.example.pdf.PdfPageCache
import com.example.pdf.ReflowPageContent
import com.example.pdf.ReflowTextExtractor
import com.example.pdf.RenderedPdfPage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class BreakTimerState(
    val isVisible: Boolean = false,
    val totalSeconds: Int = 300,
    val remainingSeconds: Int = 300,
    val isPaused: Boolean = false,
    val isFinished: Boolean = false,
    val reasonText: String = ""
)

data class ReaderUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val book: BookEntity? = null,
    val sessions: List<StudySessionEntity> = emptyList(),
    val activeSession: StudySessionEntity? = null,
    val bookmarks: List<BookmarkEntity> = emptyList(),
    val highlights: List<HighlightEntity> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val defaultAspectRatio: Float = 0.707f,
    val readerMode: ReaderMode = ReaderMode.PAGE,
    val preferences: ReaderPreferences = ReaderPreferences(),
    val renderedPages: Map<Int, RenderedPdfPage> = emptyMap(),
    val pageLayouts: Map<Int, PageLayoutMap> = emptyMap(),
    val fullOcrPages: Set<Int> = emptySet(),
    val reflowPages: Map<Int, ReflowPageContent> = emptyMap(),
    val loadingReflowPages: Set<Int> = emptySet(),
    val residentWindowPages: Set<Int> = emptySet(),
    val breakTimer: BreakTimerState = BreakTimerState(),
    val sessionJustCompletedBanner: String? = null,
    val lockedSession: StudySessionEntity? = null,
    val unlockedBeyondSession: Boolean = false,
    val sessionCompleteOverlayVisible: Boolean = false,
    val pagesReadSinceBreak: Int = 0
) {
    val isSessionScoped: Boolean
        get() = lockedSession != null && !unlockedBeyondSession

    val minAccessiblePage: Int
        get() = if (isSessionScoped) {
            lockedSession!!.startPage.coerceIn(1, totalPages.coerceAtLeast(1))
        } else 1

    val maxAccessiblePage: Int
        get() = if (isSessionScoped) {
            lockedSession!!.endPage.coerceIn(minAccessiblePage, totalPages.coerceAtLeast(1))
        } else totalPages.coerceAtLeast(1)

    val hasMorePagesAfterSession: Boolean
        get() = lockedSession != null && lockedSession.endPage < totalPages
}

class ReaderViewModel(
    private val bookId: Long,
    private val startPageOverride: Int,
    private val sessionIdOverride: Long = -1L,
    private val repository: FolioRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var pageCache: PdfPageCache? = null
    private var reflowExtractor: ReflowTextExtractor? = null
    private val layoutAnalyzer = PageLayoutAnalyzer()
    private var preloadJob: Job? = null
    private var ocrJob: Job? = null
    private var fullOcrJob: Job? = null
    private var persistJob: Job? = null
    private var breakCountdownJob: Job? = null
    private var readingTimerJob: Job? = null

    private var maxVisitedPageThisRun = 0
    private var pagesSinceBreak = 0
    private var pendingDeltaToPersist = 0
    private var secondsSinceMinuteLog = 0
    private var secondsSinceBreak = 0

    init {
        initializeReader()
    }

    private fun initializeReader() {
        viewModelScope.launch {
            val prefs = preferencesRepository.preferencesFlow.first()
            val book = repository.getBookById(bookId)
            if (book == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "PDF not found in library.") }
                return@launch
            }
            val file = File(book.localPath)
            if (!file.exists()) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "The local PDF file is missing.") }
                return@launch
            }

            val cache = PdfPageCache(file)
            pageCache = cache
            reflowExtractor = ReflowTextExtractor(file)

            val pageCount = runCatching { cache.openAndGetPageCount() }.getOrDefault(0)
            if (pageCount <= 0) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "This PDF could not be opened. It may be corrupted or protected."
                    )
                }
                return@launch
            }

            val lockedSession = if (sessionIdOverride > 0L) {
                repository.observeSessionsForBook(bookId).first()
                    .firstOrNull { it.id == sessionIdOverride && !it.isRestDay }
            } else null

            val minPage = lockedSession?.startPage?.coerceIn(1, pageCount) ?: 1
            val maxPage = lockedSession?.endPage?.coerceIn(minPage, pageCount) ?: pageCount
            val initialPage = (if (startPageOverride > 0) startPageOverride else book.currentPage)
                .coerceIn(minPage, maxPage)
            maxVisitedPageThisRun = initialPage

            // Restore this document's previously used reader mode (fallback to app default)
            val savedBookMode = book.lastReaderMode
                .takeIf { it.isNotBlank() }
                ?.let { name -> enumValues<ReaderMode>().firstOrNull { it.name == name } }
            val startingMode = savedBookMode ?: prefs.defaultReaderMode

            _uiState.update {
                it.copy(
                    isLoading = false,
                    book = book,
                    currentPage = initialPage,
                    totalPages = pageCount,
                    defaultAspectRatio = cache.getDefaultAspectRatio(),
                    readerMode = startingMode,
                    preferences = prefs,
                    lockedSession = lockedSession,
                    activeSession = lockedSession ?: it.activeSession
                )
            }

            observeStreams()

            // Immediately load ONLY 3 pages around start page (no debounce on initial open)
            preloadWindow(centerPage = initialPage, mode = startingMode, radius = 1, debounceMs = 0L)

            startReadingTimer()
        }
    }

    private fun observeStreams() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
        viewModelScope.launch {
            repository.observeBook(bookId).collect { book ->
                if (book != null) {
                    _uiState.update { it.copy(book = book) }
                }
            }
        }
        viewModelScope.launch {
            repository.observeSessionsForBook(bookId).collect { sessions ->
                val curState = _uiState.value
                val curPage = curState.currentPage
                val refreshedLocked = if (sessionIdOverride > 0L) {
                    sessions.firstOrNull { it.id == sessionIdOverride && !it.isRestDay } ?: curState.lockedSession
                } else null
                val active = if (refreshedLocked != null && !curState.unlockedBeyondSession) {
                    refreshedLocked
                } else {
                    sessions.firstOrNull { !it.isRestDay && curPage in it.startPage..it.endPage }
                        ?: sessions.firstOrNull { !it.isRestDay && !it.isCompleted }
                }
                _uiState.update {
                    it.copy(
                        sessions = sessions,
                        lockedSession = refreshedLocked,
                        activeSession = active
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeBookmarksForBook(bookId).collect { bookmarks ->
                _uiState.update { it.copy(bookmarks = bookmarks) }
            }
        }
        viewModelScope.launch {
            repository.observeHighlightsForBook(bookId).collect { highlights ->
                _uiState.update { it.copy(highlights = highlights) }
            }
        }
    }

    /**
     * Smooth sliding-window loader with optional short debounce during fast scrolling.
     * Retains at most 5 pages centered around [centerPage], reducing state emissions by
     * batching updates cleanly.
     */
    private fun preloadWindow(
        centerPage: Int,
        mode: ReaderMode,
        radius: Int = 2,
        debounceMs: Long = 55L
    ) {
        val total = _uiState.value.totalPages
        if (total <= 0) return

        preloadJob?.cancel()
        preloadJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val ordered = buildWindowList(centerPage, total, radius)

            if (mode == ReaderMode.PAGE || mode == ReaderMode.SCAN_ZOOM) {
                val cache = pageCache ?: return@launch
                cache.trimOutsideWindow(centerPage, radius = 2)

                // Always emit current page ASAP, then batch prefetched neighbors cleanly
                var firstBatchEmitted = false
                val additions = mutableMapOf<Int, RenderedPdfPage>()

                for (p in ordered) {
                    val alreadyLoaded = _uiState.value.renderedPages.containsKey(p)
                    if (alreadyLoaded) continue
                    val rendered = cache.renderPage(p) ?: continue
                    additions[p] = rendered
                    if (!firstBatchEmitted && p == centerPage) {
                        firstBatchEmitted = true
                        _uiState.update { current ->
                            val kept = current.renderedPages.filterKeys { k -> k in (centerPage - 2)..(centerPage + 2) }
                            current.copy(
                                renderedPages = kept + additions,
                                residentWindowPages = cache.residentPageNumbers()
                            )
                        }
                        additions.clear()
                    }
                }
                if (additions.isNotEmpty() || _uiState.value.renderedPages.keys.any { it !in (centerPage - 2)..(centerPage + 2) }) {
                    _uiState.update { current ->
                        val kept = current.renderedPages.filterKeys { k -> k in (centerPage - 2)..(centerPage + 2) }
                        current.copy(
                            renderedPages = kept + additions,
                            residentWindowPages = cache.residentPageNumbers()
                        )
                    }
                }
                if (mode == ReaderMode.SCAN_ZOOM) {
                    scheduleSampledOcr(centerPage)
                }
            } else {
                val extractor = reflowExtractor ?: return@launch
                extractor.trimOutsideWindow(centerPage, radius = 2)

                val toExtract = ordered.filter { !_uiState.value.reflowPages.containsKey(it) }
                if (toExtract.isNotEmpty()) {
                    _uiState.update { it.copy(loadingReflowPages = it.loadingReflowPages + toExtract) }
                }

                for (p in toExtract) {
                    val content = extractor.extractPage(p)
                    _uiState.update { current ->
                        val kept = current.reflowPages.filterKeys { k -> k in (centerPage - 2)..(centerPage + 2) }
                        current.copy(
                            reflowPages = kept + (p to content),
                            loadingReflowPages = current.loadingReflowPages - p,
                            residentWindowPages = extractor.residentPageNumbers()
                        )
                    }
                }
            }
        }
    }

    private fun buildWindowList(center: Int, total: Int, radius: Int): List<Int> {
        val list = mutableListOf(center.coerceIn(1, total))
        for (offset in 1..radius.coerceAtMost(2)) {
            if (center + offset <= total) list.add(center + offset)
            if (center - offset >= 1) list.add(center - offset)
        }
        return list.distinct().take(5)
    }

    fun onPageChanged(newPage: Int) {
        val state = _uiState.value
        val minBound = state.minAccessiblePage
        val maxBound = state.maxAccessiblePage
        if (state.isSessionScoped && newPage > maxBound) {
            requestFinishOrAdvancePastEnd()
            return
        }
        val clamped = newPage.coerceIn(minBound, maxBound)
        if (clamped == state.currentPage) return

        val deltaAdvanced = if (clamped > maxVisitedPageThisRun) {
            val d = clamped - maxVisitedPageThisRun
            maxVisitedPageThisRun = clamped
            d
        } else 0

        val prevSession = state.activeSession
        val nextActiveSession = if (state.isSessionScoped) {
            state.lockedSession
        } else {
            state.sessions.firstOrNull { !it.isRestDay && clamped in it.startPage..it.endPage }
                ?: prevSession
        }

        _uiState.update {
            it.copy(
                currentPage = clamped,
                activeSession = nextActiveSession,
                pagesReadSinceBreak = pagesSinceBreak + deltaAdvanced
            )
        }

        // Smooth debounced sliding-window prefetch (keeps scroll frames silky)
        preloadWindow(centerPage = clamped, mode = state.readerMode, radius = 2, debounceMs = 55L)

        // Debounce Room DB writes so scrolling never blocks or recomposes unnecessarily
        pendingDeltaToPersist += deltaAdvanced
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(280L)
            val delta = pendingDeltaToPersist
            pendingDeltaToPersist = 0
            repository.recordPageVisit(bookId, clamped, delta)
            if (prevSession != null && !prevSession.isCompleted && clamped >= prevSession.endPage) {
                if (state.isSessionScoped) {
                    repository.markSessionCompleted(prevSession)
                }
                _uiState.update {
                    it.copy(
                        sessionJustCompletedBanner = if (state.isSessionScoped) null
                        else "Session ${prevSession.sessionNumber} complete"
                    )
                }
            }
        }

        // Page-based break check
        val book = state.book
        if (deltaAdvanced > 0 && book != null && book.breakEnabled &&
            book.breakTriggerType == BreakTriggerType.PAGES.name &&
            !state.breakTimer.isVisible
        ) {
            pagesSinceBreak += deltaAdvanced
            _uiState.update { it.copy(pagesReadSinceBreak = pagesSinceBreak) }
            if (pagesSinceBreak >= book.breakEveryPages.coerceAtLeast(1)) {
                val label = "$pagesSinceBreak pages read — time for a gentle pause"
                pagesSinceBreak = 0
                _uiState.update { it.copy(pagesReadSinceBreak = 0) }
                triggerBreakTimer(book.breakDurationMinutes, label)
            }
        }
    }

    fun switchReaderMode(mode: ReaderMode) {
        if (_uiState.value.readerMode == mode) return
        _uiState.update { it.copy(readerMode = mode) }
        // Persist this document's chosen reader mode so it opens back in the same mode
        viewModelScope.launch { repository.saveBookReaderMode(bookId, mode) }
        preloadWindow(centerPage = _uiState.value.currentPage, mode = mode, radius = 1, debounceMs = 0L)
    }

    fun setScanZoomLevel(zoom: Float) {
        viewModelScope.launch { preferencesRepository.setScanZoomLevel(zoom.coerceIn(1.0f, 2.6f)) }
    }

    fun setFocusZoomBlurUpcoming(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setFocusZoomBlurUpcoming(enabled) }
    }

    fun setFocusZoomLineCount(count: Int) {
        viewModelScope.launch { preferencesRepository.setFocusZoomLineCount(count.coerceIn(1, 5)) }
    }

    fun markFocusZoomGuideSeen() {
        viewModelScope.launch { preferencesRepository.setHasSeenFocusZoomGuide(true) }
    }

    /**
     * Tier 1: Launches fast Start/Middle/End sampled OCR asynchronously for the active page
     * (and opportunistically for the next page) while never blocking initial bitmap display.
     */
    private fun scheduleSampledOcr(centerPage: Int) {
        ocrJob?.cancel()
        ocrJob = viewModelScope.launch {
            val targets = buildList {
                add(centerPage)
                val next = centerPage + 1
                if (next <= _uiState.value.totalPages) add(next)
            }
            for (pageNum in targets) {
                val state = _uiState.value
                if (pageNum in state.fullOcrPages) {
                    val cachedFull = layoutAnalyzer.getCachedFull(pageNum)
                    if (cachedFull != null) {
                        _uiState.update { cur -> cur.copy(pageLayouts = cur.pageLayouts + (pageNum to cachedFull)) }
                        continue
                    }
                }
                val cachedSampled = layoutAnalyzer.getCachedSampled(pageNum)
                if (cachedSampled != null) {
                    _uiState.update { cur ->
                        if (cur.pageLayouts[pageNum] == cachedSampled) cur
                        else cur.copy(pageLayouts = cur.pageLayouts + (pageNum to cachedSampled))
                    }
                    continue
                }
                val rendered = state.renderedPages[pageNum] ?: continue
                // Seed immediately with fast fallback bands while sampled OCR runs
                _uiState.update { cur ->
                    if (cur.pageLayouts.containsKey(pageNum)) cur
                    else cur.copy(
                        pageLayouts = cur.pageLayouts + (
                            pageNum to PageLayoutMap.fromFallbackBands(
                                pageNumber = pageNum,
                                bands = rendered.detectedLines,
                                status = OcrStatus.SAMPLING
                            )
                        )
                    )
                }
                val bitmap = runCatching { rendered.imageBitmap.asAndroidBitmap() }.getOrNull() ?: continue
                val analyzed = layoutAnalyzer.analyzeSampled(pageNum, bitmap)
                _uiState.update { cur ->
                    // Do not overwrite if user toggled Full OCR on while sampling was running
                    if (pageNum in cur.fullOcrPages) {
                        cur
                    } else {
                        cur.copy(pageLayouts = cur.pageLayouts + (pageNum to analyzed))
                    }
                }
            }
        }
    }

    /**
     * Tier 2: Toggles Full-Page OCR on/off for the active page so users can get exact
     * line boxes and select/copy/highlight scanned text inline.
     */
    fun toggleFullOcrForCurrentPage() {
        val state = _uiState.value
        val page = state.currentPage
        if (page in state.fullOcrPages) {
            fullOcrJob?.cancel()
            val fallbackSampled = layoutAnalyzer.getCachedSampled(page)
                ?: state.renderedPages[page]?.let {
                    PageLayoutMap.fromFallbackBands(page, it.detectedLines, OcrStatus.SAMPLING)
                }
            _uiState.update { cur ->
                cur.copy(
                    fullOcrPages = cur.fullOcrPages - page,
                    pageLayouts = if (fallbackSampled != null) cur.pageLayouts + (page to fallbackSampled) else cur.pageLayouts
                )
            }
            if (fallbackSampled?.status == OcrStatus.SAMPLING) {
                scheduleSampledOcr(page)
            }
            return
        }

        val rendered = state.renderedPages[page] ?: return
        val cachedFull = layoutAnalyzer.getCachedFull(page)
        if (cachedFull != null) {
            _uiState.update { cur ->
                cur.copy(
                    fullOcrPages = cur.fullOcrPages + page,
                    pageLayouts = cur.pageLayouts + (page to cachedFull)
                )
            }
            return
        }

        fullOcrJob?.cancel()
        _uiState.update { cur ->
            val currentMap = cur.pageLayouts[page]
                ?: PageLayoutMap.fromFallbackBands(page, rendered.detectedLines, OcrStatus.SCANNING_FULL)
            cur.copy(
                fullOcrPages = cur.fullOcrPages + page,
                pageLayouts = cur.pageLayouts + (page to currentMap.copy(status = OcrStatus.SCANNING_FULL))
            )
        }
        fullOcrJob = viewModelScope.launch {
            val bitmap = runCatching { rendered.imageBitmap.asAndroidBitmap() }.getOrNull() ?: return@launch
            val fullLayout = layoutAnalyzer.analyzeFull(page, bitmap)
            _uiState.update { cur ->
                if (page !in cur.fullOcrPages) cur
                else cur.copy(pageLayouts = cur.pageLayouts + (page to fullLayout))
            }
        }
    }

    fun saveOcrHighlight(page: Int, text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            repository.addHighlight(bookId, page, cleaned, HighlightTone.HONEY, "")
        }
    }

    fun setPageColorFilter(filter: PageColorFilterMode) {
        viewModelScope.launch { preferencesRepository.setPageColorFilter(filter) }
    }

    fun cycleInvertFilter() {
        val current = _uiState.value.preferences.pageColorFilter
        val next = when (current) {
            PageColorFilterMode.NORMAL -> PageColorFilterMode.WARM_INVERT
            PageColorFilterMode.WARM_INVERT -> PageColorFilterMode.MONO_INVERT
            PageColorFilterMode.MONO_INVERT -> PageColorFilterMode.SEPIA_DIM
            PageColorFilterMode.SEPIA_DIM -> PageColorFilterMode.NORMAL
        }
        setPageColorFilter(next)
    }

    fun setContinuousVertical(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setContinuousVertical(enabled) }
    }

    fun setReflowFont(font: ReflowFontChoice) {
        viewModelScope.launch { preferencesRepository.setReflowFont(font) }
    }

    fun setReflowFontSize(sizeSp: Float) {
        viewModelScope.launch { preferencesRepository.setReflowFontSize(sizeSp) }
    }

    fun setReflowLineHeight(multiplier: Float) {
        viewModelScope.launch { preferencesRepository.setReflowLineHeight(multiplier) }
    }

    fun setReflowMarginWidth(margin: ReflowMarginWidth) {
        viewModelScope.launch { preferencesRepository.setReflowMarginWidth(margin) }
    }

    fun setReflowSurfaceTint(tint: ReflowSurfaceTint) {
        viewModelScope.launch { preferencesRepository.setReflowSurfaceTint(tint) }
    }

    fun toggleCurrentPageBookmark() {
        val page = _uiState.value.currentPage
        viewModelScope.launch { repository.toggleBookmark(bookId, page) }
    }

    fun saveBookmarkNote(page: Int, note: String) {
        viewModelScope.launch { repository.addBookmarkNote(bookId, page, note.trim()) }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.deleteBookmark(bookmark) }
    }

    fun addHighlight(page: Int, snippet: String, tone: HighlightTone, note: String) {
        viewModelScope.launch { repository.addHighlight(bookId, page, snippet, tone, note) }
    }

    fun deleteHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { repository.deleteHighlight(highlight) }
    }

    fun dismissSessionBanner() {
        _uiState.update { it.copy(sessionJustCompletedBanner = null) }
    }

    /**
     * Triggered when a user finishes or tries to navigate past the last page of today's
     * daily learning session. Marks the session completed and opens the gentle end screen.
     */
    fun requestFinishOrAdvancePastEnd() {
        val state = _uiState.value
        val locked = state.lockedSession ?: return
        viewModelScope.launch {
            repository.markSessionCompleted(locked)
        }
        _uiState.update { it.copy(sessionCompleteOverlayVisible = true, sessionJustCompletedBanner = null) }
    }

    fun keepReadingBeyondSession() {
        val state = _uiState.value
        val nextPage = (state.maxAccessiblePage + 1).coerceAtMost(state.totalPages.coerceAtLeast(1))
        _uiState.update {
            it.copy(
                unlockedBeyondSession = true,
                sessionCompleteOverlayVisible = false,
                sessionJustCompletedBanner = null
            )
        }
        if (nextPage > state.currentPage) {
            onPageChanged(nextPage)
        }
    }

    fun dismissSessionCompleteOverlay() {
        _uiState.update { it.copy(sessionCompleteOverlayVisible = false) }
    }

    fun startManualBreak(customMinutes: Int? = null) {
        val mins = (customMinutes ?: _uiState.value.book?.breakDurationMinutes ?: 5).coerceIn(1, 45)
        triggerBreakTimer(mins, "Take a calm moment away from the screen")
    }

    private fun triggerBreakTimer(durationMinutes: Int, reason: String) {
        val totalSec = (durationMinutes.coerceIn(1, 45)) * 60
        _uiState.update {
            it.copy(
                breakTimer = BreakTimerState(
                    isVisible = true,
                    totalSeconds = totalSec,
                    remainingSeconds = totalSec,
                    isPaused = false,
                    isFinished = false,
                    reasonText = reason
                )
            )
        }
        startBreakCountdownLoop()
    }

    private fun startBreakCountdownLoop() {
        breakCountdownJob?.cancel()
        breakCountdownJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val timer = _uiState.value.breakTimer
                if (!timer.isVisible || timer.isPaused || timer.isFinished) continue
                val next = (timer.remainingSeconds - 1).coerceAtLeast(0)
                _uiState.update {
                    it.copy(
                        breakTimer = timer.copy(
                            remainingSeconds = next,
                            isFinished = next == 0
                        )
                    )
                }
                if (next == 0) break
            }
        }
    }

    fun toggleBreakPause() {
        _uiState.update {
            val t = it.breakTimer
            it.copy(breakTimer = t.copy(isPaused = !t.isPaused))
        }
    }

    fun extendBreakByOneMinute() {
        _uiState.update {
            val t = it.breakTimer
            it.copy(
                breakTimer = t.copy(
                    totalSeconds = t.totalSeconds + 60,
                    remainingSeconds = t.remainingSeconds + 60,
                    isFinished = false,
                    isPaused = false
                )
            )
        }
        startBreakCountdownLoop()
    }

    fun dismissBreakTimer() {
        breakCountdownJob?.cancel()
        secondsSinceBreak = 0
        _uiState.update { it.copy(breakTimer = BreakTimerState()) }
    }

    private fun startReadingTimer() {
        readingTimerJob?.cancel()
        readingTimerJob = viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val state = _uiState.value
                if (state.isLoading || state.breakTimer.isVisible) continue

                secondsSinceMinuteLog++
                if (secondsSinceMinuteLog >= 60) {
                    secondsSinceMinuteLog = 0
                    repository.recordReadingMinute(1)
                }

                val book = state.book
                if (book != null && book.breakEnabled &&
                    book.breakTriggerType == BreakTriggerType.MINUTES.name
                ) {
                    secondsSinceBreak++
                    if (secondsSinceBreak >= book.breakEveryMinutes.coerceAtLeast(1) * 60) {
                        secondsSinceBreak = 0
                        triggerBreakTimer(
                            book.breakDurationMinutes,
                            "${book.breakEveryMinutes} minutes read — rest your eyes"
                        )
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        preloadJob?.cancel()
        ocrJob?.cancel()
        fullOcrJob?.cancel()
        persistJob?.cancel()
        breakCountdownJob?.cancel()
        readingTimerJob?.cancel()
        pageCache?.close()
        reflowExtractor?.close()
        layoutAnalyzer.close()
    }

    companion object {
        fun provideFactory(
            bookId: Long,
            startPageOverride: Int,
            sessionIdOverride: Long = -1L,
            repository: FolioRepository,
            preferencesRepository: PreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReaderViewModel(
                    bookId = bookId,
                    startPageOverride = startPageOverride,
                    sessionIdOverride = sessionIdOverride,
                    repository = repository,
                    preferencesRepository = preferencesRepository
                ) as T
            }
        }
    }
}
