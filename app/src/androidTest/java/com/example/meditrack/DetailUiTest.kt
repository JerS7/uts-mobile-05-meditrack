package com.example.meditrack

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.DetailScreen
import com.example.meditrack.ui.HistoryScreen
import com.example.meditrack.ui.theme.MediTrackTheme
import com.example.meditrack.util.Dates
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Riwayat -> Detail -> Hapus, with the same switching the NavHost does. */
class DetailUiTest {
    @get:Rule val compose = createComposeRule()
    private val today = "2026-11-12"
    private val records = demoMedicationRecords(today)
    private val deleted = mutableListOf<MedicationRecord>()
    private var edited: MedicationRecord? = null

    private fun showHistoryThenDetail() {
        var opened by mutableStateOf<MedicationRecord?>(null)
        compose.setContent {
            MediTrackTheme {
                val record = opened
                if (record == null) HistoryScreen(records = records, today = today, onOpen = { opened = it })
                else DetailScreen(
                    record = record,
                    onBack = { opened = null },
                    onEdit = { edited = record },
                    onDelete = { deleted += record; opened = null },
                )
            }
        }
    }

    private fun openFromHistory(record: MedicationRecord) {
        compose.onNodeWithTag("history-list").performScrollToKey("record-${record.id}")
        compose.onNodeWithText(record.name).performClick()
        compose.onNodeWithTag("detail-screen").assertIsDisplayed()
    }

    private fun deleteButton() = compose.onNode(hasText("Hapus") and hasClickAction() and !hasAnyAncestor(isDialog()))

    @Test fun tappingARecordOpensItsDetailWithEveryField() {
        val taken = records.first()
        showHistoryThenDetail()
        openFromHistory(taken)
        compose.onNodeWithText("Detail Catatan").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText(taken.name).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithText(Dates.display(today)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(taken.scheduledTime).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(taken.actualTime!!).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(taken.note).performScrollTo().assertIsDisplayed()

        compose.onNodeWithText("Ubah").performScrollTo().performClick()
        assertEquals(taken, edited)
    }

    @Test fun missedRecordShowsThatThereIsNoActualTime() {
        val missed = records.last()
        showHistoryThenDetail()
        openFromHistory(missed)
        compose.onNodeWithText("Tidak ada (dosis terlewat)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Tidak sesuai jadwal (dosis tidak diminum)").performScrollTo().assertIsDisplayed()
    }

    @Test fun cancelKeepsTheRecordAndConfirmDeletesIt() {
        val record = records[1]
        showHistoryThenDetail()
        openFromHistory(record)

        deleteButton().performScrollTo().performClick()
        compose.onNodeWithText("Hapus catatan?").assertIsDisplayed()
        compose.onNodeWithText("Batal").performClick()
        compose.onNodeWithText("Hapus catatan?").assertDoesNotExist()
        compose.onNodeWithTag("detail-screen").assertIsDisplayed()
        assertTrue(deleted.isEmpty())

        deleteButton().performScrollTo().performClick()
        compose.onNode(hasText("Hapus") and hasAnyAncestor(isDialog())).performClick()
        assertEquals(listOf(record.id), deleted.map { it.id })
        compose.onNodeWithTag("history-list").assertIsDisplayed()
    }
}
