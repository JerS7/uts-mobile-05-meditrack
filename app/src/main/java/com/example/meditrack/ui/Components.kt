package com.example.meditrack.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.meditrack.R
import com.example.meditrack.model.DoseStatus
import com.example.meditrack.model.MedicationRecord
import com.example.meditrack.ui.state.ScheduleJudgment
import com.example.meditrack.ui.state.formatTime12h
import com.example.meditrack.ui.state.parseTime12h
import com.example.meditrack.ui.state.scheduleJudgment
import com.example.meditrack.ui.theme.*
import com.example.meditrack.util.Dates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs

internal val CardShape = RoundedCornerShape(24.dp)
internal val FieldShape = RoundedCornerShape(16.dp)

@Composable
internal fun SmallIcon(icon: ImageVector, tint: Color, size: Dp = 18.dp) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(size), tint = tint)
}

/**
 * Draws a two-tone medicine capsule centred on [center], turned by [rotation] degrees:
 * one half [color], the other half [shell], with a thin outline and a small shine.
 */
internal fun DrawScope.drawCapsule(
    center: Offset, length: Float, thickness: Float, rotation: Float,
    color: Color, shell: Color = Color.White, outline: Color = color,
) {
    rotate(rotation, center) {
        val topLeft = Offset(center.x - length / 2, center.y - thickness / 2)
        val size = Size(length, thickness)
        val radius = CornerRadius(thickness / 2)
        drawRoundRect(shell, topLeft, size, radius)
        clipRect(left = topLeft.x, top = topLeft.y, right = center.x, bottom = topLeft.y + thickness) {
            drawRoundRect(color, topLeft, size, radius)
        }
        drawRoundRect(outline, topLeft, size, radius, style = Stroke(thickness * 0.10f))
        drawLine(
            Color.White.copy(alpha = 0.6f),
            Offset(topLeft.x + thickness * 0.45f, topLeft.y + thickness * 0.3f),
            Offset(center.x - thickness * 0.2f, topLeft.y + thickness * 0.3f),
            strokeWidth = thickness * 0.12f, cap = StrokeCap.Round,
        )
    }
}

/** The capsule as an icon, for example in record cards and the app logo. */
@Composable
internal fun CapsuleIcon(color: Color, modifier: Modifier = Modifier, shell: Color = Color.White, rotation: Float = -40f) {
    Canvas(modifier) {
        val side = size.minDimension
        drawCapsule(center, length = side * 0.95f, thickness = side * 0.42f, rotation = rotation, color = color, shell = shell)
    }
}

/** A capsule on a round tinted background; [color] usually shows the dose status. */
@Composable
internal fun CapsuleBadge(color: Color, container: Color, size: Dp = 44.dp) {
    Box(Modifier.size(size).background(container, CircleShape), contentAlignment = Alignment.Center) {
        CapsuleIcon(color, Modifier.size(size * 0.66f))
    }
}

/** A round tinted background with an icon, used as an avatar for records and reminders. */
@Composable
internal fun IconBadge(icon: ImageVector, tint: Color, container: Color, size: Dp = 40.dp, iconSize: Dp = 20.dp) {
    Box(Modifier.size(size).background(container, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = tint)
    }
}

/** White rounded card with a soft teal shadow. With [onClick], the whole card is one button. */
@Composable
internal fun SoftCard(
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    padding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.fillMaxWidth()
            .shadow(8.dp, CardShape, ambientColor = Teal.copy(alpha = 0.10f), spotColor = Teal.copy(alpha = 0.16f))
            .clip(CardShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .background(color, CardShape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/** Teal gradient card with faint medical crosses and a heartbeat line in the background. */
@Composable
internal fun MedicalBanner(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier.fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(28.dp), ambientColor = Teal.copy(alpha = 0.25f), spotColor = Teal.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(28.dp))
            .background(BrandGradient),
    ) {
        MedicalPattern(Modifier.matchParentSize())
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = content)
    }
}

