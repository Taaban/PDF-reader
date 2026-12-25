package com.example.data

import com.example.data.local.PaceMode
import com.example.data.local.StudySessionEntity
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.ceil

object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        val offset = cal.timeZone.getOffset(cal.timeInMillis)
        return Math.floorDiv(cal.timeInMillis + offset, MILLIS_PER_DAY)
    }

    fun epochDayToCalendar(epochDay: Long): Calendar {
        val utcMillis = epochDay * MILLIS_PER_DAY
        val cal = Calendar.getInstance()
        val localOffset = TimeZone.getDefault().getOffset(utcMillis)
        cal.timeInMillis = utcMillis - localOffset
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun isWeekend(epochDay: Long): Boolean {
        val dow = epochDayToCalendar(epochDay).get(Calendar.DAY_OF_WEEK)
        return dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
    }

    fun formatShortDate(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        val monthNames = arrayOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        return "${monthNames[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.DAY_OF_MONTH)}"
    }

    fun formatDayLabel(epochDay: Long): String {
        val today = todayEpochDay()
        return when (epochDay) {
            today -> "Today"
            today + 1 -> "Tomorrow"
            today - 1 -> "Yesterday"
            else -> formatShortDate(epochDay)
        }
    }

    fun formatWeekdayShort(epochDay: Long): String {
        val dow = epochDayToCalendar(epochDay).get(Calendar.DAY_OF_WEEK)
        return when (dow) {
            Calendar.SUNDAY -> "S"
            Calendar.MONDAY -> "M"
            Calendar.TUESDAY -> "T"
            Calendar.WEDNESDAY -> "W"
            Calendar.THURSDAY -> "T"
            Calendar.FRIDAY -> "F"
            Calendar.SATURDAY -> "S"
            else -> ""
        }
    }

    fun monthYearLabel(epochDay: Long): String {
        val cal = epochDayToCalendar(epochDay)
        val months = arrayOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )
        return "${months[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}"
    }

    fun daysInMonthAndOffset(year: Int, monthZeroIndexed: Int): Pair<Long, Int> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, monthZeroIndexed)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val offset = cal.timeZone.getOffset(cal.timeInMillis)
        val firstDayEpoch = Math.floorDiv(cal.timeInMillis + offset, MILLIS_PER_DAY)
        val count = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return firstDayEpoch to count
    }
}

data class SchedulePreview(
    val sessions: List<StudySessionEntity>,
    val effectivePagesPerDay: Int,
    val studySessionCount: Int,
    val restDayCount: Int,
    val estimatedFinishEpochDay: Long
)

