package com.knowra.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Knowra has a single, dark look: deep teal fading into indigo, with a violet-pink-orange accent.
val KnowraBackground = Color(0xFF070419)
val KnowraOnBackground = Color(0xFFF5F3FF)
val KnowraSurface = Color(0xFF17142C)
val KnowraSurfaceVariant = Color(0xFF221F3B)
val KnowraOnSurfaceVariant = Color(0xFFABA7C4)
val KnowraSurfaceRaised = Color(0xFF1D1A35)
val KnowraOutline = Color(0xFF454160)
val KnowraOutlineVariant = Color(0xFF2D2A47)

val KnowraPrimary = Color(0xFFCBA6FF)
val KnowraOnPrimary = Color(0xFF230B45)
val KnowraPrimaryContainer = Color(0xFF332358)
val KnowraOnPrimaryContainer = Color(0xFFEFE3FF)

val KnowraSecondary = Color(0xFFFF9DB4)
val KnowraOnSecondary = Color(0xFF45081E)
val KnowraSecondaryContainer = Color(0xFF302A55)
val KnowraOnSecondaryContainer = Color(0xFFEAE4FF)

val KnowraTertiary = Color(0xFF8FBBFF)
val KnowraOnTertiary = Color(0xFF06264F)
val KnowraTertiaryContainer = Color(0xFF1C2F57)
val KnowraOnTertiaryContainer = Color(0xFFDCE8FF)

val KnowraError = Color(0xFFFF8F8F)
val KnowraOnError = Color(0xFF4A0808)
val KnowraErrorContainer = Color(0xFF4A1B2A)
val KnowraOnErrorContainer = Color(0xFFFFDADC)

// Accent
val AccentViolet = Color(0xFFB45CFF)
val AccentPink = Color(0xFFFF5FA2)
val AccentOrange = Color(0xFFFF9A62)
val AccentBlue = Color(0xFF5B8CFF)

val KnowraBackgroundBrush = Brush.verticalGradient(
    0f to Color(0xFF06191F),
    0.35f to Color(0xFF070B1C),
    0.7f to KnowraBackground,
    1f to Color(0xFF0E0628)
)
val KnowraAccentBrush = Brush.linearGradient(listOf(AccentViolet, AccentPink, AccentOrange))
val KnowraAccentTextBrush = Brush.horizontalGradient(listOf(AccentOrange, AccentPink, AccentBlue))

// Research Semantics Colors
val EvidenceVerified = Color(0xFF34D399)
val EvidenceUncertain = Color(0xFFFBBF24)
val EvidenceConflicting = Color(0xFFF87171)
