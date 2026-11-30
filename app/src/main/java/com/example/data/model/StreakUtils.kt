package com.example.data.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class HeatmapDay(
    val dayKey: String,
    val label: String,
    val count: Int,
)

data class StreakSummary(
    val streak: Int,
    val longestStreak: Int,
    val activeToday: Boolean,
    val totalActiveDays: Int,
    val last7Days: List<HeatmapDay>,
    val last28Days: List<HeatmapDay>,
)

object StreakCalculator {
    private val zoneId: ZoneId = ZoneId.systemDefault()
    private val shortFormatter = DateTimeFormatter.ofPattern("EEE")

    fun dayKeyFromMillis(millis: Long): String {
        val date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        return date.toString()
    }

    fun compute(activityTimestamps: List<Long>, nowMillis: Long = System.currentTimeMillis()): StreakSummary {
        val countsByDay = mutableMapOf<LocalDate, Int>()
        for (ts in activityTimestamps) {
            if (ts <= 0L) continue
            val date = Instant.ofEpochMilli(ts).atZone(zoneId).toLocalDate()
            countsByDay[date] = (countsByDay[date] ?: 0) + 1
        }

        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val activeToday = (countsByDay[today] ?: 0) > 0

        // Current streak (either starting today or yesterday if today not yet logged)
        var cursor = if (activeToday) today else today.minusDays(1)
        var currentStreak = 0
        while ((countsByDay[cursor] ?: 0) > 0) {
            currentStreak++
            cursor = cursor.minusDays(1)
        }

        // Longest streak across all recorded days
        val sortedDays = countsByDay.keys.sorted()
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (day in sortedDays) {
            run = if (prev != null && prev.plusDays(1) == day) run + 1 else 1
            if (run > longest) longest = run
            prev = day
        }

        val last7 = (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            HeatmapDay(
                dayKey = d.toString(),
                label = d.format(shortFormatter).take(2),
                count = countsByDay[d] ?: 0,
            )
        }

        val last28 = (27 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            HeatmapDay(
                dayKey = d.toString(),
                label = d.dayOfMonth.toString(),
                count = countsByDay[d] ?: 0,
            )
        }

        return StreakSummary(
            streak = currentStreak,
            longestStreak = longest,
            activeToday = activeToday,
            totalActiveDays = countsByDay.size,
            last7Days = last7,
            last28Days = last28,
        )
    }
}
