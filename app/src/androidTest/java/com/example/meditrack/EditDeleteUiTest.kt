package com.example.meditrack

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.LogScreen
import com.example.meditrack.ui.state.MedicationFormState
import com.example.meditrack.ui.theme.MediTrackTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** Editing from the form; deleting is covered by [DetailUiTest]. */
class EditDeleteUiTest {
    @get:Rule val compose = createComposeRule()
    private val today = "2026-11-12"

    @Test fun editingSavesTheSameRecordWithChanges() {
        val original = demoMedicationRecords(today).first()
        val form = MedicationFormState().apply { load(original) }
        var saved: MedicationRecord? = null
        var wasEditing = false
        compose.setContent {
            MediTrackTheme {
                LogScreen(form = form, onSave = { saved = it }, onSaved = { _, editing -> wasEditing = editing })
            }
        }
        compose.onNodeWithText("Ubah Catatan").assertIsDisplayed()
        val field = compose.onNodeWithContentDescription("Nama Obat atau Suplemen")
        field.performTextClearance()
        field.performTextInput("Obat Simulasi A (diubah)")
        compose.onNodeWithText("Simpan Perubahan").performScrollTo().performClick()
        compose.waitUntil(5000) { saved != null }
        assertEquals(original.copy(name = "Obat Simulasi A (diubah)"), saved)
        assertTrue(wasEditing)
    }
}
