package com.example.meditrack.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Clinical teal family: the main brand colour, from deep (text on light) to mint (highlights).
val TealDeep = Color(0xFF00423D)
val Teal = Color(0xFF006D66)
val TealBright = Color(0xFF00877D)
val Mint = Color(0xFF52D6C4)
val TealContainer = Color(0xFFDDF8F5)
val TealInk = Color(0xFF004D47)
val TealLight = Color(0xFF7FD8CF)

// Surfaces.
val PageBackground = Color(0xFFF2F7F6)
val PageTint = Color(0xFFE2F4F1)
val PanelBackground = Color(0xFFF0F3F4)
val TrackBackground = Color(0xFFE0E4E6)
val SoftOutline = Color(0xFF7E9693)

// Text.
val TextPrimary = Color(0xFF202526)
val TextSecondary = Color(0xFF4B5859)

// Dose status and reminders.
val TakenGreen = Color(0xFF007D35)
val TakenContainer = Color(0xFFCBE7D8)
val MissedRed = Color(0xFFC92329)
val MissedContainer = Color(0xFFFFDAD8)
val ReminderAmber = Color(0xFFA35C00)
val ReminderContainer = Color(0xFFFFEBCC)

/** Main gradient for banners and the primary button: deep teal to bright teal. */
val BrandGradient = Brush.linearGradient(listOf(TealDeep, Teal, TealBright))

/** Page background: a faint mint wash at the top that fades into the page colour. */
val PageGradient = Brush.verticalGradient(0f to PageTint, 0.35f to PageBackground, 1f to PageBackground)
