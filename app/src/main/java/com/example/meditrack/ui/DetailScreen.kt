package com.example.meditrack.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.meditrack.R
import com.example.meditrack.data.demoMedicationRecords
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.scheduleJudgment
import com.example.meditrack.ui.theme.*
import com.example.meditrack.util.Dates

/**
 * Every field of one record, with Ubah and Hapus. [onDelete] runs only after the user
 * confirms in the dialog; Batal closes the dialog and keeps the record.
 */
@Composable
fun DetailScreen(
    record: MedicationRecord,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onEdit: () -> Unit = {},
    onDelete: () -> Unit = {},
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmDelete) {
        DeleteRecordDialog(
            record,
            onConfirm = { confirmDelete = false; onDelete() },
            onDismiss = { confirmDelete = false },
        )
    }

    val taken = record.status == DoseStatus.TAKEN
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp).testTag("detail-screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 4.dp)) {
            SmallIcon(MediTrackIcons.Back, Teal)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_back), color = Teal)
        }
        PageHeader(stringResource(R.string.detail_title), stringResource(R.string.detail_subtitle), MediTrackIcons.Pill)
        SoftCard(padding = 16.dp) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CapsuleBadge(if (taken) TakenGreen else MissedRed, if (taken) TakenContainer else MissedContainer, 52.dp)
                Text(record.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
                StatusPill(taken)
            }
            HorizontalDivider(color = TrackBackground)
            DetailRow(MediTrackIcons.Pill, stringResource(R.string.detail_name), record.name)
            DetailRow(MediTrackIcons.Calendar, stringResource(R.string.detail_date), Dates.display(record.date))
            DetailRow(MediTrackIcons.Clock, stringResource(R.string.detail_scheduled), record.scheduledTime)
            DetailRow(
                if (taken) MediTrackIcons.Check else MediTrackIcons.Close, stringResource(R.string.detail_actual),
                record.actualTime ?: stringResource(R.string.detail_no_actual),
            )
            DetailRow(
                MediTrackIcons.Pulse, stringResource(R.string.detail_status),
                stringResource(if (taken) R.string.status_taken else R.string.status_missed),
            )
            DetailRow(
                MediTrackIcons.Clock, stringResource(R.string.detail_punctuality),
                scheduleJudgmentDetailText(record.scheduleJudgment()),
            )
            DetailRow(MediTrackIcons.Info, stringResource(R.string.detail_note), record.note.ifBlank { stringResource(R.string.detail_no_note) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PrimaryButton(stringResource(R.string.action_edit), MediTrackIcons.Edit, onEdit, Modifier.weight(1f))
            OutlinedButton(
                onClick = { confirmDelete = true }, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = FieldShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, MissedContainer),
            ) {
                SmallIcon(MediTrackIcons.Trash, MissedRed)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_delete), color = MissedRed)
            }
        }
    }
}

@Composable
private fun DetailRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        IconBadge(icon, Teal, TealContainer, 32.dp, 16.dp)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1000)
@Composable
private fun DetailScreenPreview() {
    MediTrackTheme { DetailScreen(record = demoMedicationRecords().first()) }
}
