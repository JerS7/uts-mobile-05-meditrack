package com.example.meditrack.ui

import androidx.compose.foundation.background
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

/**
 * Dashboard: app name, counts from the database for today or for every record ([summaryScope]),
 * next reminder, and a timeline of today's doses. [summary] comes from a COUNT query in the DAO;
 * the default only exists for previews and tests.
 */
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
    // The timeline runs through the day by scheduled time, not by when each record was added.
    val todayRecords = records.filter { it.date == today }
        .sortedBy { record -> parseTime12h(record.scheduledTime)?.let { (h, m) -> h * 60 + m } ?: Int.MAX_VALUE }
    val gap = Modifier.padding(bottom = 20.dp)
    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("home-list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
    ) {
        item(key = "header") { TopGreeting(hour, gap, user = user, onOpenAccount = { showAccountDialog = true }) }
        item(key = "summary-scope") { SummaryScopeSelector(summaryScope, onSummaryScopeChange, Modifier.padding(bottom = 12.dp)) }
        item(key = "hero") { HeroCard(summary, summaryScope, today, gap) }
        item(key = "next-reminder") { NextReminderCard(nextReminder, onOpenReminders, gap) }
        if (records.isNotEmpty()) item(key = "actions") {
            Row(gap.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryButton(stringResource(R.string.action_log_dose), MediTrackIcons.Add, onLogDose, Modifier.weight(1f))
                OutlinedButton(
                    onClick = onOpenHistory, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = FieldShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, TealLight),
                ) {
                    SmallIcon(MediTrackIcons.History, Teal)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_open_history), color = Teal)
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
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // App logo: a capsule on the brand gradient.
        val appName = stringResource(R.string.app_name)
        Box(
            Modifier.size(48.dp)
                .shadow(8.dp, RoundedCornerShape(16.dp), spotColor = Teal.copy(alpha = 0.4f))
                .background(BrandGradient, RoundedCornerShape(16.dp))
                .semantics { contentDescription = appName },
            contentAlignment = Alignment.Center,
        ) {
            CapsuleIcon(Mint, Modifier.size(30.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(greeting, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.home_eyebrow), style = MaterialTheme.typography.labelSmall, color = Teal)
            Text(stringResource(R.string.home_app_description), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (user != null) {
            val accountLabel = stringResource(R.string.account_button_label, user.displayName)
            Box(
                Modifier.size(44.dp)
                    .clip(CircleShape)
                    .background(TealContainer, CircleShape)
                    .clickable(onClickLabel = accountLabel, onClick = onOpenAccount)
                    .semantics { contentDescription = accountLabel }
                    .testTag("account-avatar"),
                contentAlignment = Alignment.Center,
            ) {
                Text(user.initial, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = TealInk)
            }
        } else {
            Box(Modifier.size(44.dp).background(TealContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(MediTrackIcons.Person, contentDescription = stringResource(R.string.profile_illustration), tint = Teal, modifier = Modifier.size(22.dp))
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
        icon = { IconBadge(MediTrackIcons.Person, Teal, TealContainer, 48.dp, 24.dp) },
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

@Composable
private fun SummaryScopeSelector(scope: SummaryScope, onChange: (SummaryScope) -> Unit, modifier: Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth().testTag("summary-scope")) {
        SummaryScope.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = scope == option,
                onClick = { onChange(option) },
                shape = SegmentedButtonDefaults.itemShape(index, SummaryScope.entries.size),
                colors = SegmentedButtonDefaults.colors(activeContainerColor = TealContainer, activeContentColor = TealInk),
            ) {
                Text(stringResource(if (option == SummaryScope.TODAY) R.string.summary_scope_today else R.string.summary_scope_all))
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
                    style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f),
                )
                Text(stringResource(R.string.home_hero_title), style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(
                    when {
                        summary.total > 0 -> stringResource(R.string.progress_detail, summary.taken, summary.total)
                        allRecords -> stringResource(R.string.progress_hint_empty_all)
                        else -> stringResource(R.string.progress_hint_empty)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f),
                )
            }
            AdherenceRing(
                summary.adherence, stringResource(R.string.percent, summary.percent), stringResource(R.string.summary_adherence),
                size = 116.dp, strokeWidth = 11.dp,
                textStyle = MaterialTheme.typography.displaySmall.copy(fontSize = 26.sp),
                progressBrush = Brush.sweepGradient(listOf(Mint, Color.White, Mint)),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroStat(MediTrackIcons.Calendar, summary.total, stringResource(R.string.summary_logged), Modifier.weight(1f))
            HeroStat(MediTrackIcons.Check, summary.taken, stringResource(R.string.summary_taken), Modifier.weight(1f))
            HeroStat(MediTrackIcons.Close, summary.missed, stringResource(R.string.summary_missed), Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun HeroStat(icon: ImageVector, value: Int, label: String, modifier: Modifier) {
    Column(
        modifier.background(Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallIcon(icon, Color.White, 14.dp)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
        }
        Text("$value", style = MaterialTheme.typography.displaySmall, color = Color.White)
    }
}

@Composable
private fun NextReminderCard(next: NextReminder?, onOpenReminders: () -> Unit, modifier: Modifier) {
    SoftCard(modifier, padding = 16.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(MediTrackIcons.Bell, ReminderAmber, ReminderContainer, 48.dp, 24.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.next_reminder_title), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                if (next == null) {
                    Text(stringResource(R.string.next_reminder_none), style = MaterialTheme.typography.titleSmall)
                } else {
                    Text(next.medicine, style = MaterialTheme.typography.titleMedium)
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
            TextButton(onClick = onOpenReminders) {
                Text(stringResource(if (next == null) R.string.action_set_reminder else R.string.action_manage), color = Teal, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** A dose on today's timeline: scheduled time on the left, a dot and line, then the card. */
@Composable
private fun TimelineItem(record: MedicationRecord, isLast: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (record.status == DoseStatus.TAKEN) TakenGreen else MissedRed
    val (clock, period) = record.scheduledTime.split(" ").let { it.first() to it.getOrElse(1) { "" } }
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(54.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(clock, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(period, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.size(14.dp).background(color.copy(alpha = 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
            }
            if (!isLast) Box(Modifier.width(2.dp).weight(1f).background(TrackBackground))
        }
        RecordCard(record, Modifier.weight(1f).padding(start = 4.dp, bottom = 16.dp), onClick = onClick)
    }
}

@Composable
private fun AcademicFooter(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().background(TealContainer.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SmallIcon(MediTrackIcons.Shield, Teal, 22.dp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.home_disclaimer), style = MaterialTheme.typography.bodyMedium, color = TealInk)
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
