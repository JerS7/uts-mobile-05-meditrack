package com.example.meditrack.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MediTrackColors = lightColorScheme(
    primary = Teal,
    onPrimary = CardSurface,
    primaryContainer = TealContainer,
    onPrimaryContainer = TealInk,
    secondary = ReminderAmber,
    onSecondary = CardSurface,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TealInk,
    tertiary = WarmPeach,
    tertiaryContainer = ReminderContainer,
    onTertiaryContainer = ReminderAmber,
    inversePrimary = TealLight,
    surfaceContainerHigh = CardSurface,
    surfaceContainerHighest = PanelBackground,
    background = PageBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = PanelBackground,
    onSurfaceVariant = TextSecondary,
    outline = SoftOutline,
    outlineVariant = TrackBackground,
    error = MissedRed,
    onError = CardSurface,
    errorContainer = MissedContainer,
)

@Composable
fun MediTrackTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MediTrackColors,
        typography = Typography,
        content = content,
    )
}
