package com.example.meditrack.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.meditrack.R
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.MedicationFormState
import com.example.meditrack.ui.state.evaluateScheduleJudgment
import com.example.meditrack.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Form page for logging a new dose or editing an existing record. [onSaved] runs only
 * after [onSave] has committed; on failure the input stays in the form.
 */
@Composable
fun LogScreen(
    form: MedicationFormState,
    modifier: Modifier = Modifier,
    onSave: suspend (MedicationRecord) -> Unit = {},
    onSaved: (record: MedicationRecord, wasEditing: Boolean) -> Unit = { _, _ -> },
    onCancelEdit: () -> Unit = {},
    searchMedicines: suspend (String) -> List<String> = { emptyList() },
) {
    val taken = form.status == DoseStatus.TAKEN
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    if (saving) {
        AlertDialog(onDismissRequest = {}, confirmButton = {}, text = { Text(stringResource(R.string.saving_record)) })
    }
    fun error(id: Int?) = id.takeIf { form.showErrors }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("log-form")
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PageHeader(
            stringResource(if (form.isEditing) R.string.log_title_edit else R.string.log_title),
            stringResource(if (form.isEditing) R.string.log_subtitle_edit else R.string.log_subtitle),
            if (form.isEditing) MediTrackIcons.Edit else MediTrackIcons.Pill,
        )
        SoftCard {
            SectionLabel(MediTrackIcons.Pill, stringResource(R.string.log_section_medicine))
            MedicineNameField(
                value = form.name,
                onValueChange = { form.updateName(it); saveError = false },
                searchMedicines = searchMedicines,
                error = error(form.nameError)?.let { stringResource(it) },
            )
            DateField(
                stringResource(R.string.field_date), form.date, { form.updateDate(it); saveError = false },
                error = error(form.dateError)?.let { stringResource(it) },
            )
        }
        SoftCard {
            SectionLabel(MediTrackIcons.Clock, stringResource(R.string.log_section_time))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeField(
                    stringResource(R.string.field_scheduled_time), form.scheduledTime, { form.scheduledTime = it }, Modifier.weight(1f),
                    error = error(form.scheduledTimeError)?.let { stringResource(it) },
                )
                TimeField(
                    stringResource(R.string.field_actual_time), form.actualTime, form::updateActualTime, Modifier.weight(1f),
                    error = error(form.actualTimeError)?.let { stringResource(it) },
                    enabled = form.isActualTimeEnabled, disabledText = stringResource(R.string.field_actual_time_disabled),
                )
            }
            Text(stringResource(R.string.field_status), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusOption(
                    stringResource(R.string.status_taken), MediTrackIcons.Check, taken, TakenGreen, TakenContainer,
                    Modifier.weight(1f),
                ) { form.selectStatus(DoseStatus.TAKEN) }
                StatusOption(
                    stringResource(R.string.status_missed), MediTrackIcons.Close, !taken, MissedRed, MissedContainer,
                    Modifier.weight(1f),
                ) { form.selectStatus(DoseStatus.MISSED) }
            }
            if (!taken) {
                Text(stringResource(R.string.missed_hint), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            } else if (form.scheduledTime != null && form.actualTime != null) {
                ScheduleJudgmentBadge(
                    evaluateScheduleJudgment(form.status, form.scheduledTime, form.actualTime),
                )
            }
        }
        SoftCard {
            SectionLabel(MediTrackIcons.Info, stringResource(R.string.log_section_note))
            FormField(
                stringResource(R.string.field_note), form.note, { form.updateNote(it); saveError = false },
                stringResource(R.string.field_note_hint), multiline = true,
            )
        }
        if (saveError) Text(stringResource(R.string.save_failed), color = MissedRed)
        PrimaryButton(
            text = stringResource(if (form.isEditing) R.string.action_save_changes else R.string.action_add_record),
            icon = if (form.isEditing) MediTrackIcons.Check else MediTrackIcons.Add,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val wasEditing = form.isEditing
                val record = form.submit(resetAfterSubmit = false)
                if (record != null) {
                    saving = true
                    saveError = false
                    scope.launch {
                        try {
                            onSave(record)
                            form.reset()
                            onSaved(record, wasEditing)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            saveError = true
                        } finally {
                            saving = false
                        }
                    }
                }
            },
        )
        if (form.isEditing) {
            TextButton(onClick = { form.reset(); saveError = false; onCancelEdit() }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel), color = TextSecondary)
            }
        } else {
            TextButton(onClick = { form.reset(); saveError = false }, modifier = Modifier.fillMaxWidth()) {
                SmallIcon(MediTrackIcons.Reset, TextSecondary)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_reset), color = TextSecondary)
            }
        }
    }
}

@Composable
private fun SectionLabel(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        IconBadge(icon, Teal, TealContainer, 32.dp, 16.dp)
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

/** A large selectable card for Diminum or Terlewat. */
@Composable
private fun StatusOption(
    label: String, icon: ImageVector, selected: Boolean, color: Color, container: Color,
    modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    Row(
        modifier.clip(FieldShape)
            .background(if (selected) container else Color.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) color else TrackBackground, FieldShape)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconBadge(icon, if (selected) Color.White else color, if (selected) color else container, 32.dp, 18.dp)
        Text(label, style = MaterialTheme.typography.titleSmall, color = if (selected) color else TextPrimary)
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 1200)
@Composable
private fun LogScreenPreview() {
    MediTrackTheme { LogScreen(form = MedicationFormState()) }
}