@Composable
private fun MedicalPattern(modifier: Modifier) {
    Canvas(modifier) {
        // Soft light in the top-right corner.
        drawCircle(
            Brush.radialGradient(listOf(Mint.copy(alpha = 0.35f), Color.Transparent), Offset(size.width, 0f), size.height),
            radius = size.height, center = Offset(size.width, 0f),
        )
        val cross = Color.White.copy(alpha = 0.10f)
        fun plus(cx: Float, cy: Float, s: Float) {
            val t = s / 3f
            drawRoundRect(cross, Offset(cx - t / 2, cy - s / 2), Size(t, s), CornerRadius(t / 3))
            drawRoundRect(cross, Offset(cx - s / 2, cy - t / 2), Size(s, t), CornerRadius(t / 3))
        }
        plus(size.width * 0.88f, size.height * 0.16f, 52.dp.toPx())
        plus(size.width * 0.97f, size.height * 0.55f, 18.dp.toPx())
        plus(size.width * 0.64f, size.height * 0.06f, 12.dp.toPx())

        val y = size.height * 0.90f
        val w = size.width
        val pulse = Path().apply {
            moveTo(0f, y)
            lineTo(w * 0.40f, y)
            lineTo(w * 0.44f, y - 12.dp.toPx())
            lineTo(w * 0.48f, y + 10.dp.toPx())
            lineTo(w * 0.52f, y - 30.dp.toPx())
            lineTo(w * 0.56f, y + 8.dp.toPx())
            lineTo(w * 0.59f, y)
            lineTo(w, y)
        }
        drawPath(pulse, Color.White.copy(alpha = 0.20f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Page header for Catat, Riwayat, and Pengingat. */
@Composable
internal fun PageHeader(title: String, subtitle: String, icon: ImageVector) {
    MedicalBanner {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconBadge(icon, Color.White, Color.White.copy(alpha = 0.18f), 48.dp, 24.dp)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White, modifier = Modifier.semantics { heading() })
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Circular progress that animates when the percentage changes. */
@Composable
internal fun AdherenceRing(
    progress: Float, percentText: String, label: String,
    modifier: Modifier = Modifier, size: Dp = 108.dp, strokeWidth: Dp = 10.dp,
    color: Color = Color.White, track: Color = Color.White.copy(alpha = 0.22f), textColor: Color = Color.White,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineSmall,
    progressBrush: Brush? = null,
) {
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "adherence")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(stroke))
            if (animated > 0f) {
                val style = Stroke(stroke, cap = StrokeCap.Round)
                if (progressBrush != null) drawArc(progressBrush, -90f, 360f * animated, false, topLeft, arc, style = style)
                else drawArc(color, -90f, 360f * animated, false, topLeft, arc, style = style)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(percentText, style = textStyle, color = textColor)
            if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.85f))
        }
    }
}

@Composable
internal fun StatusPill(taken: Boolean) {
    val color = if (taken) TakenGreen else MissedRed
    Row(
        Modifier.background(if (taken) TakenContainer else MissedContainer, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(if (taken) MediTrackIcons.Check else MediTrackIcons.Close, null, Modifier.size(12.dp), tint = color)
        Text(stringResource(if (taken) R.string.status_taken else R.string.status_missed), style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
private fun fieldBorder(focused: Boolean, error: Boolean): Color = when {
    error -> MissedRed
    focused -> Teal
    else -> TrackBackground
}

@Composable
internal fun FormField(
    label: String, value: String, onValueChange: (String) -> Unit, placeholder: String,
    modifier: Modifier = Modifier, icon: ImageVector? = null, multiline: Boolean = false,
    error: String? = null,
    onFocusChanged: (Boolean) -> Unit = {},
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        BasicTextField(
            value = value, onValueChange = onValueChange,
            singleLine = !multiline, minLines = if (multiline) 2 else 1,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary),
            modifier = Modifier.onFocusChanged { focused = it.isFocused; onFocusChanged(it.isFocused) }.fillMaxWidth()
                .background(Color.White, FieldShape)
                .border(if (focused) 2.dp else 1.dp, fieldBorder(focused, error != null), FieldShape)
                .padding(16.dp)
                .semantics { contentDescription = label },
            decorationBox = { innerTextField ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) SmallIcon(icon, if (focused) Teal else TextSecondary)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = TextSecondary.copy(alpha = 0.6f))
                        innerTextField()
                    }
                }
            },
        )
        if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = MissedRed)
    }
}

