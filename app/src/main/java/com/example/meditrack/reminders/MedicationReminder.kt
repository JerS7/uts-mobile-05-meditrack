package com.example.meditrack.reminders

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.UUID

enum class ReminderRepeat {
    ONCE,
    DAILY,
    WEEKLY,
}

/** Monday = bit 0 .. Sunday = bit 6. */
enum class WeekdayBit(val bit: Int, val calendarDay: Int) {
    MON(1 shl 0, Calendar.MONDAY),
    TUE(1 shl 1, Calendar.TUESDAY),
    WED(1 shl 2, Calendar.WEDNESDAY),
    THU(1 shl 3, Calendar.THURSDAY),
    FRI(1 shl 4, Calendar.FRIDAY),
    SAT(1 shl 5, Calendar.SATURDAY),
    SUN(1 shl 6, Calendar.SUNDAY);

    companion object {
        const val ALL_DAYS_MASK = 0b1111111

        fun fromCalendarDay(calendarDay: Int): WeekdayBit =
            entries.first { it.calendarDay == calendarDay }

        fun isSelected(mask: Int, day: WeekdayBit): Boolean = (mask and day.bit) != 0

        fun toggle(mask: Int, day: WeekdayBit): Int = mask xor day.bit
    }
}

/** Stored in the shared app database; see [com.example.meditrack.data.MediTrackDatabase]. */
@Entity(tableName = "reminders")
data class MedicationReminder(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val medicine: String,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val repeatMode: String = ReminderRepeat.DAILY.name,
    val daysMask: Int = WeekdayBit.ALL_DAYS_MASK,
) {
    val repeat: ReminderRepeat
        get() = runCatching { ReminderRepeat.valueOf(repeatMode) }.getOrDefault(ReminderRepeat.DAILY)

    /** Effective weekday mask used to detect schedule overlaps across reminders. */
    val effectiveDaysMask: Int
        get() = if (repeat == ReminderRepeat.WEEKLY) (daysMask and WeekdayBit.ALL_DAYS_MASK) else WeekdayBit.ALL_DAYS_MASK
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY hour, minute, medicine")
    fun observe(): Flow<List<MedicationReminder>>
    @Query("SELECT * FROM reminders")
    suspend fun all(): List<MedicationReminder>
    @Query("SELECT * FROM reminders WHERE enabled = 1")
    suspend fun enabled(): List<MedicationReminder>
    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun find(id: String): MedicationReminder?
    @Upsert suspend fun save(reminder: MedicationReminder)
    @Query("DELETE FROM reminders WHERE id = :id") suspend fun delete(id: String)
}
