package io.github.nopnop9090.offpeakwear

import androidx.compose.ui.graphics.Color

/** Color scheme of the app. */
data class Palette(
    val id: String,
    val name: String,
    val bg: Color,
    val panel: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val peak: Color,
    val off: Color,
    val std: Color,
    val hol: Color
)

object Palettes {
    val all: List<Palette> = listOf(
        Palette(
            id = "nachtblau", name = "Nachtblau",
            bg = Color(0xFF0A0E14), panel = Color(0xFF131820), border = Color(0xFF232B38),
            text = Color(0xFFE6EDF3), muted = Color(0xFF8B96A7), accent = Color(0xFF4D9FFF),
            peak = Color(0xFFFF5C5C), off = Color(0xFF2ECC71), std = Color(0xFFFFB340),
            hol = Color(0xFFF5C542)
        ),
        Palette(
            id = "ozean", name = "Ozean",
            bg = Color(0xFF04121F), panel = Color(0xFF0B2136), border = Color(0xFF163A57),
            text = Color(0xFFE6F4FF), muted = Color(0xFF7FA6C4), accent = Color(0xFF38BDF8),
            peak = Color(0xFFFF6B8B), off = Color(0xFF2DD4BF), std = Color(0xFFFBBF24),
            hol = Color(0xFFFDE68A)
        ),
        Palette(
            id = "smaragd", name = "Smaragd",
            bg = Color(0xFF06130F), panel = Color(0xFF0D241D), border = Color(0xFF184034),
            text = Color(0xFFE9FBF3), muted = Color(0xFF7FAA9A), accent = Color(0xFF34D399),
            peak = Color(0xFFFB7185), off = Color(0xFF4ADE80), std = Color(0xFFFBBF24),
            hol = Color(0xFFFDE047)
        ),
        Palette(
            id = "sunset", name = "Sunset",
            bg = Color(0xFF160B18), panel = Color(0xFF261230), border = Color(0xFF3F2350),
            text = Color(0xFFFBEFFF), muted = Color(0xFFB39AC4), accent = Color(0xFFF472B6),
            peak = Color(0xFFFF7A59), off = Color(0xFFA3E635), std = Color(0xFFFBBF24),
            hol = Color(0xFFFDE047)
        )
    )

    fun byId(id: String?): Palette = all.firstOrNull { it.id == id } ?: all.first()
}
