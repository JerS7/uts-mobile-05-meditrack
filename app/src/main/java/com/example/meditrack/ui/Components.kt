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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
private val SquircleBadgeShape = RoundedCornerShape(15.dp)

@Composable
internal fun SmallIcon(icon: ImageVector, tint: Color, size: Dp = 18.dp) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(size), tint = tint)
}

/**
 * Draws a warm two-tone wellness capsule centred on [center], turned by [rotation] degrees.
 */
internal fun DrawScope.drawCapsule(
    center: Offset, length: Float, thickness: Float, rotation: Float,
    color: Color, shell: Color = CardSurface, outline: Color = color,
) {
    rotate(rotation, center) {
        val topLeft = Offset(center.x - length / 2, center.y - thickness / 2)
        val size = Size(length, thickness)
        val radius = CornerRadius(thickness / 2)
        drawRoundRect(shell, topLeft, size, radius)
        clipRect(left = topLeft.x, top = topLeft.y, right = center.x, bottom = topLeft.y + thickness) {
            drawRoundRect(color, topLeft, size, radius)
        }
        drawRoundRect(outline, topLeft, size, radius, style = Stroke(thickness * 0.09f))
        drawLine(
            Color.White.copy(alpha = 0.65f),
            Offset(topLeft.x + thickness * 0.45f, topLeft.y + thickness * 0.3f),
            Offset(center.x - thickness * 0.2f, topLeft.y + thickness * 0.3f),
            strokeWidth = thickness * 0.12f, cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun CapsuleIcon(color: Color, modifier: Modifier = Modifier, shell: Color = CardSurface, rotation: Float = -38f) {
    Canvas(modifier) {
        val side = size.minDimension
        drawCapsule(center, length = side * 0.94f, thickness = side * 0.44f, rotation = rotation, color = color, shell = shell)
    }
}

/** Soft rounded squircle capsule badge for records, warmer and more organic than clinical circles. */
@Composable
internal fun CapsuleBadge(color: Color, container: Color, size: Dp = 46.dp) {
    Box(
        Modifier
            .size(size)
            .background(container, SquircleBadgeShape),
        contentAlignment = Alignment.Center,
    ) {
        CapsuleIcon(color, Modifier.size(size * 0.64f))
    }
}

/** Rounded squircle icon badge used across headers, fields, and list items. */
@Composable
internal fun IconBadge(icon: ImageVector, tint: Color, container: Color, size: Dp = 40.dp, iconSize: Dp = 20.dp) {
    val corner = (size.value * 0.34f).dp
    Box(
        Modifier
            .size(size)
            .background(container, RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = tint)
    }
}

/** Warm ivory card with a delicate sand outline and whisper-soft natural elevation. */
@Composable
internal fun SoftCard(
    modifier: Modifier = Modifier,
    color: Color = CardSurface,
    padding: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(
                elevation = 5.dp,
                shape = CardShape,
                ambientColor = TextPrimary.copy(alpha = 0.05f),
                spotColor = TextPrimary.copy(alpha = 0.08f),
            )
            .clip(CardShape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .background(color, CardShape)
            .border(1.dp, TrackBackground.copy(alpha = 0.7f), CardShape)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

/**
 * Warm botanical hero card with soft sunlit organic circles (no hospital crosses or ICU lines).
 */
@Composable
internal fun MedicalBanner(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier
            .fillMaxWidth()
            .shadow(10.dp, shape, ambientColor = TealDeep.copy(alpha = 0.16f), spotColor = TealDeep.copy(alpha = 0.24f))
            .clip(shape)
            .background(BrandGradient),
    ) {
        OrganicSunPattern(Modifier.matchParentSize())
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
    }
}

@Composable
private fun OrganicSunPattern(modifier: Modifier) {
    Canvas(modifier) {
        // Warm morning sun glow in the top-right corner
        drawCircle(
            Brush.radialGradient(
                listOf(WarmSun.copy(alpha = 0.28f), WarmPeach.copy(alpha = 0.10f), Color.Transparent),
                Offset(size.width * 0.92f, size.height * 0.08f),
                size.height * 0.95f,
            ),
            radius = size.height * 0.95f,
            center = Offset(size.width * 0.92f, size.height * 0.08f),
        )
        // Soft sage mist wave in the bottom-left
        drawCircle(
            Color.White.copy(alpha = 0.06f),
            radius = size.width * 0.42f,
            center = Offset(size.width * 0.08f, size.height * 1.08f),
        )
        drawCircle(
            Mint.copy(alpha = 0.10f),
            radius = size.height * 0.36f,
            center = Offset(size.width * 0.88f, size.height * 0.18f),
        )
    }
}

/**
 * Clean, airy editorial page header for sub-pages (Catat, Pengingat, Riwayat, Detail)
 * instead of repeating a heavy dark banner on every screen.
 */
@Composable
internal fun PageHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = Teal,
    accentContainer: Color = TealContainer,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(50.dp)
                .background(accentContainer, RoundedCornerShape(17.dp))
                .border(1.dp, accentColor.copy(alpha = 0.18f), RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(23.dp), tint = accentColor)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

/** Circular progress ring that animates smoothly when adherence changes. */
@Composable
internal fun AdherenceRing(
    progress: Float, percentText: String, label: String,
    modifier: Modifier = Modifier, size: Dp = 108.dp, strokeWidth: Dp = 10.dp,
    color: Color = Color.White, track: Color = Color.White.copy(alpha = 0.20f), textColor: Color = Color.White,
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
            if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.88f))
        }
    }
}

