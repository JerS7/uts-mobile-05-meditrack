package com.example.meditrack

import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.example.meditrack.data.MediTrackDatabase
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.data.toEntity
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.reminders.ReminderRepeat
import com.example.meditrack.reminders.WeekdayBit
import com.example.meditrack.util.Dates
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Opens files written by older versions with the current (version 3) database. */
class MigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** Creates a database file with raw SQL, as an older app version would have left it. */
    private fun createOldFile(name: String, version: Int, vararg sql: String) {
        context.deleteDatabase(name)
        context.getDatabasePath(name).parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name), null).use { db ->
            sql.forEach { db.execSQL(it) }
            db.version = version
        }
    }

    @Test
    fun version1RecordsKeepTheirDataAndGetADate() = runBlocking {
        val name = "migration-test.db"
        createOldFile(
            name, 1,
            "CREATE TABLE IF NOT EXISTS `medication_records` (`sequence` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `id` TEXT NOT NULL, `name` TEXT NOT NULL, `scheduledTime` TEXT NOT NULL, `actualTime` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_medication_records_id` ON `medication_records` (`id`)",
            "INSERT INTO medication_records (id, name, scheduledTime, actualTime, note, status) VALUES ('mine', 'My record', '08:00 AM', '08:10 AM', 'note', 'TAKEN')",
            "INSERT INTO medication_records (id, name, scheduledTime, actualTime, note, status) VALUES ('uts-demo-c', 'Obat Simulasi C', '07:00 PM', NULL, '', 'MISSED')",
        )
        val database = MediTrackDatabase.open(context, name)
        try {
            val records = database.medicationDao().observeRecords().first().map { it.toRecord() }
            assertEquals(2, records.size)
            assertTrue(records.all { it.date == Dates.today() })
            val mine = records.single { it.id == "mine" }
            assertEquals("My record", mine.name)
            assertEquals("08:10 AM", mine.actualTime)
            assertEquals(DoseStatus.TAKEN, mine.status)
            // 1 -> 2 renamed the sample record, 2 -> 3 gives it its simulation name back.
            assertEquals("Obat Simulasi C", records.single { it.id == "uts-demo-c" }.name)
            assertEquals(30, database.catalog().count())
            assertTrue(database.reminders().observe().first().isEmpty())
            // New records still get sequence numbers after the copied ones.
            database.medicationDao().save(mine.copy(id = "new", name = "New").toEntity())
            assertEquals("new", database.medicationDao().observeRecords().first().first().id)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun version2SampleRecordsGetSimulationNamesAndOtherRecordsStay() = runBlocking {
        val name = "migration-2-3-test.db"
        val insert = "INSERT INTO medication_records (id, date, name, scheduledTime, actualTime, note, status) VALUES "
        createOldFile(
            name, 2,
            // Tables exactly as in schemas/.../2.json.
            "CREATE TABLE IF NOT EXISTS `medication_records` (`sequence` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `name` TEXT NOT NULL, `scheduledTime` TEXT NOT NULL, `actualTime` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_medication_records_id` ON `medication_records` (`id`)",
            "CREATE TABLE IF NOT EXISTS `medicines` (`name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `source` TEXT NOT NULL, PRIMARY KEY(`name`))",
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` TEXT NOT NULL, `medicine` TEXT NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'de458823343d51f396d835f7d212433b')",
            // Sample record exactly as version 2 added it.
            insert + "('uts-demo-a', '2026-11-12', 'Paracetamol', '08:00 AM', '08:05 AM', 'Data dummy UTS: contoh dosis diminum pada pagi hari.', 'TAKEN')",
            // Sample record whose name the user changed: the name stays, the old note is replaced.
            insert + "('uts-demo-b', '2026-11-12', 'Nama saya', '12:00 PM', '12:10 PM', 'Data dummy UTS: contoh dosis diminum pada siang hari.', 'TAKEN')",
            // The user's own record with the same name as a sample: not a sample ID, so it stays.
            insert + "('mine', '2026-11-11', 'Loratadine', '09:00 PM', NULL, 'catatan saya', 'MISSED')",
            "INSERT INTO reminders (id, medicine, hour, minute, enabled) VALUES ('r1', 'Obat Simulasi A', 8, 0, 1)",
        )
        val database = MediTrackDatabase.open(context, name)
        try {
            val records = database.medicationDao().observeRecords().first().map { it.toRecord() }.associateBy { it.id }
            val demo = demoMedicationRecords("2026-11-12").associateBy { it.id }
            assertEquals(demo.getValue("uts-demo-a"), records.getValue("uts-demo-a"))
            assertEquals("Nama saya", records.getValue("uts-demo-b").name)
            assertEquals(demo.getValue("uts-demo-b").note, records.getValue("uts-demo-b").note)
            val mine = records.getValue("mine")
            assertEquals("Loratadine", mine.name)
            assertEquals("catatan saya", mine.note)
            assertEquals("2026-11-11", mine.date)
            val migratedReminder = database.reminders().observe().first().single()
            assertEquals("r1", migratedReminder.id)
            assertEquals(ReminderRepeat.DAILY, migratedReminder.repeat)
            assertEquals(WeekdayBit.ALL_DAYS_MASK, migratedReminder.daysMask)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun version3RemindersKeepDataAndDefaultToDailyInVersion4() = runBlocking {
        val name = "migration-3-4-test.db"
        createOldFile(
            name, 3,
            "CREATE TABLE IF NOT EXISTS `medication_records` (`sequence` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `id` TEXT NOT NULL, `date` TEXT NOT NULL, `name` TEXT NOT NULL, `scheduledTime` TEXT NOT NULL, `actualTime` TEXT, `note` TEXT NOT NULL, `status` TEXT NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_medication_records_id` ON `medication_records` (`id`)",
            "CREATE TABLE IF NOT EXISTS `medicines` (`name` TEXT NOT NULL, `aliases` TEXT NOT NULL, `source` TEXT NOT NULL, PRIMARY KEY(`name`))",
            "CREATE TABLE IF NOT EXISTS `reminders` (`id` TEXT NOT NULL, `medicine` TEXT NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `enabled` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'de458823343d51f396d835f7d212433b')",
            "INSERT INTO reminders (id, medicine, hour, minute, enabled) VALUES ('r3', 'Obat Simulasi B', 19, 30, 1)",
        )
        val database = MediTrackDatabase.open(context, name)
        try {
            val r = database.reminders().find("r3")!!
            assertEquals("Obat Simulasi B", r.medicine)
            assertEquals(19, r.hour)
            assertEquals(30, r.minute)
            assertTrue(r.enabled)
            assertEquals(ReminderRepeat.DAILY, r.repeat)
            assertEquals(WeekdayBit.ALL_DAYS_MASK, r.daysMask)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
