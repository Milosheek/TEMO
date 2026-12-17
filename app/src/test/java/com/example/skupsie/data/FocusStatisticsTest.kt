package com.example.skupsie.data
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class FocusStatisticsTest {
    private fun session(day: String, demo: Boolean = false, result: SessionResult = SessionResult.COMPLETED) =
        FocusSession(day, "u", null, day + "T10:00:00Z", 25, 25, 0, result, FocusMode.GENTLE, "", demo)
    @Test fun duplicatesYesterdayAndGap() {
        val today = LocalDate.parse("2026-11-19")
        val sessions = listOf(session("2026-11-17"), session("2026-11-18"), session("2026-11-18"),
            session("2026-11-15"), session("2026-11-19", result = SessionResult.FAILED))
        val stats = calculateStatistics(sessions, today = today)
        assertEquals(2, stats.current)
        assertEquals(2, stats.longest)
        assertEquals(4, stats.sessions)
        assertEquals(100L, stats.minutes)
        assertEquals(2, stats.days.getValue(today.minusDays(1)).sessions)
        assertEquals(0, calculateStatistics(sessions.filterNot { it.startedAt.startsWith("2026-11-18") }, today = today).current)
    }
    @Test fun distinguishesMissingMeasurementsFromZeroAndCountsStrictFailures() {
        val old = session("2026-11-18")
        val missing = old.copy(monitoring = "UNAVAILABLE", distractions = -1)
        val zero = old.copy(monitoring = "COMPLETE")
        val failed = zero.copy(result = SessionResult.FAILED, distractions = 1)
        assertNull(calculateStatistics(listOf(old, missing, zero.copy(isDemo = true))).distractions)
        assertEquals(0, calculateStatistics(listOf(zero)).distractions)
        assertEquals(1, calculateStatistics(listOf(old, missing, zero, failed)).distractions)
    }
    @Test fun emptyAndDemoSeparation() {
        val list = listOf(session("2026-11-19", demo = true))
        assertEquals(0, calculateStatistics(list).sessions)
        assertEquals(1, calculateStatistics(list, demo = true).sessions)
        assertEquals(0, calculateStatistics(emptyList()).longest)
        assertTrue(calculateStatistics(emptyList()).days.isEmpty())
    }
    @Test fun polishMidnightAndDaylightSaving() {
        assertEquals(LocalDate.parse("2026-11-19"), FocusDates.day("2026-11-18T23:30:00Z"))
        assertEquals(LocalDate.parse("2026-07-02"), FocusDates.day("2026-07-01T22:30:00Z"))
        assertEquals(LocalDate.parse("2026-03-29"), FocusDates.day("2026-03-29T01:30:00Z"))
    }
    @Test fun todayExtendsYesterdayAndDeletionRecalculates() {
        val today = LocalDate.parse("2026-11-19")
        val values = (16..19).map { session("2026-11-$it") }
        assertEquals(4, calculateStatistics(values, today = today).current)
        assertEquals(1, calculateStatistics(values.filterNot { it.startedAt.startsWith("2026-11-18") }, today = today).current)
    }
}
