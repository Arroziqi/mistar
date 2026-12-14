package io.github.arroziqi.mistar.core.ar.render

/**
 * Colours (ARGB) and sizes (dp) of the AR overlay. The defaults match the app's design system;
 * `:core:ar` does not depend on Compose, so they are plain values here.
 */
data class OverlayStyle(
    val accent: Int = 0xFFC8F560.toInt(),
    val secondary: Int = 0xFF5ED6E8.toInt(),
    val paper: Int = 0xFFF4F6F8.toInt(),
    val ink: Int = 0xFF0D0F12.toInt(),
    val halo: Int = 0x59000000,
    val lineWidthDp: Float = 3f,
    val haloWidthDp: Float = 6f,
    val pinRadiusDp: Float = 9f,
    val highlightedPinRadiusDp: Float = 14f,
    val lensRadiusDp: Float = 26f,
    val labelTextSp: Float = 13f,
)
