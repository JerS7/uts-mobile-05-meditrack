package com.example.meditrack

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.ui.HistoryScreen
import com.example.meditrack.ui.HomeScreen
import com.example.meditrack.ui.state.HistoryFilter
import com.example.meditrack.ui.state.RecordSummary
import com.example.meditrack.ui.state.SummaryScope
import com.example.meditrack.ui.state.StatusFilter
import com.example.meditrack.ui.theme.MediTrackTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MedicationListTest {
    @get:Rule val compose = createComposeRule()
    private val today = "2026-11-12"

    @Test fun homeShowsTodaysDemoRecordsAndCount() {
        val records = demoMedicationRecords(today)
        compose.setContent { MediTrackTheme { HomeScreen(records = records, today = today) } }
        val list = compose.onNodeWithTag("home-list")
        list.performScrollToKey("records-header")
        compose.onNodeWithText("3 Catatan").assertIsDisplayed()
        records.forEach {
            list.performScrollToKey("record-${it.id}")
            compose.onNodeWithText(it.name).assertIsDisplayed()
        }
    }

    @Test fun dashboardSwitchesBetweenTodayAndAllRecords() {
        var scope by mutableStateOf(SummaryScope.TODAY)
        compose.setContent {
            MediTrackTheme {
                // Counts as the database would give them: 3 today, 5 in total.
                val summary = if (scope == SummaryScope.TODAY) RecordSummary(3, 2, 1) else RecordSummary(5, 3, 2)
                HomeScreen(records = demoMedicationRecords(today), today = today, summaryScope = scope, summary = summary, onSummaryScopeChange = { scope = it })
            }
        }
        compose.onNodeWithText("MEDITRACK • PENCATAT KONSUMSI OBAT").assertIsDisplayed()
        compose.onNodeWithText("2 dari 3 dosis tercatat telah diminum").assertIsDisplayed()
        compose.onNodeWithText("66%").assertIsDisplayed()

        compose.onNode(hasText("Semua") and hasClickAction()).performClick()
        assertEquals(SummaryScope.ALL, scope)
        compose.onNodeWithText("Ringkasan semua catatan").assertIsDisplayed()
        compose.onNodeWithText("3 dari 5 dosis tercatat telah diminum").assertIsDisplayed()
        compose.onNodeWithText("60%").assertIsDisplayed()
    }

    @Test fun firstLaunchShowsEmptyStateWithSampleDataButton() {
        var demoRequested = false
        compose.setContent { MediTrackTheme { HomeScreen(records = emptyList(), today = today, onAddDemoRecords = { demoRequested = true }) } }
        compose.onNodeWithTag("home-list").performScrollToKey("empty-records")
        compose.onNodeWithText("Belum ada catatan").assertIsDisplayed()
        compose.onNodeWithText("Isi data contoh").performClick()
        assertEquals(true, demoRequested)
    }

    @Test fun olderRecordsOnlyAppearInHistory() {
        val records = demoMedicationRecords("2026-11-11")
        compose.setContent { MediTrackTheme { HomeScreen(records = records, today = today) } }
        compose.onNodeWithTag("home-list").performScrollToKey("empty-today")
        compose.onNodeWithText("Belum ada catatan hari ini").assertIsDisplayed()
    }

    @Test fun historySendsSearchAndStatusToTheFilter() {
        var filter by mutableStateOf(HistoryFilter())
        compose.setContent {
            MediTrackTheme {
                HistoryScreen(records = demoMedicationRecords(today), today = today, filter = filter, onFilterChange = { filter = it })
            }
        }
        compose.onNodeWithText("3 Catatan").assertIsDisplayed()
        // The status chip, not the "Terlewat" label inside a record card.
        compose.onNodeWithTag("status-filter-MISSED").performClick()
        assertEquals(StatusFilter.MISSED, filter.status)
        compose.onNodeWithTag("history-search").performTextInput("simulasi")
        assertEquals("simulasi", filter.query)
        compose.onNodeWithContentDescription("Hapus teks pencarian").performClick()
        assertEquals(HistoryFilter(status = StatusFilter.MISSED), filter)
    }

    @Test fun historyTellsEmptyDatabaseApartFromNoMatches() {
        var filter by mutableStateOf(HistoryFilter())
        var databaseEmpty by mutableStateOf(true)
        compose.setContent {
            MediTrackTheme {
                HistoryScreen(records = emptyList(), today = today, filter = filter, databaseEmpty = databaseEmpty, onFilterChange = { filter = it })
            }
        }
        compose.onNodeWithTag("history-list").performScrollToKey("empty-records")
        compose.onNodeWithText("Belum ada catatan").assertIsDisplayed()

        databaseEmpty = false
        filter = HistoryFilter(query = "tidak ada")
        compose.onNodeWithTag("history-list").performScrollToKey("empty-records")
        compose.onNodeWithText("Tidak ada catatan yang cocok").assertIsDisplayed()
        compose.onNodeWithText("Hapus semua filter").performClick()
        assertEquals(HistoryFilter(), filter)
    }
}
