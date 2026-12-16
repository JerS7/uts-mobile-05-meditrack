package com.example.meditrack.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.meditrack.R
import com.example.meditrack.reminders.DuplicateReminderException
import com.example.meditrack.reminders.MedicationReminder
import com.example.meditrack.reminders.ReminderManager
import com.example.meditrack.reminders.ReminderRepeat
import com.example.meditrack.reminders.WeekdayBit
import com.example.meditrack.ui.state.MAX_NAME_LENGTH
import com.example.meditrack.ui.state.formatTime12h
import com.example.meditrack.ui.state.parseTime12h
import com.example.meditrack.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Flexible medication reminders supporting one-time, daily, and selected-weekdays schedules. */
@Composable
fun ReminderScreen(
    modifier: Modifier = Modifier,
    searchMedicines: suspend (String) -> List<String> = { emptyList() },
) {
    val context = LocalContext.current
    val manager = remember(context) { ReminderManager.get(context) }
    val scope = rememberCoroutineScope()
    var reminders by remember { mutableStateOf<List<MedicationReminder>?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var notificationsAllowed by remember { mutableStateOf(manager.notificationsAllowed()) }
    var exactAllowed by remember { mutableStateOf(manager.exactAllowed()) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    // The reminder being edited keeps its ID, schedule, and on/off state when saved again.
    var name by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf<String?>(null) }
    var repeatMode by rememberSaveable { mutableStateOf(ReminderRepeat.DAILY) }
    var daysMask by rememberSaveable { mutableIntStateOf(WeekdayBit.MON.bit or WeekdayBit.THU.bit) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingEnabled by rememberSaveable { mutableStateOf(true) }

    fun clearForm() {
        name = ""
        time = null
        repeatMode = ReminderRepeat.DAILY
        daysMask = WeekdayBit.MON.bit or WeekdayBit.THU.bit
        editingId = null
        editingEnabled = true
    }

    val failedUpdate = stringResource(R.string.reminder_update_failed)
    val duplicateError = stringResource(R.string.reminder_duplicate_error)
    val missingInput = stringResource(R.string.reminder_missing_input)
    val missingDays = stringResource(R.string.reminder_missing_days)
    val savedText = stringResource(R.string.reminder_saved)
    val savedNoNotificationText = stringResource(R.string.reminder_saved_no_notifications)
    val editHint = stringResource(R.string.reminder_edit_hint)

    fun refreshPermissions() {
        notificationsAllowed = manager.notificationsAllowed()
        exactAllowed = manager.exactAllowed()
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refreshPermissions()
    }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshPermissions()
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, manager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPermissions()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(manager, attempt) {
        loadError = false
        try {
            manager.reminders.collect { reminders = it }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadError = true
        }
    }
    fun change(action: suspend () -> Unit, success: () -> Unit = {}) {
        working = true; error = null; message = null
        scope.launch {
            try {
                action()
                success()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: DuplicateReminderException) {
                error = duplicateError
            } catch (_: Exception) {
                error = failedUpdate
            } finally {
                working = false
            }
        }
    }
    if (working) AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Text(stringResource(R.string.reminder_working)) })

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("reminder-page")
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        PageHeader(
            stringResource(R.string.reminder_title),
            stringResource(R.string.reminder_subtitle),
            MediTrackIcons.Bell,
            accentColor = ReminderAmber,
            accentContainer = ReminderContainer,
        )
        if (!notificationsAllowed || !exactAllowed) {
            SoftCard(color = ReminderContainer, padding = 16.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(MediTrackIcons.Info, ReminderAmber, CardSurface, 36.dp, 18.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (!notificationsAllowed) {
                            Text(stringResource(R.string.reminder_notifications_off), style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                            FlowRow {
                                if (Build.VERSION.SDK_INT >= 33) TextButton(onClick = {
                                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }) { Text(stringResource(R.string.reminder_allow_notifications), color = ReminderAmber) }
                                TextButton(onClick = {
                                    val intent = if (Build.VERSION.SDK_INT >= 26) Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    settings.launch(intent)
                                }) { Text(stringResource(R.string.reminder_notification_settings), color = ReminderAmber) }
                            }
                        }
                        if (!exactAllowed) {
                            Text(stringResource(R.string.reminder_exact_off), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            if (Build.VERSION.SDK_INT >= 31) TextButton(onClick = {
                                settings.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")))
                            }) { Text(stringResource(R.string.reminder_allow_exact), color = ReminderAmber) }
                        }
                    }
                }
            }
        }
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconBadge(if (editingId == null) MediTrackIcons.Add else MediTrackIcons.Edit, Teal, TealContainer, 32.dp, 16.dp)
                Text(
                    stringResource(if (editingId == null) R.string.reminder_form_new else R.string.reminder_form_edit),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            MedicineNameField(
                value = name,
                onValueChange = { name = it.take(MAX_NAME_LENGTH); error = null; message = null },
                searchMedicines = searchMedicines,
            )
            TimeField(stringResource(R.string.field_reminder_time), time, { time = it; error = null; message = null })

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.field_reminder_repeat), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                val repeatOptions = listOf(
                    ReminderRepeat.DAILY to R.string.repeat_daily,
                    ReminderRepeat.WEEKLY to R.string.repeat_weekly,
                    ReminderRepeat.ONCE to R.string.repeat_once,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PanelBackground, RoundedCornerShape(16.dp))
                        .padding(4.dp)
                        .testTag("reminder-repeat-selector"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    repeatOptions.forEach { (option, labelRes) ->
                        val selected = repeatMode == option
                        val pillShape = RoundedCornerShape(12.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (selected) Modifier.shadow(3.dp, pillShape, ambientColor = TextPrimary.copy(alpha = 0.08f))
                                    else Modifier,
                                )
                                .clip(pillShape)
                                .background(if (selected) CardSurface else Color.Transparent, pillShape)
                                .clickable(role = Role.Tab, onClick = { repeatMode = option; error = null; message = null })
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) TealInk else TextSecondary,
                            )
                        }
                    }
                }
            }

            if (repeatMode == ReminderRepeat.WEEKLY) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.field_reminder_days), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WeekdayBit.entries.forEach { day ->
                            val selected = WeekdayBit.isSelected(daysMask, day)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    daysMask = WeekdayBit.toggle(daysMask, day)
                                    error = null
                                    message = null
                                },
                                label = { Text(weekdayShortLabel(day)) },
                                leadingIcon = if (selected) ({ SmallIcon(MediTrackIcons.Check, TealInk, 14.dp) }) else null,
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TealContainer,
                                    selectedLabelColor = TealInk,
                                ),
                                modifier = Modifier.testTag("weekday-${day.name}"),
                            )
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().background(PageTint, RoundedCornerShape(12.dp)).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallIcon(MediTrackIcons.Info, ReminderAmber, 16.dp)
                Text(stringResource(R.string.reminder_notification_hint), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            PrimaryButton(
                text = stringResource(if (editingId == null) R.string.reminder_save else R.string.reminder_update),
                icon = MediTrackIcons.Bell,
                enabled = !working && reminders != null && !loadError,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val parsed = time?.let(::parseTime12h)
                    val chosenMask = if (repeatMode == ReminderRepeat.WEEKLY) (daysMask and WeekdayBit.ALL_DAYS_MASK) else WeekdayBit.ALL_DAYS_MASK
                    when {
                        name.isBlank() || parsed == null -> error = missingInput
                        repeatMode == ReminderRepeat.WEEKLY && chosenMask == 0 -> error = missingDays
                        else -> {
                            val reminder = MedicationReminder(
                                medicine = name.trim(),
                                hour = parsed.first,
                                minute = parsed.second,
                                enabled = editingEnabled,
                                repeatMode = repeatMode.name,
                                daysMask = chosenMask,
                            ).let { r -> editingId?.let { r.copy(id = it) } ?: r }
                            change({ manager.save(reminder) }) {
                                clearForm()
                                message = if (notificationsAllowed) savedText else savedNoNotificationText
                            }
                        }
                    }
                },
            )
            if (editingId != null) TextButton(onClick = { clearForm(); message = null; error = null }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel), color = TextSecondary)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            message?.let { Text(it, color = TakenGreen) }
        }
        val reminderCount = reminders?.size ?: 0
        RecordCountHeader(
            stringResource(R.string.reminder_list_title), reminderCount,
            countText = stringResource(R.string.reminder_count, reminderCount),
        )
        when {
            loadError -> {
                Text(stringResource(R.string.reminder_load_failed))
                TextButton(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
            }
            reminders == null -> CircularProgressIndicator()
            reminders!!.isEmpty() -> EmptyRecords(stringResource(R.string.reminder_empty), stringResource(R.string.reminder_empty_message))
            else -> reminders!!.forEach { reminder ->
                val label = formatTime12h(reminder.hour, reminder.minute)
                val switchLabel = stringResource(R.string.reminder_switch_label, reminder.medicine, label)
                val clock = label.substringBefore(" ")
                val period = label.substringAfter(" ")
                SoftCard(padding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(
                            Modifier.background(if (reminder.enabled) ReminderContainer else PanelBackground, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(clock, style = MaterialTheme.typography.titleLarge, color = if (reminder.enabled) ReminderAmber else TextSecondary)
                            Text(period, style = MaterialTheme.typography.labelSmall, color = if (reminder.enabled) ReminderAmber else TextSecondary)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(reminder.medicine, style = MaterialTheme.typography.titleMedium)
                            Text(reminderScheduleSummary(reminder, label), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        Switch(
                            checked = reminder.enabled, enabled = !working,
                            modifier = Modifier.semantics { contentDescription = switchLabel },
                            colors = SwitchDefaults.colors(checkedTrackColor = Teal),
                            onCheckedChange = { enabled ->
                                change({ manager.save(reminder.copy(enabled = enabled)) }) {
                                    if (editingId == reminder.id) editingEnabled = enabled
                                }
                            },
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(enabled = !working, onClick = {
                            editingId = reminder.id
                            editingEnabled = reminder.enabled
                            name = reminder.medicine
                            time = label
                            repeatMode = reminder.repeat
                            daysMask = if (reminder.repeat == ReminderRepeat.WEEKLY) reminder.daysMask else (WeekdayBit.MON.bit or WeekdayBit.THU.bit)
                            error = null
                            message = editHint
                        }) {
                            SmallIcon(MediTrackIcons.Edit, Teal, 16.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_edit), color = Teal)
                        }
                        TextButton(enabled = !working, onClick = {
                            change({ manager.delete(reminder.id) }) { if (editingId == reminder.id) clearForm() }
                        }) {
                            SmallIcon(MediTrackIcons.Trash, MissedRed, 16.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_delete), color = MissedRed)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun weekdayShortLabel(day: WeekdayBit): String = stringResource(
    when (day) {
        WeekdayBit.MON -> R.string.day_short_mon
        WeekdayBit.TUE -> R.string.day_short_tue
        WeekdayBit.WED -> R.string.day_short_wed
        WeekdayBit.THU -> R.string.day_short_thu
        WeekdayBit.FRI -> R.string.day_short_fri
        WeekdayBit.SAT -> R.string.day_short_sat
        WeekdayBit.SUN -> R.string.day_short_sun
    },
)

@Composable
private fun reminderScheduleSummary(reminder: MedicationReminder, timeLabel: String): String = when (reminder.repeat) {
    ReminderRepeat.DAILY -> stringResource(R.string.reminder_daily_at, timeLabel)
    ReminderRepeat.ONCE -> stringResource(R.string.reminder_once_at, timeLabel)
    ReminderRepeat.WEEKLY -> {
        val selected = WeekdayBit.entries.filter { WeekdayBit.isSelected(reminder.daysMask, it) }
        if (selected.size == WeekdayBit.entries.size) {
            stringResource(R.string.reminder_daily_at, timeLabel)
        } else {
            val daysText = selected.map { weekdayShortLabel(it) }.joinToString(", ")
            stringResource(R.string.reminder_weekly_at, daysText, timeLabel)
        }
    }
}