/** Medicine name field with suggestions from the local reference catalog. */
@Composable
internal fun MedicineNameField(
    value: String,
    onValueChange: (String) -> Unit,
    searchMedicines: suspend (String) -> List<String>,
    error: String? = null,
) {
    var showSuggestions by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused, showSuggestions) {
        suggestions = emptyList()
        searchFailed = false
        searching = false
        if (focused && showSuggestions && value.trim().length >= 2) {
            searching = true
            try {
                delay(200)
                suggestions = searchMedicines(value)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                searchFailed = true
            } finally {
                searching = false
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FormField(
            stringResource(R.string.field_medicine_name), value,
            { onValueChange(it); showSuggestions = true },
            stringResource(R.string.field_medicine_name_hint), icon = MediTrackIcons.Pill,
            error = error,
            onFocusChanged = { focused = it },
        )
        if (showSuggestions && focused && value.trim().length >= 2) {
            if (suggestions.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().background(Color.White, FieldShape).border(1.dp, TrackBackground, FieldShape).clip(FieldShape)) {
                    suggestions.forEachIndexed { index, suggestion ->
                        if (index > 0) HorizontalDivider(color = PanelBackground)
                        Row(
                            Modifier.fillMaxWidth().clickable { onValueChange(suggestion); showSuggestions = false }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            IconBadge(MediTrackIcons.Pill, Teal, TealContainer, 28.dp, 14.dp)
                            Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            val hint = when {
                searching -> R.string.search_in_progress
                searchFailed -> R.string.search_failed
                suggestions.isEmpty() -> R.string.search_no_match
                else -> null
            }
            if (hint != null) Text(stringResource(hint), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

/** A field that opens a picker dialog; shared by the time and date fields. */
@Composable
private fun PickerField(
    label: String, text: String, hasValue: Boolean, icon: ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier, error: String? = null, enabled: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Row(
            Modifier.fillMaxWidth()
                .clip(FieldShape)
                .background(if (enabled) Color.White else PanelBackground)
                .border(1.dp, fieldBorder(false, error != null), FieldShape)
                .clickable(enabled = enabled, onClickLabel = stringResource(R.string.pick_value, label), onClick = onClick)
                .padding(16.dp)
                .semantics { contentDescription = "$label: $text" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallIcon(icon, if (enabled && hasValue) Teal else TextSecondary)
            Text(
                text, style = MaterialTheme.typography.bodyLarge,
                color = if (enabled && hasValue) TextPrimary else TextSecondary.copy(alpha = 0.6f),
            )
        }
        if (error != null) Text(error, style = MaterialTheme.typography.bodySmall, color = MissedRed)
    }
}

@Composable
internal fun TimeField(
    label: String, value: String?, onTimeSelected: (String) -> Unit,
    modifier: Modifier = Modifier, error: String? = null,
    enabled: Boolean = true, disabledText: String = "--",
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    PickerField(
        label = label,
        text = if (!enabled) disabledText else value ?: stringResource(R.string.pick),
        hasValue = value != null, icon = MediTrackIcons.Clock,
        onClick = { showPicker = true }, modifier = modifier, error = error, enabled = enabled,
    )
    if (showPicker && enabled) {
        MediTimePickerDialog(
            title = label, initialTime = value,
            onDismiss = { showPicker = false },
            onConfirm = { onTimeSelected(it); showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediTimePickerDialog(
    title: String, initialTime: String?, onDismiss: () -> Unit, onConfirm: (String) -> Unit,
) {
    val (hour, minute) = initialTime?.let(::parseTime12h) ?: (8 to 0)
    val pickerState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onConfirm(formatTime12h(pickerState.hour, pickerState.minute)) }) { Text(stringResource(R.string.ok), color = Teal) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = TextSecondary) } },
    )
}

/** Picks a day up to [latestDate] (inclusive). Dates are yyyy-MM-dd text. */
@Composable
internal fun DateField(
    label: String, value: String?, onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier, error: String? = null, emptyText: String? = null,
    latestDate: String = Dates.today(),
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    PickerField(
        label = label,
        text = value?.let { Dates.display(it) } ?: emptyText ?: stringResource(R.string.pick),
        hasValue = value != null, icon = MediTrackIcons.Calendar,
        onClick = { showPicker = true }, modifier = modifier, error = error,
    )
    if (showPicker) {
        MediDatePickerDialog(
            initialDate = value, latestDate = latestDate,
            onDismiss = { showPicker = false },
            onConfirm = { onDateSelected(it); showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MediDatePickerDialog(
    initialDate: String?, latestDate: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit,
) {
    val latest = Dates.toUtcMillis(latestDate)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate?.let(Dates::toUtcMillis) ?: latest,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = latest == null || utcTimeMillis <= latest
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onConfirm(Dates.fromUtcMillis(it)) } },
                enabled = state.selectedDateMillis != null,
            ) { Text(stringResource(R.string.ok), color = Teal) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = TextSecondary) } },
    ) { DatePicker(state = state) }
}

@Composable
private fun TimeChip(icon: ImageVector, label: String, value: String, color: Color, container: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.background(container, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SmallIcon(icon, color, 16.dp)
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
        }
    }
}

/**
 * One record: a coloured strip and capsule show the status at a glance. With [onClick],
 * the card opens the detail page and shows an arrow.
 */
@Composable
internal fun RecordCard(
    record: MedicationRecord,
    modifier: Modifier = Modifier,
    showDate: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val taken = record.status == DoseStatus.TAKEN
    val statusColor = if (taken) TakenGreen else MissedRed
    val statusContainer = if (taken) TakenContainer else MissedContainer
    val openLabel = stringResource(R.string.action_open_detail, record.name)
    SoftCard(modifier, padding = 0.dp, onClick = onClick, onClickLabel = openLabel) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(5.dp).fillMaxHeight().background(Brush.verticalGradient(listOf(statusColor, statusColor.copy(alpha = 0.45f)))))
            Column(Modifier.weight(1f).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CapsuleBadge(statusColor, statusContainer, 46.dp)
                    Column(Modifier.weight(1f)) {
                        Text(record.name, style = MaterialTheme.typography.titleMedium)
                        if (showDate) Text(Dates.display(record.date), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(taken)
                    if (onClick != null) SmallIcon(MediTrackIcons.Chevron, TextSecondary.copy(alpha = 0.6f), 18.dp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeChip(MediTrackIcons.Clock, stringResource(R.string.label_scheduled), record.scheduledTime, TextPrimary, PanelBackground, Modifier.weight(1f))
                    TimeChip(
                        if (taken) MediTrackIcons.Check else MediTrackIcons.Close,
                        stringResource(R.string.label_actual), record.actualTime ?: "--", statusColor, statusContainer.copy(alpha = 0.55f), Modifier.weight(1f),
                    )
                }
                ScheduleJudgmentBadge(record.scheduleJudgment())
                if (record.note.isNotBlank()) {
                    Row(
                        Modifier.fillMaxWidth().background(PageBackground, RoundedCornerShape(12.dp)).padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallIcon(MediTrackIcons.Info, Teal, 16.dp)
                        Text(
                            stringResource(R.string.record_note, record.note),
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic), color = TextSecondary,
                        )
                    }
                }
            }
        }
    }
}

/** Asks before a record is deleted. Used by the detail page. */
@Composable
internal fun DeleteRecordDialog(record: MedicationRecord, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { IconBadge(MediTrackIcons.Trash, MissedRed, MissedContainer, 48.dp, 24.dp) },
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.delete_message, record.name, Dates.display(record.date))) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.action_delete), color = MissedRed) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = TextSecondary) }
        },
    )
}

