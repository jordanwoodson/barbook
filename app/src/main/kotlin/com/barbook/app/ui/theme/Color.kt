package com.barbook.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class RhymeSwatch(
    val background: Color,
    val backgroundFocused: Color,
    val ink: Color,
    val dot: Color
)

@Immutable
data class BarbookColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val border: Color,
    val borderStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkDim: Color,
    val accent: Color,
    val accentInk: Color,
    val accentWash: Color,
    val warn: Color,
    val warnWash: Color,
    val positive: Color,
    val positiveWash: Color,
    val rhymeSwatches: List<RhymeSwatch>
) {
    fun rhyme(familyIndex: Int): RhymeSwatch =
        rhymeSwatches[Math.floorMod(familyIndex, rhymeSwatches.size)]
}

val DarkBarbookColors = BarbookColors(
    isDark = true,
    canvas = Color(0xFF111110),
    surface = Color(0xFF181816),
    surfaceRaised = Color(0xFF22211E),
    border = Color(0xFF2E2C28),
    borderStrong = Color(0xFF44413B),
    ink = Color(0xFFF1EDE4),
    inkMuted = Color(0xFFA59F93),
    inkDim = Color(0xFF6E695F),
    accent = Color(0xFFE05A3A),
    accentInk = Color(0xFFFFF9F5),
    accentWash = Color(0xFF331A14),
    warn = Color(0xFFE5B454),
    warnWash = Color(0xFF312611),
    positive = Color(0xFF7CC8A0),
    positiveWash = Color(0xFF172D21),
    rhymeSwatches = listOf(
        RhymeSwatch(Color(0xFF3B2E14), Color(0xFF59441A), Color(0xFFF6CC70), Color(0xFFF6CC70)), // Ochre
        RhymeSwatch(Color(0xFF3F201A), Color(0xFF612F25), Color(0xFFF49C88), Color(0xFFF49C88)), // Terracotta
        RhymeSwatch(Color(0xFF1B3226), Color(0xFF274D3A), Color(0xFF8AD6AE), Color(0xFF8AD6AE)), // Sage
        RhymeSwatch(Color(0xFF1A2D3D), Color(0xFF25455E), Color(0xFF8CC5F2), Color(0xFF8CC5F2)), // Cerulean
        RhymeSwatch(Color(0xFF33203A), Color(0xFF4F305A), Color(0xFFD9A7EB), Color(0xFFD9A7EB)), // Fig
        RhymeSwatch(Color(0xFF163133), Color(0xFF204B4E), Color(0xFF7ED4D8), Color(0xFF7ED4D8)), // Verdigris
        RhymeSwatch(Color(0xFF36291A), Color(0xFF523D25), Color(0xFFEAB880), Color(0xFFEAB880)), // Sand
        RhymeSwatch(Color(0xFF3C1F2B), Color(0xFF5B2E41), Color(0xFFF09EBC), Color(0xFFF09EBC))  // Clay
    )
)

val LightBarbookColors = BarbookColors(
    isDark = false,
    canvas = Color(0xFFF6F2E9),
    surface = Color(0xFFEDE7DA),
    surfaceRaised = Color(0xFFE3DCCD),
    border = Color(0xFFD4CCB9),
    borderStrong = Color(0xFFB5AC97),
    ink = Color(0xFF1A1916),
    inkMuted = Color(0xFF625C51),
    inkDim = Color(0xFF8F8779),
    accent = Color(0xFFC94729),
    accentInk = Color(0xFFFFF9F5),
    accentWash = Color(0xFFF5DDD6),
    warn = Color(0xFF9B6800),
    warnWash = Color(0xFFF5E6C2),
    positive = Color(0xFF1E6A43),
    positiveWash = Color(0xFFD2ECDC),
    rhymeSwatches = listOf(
        RhymeSwatch(Color(0xFFF7E3B5), Color(0xFFEFCE84), Color(0xFF6B4700), Color(0xFFB07800)), // Ochre
        RhymeSwatch(Color(0xFFF7CFC6), Color(0xFFEFB0A1), Color(0xFF7A2414), Color(0xFFC2462D)), // Terracotta
        RhymeSwatch(Color(0xFFCBEAD9), Color(0xFFA7DBC0), Color(0xFF145233), Color(0xFF277F53)), // Sage
        RhymeSwatch(Color(0xFFCAE2F5), Color(0xFFA5CEEE), Color(0xFF12446B), Color(0xFF246CA6)), // Cerulean
        RhymeSwatch(Color(0xFFE7D1F0), Color(0xFFD5B1E6), Color(0xFF542169), Color(0xFF823BA0)), // Fig
        RhymeSwatch(Color(0xFFC4E8EA), Color(0xFF9BD9DD), Color(0xFF0F4F54), Color(0xFF1D7D84)), // Verdigris
        RhymeSwatch(Color(0xFFF2DEC6), Color(0xFFE6C59E), Color(0xFF663E12), Color(0xFFA16726)), // Sand
        RhymeSwatch(Color(0xFFF4CEDC), Color(0xFFE9ACC3), Color(0xFF731B3E), Color(0xFFB03464))  // Clay
    )
)
