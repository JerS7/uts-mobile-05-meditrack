package com.example.meditrack.ui.state

import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import kotlin.math.abs

/** Maximum difference (in minutes) from scheduled time that still counts as on schedule. */
const val ON_TIME_TOLERANCE_MINUTES = 10

/**
 * Evaluates whether a dose was taken within ±[ON_TIME_TOLERANCE_MINUTES] of its schedule.
 * This measures schedule punctuality only, not a clinical or therapeutic decision.
 */
sealed interface ScheduleJudgment {
    val isCompliant: Boolean

    /** Taken within ±10 minutes of scheduled time. [deltaMinutes] > 0 means after schedule, < 0 before. */
    data class OnTime(val deltaMinutes: Int) : ScheduleJudgment {
        override val isCompliant: Boolean get() = true
    }

    /** Taken more than 10 minutes earlier or later than scheduled. */
    data class OffSchedule(val deltaMinutes: Int) : ScheduleJudgment {
        override val isCompliant: Boolean get() = false
    }

    /** Dose was missed (or lacks valid times to confirm punctuality). */
    data object Missed : ScheduleJudgment {
        override val isCompliant: Boolean get() = false
    }
}

fun evaluateScheduleJudgment(
    status: DoseStatus,
    scheduledTime: String?,
    actualTime: String?,
    toleranceMinutes: Int = ON_TIME_TOLERANCE_MINUTES,
): ScheduleJudgment {
    if (status == DoseStatus.MISSED) return ScheduleJudgment.Missed
    val scheduled = scheduledTime?.let(::parseTime12h) ?: return ScheduleJudgment.Missed
    val actual = actualTime?.let(::parseTime12h) ?: return ScheduleJudgment.Missed
    val scheduledTotal = scheduled.first * 60 + scheduled.second
    val actualTotal = actual.first * 60 + actual.second
    var diff = actualTotal - scheduledTotal
    // Handle late-night schedule taken right after midnight (for example 11:55 PM -> 12:02 AM).
    if (diff < -720) diff += 1440
    return if (abs(diff) <= toleranceMinutes) {
        ScheduleJudgment.OnTime(diff)
    } else {
        ScheduleJudgment.OffSchedule(diff)
    }
}

fun MedicationRecord.scheduleJudgment(toleranceMinutes: Int = ON_TIME_TOLERANCE_MINUTES): ScheduleJudgment =
    evaluateScheduleJudgment(status, scheduledTime, actualTime, toleranceMinutes)

/** Counts for a set of records. The percentage drops fractions, so 2 of 3 is 66%. */
data class RecordSummary(val total: Int, val taken: Int, val missed: Int) {
    val adherence: Float get() = if (total == 0) 0f else taken.toFloat() / total
    val percent: Int get() = if (total == 0) 0 else taken * 100 / total
}

fun List<MedicationRecord>.summary() = RecordSummary(
    total = size,
    taken = count { it.status == DoseStatus.TAKEN },
    missed = count { it.status == DoseStatus.MISSED },
)

/** Which records the dashboard counts: today's only, or every record in the database. */
enum class SummaryScope { TODAY, ALL }

enum class StatusFilter { ALL, TAKEN, MISSED }

/**
 * What the Riwayat page asks the database for. The database does the filtering
 * (see MedicationDao.observeFiltered); an empty [query] and a null [date] mean "every".
 */
data class HistoryFilter(
    val query: String = "",
    val status: StatusFilter = StatusFilter.ALL,
    val date: String? = null,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || status != StatusFilter.ALL || date != null

    /** The status text stored in the database, or null for every status. */
    val statusValue: String?
        get() = when (status) {
            StatusFilter.ALL -> null
            StatusFilter.TAKEN -> DoseStatus.TAKEN.name
            StatusFilter.MISSED -> DoseStatus.MISSED.name
        }

    /** Trimmed search text for LIKE. %, _ and \ are escaped, so they match themselves. */
    val searchText: String
        get() = query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