/** Shown when a record ID no longer exists, for example after it was deleted. */
@Composable
internal fun NotFound(modifier: Modifier, onBack: () -> Unit) {
    Column(modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(stringResource(R.string.record_not_found), style = MaterialTheme.typography.bodyLarge)
        TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
    }
}

@Composable
internal fun RecordCountHeader(title: String, count: Int, countText: String = stringResource(R.string.record_count, count)) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        Text(countText, modifier = Modifier.background(TealContainer, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium, color = TealInk)
    }
}

/** Empty message with optional buttons, for example "Catat obat" and "Isi data contoh". */
@Composable
internal fun EmptyRecords(
    title: String = stringResource(R.string.empty_title),
    message: String = stringResource(R.string.empty_message),
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    SoftCard(padding = 28.dp) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            EmptyIllustration()
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            actions()
        }
    }
}

/** Two capsules and a medical cross in a mint circle, shown when there is nothing to list. */
@Composable
private fun EmptyIllustration() {
    Canvas(Modifier.size(112.dp)) {
        val r = size.minDimension / 2
        drawCircle(Brush.radialGradient(listOf(TealContainer, TealContainer.copy(alpha = 0.3f)), center, r), r)
        drawCircle(Color.White, r * 0.68f)
        drawCapsule(Offset(center.x - r * 0.08f, center.y + r * 0.05f), r * 0.95f, r * 0.38f, -40f, Teal)
        drawCapsule(Offset(center.x + r * 0.42f, center.y + r * 0.42f), r * 0.5f, r * 0.2f, 25f, Mint)
        // A small cross badge, top-left.
        val c = Offset(center.x - r * 0.55f, center.y - r * 0.55f)
        drawCircle(Teal, r * 0.2f, c)
        val arm = r * 0.11f
        val w = r * 0.06f
        drawLine(Color.White, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), w, StrokeCap.Round)
        drawLine(Color.White, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), w, StrokeCap.Round)
    }
}

