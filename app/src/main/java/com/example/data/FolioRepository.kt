package com.example.data

import com.example.data.local.BookEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.DailyReadingLogEntity
import com.example.data.local.FolioDao
import com.example.data.local.HighlightEntity
import com.example.data.local.HighlightTone
import com.example.data.local.PaceMode
import com.example.data.local.StudySessionEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

data class ReadingStats(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val todayPagesRead: Int = 0,
    val todayMinutesRead: Int = 0,
    val totalPagesReadAllTime: Int = 0,
    val totalSessionsCompleted: Int = 0,
    val logsByDay: Map<Long, DailyReadingLogEntity> = emptyMap()
)

class FolioRepository(private val dao: FolioDao) {

    val allBooks: Flow<List<BookEntity>> = dao.observeAllBooks()
    val allSessions: Flow<List<StudySessionEntity>> = dao.observeAllSessions()
    val allLogs: Flow<List<DailyReadingLogEntity>> = dao.observeAllLogs()

    fun observeBook(bookId: Long): Flow<BookEntity?> = dao.observeBook(bookId)
    fun observeSessionsForBook(bookId: Long): Flow<List<StudySessionEntity>> =
        dao.observeSessionsForBook(bookId)
    fun observeBookmarksForBook(bookId: Long): Flow<List<BookmarkEntity>> =
        dao.observeBookmarksForBook(bookId)
    fun observeHighlightsForBook(bookId: Long): Flow<List<HighlightEntity>> =
        dao.observeHighlightsForBook(bookId)

    suspend fun getBookById(bookId: Long): BookEntity? = dao.getBookById(bookId)

    suspend fun saveBookReaderMode(bookId: Long, mode: com.example.data.local.ReaderMode) {
        dao.updateBookReaderMode(bookId, mode.name)
    }

    suspend fun createBookWithPlan(book: BookEntity): Long {
        val pace = runCatching { PaceMode.valueOf(book.paceMode) }.getOrDefault(PaceMode.PAGES_PER_DAY)
        val restDays = SessionScheduler.parseRestDaysCsv(book.restDaysCsv, book.skipWeekends)
        val preview = SessionScheduler.buildSchedule(
            bookId = 0L,
            totalPages = book.totalPages,
            startPage = 1,
            paceMode = pace,
            pagesPerDay = book.pagesPerDay,
            targetFinishEpochDay = book.targetFinishEpochDay,
            skipWeekends = book.skipWeekends,
            customRestDays = restDays
        )
        val updatedBook = book.copy(pagesPerDay = preview.effectivePagesPerDay)
        return dao.insertBookWithSessions(updatedBook, preview.sessions)
    }

    suspend fun updateStudyPlan(book: BookEntity, rescheduleFromCurrent: Boolean = true) {
        val pace = runCatching { PaceMode.valueOf(book.paceMode) }.getOrDefault(PaceMode.PAGES_PER_DAY)
        val startPage = if (rescheduleFromCurrent) book.currentPage.coerceIn(1, book.totalPages) else 1
        val restDays = SessionScheduler.parseRestDaysCsv(book.restDaysCsv, book.skipWeekends)
        val preview = SessionScheduler.buildSchedule(
            bookId = book.id,
            totalPages = book.totalPages,
            startPage = startPage,
            paceMode = pace,
            pagesPerDay = book.pagesPerDay,
            targetFinishEpochDay = book.targetFinishEpochDay,
            skipWeekends = book.skipWeekends,
            customRestDays = restDays
        )
        val updatedBook = book.copy(pagesPerDay = preview.effectivePagesPerDay)
        dao.replaceSessionsForBook(updatedBook, preview.sessions)
    }

    suspend fun deleteBook(book: BookEntity) {
        dao.deleteBook(book)
        runCatching {
            val file = File(book.localPath)
            if (file.exists()) file.delete()
        }
    }

    suspend fun recordPageVisit(bookId: Long, page: Int, deltaPagesAdvanced: Int) {
        val now = System.currentTimeMillis()
        dao.updateBookProgress(bookId, page, now)

        val sessions = dao.getSessionsForBook(bookId)
        val matching = sessions.firstOrNull { !it.isRestDay && page in it.startPage..it.endPage }
        var sessionJustCompleted = false
        if (matching != null) {
            val completedInSlice = (page - matching.startPage + 1).coerceIn(0, matching.totalPagesInSession)
            val nowDone = matching.isCompleted || page >= matching.endPage
            if (completedInSlice > matching.completedPages || nowDone != matching.isCompleted) {
                if (nowDone && !matching.isCompleted) sessionJustCompleted = true
                dao.updateSession(
                    matching.copy(
                        completedPages = completedInSlice.coerceAtLeast(matching.completedPages),
                        isCompleted = nowDone,
                        completedAt = if (nowDone && matching.completedAt == null) now else matching.completedAt
                    )
                )
            }
        }

        if (deltaPagesAdvanced > 0 || sessionJustCompleted) {
            val today = DateUtils.todayEpochDay()
            val existing = dao.getLogForDay(today) ?: DailyReadingLogEntity(epochDay = today)
            dao.upsertLog(
                existing.copy(
                    pagesRead = existing.pagesRead + deltaPagesAdvanced.coerceAtLeast(0),
                    sessionsCompleted = existing.sessionsCompleted + if (sessionJustCompleted) 1 else 0
                )
            )
        }
    }

