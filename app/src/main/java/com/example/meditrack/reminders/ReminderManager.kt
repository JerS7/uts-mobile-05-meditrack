package com.example.meditrack.reminders

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.meditrack.MainActivity
import com.example.meditrack.R
import com.example.meditrack.data.MediTrackDatabase
import com.example.meditrack.data.toEntity
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.formatTime12h
import com.example.meditrack.util.Dates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

class DuplicateReminderException : IllegalArgumentException("Pengingat dengan jadwal yang sama sudah ada")

class ReminderManager private constructor(private val context: Context) {
    private val database = MediTrackDatabase.getInstance(context)
    private val dao = database.reminders()
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()
    private val workScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private suspend fun <T> update(block: suspend () -> T): T =
        workScope.async { mutex.withLock { block() } }.await()
    val reminders = dao.observe()

    fun exactAllowed() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
    fun notificationsAllowed(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val channel = if (Build.VERSION.SDK_INT >= 26) context.getSystemService(NotificationManager::class.java).getNotificationChannel(CHANNEL) else null
        return channel == null || channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    private fun pending(id: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java).apply {
            data = Uri.parse("meditrack://reminder/$id")
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_IS_SNOOZE, false)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun pendingSnooze(id: String): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java).apply {
            data = Uri.parse("meditrack://reminder-snooze/$id")
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_IS_SNOOZE, true)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleAt(triggerAtMillis: Long, intent: PendingIntent) {
        if (exactAllowed()) {
            try {
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, intent)
                return
            } catch (_: SecurityException) { /* Permission may have just changed. */ }
        }
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, intent)
    }

    private fun schedule(reminder: MedicationReminder) {
        val time = nextReminderTime(
            reminder.hour, reminder.minute,
            repeat = reminder.repeat, daysMask = reminder.daysMask,
        )
        scheduleAt(time, pending(reminder.id))
    }

    suspend fun save(reminder: MedicationReminder) = update {
        val cleanMedicine = reminder.medicine.trim()
        require(cleanMedicine.isNotBlank() && cleanMedicine.length <= 60)
        require(reminder.hour in 0..23 && reminder.minute in 0..59)
        if (reminder.repeat == ReminderRepeat.WEEKLY) {
            require((reminder.daysMask and WeekdayBit.ALL_DAYS_MASK) != 0)
        }
        val normalized = reminder.copy(
            medicine = cleanMedicine,
            daysMask = if (reminder.repeat == ReminderRepeat.WEEKLY) (reminder.daysMask and WeekdayBit.ALL_DAYS_MASK) else WeekdayBit.ALL_DAYS_MASK,
        )
        val hasOverlap = dao.all().any { existing ->
            existing.id != normalized.id &&
                existing.medicine.trim().equals(cleanMedicine, ignoreCase = true) &&
                existing.hour == normalized.hour &&
                existing.minute == normalized.minute &&
                (existing.effectiveDaysMask and normalized.effectiveDaysMask) != 0
        }
        if (hasOverlap) throw DuplicateReminderException()

        val previous = dao.find(normalized.id)
        dao.save(normalized)
        try {
            if (normalized.enabled) schedule(normalized) else cancel(normalized.id)
        } catch (error: Exception) {
            if (previous == null) dao.delete(normalized.id) else dao.save(previous)
            throw error
        }
    }

    suspend fun delete(id: String) = update {
        dao.delete(id)
        cancel(id)
    }

    private fun cancel(id: String) {
        alarms.cancel(pending(id))
        alarms.cancel(pendingSnooze(id))
        NotificationManagerCompat.from(context).cancel(id, 0)
    }

    suspend fun reschedule() = update {
        dao.enabled().forEach { schedule(it) }
    }

    suspend fun deliver(id: String, isSnooze: Boolean = false) = update {
        val stored = dao.find(id) ?: return@update
        if (!isSnooze && !stored.enabled) return@update
        if (!isSnooze) {
            if (stored.repeat == ReminderRepeat.ONCE) {
                // One-time reminders disable themselves after firing once.
                dao.save(stored.copy(enabled = false))
                alarms.cancel(pending(stored.id))
            } else {
                // Schedule next matching occurrence (tomorrow for DAILY, next chosen weekday for WEEKLY).
                schedule(stored)
            }
        }
        val firedAt = System.currentTimeMillis()
        val scheduledTime = formatTime12h(stored.hour, stored.minute)
        // Skip alarm if the user already logged this medicine for this schedule today.
        if (database.medicationDao().hasRecordForSchedule(Dates.today(firedAt), stored.medicine, scheduledTime)) {
            return@update
        }
        createChannel()
        if (!notificationsAllowed()) return@update

        // Tapping the notification silences the alarm and opens the prefilled form.
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                action = MainActivity.ACTION_LOG_DOSE
                data = Uri.parse("meditrack://log/$id")
                putExtra(EXTRA_REMINDER_ID, id)
                putExtra(MainActivity.EXTRA_MEDICINE, stored.medicine)
                putExtra(MainActivity.EXTRA_SCHEDULED_TIME, scheduledTime)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarmSound = resolveAlarmSoundUri()
        val text = context.getString(R.string.notification_text, stored.medicine, scheduledTime)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(context.getString(R.string.notification_big_text, stored.medicine, scheduledTime)))
            .setContentIntent(open)
            .setSound(alarmSound)
            .setVibrate(ALARM_VIBRATION_PATTERN)
            .addAction(
                R.drawable.ic_reminder,
                context.getString(R.string.notification_action_taken),
                actionIntent(id, DoseStatus.TAKEN, firedAt),
            )
            .addAction(
                R.drawable.ic_reminder,
                context.getString(R.string.notification_action_snooze),
                snoozeIntent(id, firedAt),
            )
            .addAction(
                R.drawable.ic_reminder,
                context.getString(R.string.notification_action_missed),
                actionIntent(id, DoseStatus.MISSED, firedAt),
            )
            .setAutoCancel(true)
            .setTimeoutAfter(ALARM_RING_TIMEOUT_MS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
            .apply {
                // Loop the alarm ringtone continuously until the user acts or dismisses it.
                flags = flags or Notification.FLAG_INSISTENT
            }
        try {
            NotificationManagerCompat.from(context).notify(id, 0, notification)
        } catch (_: SecurityException) {
            /* The user can revoke notification access at any time. */
        }
    }

    /** Silences the active alarm and rings again in [SNOOZE_MINUTES] (within the 10-min window). */
    suspend fun snooze(id: String, now: Long = System.currentTimeMillis()) = update {
        NotificationManagerCompat.from(context).cancel(id, 0)
        if (dao.find(id) == null) return@update
        scheduleAt(now + SNOOZE_MINUTES * 60_000L, pendingSnooze(id))
    }

    private fun actionIntent(id: String, status: DoseStatus, firedAt: Long): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderActionReceiver::class.java).apply {
            data = Uri.parse("meditrack://reminder/$id/${status.name.lowercase()}")
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_STATUS, status.name)
            putExtra(EXTRA_FIRED_AT, firedAt)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun snoozeIntent(id: String, firedAt: Long): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderActionReceiver::class.java).apply {
            data = Uri.parse("meditrack://reminder/$id/snooze")
            putExtra(EXTRA_REMINDER_ID, id)
            putExtra(EXTRA_SNOOZE, true)
            putExtra(EXTRA_FIRED_AT, firedAt)
        }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /**
     * Saves a Taken or Missed record from an alarm button and silences any pending snooze.
     * The record ID is fixed per reminder and day, so repeated taps update one record.
     */
    suspend fun logFromNotification(id: String, status: DoseStatus, firedAt: Long, now: Long = System.currentTimeMillis()) = update {
        NotificationManagerCompat.from(context).cancel(id, 0)
        alarms.cancel(pendingSnooze(id))
        val reminder = dao.find(id) ?: return@update
        val date = Dates.today(firedAt)
        val actual = Calendar.getInstance().apply { timeInMillis = now }
        database.medicationDao().save(
            MedicationRecord(
                id = notificationRecordId(id, date),
                name = reminder.medicine,
                scheduledTime = formatTime12h(reminder.hour, reminder.minute),
                actualTime = if (status == DoseStatus.TAKEN) formatTime12h(actual.get(Calendar.HOUR_OF_DAY), actual.get(Calendar.MINUTE)) else null,
                note = context.getString(R.string.notification_record_note),
                status = status,
                date = date,
            ).toEntity(),
        )
    }

    private fun resolveAlarmSoundUri(): Uri =
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.deleteNotificationChannel(LEGACY_CHANNEL)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.notification_channel_description)
                    setSound(resolveAlarmSoundUri(), audioAttributes)
                    enableVibration(true)
                    vibrationPattern = ALARM_VIBRATION_PATTERN
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                },
            )
        }
    }

    companion object {
        private const val LEGACY_CHANNEL = "medication_reminders"
        const val CHANNEL = "medication_alarm_v2"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_STATUS = "status"
        const val EXTRA_SNOOZE = "snooze"
        const val EXTRA_IS_SNOOZE = "is_snooze"
        const val EXTRA_FIRED_AT = "fired_at"
        const val SNOOZE_MINUTES = 5L
        private const val ALARM_RING_TIMEOUT_MS = 5 * 60_000L
        private val ALARM_VIBRATION_PATTERN = longArrayOf(0, 600, 400, 600, 400, 800)

        fun notificationRecordId(reminderId: String, date: String) = "reminder-$reminderId-$date"

        @Volatile private var instance: ReminderManager? = null
        fun get(context: Context): ReminderManager = instance ?: synchronized(this) {
            instance ?: ReminderManager(context.applicationContext).also { instance = it }
        }
    }
}