@Composable
internal fun formatOffsetDuration(minutes: Int): String {
    val total = abs(minutes)
    val hours = total / 60
    val rem = total % 60
    return when {
        hours == 0 -> stringResource(R.string.duration_minutes, rem)
        rem == 0 -> stringResource(R.string.duration_hours_only, hours)
        else -> stringResource(R.string.duration_hours_minutes, hours, rem)
    }
}

@Composable
internal fun scheduleJudgmentDetailText(judgment: ScheduleJudgment): String = when (judgment) {
    is ScheduleJudgment.OnTime -> when {
        judgment.deltaMinutes == 0 -> stringResource(R.string.judgment_detail_on_time_exact)
        judgment.deltaMinutes > 0 -> stringResource(R.string.judgment_detail_on_time_after, formatOffsetDuration(judgment.deltaMinutes))
        else -> stringResource(R.string.judgment_detail_on_time_early, formatOffsetDuration(judgment.deltaMinutes))
    }
    is ScheduleJudgment.OffSchedule -> if (judgment.deltaMinutes > 0) {
        stringResource(R.string.judgment_detail_off_late, formatOffsetDuration(judgment.deltaMinutes))
    } else {
        stringResource(R.string.judgment_detail_off_early, formatOffsetDuration(judgment.deltaMinutes))
    }
    ScheduleJudgment.Missed -> stringResource(R.string.judgment_detail_missed)
}

/** Shows whether a dose was within the ±10 minute schedule window ("Sesuai" vs "Tidak sesuai"). */
@Composable
internal fun ScheduleJudgmentBadge(judgment: ScheduleJudgment, modifier: Modifier = Modifier) {
    val (color, container, icon, text) = when (judgment) {
        is ScheduleJudgment.OnTime -> {
            val label = when {
                judgment.deltaMinutes == 0 -> stringResource(R.string.judgment_on_time_exact)
                judgment.deltaMinutes > 0 -> stringResource(R.string.judgment_on_time_after, formatOffsetDuration(judgment.deltaMinutes))
                else -> stringResource(R.string.judgment_on_time_early, formatOffsetDuration(judgment.deltaMinutes))
            }
            JudgmentStyle(TakenGreen, TakenContainer.copy(alpha = 0.65f), MediTrackIcons.Check, label)
        }
        is ScheduleJudgment.OffSchedule -> {
            val label = if (judgment.deltaMinutes > 0) {
                stringResource(R.string.judgment_off_late, formatOffsetDuration(judgment.deltaMinutes))
            } else {
                stringResource(R.string.judgment_off_early, formatOffsetDuration(judgment.deltaMinutes))
            }
            JudgmentStyle(ReminderAmber, ReminderContainer.copy(alpha = 0.85f), MediTrackIcons.Clock, label)
        }
        ScheduleJudgment.Missed -> JudgmentStyle(
            MissedRed, MissedContainer.copy(alpha = 0.65f), MediTrackIcons.Close, stringResource(R.string.judgment_missed),
        )
    }
    Row(
        modifier = modifier
            .background(container, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SmallIcon(icon, color, 14.dp)
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

private data class JudgmentStyle(val color: Color, val container: Color, val icon: ImageVector, val text: String)

/** Primary button for the main action on a page, filled with the teal brand gradient. */
@Composable
internal fun PrimaryButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp)
            .shadow(if (enabled) 6.dp else 0.dp, FieldShape, ambientColor = Teal.copy(alpha = 0.3f), spotColor = Teal.copy(alpha = 0.4f))
            .background(if (enabled) BrandGradient else SolidColor(TextSecondary.copy(alpha = 0.35f)), FieldShape),
        shape = FieldShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent, contentColor = Color.White,
            disabledContainerColor = Color.Transparent, disabledContentColor = Color.White,
        ),
    ) {
        if (icon != null) {
            SmallIcon(icon, Color.White)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
    }
}
