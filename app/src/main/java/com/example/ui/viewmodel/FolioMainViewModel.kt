package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.DateUtils
import com.example.data.FolioRepository
import com.example.data.ReadingStats
import com.example.data.local.AppThemeMode
import com.example.data.local.BookEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.HighlightEntity
import com.example.data.local.PageColorFilterMode
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReaderMode
import com.example.data.local.ReaderPreferences
import com.example.data.local.ReflowFontChoice
import com.example.data.local.ReflowMarginWidth
import com.example.data.local.ReflowSurfaceTint
import com.example.data.local.StudySessionEntity
import com.example.pdf.PdfImportResult
import com.example.pdf.PdfImporter
import com.example.pdf.SamplePdfGenerator
import com.example.ui.components.StudyPlanConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TodaySessionItem(
    val book: BookEntity,
    val session: StudySessionEntity
)

data class PendingPdfImport(
    val title: String,
    val localPath: String,
    val totalPages: Int,
    val isSample: Boolean = false
)

data class FolioMainUiState(
    val books: List<BookEntity> = emptyList(),
    val allSessions: List<StudySessionEntity> = emptyList(),
    val sessionsByBookId: Map<Long, List<StudySessionEntity>> = emptyMap(),
    val todaySessions: List<TodaySessionItem> = emptyList(),
    val stats: ReadingStats = ReadingStats(),
    val preferences: ReaderPreferences = ReaderPreferences(),
    val isImporting: Boolean = false,
    val errorMessage: String? = null
)

