package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolioDao {
    // Books
    @Query("SELECT * FROM books ORDER BY lastOpenedAt DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBookById(bookId: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Update
    suspend fun updateBook(book: BookEntity)

    @Delete
    suspend fun deleteBook(book: BookEntity)

    @Query("UPDATE books SET currentPage = :page, lastOpenedAt = :timestamp WHERE id = :bookId")
    suspend fun updateBookProgress(bookId: Long, page: Int, timestamp: Long)

    @Query("UPDATE books SET lastReaderMode = :mode WHERE id = :bookId")
    suspend fun updateBookReaderMode(bookId: Long, mode: String)

    // Study sessions
    @Query("SELECT * FROM study_sessions WHERE bookId = :bookId ORDER BY sessionNumber ASC")
    fun observeSessionsForBook(bookId: Long): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE bookId = :bookId ORDER BY sessionNumber ASC")
    suspend fun getSessionsForBook(bookId: Long): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions ORDER BY scheduledEpochDay ASC, sessionNumber ASC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessions(sessions: List<StudySessionEntity>)

    @Update
    suspend fun updateSession(session: StudySessionEntity)

    @Query("DELETE FROM study_sessions WHERE bookId = :bookId")
    suspend fun deleteSessionsForBook(bookId: Long)

    @Transaction
    suspend fun insertBookWithSessions(book: BookEntity, sessions: List<StudySessionEntity>): Long {
        val id = insertBook(book)
        insertSessions(sessions.map { it.copy(bookId = id) })
        return id
    }

    @Transaction
    suspend fun replaceSessionsForBook(book: BookEntity, sessions: List<StudySessionEntity>) {
        updateBook(book)
        deleteSessionsForBook(book.id)
        insertSessions(sessions.map { it.copy(bookId = book.id) })
    }

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId ORDER BY pageNumber ASC")
    fun observeBookmarksForBook(bookId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE bookId = :bookId AND pageNumber = :page LIMIT 1")
    suspend fun getBookmark(bookId: Long, page: Int): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Delete
    suspend fun deleteBookmark(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE bookId = :bookId AND pageNumber = :page")
    suspend fun deleteBookmarkForPage(bookId: Long, page: Int)

    // Highlights
    @Query("SELECT * FROM highlights WHERE bookId = :bookId ORDER BY pageNumber ASC, createdAt ASC")
    fun observeHighlightsForBook(bookId: Long): Flow<List<HighlightEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHighlight(highlight: HighlightEntity): Long

    @Delete
    suspend fun deleteHighlight(highlight: HighlightEntity)

    // Daily Reading Logs
    @Query("SELECT * FROM daily_reading_logs ORDER BY epochDay DESC")
    fun observeAllLogs(): Flow<List<DailyReadingLogEntity>>

    @Query("SELECT * FROM daily_reading_logs WHERE epochDay = :epochDay LIMIT 1")
    suspend fun getLogForDay(epochDay: Long): DailyReadingLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: DailyReadingLogEntity)
}