    suspend fun recordReadingMinute(minutesToAdd: Int = 1) {
        if (minutesToAdd <= 0) return
        val today = DateUtils.todayEpochDay()
        val existing = dao.getLogForDay(today) ?: DailyReadingLogEntity(epochDay = today)
        dao.upsertLog(existing.copy(minutesRead = existing.minutesRead + minutesToAdd))
    }

    suspend fun toggleSessionCompletion(session: StudySessionEntity) {
        if (session.isRestDay) return
        val markingDone = !session.isCompleted
        dao.updateSession(
            session.copy(
                isCompleted = markingDone,
                completedPages = if (markingDone) session.totalPagesInSession else 0,
                completedAt = if (markingDone) System.currentTimeMillis() else null
            )
        )
        if (markingDone) {
            val today = DateUtils.todayEpochDay()
            val existing = dao.getLogForDay(today) ?: DailyReadingLogEntity(epochDay = today)
            dao.upsertLog(
                existing.copy(
                    sessionsCompleted = existing.sessionsCompleted + 1,
                    pagesRead = existing.pagesRead.coerceAtLeast(session.totalPagesInSession)
                )
            )
        }
    }

    suspend fun markSessionCompleted(session: StudySessionEntity) {
        if (session.isRestDay || session.isCompleted) return
        dao.updateSession(
            session.copy(
                isCompleted = true,
                completedPages = session.totalPagesInSession,
                completedAt = System.currentTimeMillis()
            )
        )
        val today = DateUtils.todayEpochDay()
        val existing = dao.getLogForDay(today) ?: DailyReadingLogEntity(epochDay = today)
        dao.upsertLog(
            existing.copy(
                sessionsCompleted = existing.sessionsCompleted + 1,
                pagesRead = existing.pagesRead.coerceAtLeast(session.totalPagesInSession)
            )
        )
    }

    suspend fun toggleBookmark(bookId: Long, page: Int, note: String = ""): Boolean {
        val existing = dao.getBookmark(bookId, page)
        return if (existing != null) {
            dao.deleteBookmark(existing)
            false
        } else {
            dao.insertBookmark(BookmarkEntity(bookId = bookId, pageNumber = page, note = note))
            true
        }
    }

    suspend fun addBookmarkNote(bookId: Long, page: Int, note: String) {
        val existing = dao.getBookmark(bookId, page)
        if (existing != null) {
            dao.insertBookmark(existing.copy(note = note))
        } else {
            dao.insertBookmark(BookmarkEntity(bookId = bookId, pageNumber = page, note = note))
        }
    }

    suspend fun deleteBookmark(bookmark: BookmarkEntity) = dao.deleteBookmark(bookmark)

    suspend fun addHighlight(
        bookId: Long,
        page: Int,
        snippet: String,
        tone: HighlightTone,
        note: String = ""
    ) {
        dao.insertHighlight(
            HighlightEntity(
                bookId = bookId,
                pageNumber = page,
                textSnippet = snippet.trim(),
                tone = tone.name,
                note = note.trim()
            )
        )
    }

    suspend fun deleteHighlight(highlight: HighlightEntity) = dao.deleteHighlight(highlight)

    companion object {
        fun computeStats(logs: List<DailyReadingLogEntity>): ReadingStats {
            val today = DateUtils.todayEpochDay()
            val map = logs.associateBy { it.epochDay }
            val activeDays = logs.filter { it.pagesRead > 0 || it.minutesRead > 0 || it.sessionsCompleted > 0 }
                .map { it.epochDay }
                .toSortedSet()

            // Current streak: counts back from today (or yesterday if today hasn't started yet)
            var currentStreak = 0
            var cursor = if (activeDays.contains(today)) today else today - 1
            while (activeDays.contains(cursor)) {
                currentStreak++
                cursor--
            }

            // Longest streak
            var longest = 0
            var run = 0
            var prev: Long? = null
            for (day in activeDays) {
                run = if (prev != null && day == prev + 1) run + 1 else 1
                if (run > longest) longest = run
                prev = day
            }

            val todayLog = map[today]
            return ReadingStats(
                currentStreakDays = currentStreak,
                longestStreakDays = longest,
                todayPagesRead = todayLog?.pagesRead ?: 0,
                todayMinutesRead = todayLog?.minutesRead ?: 0,
                totalPagesReadAllTime = logs.sumOf { it.pagesRead },
                totalSessionsCompleted = logs.sumOf { it.sessionsCompleted },
                logsByDay = map
            )
        }
    }
}
