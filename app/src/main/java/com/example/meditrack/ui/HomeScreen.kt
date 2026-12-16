package com.example.meditrack.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meditrack.R
import com.example.meditrack.auth.AuthProvider
import com.example.meditrack.auth.SignedInUser
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.RecordSummary
import com.example.meditrack.ui.state.SummaryScope
import com.example.meditrack.ui.state.parseTime12h
import com.example.meditrack.ui.state.summary
import com.example.meditrack.ui.theme.*
import com.example.meditrack.util.Dates
import java.util.Calendar

/** The next enabled reminder, shown on the dashboard. */
data class NextReminder(val medicine: String, val time: String, val minutesUntil: Long)

@Composable
fun HomeScreen(
    records: List<MedicationRecord>,
    modifier: Modifier = Modifier,
    today: String = Dates.today(),
    hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
    nextReminder: NextReminder? = null,
    onLogDose: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
    onAddDemoRecords: () -> Unit = {},
    onOpenRecord: (MedicationRecord) -> Unit = {},
    summaryScope: SummaryScope = SummaryScope.TODAY,
    summary: RecordSummary = records.filter { it.date == today }.summary(),
    onSummaryScopeChange: (SummaryScope) -> Unit = {},
    user: SignedInUser? = null,
    onSignOut: () -> Unit = {},
) {
    var showAccountDialog by rememberSaveable { mutableStateOf(false) }
    if (showAccountDialog && user != null) {
        AccountDialog(
            user = user,
            onDismiss = { showAccountDialog = false },
            onSignOut = {
                showAccountDialog = false
                onSignOut()
            },
        )
    }
    val todayRecords = records.filter { it.date == today }
        .sortedBy { record -> parseTime12h(record.scheduledTime)?.let { (h, m) -> h * 60 + m } ?: Int.MAX_VALUE }
    val gap = Modifier.padding(bottom = 18.dp)
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("home-list"),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
    ) {
        item(key = "header") { TopGreeting(hour, gap, user = user, onOpenAccount = { showAccountDialog = true }) }
        item(key = "summary-scope") { SummaryScopeSelector(summaryScope, onSummaryScopeChange, Modifier.padding(bottom = 14.dp)) }
        item(key = "hero") { HeroCard(summary, summaryScope, today, gap) }
        item(key = "next-reminder") { NextReminderCard(nextReminder, onOpenReminders, gap) }
        if (records.isNotEmpty()) item(key = "actions") {
            Row(gap.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton(stringResource(R.string.action_log_dose), MediTrackIcons.Add, onLogDose, Modifier.weight(1f))
                OutlinedButton(
                    onClick = onOpenHistory,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = FieldShape,
                    border = BorderStroke(1.dp, TrackBackground),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = CardSurface, contentColor = TealInk),
                ) {
                    SmallIcon(MediTrackIcons.History, Teal)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_open_history), color = TealInk, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item(key = "records-header") {
            Box(Modifier.padding(bottom = 14.dp)) { RecordCountHeader(stringResource(R.string.home_today_records), todayRecords.size) }
        }
        when {
            records.isEmpty() -> item(key = "empty-records") {
                Box(gap) {
                    EmptyRecords {
                        PrimaryButton(stringResource(R.string.action_log_dose), MediTrackIcons.Add, onLogDose)
                        TextButton(onClick = onAddDemoRecords) { Text(stringResource(R.string.action_add_demo), color = Teal) }
                    }
                }
            }
            todayRecords.isEmpty() -> item(key = "empty-today") {
                Box(gap) {
                    EmptyRecords(
                        title = stringResource(R.string.empty_today_title),
                        message = stringResource(R.string.empty_today_message),
                    ) {
                        PrimaryButton(stringResource(R.string.action_log_dose), MediTrackIcons.Add, onLogDose)
                    }
                }
            }
            else -> itemsIndexed(todayRecords, key = { _, it -> "record-${it.id}" }, contentType = { _, _ -> "medication-record" }) { index, record ->
                TimelineItem(record, modifier = Modifier.animateItem(), isLast = index == todayRecords.lastIndex, onClick = { onOpenRecord(record) })
            }
        }
        item(key = "footer") { AcademicFooter(Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun TopGreeting(
    hour: Int,
    modifier: Modifier,
    user: SignedInUser? = null,
    onOpenAccount: () -> Unit = {},
) {
    val baseGreeting = stringResource(
        when (hour) {
            in 4..10 -> R.string.greeting_morning
            in 11..14 -> R.string.greeting_afternoon
            in 15..17 -> R.string.greeting_evening
            else -> R.string.greeting_night
        },
    )
    val greeting = if (user != null) stringResource(R.string.greeting_with_name, baseGreeting, user.displayName) else baseGreeting
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
    ) {
        val appName = stringResource(R.string.app_name)
        Box(
            Modifier
                .size(48.dp)
                .shadow(8.dp, RoundedCornerShape(16.dp), ambientColor = TealDeep.copy(alpha = 0.16f), spotColor = TealDeep.copy(alpha = 0.24f))
                .background(BrandGradient, RoundedCornerShape(16.dp))
                .semantics { contentDescription = appName },
            contentAlignment = Alignment.Center,
        ) {
            CapsuleIcon(WarmPeach, Modifier.size(29.dp), shell = CardSurface)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.home_eyebrow), style = MaterialTheme.typography.labelSmall, color = Teal)
            Text(greeting, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.home_app_description), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        val avatarShape = RoundedCornerShape(15.dp)
        if (user != null) {
            val accountLabel = stringResource(R.string.account_button_label, user.displayName)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(avatarShape)
                    .background(ReminderContainer, avatarShape)
                    .border(1.dp, ReminderAmber.copy(alpha = 0.28f), avatarShape)
                    .clickable(onClickLabel = accountLabel, onClick = onOpenAccount)
                    .semantics { contentDescription = accountLabel }
                    .testTag("account-avatar"),
                contentAlignment = Alignment.Center,
            ) {
                Text(user.initial, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = ReminderAmber)
            }
        } else {
            Box(
                Modifier
                    .size(44.dp)
                    .background(ReminderContainer, avatarShape)
                    .border(1.dp, ReminderAmber.copy(alpha = 0.22f), avatarShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MediTrackIcons.Person, contentDescription = stringResource(R.string.profile_illustration), tint = ReminderAmber, modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
private fun AccountDialog(
    user: SignedInUser,
    onDismiss: () -> Unit,
    onSignOut: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { IconBadge(MediTrackIcons.Person, ReminderAmber, ReminderContainer, 48.dp, 24.dp) },
        title = { Text(stringResource(R.string.account_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(user.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Text(
                    stringResource(
                        if (user.provider == AuthProvider.GOOGLE) R.string.account_verified_google
                        else R.string.account_verified_email,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Teal,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSignOut, modifier = Modifier.testTag("sign-out-button")) {
                SmallIcon(MediTrackIcons.Logout, MissedRed, 16.dp)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_sign_out), color = MissedRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = TextSecondary)
            }
        },
    )
}

/** Soft tactile pill switcher replacing cold wireframe Material SegmentedButtons. */
@Composable
private fun SummaryScopeSelector(scope: SummaryScope, onChange: (SummaryScope) -> Unit, modifier: Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(PanelBackground, RoundedCornerShape(16.dp))
            .padding(4.dp)
            .testTag("summary-scope"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SummaryScope.entries.forEach { option ->
            val selected = scope == option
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
                    .clickable(role = Role.Tab, onClick = { onChange(option) })
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(if (option == SummaryScope.TODAY) R.string.summary_scope_today else R.string.summary_scope_all),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (selected) TealInk else TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun HeroCard(summary: RecordSummary, scope: SummaryScope, today: String, modifier: Modifier) {
    val allRecords = scope == SummaryScope.ALL
    MedicalBanner(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (allRecords) stringResource(R.string.home_all_label) else stringResource(R.string.home_today_label, Dates.display(today)),
                    style = MaterialTheme.typography.labelMedium,
                    color = WarmSun.copy(alpha = 0.95f),
                )
                Text(stringResource(R.string.home_hero_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    when {
                        summary.total > 0 -> stringResource(R.string.progress_detail, summary.taken, summary.total)
                        allRecords -> stringResource(R.string.progress_hint_empty_all)
                        else -> stringResource(R.string.progress_hint_empty)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
            AdherenceRing(
                summary.adherence,
                stringResource(R.string.percent, summary.percent),
                stringResource(R.string.summary_adherence),
                size = 114.dp,
                strokeWidth = 10.dp,
                textStyle = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp),
                progressBrush = Brush.sweepGradient(listOf(WarmSun, Mint, Color.White, WarmSun)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroStat(MediTrackIcons.Calendar, summary.total, stringResource(R.string.summary_logged), Modifier.weight(1f))
            HeroStat(MediTrackIcons.Check, summary.taken, stringResource(R.string.summary_taken), Modifier.weight(1f))
            HeroStat(MediTrackIcons.Close, summary.missed, stringResource(R.string.summary_missed), Modifier.weight(1f))
        }
    }
}

@Composable
private fun HeroStat(icon: ImageVector, value: Int, label: String, modifier: Modifier) {
    Column(
        modifier
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallIcon(icon, WarmSun, 13.dp)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.92f))
        }
        Text("$value", style = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp), color = Color.White)
    }
}

@Composable
private fun NextReminderCard(next: NextReminder?, onOpenReminders: () -> Unit, modifier: Modifier) {
    SoftCard(
        modifier = modifier,
        color = if (next != null) ReminderContainer.copy(alpha = 0.55f) else CardSurface,
        padding = 16.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(MediTrackIcons.Bell, ReminderAmber, ReminderContainer, 46.dp, 22.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.next_reminder_title), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                if (next == null) {
                    Text(stringResource(R.string.next_reminder_none), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                } else {
                    Text(next.medicine, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    val totalHours = next.minutesUntil / 60
                    val days = totalHours / 24
                    val remHours = totalHours % 24
                    val minutes = next.minutesUntil % 60
                    val until = when {
                        days > 0 -> stringResource(R.string.next_reminder_in_days, days.toInt(), remHours.toInt())
                        totalHours > 0 -> stringResource(R.string.next_reminder_in_hours, totalHours.toInt(), minutes.toInt())
                        else -> stringResource(R.string.next_reminder_in_minutes, minutes.toInt())
                    }
                    Text(stringResource(R.string.next_reminder_at, next.time, until), style = MaterialTheme.typography.bodyMedium, color = ReminderAmber)
                }
            }
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(CardSurface, CircleShape)
                    .border(1.dp, TrackBackground, CircleShape)
                    .clickable(onClick = onOpenReminders)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    stringResource(if (next == null) R.string.action_set_reminder else R.string.action_manage),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TealInk,
                )
            }
        }
    }
}

@Composable
private fun TimelineItem(record: MedicationRecord, isLast: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (record.status == DoseStatus.TAKEN) TakenGreen else MissedRed
    val (clock, period) = record.scheduledTime.split(" ").let { it.first() to it.getOrElse(1) { "" } }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(54.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(clock, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(period, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.size(14.dp).background(color.copy(alpha = 0.18f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
            }
            if (!isLast) Box(Modifier.width(2.dp).weight(1f).background(TrackBackground))
        }
        RecordCard(record, Modifier.weight(1f).padding(start = 6.dp, bottom = 16.dp), onClick = onClick)
    }
}

@Composable
private fun AcademicFooter(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(PanelBackground.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .border(1.dp, TrackBackground.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SmallIcon(MediTrackIcons.Shield, ReminderAmber, 20.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.home_disclaimer), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(stringResource(R.string.footer_project), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(stringResource(R.string.footer_disclaimer), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1600)
@Composable
private fun HomeScreenPreview() {
    MediTrackTheme {
        HomeScreen(records = demoMedicationRecords(), hour = 8, nextReminder = NextReminder("Obat Simulasi A", "12:00 PM", 135))
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1400)
@Composable
private fun EmptyHomeScreenPreview() {
    MediTrackTheme { HomeScreen(records = emptyList()) }
}
