package com.example.meditrack.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.meditrack.R
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.HistoryFilter
import com.example.meditrack.ui.state.StatusFilter
import com.example.meditrack.ui.state.summary
import com.example.meditrack.ui.theme.*
import com.example.meditrack.util.Dates

/**
 * Records grouped by day, with name search, status, and date filters. [records] already
 * match [filter]: the database does the filtering. [databaseEmpty] tells "no records at all"
 * apart from "nothing matches". Tapping a record opens its detail page.
 */
@Composable
fun HistoryScreen(
    records: List<MedicationRecord>,
    modifier: Modifier = Modifier,
    filter: HistoryFilter = HistoryFilter(),
    databaseEmpty: Boolean = records.isEmpty() && !filter.isActive,
    today: String = Dates.today(),
    onFilterChange: (HistoryFilter) -> Unit = {},
    onOpen: (MedicationRecord) -> Unit = {},
) {
    val summary = records.summary()
    val focus = LocalFocusManager.current

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("history-list"),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            PageHeader(stringResource(R.string.history_title), stringResource(R.string.history_subtitle), MediTrackIcons.History)
        }
        item(key = "filters") {
            SoftCard(padding = 16.dp) {
                val clearLabel = stringResource(R.string.search_clear)
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { onFilterChange(filter.copy(query = it)) },
                    modifier = Modifier.fillMaxWidth().testTag("history-search"),
                    label = { Text(stringResource(R.string.search_label)) },
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { SmallIcon(MediTrackIcons.Search, Teal) },
                    trailingIcon = if (filter.query.isNotEmpty()) ({
                        IconButton(
                            onClick = { onFilterChange(filter.copy(query = "")) },
                            modifier = Modifier.semantics { contentDescription = clearLabel },
                        ) { SmallIcon(MediTrackIcons.Close, TextSecondary) }
                    }) else null,
                    singleLine = true,
                    shape = FieldShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardSurface,
                        unfocusedContainerColor = PageTint,
                        focusedBorderColor = Teal,
                        unfocusedBorderColor = TrackBackground,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusFilter.entries.forEach { option ->
                        val selected = filter.status == option
                        FilterChip(
                            selected = selected,
                            onClick = { onFilterChange(filter.copy(status = option)) },
                            leadingIcon = if (selected) ({ SmallIcon(MediTrackIcons.Check, TealInk, 16.dp) }) else null,
                            label = {
                                Text(stringResource(when (option) {
                                    StatusFilter.ALL -> R.string.filter_all
                                    StatusFilter.TAKEN -> R.string.status_taken
                                    StatusFilter.MISSED -> R.string.status_missed
                                }))
                            },
                            shape = CircleShape,
                            modifier = Modifier.testTag("status-filter-${option.name}"),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(
                        stringResource(R.string.filter_date), filter.date, { onFilterChange(filter.copy(date = it)) }, Modifier.weight(1f),
                        emptyText = stringResource(R.string.filter_all_dates), latestDate = today,
                    )
                    if (filter.date != null) TextButton(onClick = { onFilterChange(filter.copy(date = null)) }) {
                        Text(stringResource(R.string.filter_clear_date), color = Teal)
                    }
                }
            }
        }
        item(key = "records-header") {
            SoftCard(color = TealContainer.copy(alpha = 0.45f), padding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    AdherenceRing(
                        summary.adherence, stringResource(R.string.percent, summary.percent), "",
                        size = 64.dp, strokeWidth = 6.dp, color = Teal, track = TrackBackground, textColor = TealInk,
                        textStyle = MaterialTheme.typography.titleSmall,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        RecordCountHeader(stringResource(R.string.history_records), records.size)
                        Text(stringResource(R.string.history_summary, summary.taken, summary.missed, summary.percent), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
        if (records.isEmpty()) {
            item(key = "empty-records") {
                if (databaseEmpty) EmptyRecords()
                else EmptyRecords(stringResource(R.string.empty_filter_title), stringResource(R.string.empty_filter_message)) {
                    TextButton(onClick = { onFilterChange(HistoryFilter()) }) { Text(stringResource(R.string.filter_reset_all), color = Teal) }
                }
            }
        } else {
            records.groupBy { it.date }.forEach { (day, dayRecords) ->
                item(key = "day-$day", contentType = "day-header") { DayHeader(dayLabel(day, today)) }
                items(dayRecords, key = { "record-${it.id}" }, contentType = { "medication-record" }) { record ->
                    // animateItem: cards fade and slide into place when search or filters change.
                    RecordCard(record, Modifier.animateItem(), onClick = { onOpen(record) })
                }
            }
        }
    }
}

@Composable
private fun DayHeader(label: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier
                .background(PanelBackground, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SmallIcon(MediTrackIcons.Calendar, ReminderAmber, 15.dp)
            Text(label, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.semantics { heading() })
        }
        HorizontalDivider(Modifier.weight(1f), color = TrackBackground.copy(alpha = 0.7f))
    }
}

@Composable
private fun dayLabel(day: String, today: String): String = when (day) {
    today -> stringResource(R.string.day_today, Dates.display(day))
    Dates.previousDay(today) -> stringResource(R.string.day_yesterday, Dates.display(day))
    else -> Dates.display(day)
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1400)
@Composable
private fun HistoryScreenPreview() {
    MediTrackTheme { HistoryScreen(records = demoMedicationRecords()) }
}