class FolioMainViewModel(
    private val repository: FolioRepository,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    private val _pendingImport = MutableStateFlow<PendingPdfImport?>(null)
    val pendingImport: StateFlow<PendingPdfImport?> = _pendingImport.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val _lastCreatedBookId = MutableStateFlow<Long?>(null)
    val lastCreatedBookId: StateFlow<Long?> = _lastCreatedBookId.asStateFlow()

    val uiState: StateFlow<FolioMainUiState> = combine(
        repository.allBooks,
        repository.allSessions,
        repository.allLogs,
        preferencesRepository.preferencesFlow,
        combine(_isImporting, _errorMessage) { imp, err -> imp to err }
    ) { books, sessions, logs, prefs, (importing, error) ->
        val today = DateUtils.todayEpochDay()
        val groupedSessions = sessions.groupBy { it.bookId }

        val todayItems = mutableListOf<TodaySessionItem>()
        for (book in books) {
            val bookSessions = groupedSessions[book.id].orEmpty()
            val exactToday = bookSessions.firstOrNull { it.scheduledEpochDay == today }
            val chosen = when {
                exactToday != null && !exactToday.isRestDay -> exactToday
                exactToday != null && exactToday.isRestDay -> exactToday
                else -> bookSessions.firstOrNull { !it.isRestDay && !it.isCompleted }
            }
            if (chosen != null) {
                todayItems.add(TodaySessionItem(book = book, session = chosen))
            }
        }

        FolioMainUiState(
            books = books,
            allSessions = sessions,
            sessionsByBookId = groupedSessions,
            todaySessions = todayItems.sortedBy { it.session.isCompleted },
            stats = FolioRepository.computeStats(logs),
            preferences = prefs,
            isImporting = importing,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FolioMainUiState()
    )

    fun observeBook(bookId: Long) = repository.observeBook(bookId)
    fun observeSessionsForBook(bookId: Long) = repository.observeSessionsForBook(bookId)
    fun observeBookmarksForBook(bookId: Long) = repository.observeBookmarksForBook(bookId)
    fun observeHighlightsForBook(bookId: Long) = repository.observeHighlightsForBook(bookId)

    fun importPdfFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            _errorMessage.value = null
            when (val result = PdfImporter.importFromUri(context.applicationContext, uri)) {
                is PdfImportResult.Success -> {
                    _pendingImport.value = PendingPdfImport(
                        title = result.title,
                        localPath = result.localPath,
                        totalPages = result.totalPages,
                        isSample = false
                    )
                }
                is PdfImportResult.Error -> {
                    _errorMessage.value = result.message
                }
            }
            _isImporting.value = false
        }
    }

    fun loadSampleStudyGuide(context: Context) {
        viewModelScope.launch {
            _isImporting.value = true
            _errorMessage.value = null
            when (val result = SamplePdfGenerator.generateSamplePdf(context.applicationContext)) {
                is PdfImportResult.Success -> {
                    _pendingImport.value = PendingPdfImport(
                        title = result.title,
                        localPath = result.localPath,
                        totalPages = result.totalPages,
                        isSample = true
                    )
                }
                is PdfImportResult.Error -> {
                    _errorMessage.value = result.message
                }
            }
            _isImporting.value = false
        }
    }

    fun dismissPendingImport() {
        _pendingImport.value = null
    }

    fun confirmPendingImport(config: StudyPlanConfig) {
        val pending = _pendingImport.value ?: return
        viewModelScope.launch {
            val book = BookEntity(
                title = config.title,
                localPath = pending.localPath,
                totalPages = pending.totalPages,
                currentPage = 1,
                paceMode = config.paceMode.name,
                pagesPerDay = config.pagesPerDay,
                targetFinishEpochDay = config.targetFinishEpochDay,
                breakEnabled = config.breakEnabled,
                breakTriggerType = config.breakTriggerType.name,
                breakEveryPages = config.breakEveryPages,
                breakEveryMinutes = config.breakEveryMinutes,
                breakDurationMinutes = config.breakDurationMinutes,
                skipWeekends = config.skipWeekends,
                restDaysCsv = com.example.data.SessionScheduler.formatRestDaysCsv(config.customRestDays),
                isSample = pending.isSample
            )
            val newId = repository.createBookWithPlan(book)
            _pendingImport.value = null
            _lastCreatedBookId.value = newId
        }
    }

    fun consumeCreatedBookId() {
        _lastCreatedBookId.value = null
    }

    fun updateStudyPlan(book: BookEntity, config: StudyPlanConfig) {
        viewModelScope.launch {
            val updated = book.copy(
                title = config.title,
                paceMode = config.paceMode.name,
                pagesPerDay = config.pagesPerDay,
                targetFinishEpochDay = config.targetFinishEpochDay,
                breakEnabled = config.breakEnabled,
                breakTriggerType = config.breakTriggerType.name,
                breakEveryPages = config.breakEveryPages,
                breakEveryMinutes = config.breakEveryMinutes,
                breakDurationMinutes = config.breakDurationMinutes,
                skipWeekends = config.skipWeekends,
                restDaysCsv = com.example.data.SessionScheduler.formatRestDaysCsv(config.customRestDays)
            )
            repository.updateStudyPlan(updated, rescheduleFromCurrent = true)
        }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch { repository.deleteBook(book) }
    }

    fun toggleSessionDone(session: StudySessionEntity) {
        viewModelScope.launch { repository.toggleSessionCompletion(session) }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.deleteBookmark(bookmark) }
    }

    fun deleteHighlight(highlight: HighlightEntity) {
        viewModelScope.launch { repository.deleteHighlight(highlight) }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    // Preferences actions
    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setDefaultReaderMode(mode: ReaderMode) {
        viewModelScope.launch { preferencesRepository.setDefaultReaderMode(mode) }
    }

    fun setPageColorFilter(filter: PageColorFilterMode) {
        viewModelScope.launch { preferencesRepository.setPageColorFilter(filter) }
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

    fun setDailyPageGoal(goal: Int) {
        viewModelScope.launch { preferencesRepository.setDailyPageGoal(goal) }
    }

    fun setContinuousVertical(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setContinuousVertical(enabled) }
    }

    companion object {
        fun provideFactory(
            repository: FolioRepository,
            preferencesRepository: PreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FolioMainViewModel(repository, preferencesRepository) as T
            }
        }
    }
}