object SessionScheduler {
    fun parseRestDaysCsv(csv: String, skipWeekendsFallback: Boolean): Set<Int> {
        val parsed = csv.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in Calendar.SUNDAY..Calendar.SATURDAY }
            .toSet()
        return when {
            parsed.isNotEmpty() -> parsed
            skipWeekendsFallback -> setOf(Calendar.SATURDAY, Calendar.SUNDAY)
            else -> emptySet()
        }
    }

    fun formatRestDaysCsv(days: Set<Int>): String =
        days.filter { it in Calendar.SUNDAY..Calendar.SATURDAY }.sorted().joinToString(",")

    /**
     * Generates a balanced schedule of daily study sessions starting from [startEpochDay]
     * covering pages [startPage]..[totalPages]. Supports fixed pages/day, target finish date,
     * and custom rest weekdays.
     */
    fun buildSchedule(
        bookId: Long,
        totalPages: Int,
        startPage: Int = 1,
        paceMode: PaceMode,
        pagesPerDay: Int,
        targetFinishEpochDay: Long?,
        skipWeekends: Boolean,
        customRestDays: Set<Int> = if (skipWeekends) setOf(Calendar.SATURDAY, Calendar.SUNDAY) else emptySet(),
        startEpochDay: Long = DateUtils.todayEpochDay()
    ): SchedulePreview {
        val safeTotal = totalPages.coerceAtLeast(1)
        val safeStart = startPage.coerceIn(1, safeTotal)
        val remainingPages = (safeTotal - safeStart + 1).coerceAtLeast(1)
        val activeRestDays = if (customRestDays.size >= 7) emptySet() else customRestDays

        fun isRestEpochDay(epochDay: Long): Boolean {
            if (activeRestDays.isEmpty()) return false
            val dow = DateUtils.epochDayToCalendar(epochDay).get(Calendar.DAY_OF_WEEK)
            return activeRestDays.contains(dow)
        }

        if (paceMode == PaceMode.TARGET_DATE && targetFinishEpochDay != null) {
            val finish = targetFinishEpochDay.coerceAtLeast(startEpochDay)
            val allDays = (startEpochDay..finish).toList()
            val studyDays = allDays.filter { day -> !isRestEpochDay(day) }
                .ifEmpty { listOf(startEpochDay) }

            val base = remainingPages / studyDays.size
            val remainder = remainingPages % studyDays.size
            val sessions = mutableListOf<StudySessionEntity>()
            var pageCursor = safeStart
            var studyIndex = 0
            var sessionNumber = 1

            for (day in allDays) {
                if (pageCursor > safeTotal) break
                val isRest = isRestEpochDay(day) && studyDays.size < allDays.size
                if (isRest) {
                    sessions.add(
                        StudySessionEntity(
                            bookId = bookId,
                            sessionNumber = sessionNumber++,
                            scheduledEpochDay = day,
                            startPage = pageCursor,
                            endPage = pageCursor,
                            isRestDay = true
                        )
                    )
                } else {
                    val count = (base + if (studyIndex < remainder) 1 else 0).coerceAtLeast(0)
                    studyIndex++
                    if (count > 0) {
                        val end = (pageCursor + count - 1).coerceAtMost(safeTotal)
                        sessions.add(
                            StudySessionEntity(
                                bookId = bookId,
                                sessionNumber = sessionNumber++,
                                scheduledEpochDay = day,
                                startPage = pageCursor,
                                endPage = end,
                                isRestDay = false
                            )
                        )
                        pageCursor = end + 1
                    }
                }
            }

            if (pageCursor <= safeTotal) {
                val last = sessions.lastOrNull { !it.isRestDay }
                if (last != null) {
                    val idx = sessions.indexOf(last)
                    sessions[idx] = last.copy(endPage = safeTotal)
                }
            }

            val studyCount = sessions.count { !it.isRestDay }
            val restCount = sessions.count { it.isRestDay }
            val effectivePpd = ceil(remainingPages.toDouble() / studyCount.coerceAtLeast(1)).toInt()
            val lastStudyDay = sessions.lastOrNull { !it.isRestDay }?.scheduledEpochDay ?: startEpochDay
            return SchedulePreview(
                sessions = sessions,
                effectivePagesPerDay = effectivePpd,
                studySessionCount = studyCount,
                restDayCount = restCount,
                estimatedFinishEpochDay = lastStudyDay
            )
        } else {
            val safePpd = pagesPerDay.coerceIn(1, 200)
            val sessions = mutableListOf<StudySessionEntity>()
            var pageCursor = safeStart
            var day = startEpochDay
            var sessionNumber = 1
            var maxGuard = 0

            while (pageCursor <= safeTotal && maxGuard < 730) {
                maxGuard++
                if (isRestEpochDay(day)) {
                    sessions.add(
                        StudySessionEntity(
                            bookId = bookId,
                            sessionNumber = sessionNumber++,
                            scheduledEpochDay = day,
                            startPage = pageCursor,
                            endPage = pageCursor,
                            isRestDay = true
                        )
                    )
                } else {
                    val end = (pageCursor + safePpd - 1).coerceAtMost(safeTotal)
                    sessions.add(
                        StudySessionEntity(
                            bookId = bookId,
                            sessionNumber = sessionNumber++,
                            scheduledEpochDay = day,
                            startPage = pageCursor,
                            endPage = end,
                            isRestDay = false
                        )
                    )
                    pageCursor = end + 1
                }
                day++
            }

            val studyCount = sessions.count { !it.isRestDay }
            val restCount = sessions.count { it.isRestDay }
            val lastStudyDay = sessions.lastOrNull { !it.isRestDay }?.scheduledEpochDay ?: startEpochDay
            return SchedulePreview(
                sessions = sessions,
                effectivePagesPerDay = safePpd,
                studySessionCount = studyCount,
                restDayCount = restCount,
                estimatedFinishEpochDay = lastStudyDay
            )
        }
    }
}
