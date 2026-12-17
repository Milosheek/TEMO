package com.example.skupsie.data

import java.time.*

// Jedna jawna strefa dla historii, kalendarza, importu i obliczania serii.
object FocusDates {
    val zone: ZoneId = ZoneId.of("Europe/Warsaw")
    fun dateTime(iso: String): LocalDateTime = try {
        Instant.parse(iso).atZone(zone).toLocalDateTime()
    } catch (_: java.time.format.DateTimeParseException) { LocalDateTime.parse(iso) }
    fun day(iso: String): LocalDate = dateTime(iso).toLocalDate()
}
data class DayFocus(val minutes: Long = 0, val sessions: Int = 0)
data class FocusStatistics(val minutes: Long, val sessions: Int, val current: Int,
    val longest: Int, val days: Map<LocalDate, DayFocus>, val distractions: Int? = null)
fun calculateStatistics(sessions: List<FocusSession>, demo: Boolean = false,
    today: LocalDate = LocalDate.now(FocusDates.zone)): FocusStatistics {
    val completed = sessions.filter { it.result == SessionResult.COMPLETED && it.isDemo == demo }
    val days = completed.groupBy { FocusDates.day(it.startedAt) }.mapValues { (_, values) ->
        DayFocus(values.sumOf { it.actualSeconds } / 60, values.size)
    }
    val dates = days.keys.filter { !it.isAfter(today) }.sorted()
    var longest = 0
    var run = 0
    var previous: LocalDate? = null
    dates.forEach { date ->
        run = if (previous?.plusDays(1) == date) run + 1 else 1
        longest = maxOf(longest, run)
        previous = date
    }
    var current = 0
    var cursor = if (today in days) today else today.minusDays(1)
    while (cursor in days) { current++; cursor = cursor.minusDays(1) }
    val measured = sessions.filter { it.isDemo == demo && it.hasMeasurement }
    return FocusStatistics(completed.sumOf { it.actualSeconds } / 60, completed.size, current, longest, days,
        measured.takeIf { it.isNotEmpty() }?.sumOf { it.distractions })
}
