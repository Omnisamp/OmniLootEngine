package com.salyvn.omnilootengine.rarity

import org.bukkit.Color

data class RarityTier(
    val id: String,
    val order: Int,
    val display: String,
    val color: String,
    val beamColor: Color,
    val glowColor: Color,
    val showBeam: Boolean,
    val announce: Boolean,
    val labelPrefix: String,
    val iconMaterial: String
) {
    fun rgbInt(): Int =
        ((beamColor.red and 0xFF) shl 16) or ((beamColor.green and 0xFF) shl 8) or (beamColor.blue and 0xFF)

    companion object {
        fun parseHexColor(hex: String?): Color {
            val raw = (hex ?: "#ffffff").trim().removePrefix("#").removePrefix("&#")
            return try {
                val rgb = raw.toInt(16)
                Color.fromRGB((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
            } catch (_: Exception) {
                Color.WHITE
            }
        }
    }
}
