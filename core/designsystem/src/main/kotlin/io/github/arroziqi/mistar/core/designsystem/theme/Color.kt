package io.github.arroziqi.mistar.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * Mistar's palette: a dark, camera-first UI where the only loud colour is the measuring accent.
 * Everything drawn over the live camera uses [Glass] so the scene stays readable behind it.
 */
object MistarColors {
    val Ink = Color(0xFF0D0F12)
    val Graphite = Color(0xFF171A1F)
    val Slate = Color(0xFF252A31)
    val Mist = Color(0xFF9AA3AE)
    val Paper = Color(0xFFF4F6F8)

    /** The measuring accent: pins, live lines, the primary action. */
    val Volt = Color(0xFFC8F560)
    val VoltDim = Color(0xFF7F9F33)

    /** Secondary accent for areas and the height pole. */
    val Aqua = Color(0xFF5ED6E8)

    /** Warnings: estimated surface, weak tracking. */
    val Amber = Color(0xFFFFB648)
    val Coral = Color(0xFFFF6B5E)

    val Glass = Color(0xB3121418)
    val GlassStroke = Color(0x33FFFFFF)
}