@Composable
internal fun StatusPill(taken: Boolean) {
    val color = if (taken) TakenGreen else MissedRed
    val bg = if (taken) TakenContainer else MissedContainer
    Row(
        Modifier
            .background(bg, CircleShape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(if (taken) MediTrackIcons.Check else MediTrackIcons.Close, null, Modifier.size(12.dp), tint = color)
        Text(
            stringResource(if (taken) R.string.status_taken else R.string.status_missed),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
        )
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
            modifier = Modifier
                .onFocusChanged { focused = it.isFocused; onFocusChanged(it.isFocused) }
                .fillMaxWidth()
                .background(if (focused) CardSurface else PageTint, FieldShape)
                .border(if (focused) 1.8.dp else 1.dp, fieldBorder(focused, error != null), FieldShape)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { contentDescription = label },
            decorationBox = { innerTextField ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) SmallIcon(icon, if (focused) Teal else TextSecondary)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = TextSecondary.copy(alpha = 0.55f))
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
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(CardSurface, FieldShape)
                        .border(1.dp, TrackBackground, FieldShape)
                        .clip(FieldShape),
                ) {
                    suggestions.forEachIndexed { index, suggestion ->
                        if (index > 0) HorizontalDivider(color = PanelBackground)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onValueChange(suggestion); showSuggestions = false }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            IconBadge(MediTrackIcons.Pill, Teal, TealContainer, 28.dp, 14.dp)
                            Text(suggestion, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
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

@Composable
private fun PickerField(
    label: String, text: String, hasValue: Boolean, icon: ImageVector,
    onClick: () -> Unit, modifier: Modifier = Modifier, error: String? = null, enabled: Boolean = true,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(FieldShape)
                .background(if (enabled) PageTint else PanelBackground.copy(alpha = 0.7f))
                .border(1.dp, fieldBorder(false, error != null), FieldShape)
                .clickable(enabled = enabled, onClickLabel = stringResource(R.string.pick_value, label), onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .semantics { contentDescription = "$label: $text" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
        modifier
            .background(container, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SmallIcon(icon, color, 15.dp)
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(value, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
        }
    }
}

/**
 * Warm, approachable record card without sharp clinical side stripes.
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
    SoftCard(modifier, padding = 16.dp, onClick = onClick, onClickLabel = openLabel) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CapsuleBadge(statusColor, statusContainer, 46.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(record.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                if (showDate) {
                    Text(Dates.display(record.date), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
            StatusPill(taken)
            if (onClick != null) SmallIcon(MediTrackIcons.Chevron, TextSecondary.copy(alpha = 0.5f), 17.dp)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TimeChip(
                MediTrackIcons.Clock,
                stringResource(R.string.label_scheduled),
                record.scheduledTime,
                TextPrimary,
                PanelBackground.copy(alpha = 0.75f),
                Modifier.weight(1f),
            )
            TimeChip(
                if (taken) MediTrackIcons.Check else MediTrackIcons.Close,
                stringResource(R.string.label_actual),
                record.actualTime ?: "--",
                statusColor,
                statusContainer.copy(alpha = 0.55f),
                Modifier.weight(1f),
            )
        }

        ScheduleJudgmentBadge(record.scheduleJudgment())

        if (record.note.isNotBlank()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(PageTint, RoundedCornerShape(12.dp))
                    .border(1.dp, TrackBackground.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallIcon(MediTrackIcons.Info, ReminderAmber, 15.dp)
                Text(
                    stringResource(R.string.record_note, record.note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }
        }
    }
}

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
        Text(title, modifier = Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Text(
            countText,
            modifier = Modifier
                .background(PanelBackground, CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            color = TealInk,
        )
    }
}

@Composable
internal fun EmptyRecords(
    title: String = stringResource(R.string.empty_title),
    message: String = stringResource(R.string.empty_message),
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    SoftCard(padding = 28.dp) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmptyIllustration()
            Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            actions()
        }
    }
}

/** Warm sun-and-sage wellness illustration (replaces hospital cross badge). */
@Composable
private fun EmptyIllustration() {
    Canvas(Modifier.size(112.dp)) {
        val r = size.minDimension / 2
        drawCircle(
            Brush.radialGradient(listOf(ReminderContainer, TealContainer.copy(alpha = 0.55f), Color.Transparent), center, r),
            r,
        )
        drawCircle(CardSurface, r * 0.68f)
        drawCapsule(Offset(center.x - r * 0.06f, center.y + r * 0.04f), r * 0.92f, r * 0.38f, -36f, Teal, shell = PageTint)
        drawCapsule(Offset(center.x + r * 0.40f, center.y + r * 0.38f), r * 0.48f, r * 0.21f, 24f, WarmPeach, shell = CardSurface)
        // Warm morning sun accent dot in top-left (replaces hospital '+' cross)
        val sunCenter = Offset(center.x - r * 0.52f, center.y - r * 0.50f)
        drawCircle(WarmSun.copy(alpha = 0.45f), r * 0.24f, sunCenter)
        drawCircle(ReminderAmber.copy(alpha = 0.85f), r * 0.13f, sunCenter)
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

@Composable
internal fun ScheduleJudgmentBadge(judgment: ScheduleJudgment, modifier: Modifier = Modifier) {
    val (color, container, icon, text) = when (judgment) {
        is ScheduleJudgment.OnTime -> {
            val label = when {
                judgment.deltaMinutes == 0 -> stringResource(R.string.judgment_on_time_exact)
                judgment.deltaMinutes > 0 -> stringResource(R.string.judgment_on_time_after, formatOffsetDuration(judgment.deltaMinutes))
                else -> stringResource(R.string.judgment_on_time_early, formatOffsetDuration(judgment.deltaMinutes))
            }
            JudgmentStyle(TakenGreen, TakenContainer.copy(alpha = 0.7f), MediTrackIcons.Check, label)
        }
        is ScheduleJudgment.OffSchedule -> {
            val label = if (judgment.deltaMinutes > 0) {
                stringResource(R.string.judgment_off_late, formatOffsetDuration(judgment.deltaMinutes))
            } else {
                stringResource(R.string.judgment_off_early, formatOffsetDuration(judgment.deltaMinutes))
            }
            JudgmentStyle(ReminderAmber, ReminderContainer.copy(alpha = 0.9f), MediTrackIcons.Clock, label)
        }
        ScheduleJudgment.Missed -> JudgmentStyle(
            MissedRed, MissedContainer.copy(alpha = 0.7f), MediTrackIcons.Close, stringResource(R.string.judgment_missed),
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

/** Primary button filled with the warm botanical sage gradient. */
@Composable
internal fun PrimaryButton(text: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier
            .heightIn(min = 52.dp)
            .shadow(
                if (enabled) 6.dp else 0.dp,
                FieldShape,
                ambientColor = TealDeep.copy(alpha = 0.18f),
                spotColor = TealDeep.copy(alpha = 0.28f),
            )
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
