package com.zykrave.wifumi.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class AppThemeMode {
    LIGHT,
    DARK,
    SYSTEM
}

enum class CreamInkAccent(
    val label: String,
    val lightAccent: Color,
    val onLightAccent: Color,
    val darkAccent: Color,
    val onDarkAccent: Color
) {
    TEAL(
        label = "Teal (WIFUMI)",
        lightAccent = Color(0xFF0E9F8E),
        onLightAccent = Color(0xFFFFFFFF),
        darkAccent = Color(0xFF4FD1BF),
        onDarkAccent = Color(0xFF171512)
    ),
    BLUE(
        label = "Ink Blue",
        lightAccent = Color(0xFF2B47E8),
        onLightAccent = Color(0xFFFFFFFF),
        darkAccent = Color(0xFF7B91FF),
        onDarkAccent = Color(0xFF171512)
    ),
    DEEP_RED(
        label = "Deep Red",
        lightAccent = Color(0xFFD1243B),
        onLightAccent = Color(0xFFFFFFFF),
        // Lighter coral-crimson derived for WCAG AA (>= 7:1) on #171512 and #000000
        darkAccent = Color(0xFFFF7A8A),
        onDarkAccent = Color(0xFF171512)
    ),
    INDIGO(
        label = "Indigo",
        lightAccent = Color(0xFF5B3DF5),
        onLightAccent = Color(0xFFFFFFFF),
        // Lighter periwinkle-indigo derived for WCAG AA (>= 6.5:1) on #171512 and #000000
        darkAccent = Color(0xFFA28CFF),
        onDarkAccent = Color(0xFF171512)
    )
}

@Immutable
data class CreamInkColors(
    val background: Color,
    val surface: Color,
    val card: Color,
    val tonalPlate: Color,
    val text: Color,
    val mutedText: Color,
    val hairline: Color,
    val accent: Color,
    val onAccent: Color,
    val accentTint: Color,
    val redSpark: Color,
    val onRedSpark: Color,
    val warning: Color,
    val isDark: Boolean,
    val isAmoled: Boolean
)

object CreamInkPalette {
    // Light tokens
    val LightBackground = Color(0xFFF2EBDD)
    val LightSurface = Color(0xFFF9F4EA)
    val LightCard = Color(0xFFFBF8F1)
    val LightTonalPlate = Color(0xFFE7DEC9)
    val LightText = Color(0xFF1A1714)
    val LightMutedText = Color(0xFF6E665B)
    val LightHairline = Color(0xFFDDD3C2)

    // Warm Dark tokens (never cold gray)
    val DarkBackground = Color(0xFF171512)
    val DarkSurface = Color(0xFF1F1C18)
    val DarkCard = Color(0xFF26221D)
    val DarkTonalPlate = Color(0xFF2E2923)
    val DarkText = Color(0xFFF2EBDD)
    val DarkMutedText = Color(0xFFA39A8B)
    val DarkHairline = Color(0xFF34302A)

    // Dark AMOLED tokens
    val AmoledBackground = Color(0xFF000000)
    val AmoledSurface = Color(0xFF0B0A09)
    val AmoledCard = Color(0xFF14120F)
    val AmoledTonalPlate = Color(0xFF1D1A16)
    val AmoledText = Color(0xFFF2EBDD)
    val AmoledMutedText = Color(0xFFA39A8B)
    val AmoledHairline = Color(0xFF26231E)

    // Semantic spark & status
    val RedSpark = Color(0xFFE5383B)
    val OnRedSpark = Color(0xFFFFFFFF)
    val WarningLight = Color(0xFFC98A1B)
    val WarningDark = Color(0xFFE0A84A)

    fun build(
        isDark: Boolean,
        amoled: Boolean,
        accent: CreamInkAccent,
        dynamicAccentOverride: Color? = null
    ): CreamInkColors {
        val activeAccent = dynamicAccentOverride ?: if (isDark) accent.darkAccent else accent.lightAccent
        val activeOnAccent = if (isDark) Color(0xFF171512) else Color(0xFFFFFFFF)
        return when {
            !isDark -> CreamInkColors(
                background = LightBackground,
                surface = LightSurface,
                card = LightCard,
                tonalPlate = LightTonalPlate,
                text = LightText,
                mutedText = LightMutedText,
                hairline = LightHairline,
                accent = activeAccent,
                onAccent = activeOnAccent,
                accentTint = activeAccent.copy(alpha = 0.18f),
                redSpark = RedSpark,
                onRedSpark = OnRedSpark,
                warning = WarningLight,
                isDark = false,
                isAmoled = false
            )
            amoled -> CreamInkColors(
                background = AmoledBackground,
                surface = AmoledSurface,
                card = AmoledCard,
                tonalPlate = AmoledTonalPlate,
                text = AmoledText,
                mutedText = AmoledMutedText,
                hairline = AmoledHairline,
                accent = activeAccent,
                onAccent = activeOnAccent,
                accentTint = activeAccent.copy(alpha = 0.20f),
                redSpark = RedSpark,
                onRedSpark = OnRedSpark,
                warning = WarningDark,
                isDark = true,
                isAmoled = true
            )
            else -> CreamInkColors(
                background = DarkBackground,
                surface = DarkSurface,
                card = DarkCard,
                tonalPlate = DarkTonalPlate,
                text = DarkText,
                mutedText = DarkMutedText,
                hairline = DarkHairline,
                accent = activeAccent,
                onAccent = activeOnAccent,
                accentTint = activeAccent.copy(alpha = 0.20f),
                redSpark = RedSpark,
                onRedSpark = OnRedSpark,
                warning = WarningDark,
                isDark = true,
                isAmoled = false
            )
        }
    }
}
