package com.example.meditrack.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Warm Wellness botanical sage family (replaces cold surgical hospital teal).
val TealDeep = Color(0xFF244336)
val Teal = Color(0xFF3B6B56)
val TealBright = Color(0xFF538870)
val Mint = Color(0xFFB7DEC5)
val TealContainer = Color(0xFFE6F0EA)
val TealInk = Color(0xFF1F3A2E)
val TealLight = Color(0xFFB8CFC1)

// Warm cream, linen, and sand surfaces (replaces sterile bluish-grey hospital surfaces).
val CardSurface = Color(0xFFFFFDF9)
val PageBackground = Color(0xFFF6F1E9)
val PageTint = Color(0xFFFDF8F1)
val PanelBackground = Color(0xFFEFE9DF)
val TrackBackground = Color(0xFFE3DCD0)
val SoftOutline = Color(0xFF91887C)

// Warm espresso & stone typography.
val TextPrimary = Color(0xFF25231F)
val TextSecondary = Color(0xFF686259)

// Gentle natural accents: leaf green, terracotta coral, and warm apricot/amber.
val TakenGreen = Color(0xFF2E7A50)
val TakenContainer = Color(0xFFDCEFE3)
val MissedRed = Color(0xFFC25443)
val MissedContainer = Color(0xFFFBE6E1)
val ReminderAmber = Color(0xFFB86B25)
val ReminderContainer = Color(0xFFFDF0DF)
val WarmPeach = Color(0xFFF3B391)
val WarmSun = Color(0xFFF8D49D)

/** Warm botanical sage gradient for the hero summary card and primary actions. */
val BrandGradient = Brush.linearGradient(listOf(TealDeep, Teal, TealBright))

/** Warm sunlit cream wash at the top fading gently into soft linen. */
val PageGradient = Brush.verticalGradient(0f to PageTint, 0.38f to PageBackground, 1f to Color(0xFFF3EDE3))
