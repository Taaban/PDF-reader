package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class PaceMode {
    PAGES_PER_DAY,
    TARGET_DATE
}

enum class BreakTriggerType {
    PAGES,
    MINUTES
}

enum class HighlightTone(val label: String) {
    HONEY("Amber"),
    SAGE("Sage"),
    CLAY("Clay")
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Parchment"),
    DARK("Espresso"),
    MONO_LIGHT("Grey & White"),
    MONO_DARK("Graphite Dark")
}

enum class ReaderMode(val label: String) {
    PAGE("Page View"),
    REFLOW("Reflow Mode"),
    SCAN_ZOOM("Focus Zoom")
}

enum class PageColorFilterMode(val label: String) {
    NORMAL("Normal"),
    WARM_INVERT("Warm Invert"),
    MONO_INVERT("Dark Invert"),
    SEPIA_DIM("Sepia Tint")
}

enum class ReflowFontChoice(val label: String) {
    SERIF("Lora"),
    SANS("Jakarta")
}

enum class ReflowMarginWidth(val label: String, val horizontalPaddingDp: Int) {
    COMPACT("Narrow", 16),
    STANDARD("Balanced", 24),
    WIDE("Wide", 36)
}

enum class ReflowSurfaceTint(val label: String) {
    AUTO("Match theme"),
    PARCHMENT("Parchment"),
    PURE_GREY("Grey & White"),
    STONE("Soft stone"),
    GRAPHITE("Graphite"),
    NIGHT("Warm night")
}

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val localPath: String,
    val totalPages: Int,
    val currentPage: Int = 1,
    val paceMode: String = PaceMode.PAGES_PER_DAY.name,
    val pagesPerDay: Int = 10,
    val targetFinishEpochDay: Long? = null,
    val breakEnabled: Boolean = true,
    val breakTriggerType: String = BreakTriggerType.PAGES.name,
    val breakEveryPages: Int = 5,
    val breakEveryMinutes: Int = 20,
    val breakDurationMinutes: Int = 5,
    val skipWeekends: Boolean = false,
    val restDaysCsv: String = "", // Comma-separated Calendar.DAY_OF_WEEK ints (1=Sun..7=Sat)
    val lastReaderMode: String = "", // Per-document saved ReaderMode name (empty = use app default)
    val isSample: Boolean = false,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "study_sessions",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId"), Index("scheduledEpochDay")]
)
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val sessionNumber: Int,
    val scheduledEpochDay: Long,
    val startPage: Int,
    val endPage: Int,
    val isRestDay: Boolean = false,
    val completedPages: Int = 0,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null
) {
    val totalPagesInSession: Int get() = if (isRestDay) 0 else (endPage - startPage + 1).coerceAtLeast(1)
}

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val pageNumber: Int,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "highlights",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bookId: Long,
    val pageNumber: Int,
    val textSnippet: String,
    val tone: String = HighlightTone.HONEY.name,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_reading_logs")
data class DailyReadingLogEntity(
    @PrimaryKey val epochDay: Long,
    val pagesRead: Int = 0,
    val minutesRead: Int = 0,
    val sessionsCompleted: Int = 0
)
