package com.example.meditrack

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.meditrack.data.MediTrackDatabase
import com.example.meditrack.data.RecordCounts
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.data.toEntity
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.HistoryFilter
import com.example.meditrack.ui.state.StatusFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class MedicationDatabaseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private suspend fun MediTrackDatabase.records() =
        medicationDao().observeRecords().first().map { it.toRecord() }

    @Test
    fun demoRecordsAreAddedOnceWithoutReplacingExistingRecords() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        val existing = MedicationRecord("Existing record", "08:00 AM", null, "Keep this", DoseStatus.MISSED, "2026-11-12")
        try {
            database.medicationDao().insert(existing.toEntity())
            val demo = demoMedicationRecords("2026-11-12").map { it.toEntity() }
            database.medicationDao().insertMissing(demo)
            database.medicationDao().insertMissing(demo)
            val records = database.records()
            assertEquals(4, records.size)
            assertTrue(existing in records)
            assertEquals(3, records.count { it.id.startsWith("uts-demo-") })
            assertEquals(2, records.count { it.status == DoseStatus.TAKEN })
            assertEquals(2, records.count { it.status == DoseStatus.MISSED })
        } finally { database.close() }
    }

    @Test
    fun newestDayAndNewestRecordComeFirst() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        try {
            val dao = database.medicationDao()
            dao.insert(MedicationRecord("Older day", "08:00 AM", null, "", DoseStatus.MISSED, "2026-11-10", "a").toEntity())
            dao.insert(MedicationRecord("Today first", "08:00 AM", null, "", DoseStatus.MISSED, "2026-11-12", "b").toEntity())
            dao.insert(MedicationRecord("Today second", "09:00 AM", null, "", DoseStatus.MISSED, "2026-11-12", "c").toEntity())
            dao.insert(MedicationRecord("Middle day", "08:00 AM", null, "", DoseStatus.MISSED, "2026-11-11", "d").toEntity())
            assertEquals(listOf("c", "b", "d", "a"), database.records().map { it.id })
        } finally { database.close() }
    }

    @Test
    fun saveUpdatesInPlaceAndDeleteRemovesOnlyThatRecord() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        try {
            val dao = database.medicationDao()
            val first = MedicationRecord("First", "08:00 AM", "08:05 AM", "", DoseStatus.TAKEN, "2026-11-12", "first")
            val second = MedicationRecord("Second", "09:00 AM", null, "", DoseStatus.MISSED, "2026-11-12", "second")
            dao.save(first.toEntity())
            dao.save(second.toEntity())
            val edited = first.copy(name = "First edited", status = DoseStatus.MISSED, actualTime = null)
            dao.save(edited.toEntity())
            // Editing keeps the record in its place instead of moving it to the top.
            assertEquals(listOf(second, edited), database.records())
            assertEquals(1, dao.delete("second"))
            assertEquals(0, dao.delete("second"))
            assertEquals(listOf(edited), database.records())
        } finally { database.close() }
    }

    @Test
    fun filteredQueryCombinesNameStatusAndDate() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        try {
            val dao = database.medicationDao()
            listOf(
                MedicationRecord("Obat Simulasi A", "08:00 AM", "08:05 AM", "", DoseStatus.TAKEN, "2026-11-11", "a"),
                MedicationRecord("Obat Simulasi B", "09:00 AM", null, "", DoseStatus.MISSED, "2026-11-12", "b"),
                MedicationRecord("obat simulasi a", "10:00 AM", null, "", DoseStatus.MISSED, "2026-11-12", "c"),
                MedicationRecord("Vitamin 100%", "11:00 AM", "11:00 AM", "", DoseStatus.TAKEN, "2026-11-12", "d"),
            ).forEach { dao.save(it.toEntity()) }
            suspend fun ids(filter: HistoryFilter) =
                dao.observeFiltered(filter.searchText, filter.statusValue, filter.date).first().map { it.id }

            // No filter: everything, newest day first, then newest record first.
            assertEquals(listOf("d", "c", "b", "a"), ids(HistoryFilter()))
            // Part of a name, any upper/lower case.
            assertEquals(listOf("c", "a"), ids(HistoryFilter(query = "SIMULASI A")))
            assertEquals(listOf("c"), ids(HistoryFilter(query = "simulasi a", status = StatusFilter.MISSED)))
            assertEquals(listOf("a"), ids(HistoryFilter(query = "simulasi a", date = "2026-11-11")))
            assertEquals(listOf("b"), ids(HistoryFilter(status = StatusFilter.MISSED, date = "2026-11-12", query = "Simulasi B")))
            // % is searched for literally, not as "anything".
            assertEquals(listOf("d"), ids(HistoryFilter(query = "100%")))
            assertEquals(emptyList<String>(), ids(HistoryFilter(query = "%a")))
            assertEquals(emptyList<String>(), ids(HistoryFilter(query = "tidak ada")))
        } finally { database.close() }
    }

    @Test
    fun countsFollowAddEditAndDeleteForTodayAndForAll() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        try {
            val dao = database.medicationDao()
            val today = "2026-11-12"
            assertEquals(RecordCounts(0, 0, 0), dao.observeCounts(null).first())
            assertEquals(RecordCounts(0, 0, 0), dao.observeCounts(today).first())

            val taken = MedicationRecord("Obat Simulasi A", "08:00 AM", "08:05 AM", "", DoseStatus.TAKEN, today, "a")
            dao.save(taken.toEntity())
            dao.save(MedicationRecord("Obat Simulasi B", "09:00 AM", null, "", DoseStatus.MISSED, today, "b").toEntity())
            dao.save(MedicationRecord("Obat Simulasi C", "07:00 PM", "07:10 PM", "", DoseStatus.TAKEN, "2026-11-10", "c").toEntity())
            assertEquals(RecordCounts(total = 2, taken = 1, missed = 1), dao.observeCounts(today).first())
            assertEquals(RecordCounts(total = 3, taken = 2, missed = 1), dao.observeCounts(null).first())

            // Edit: Diminum becomes Terlewat.
            dao.save(taken.copy(status = DoseStatus.MISSED, actualTime = null).toEntity())
            assertEquals(RecordCounts(total = 2, taken = 0, missed = 2), dao.observeCounts(today).first())

            dao.delete("b")
            assertEquals(RecordCounts(total = 1, taken = 0, missed = 1), dao.observeCounts(today).first())
            assertEquals(RecordCounts(total = 2, taken = 1, missed = 1), dao.observeCounts(null).first())
        } finally { database.close() }
    }

    @Test
    fun observeByIdFollowsEditsAndReportsDeletion() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        try {
            val dao = database.medicationDao()
            val record = MedicationRecord("Obat Simulasi A", "08:00 AM", "08:05 AM", "Data simulasi", DoseStatus.TAKEN, "2026-11-12", "detail")
            assertNull(dao.observeById("detail").first())
            dao.save(record.toEntity())
            assertEquals(record, dao.observeById("detail").first()?.toRecord())
            val edited = record.copy(name = "Obat Simulasi B", status = DoseStatus.MISSED, actualTime = null)
            dao.save(edited.toEntity())
            assertEquals(edited, dao.observeById("detail").first()?.toRecord())
            dao.delete("detail")
            assertNull(dao.observeById("detail").first())
        } finally { database.close() }
    }

    @Test
    fun recordsSurviveClosingAndReopeningDatabase() = runBlocking {
        // A separate database keeps user records untouched.
        val name = "persistence-test.db"
        context.deleteDatabase(name)
        var database = MediTrackDatabase.open(context, name)
        val taken = MedicationRecord("Test taken", "08:00 AM", "08:05 AM", "Test note", DoseStatus.TAKEN, "2026-11-12")
        val missed = MedicationRecord("Test missed", "09:00 AM", null, "", DoseStatus.MISSED, "2026-11-11")
        try {
            assertTrue(database.records().isEmpty())
            database.medicationDao().save(taken.toEntity())
            database.medicationDao().save(missed.toEntity())
            database.close()
            database = MediTrackDatabase.open(context, name)
            assertEquals(listOf(taken, missed), database.records())
            assertEquals(30, database.catalog().count())
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun hasRecordForScheduleMatchesMedicineCaseInsensitivelyOnSameDayAndSlot() = runBlocking {
        val database = Room.inMemoryDatabaseBuilder(context, MediTrackDatabase::class.java).build()
        try {
            val dao = database.medicationDao()
            val today = "2026-11-12"
            assertFalse(dao.hasRecordForSchedule(today, "Obat Simulasi A", "08:00 AM"))

            dao.save(MedicationRecord("Obat Simulasi A", "08:00 AM", "08:04 AM", "", DoseStatus.TAKEN, today, "slot-1").toEntity())
            assertTrue(dao.hasRecordForSchedule(today, "  obat simulasi a ", "08:00 AM"))
            // Evening dose on the same day or morning dose tomorrow must still ring.
            assertFalse(dao.hasRecordForSchedule(today, "Obat Simulasi A", "08:00 PM"))
            assertFalse(dao.hasRecordForSchedule("2026-11-13", "Obat Simulasi A", "08:00 AM"))
        } finally {
            database.close()
        }
    }
}
