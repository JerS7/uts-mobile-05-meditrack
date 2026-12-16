package com.example.meditrack.ui.state

import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import org.junit.Assert.*
import org.junit.Test

class RecordStatsTest {
    private fun record(status: DoseStatus, date: String, id: String) =
        MedicationRecord("Test", "08:00 AM", if (status == DoseStatus.TAKEN) "08:05 AM" else null, "", status, date, id)

    private val records = listOf(
        record(DoseStatus.TAKEN, "2026-11-12", "a"),
        record(DoseStatus.MISSED, "2026-11-12", "b"),
        record(DoseStatus.TAKEN, "2026-11-12", "c"),
        record(DoseStatus.TAKEN, "2026-11-11", "d"),
    )

    @Test fun summaryDropsFractions() {
        val today = records.filter { it.date == "2026-11-12" }.summary()
        assertEquals(RecordSummary(total = 3, taken = 2, missed = 1), today)
        assertEquals(66, today.percent)
        assertEquals(75, records.summary().percent)
    }

    @Test fun emptySummaryIsZero() {
        val empty = emptyList<MedicationRecord>().summary()
        assertEquals(0, empty.percent)
        assertEquals(0f, empty.adherence)
    }

    @Test fun historyFilterMapsStatusForTheDatabase() {
        assertNull(HistoryFilter().statusValue)
        assertEquals("TAKEN", HistoryFilter(status = StatusFilter.TAKEN).statusValue)
        assertEquals("MISSED", HistoryFilter(status = StatusFilter.MISSED).statusValue)
    }

    @Test fun historyFilterTrimsAndEscapesSearchText() {
        assertEquals("", HistoryFilter(query = "   ").searchText)
        assertEquals("Simulasi A", HistoryFilter(query = "  Simulasi A ").searchText)
        assertEquals("50\\%", HistoryFilter(query = "50%").searchText)
        assertEquals("a\\_b", HistoryFilter(query = "a_b").searchText)
        assertEquals("a\\\\b", HistoryFilter(query = "a\\b").searchText)
    }

    @Test fun historyFilterIsActiveOnlyWhenSomethingIsChosen() {
        assertFalse(HistoryFilter().isActive)
        assertFalse(HistoryFilter(query = "  ").isActive)
        assertTrue(HistoryFilter(query = "obat").isActive)
        assertTrue(HistoryFilter(status = StatusFilter.MISSED).isActive)
        assertTrue(HistoryFilter(date = "2026-11-12").isActive)
    }

    @Test fun scheduleJudgmentAppliesTenMinuteTolerance() {
        assertEquals(ScheduleJudgment.OnTime(0), evaluateScheduleJudgment(DoseStatus.TAKEN, "08:00 AM", "08:00 AM"))
        assertEquals(ScheduleJudgment.OnTime(10), evaluateScheduleJudgment(DoseStatus.TAKEN, "08:00 AM", "08:10 AM"))
        assertEquals(ScheduleJudgment.OnTime(-10), evaluateScheduleJudgment(DoseStatus.TAKEN, "08:00 AM", "07:50 AM"))

        assertEquals(ScheduleJudgment.OffSchedule(11), evaluateScheduleJudgment(DoseStatus.TAKEN, "08:00 AM", "08:11 AM"))
        assertEquals(ScheduleJudgment.OffSchedule(-15), evaluateScheduleJudgment(DoseStatus.TAKEN, "08:00 AM", "07:45 AM"))
        assertEquals(ScheduleJudgment.OffSchedule(125), evaluateScheduleJudgment(DoseStatus.TAKEN, "08:00 AM", "10:05 AM"))

        // Late-night dose taken just after midnight stays within 10 minutes.
        assertEquals(ScheduleJudgment.OnTime(7), evaluateScheduleJudgment(DoseStatus.TAKEN, "11:55 PM", "12:02 AM"))

        // Missed dose is never compliant regardless of times.
        assertEquals(ScheduleJudgment.Missed, evaluateScheduleJudgment(DoseStatus.MISSED, "08:00 AM", null))
        assertEquals(ScheduleJudgment.Missed, evaluateScheduleJudgment(DoseStatus.MISSED, "08:00 AM", "08:00 AM"))
    }
}
