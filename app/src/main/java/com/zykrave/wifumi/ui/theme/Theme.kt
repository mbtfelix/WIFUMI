package com.zykrave.wifumi.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalCreamInkColors = staticCompositionLocalOf {
    CreamInkPalette.build(isDark = false, amoled = false, accent = CreamInkAccent.TEAL)
}

val LocalCreamInkExtraType = staticCompositionLocalOf { CreamInkExtraType }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalHapticsEnabled = staticCompositionLocalOf { true }

object WifumiThemeTokens {
    val colors: CreamInkColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCreamInkColors.current

    val extraType: CreamInkExtendedTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalCreamInkExtraType.current

    val reducedMotion: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalReducedMotion.current

    val hapticsEnabled: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalHapticsEnabled.current
}

@Composable
fun WifumiTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    amoledDark: Boolean = false,
    accent: CreamInkAccent = CreamInkAccent.TEAL,
    dynamicAccentOnly: Boolean = false,
    reducedMotion: Boolean = false,
    hapticsEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val dynamicAccent = if (dynamicAccentOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (isDark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
    } else {
        null
    }

    val creamInk = CreamInkPalette.build(
        isDark = isDark,
        amoled = amoledDark && isDark,
        accent = accent,
        dynamicAccentOverride = dynamicAccent
    )

    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = creamInk.accent,
            onPrimary = creamInk.onAccent,
            primaryContainer = creamInk.accentTint,
            onPrimaryContainer = creamInk.accent,
            secondary = creamInk.accent,
            onSecondary = creamInk.onAccent,
            secondaryContainer = creamInk.tonalPlate,
            onSecondaryContainer = creamInk.text,
            background = creamInk.background,
            onBackground = creamInk.text,
            surface = creamInk.surface,
            onSurface = creamInk.text,
            surfaceVariant = creamInk.card,
            onSurfaceVariant = creamInk.mutedText,
            outline = creamInk.hairline,
            outlineVariant = creamInk.hairline,
            error = creamInk.redSpark,
            onError = creamInk.onRedSpark
        )
    } else {
        lightColorScheme(
            primary = creamInk.accent,
            onPrimary = creamInk.onAccent,
            primaryContainer = creamInk.accentTint,
            onPrimaryContainer = creamInk.accent,
            secondary = creamInk.accent,
            onSecondary = creamInk.onAccent,
            secondaryContainer = creamInk.tonalPlate,
            onSecondaryContainer = creamInk.text,
            background = creamInk.background,
            onBackground = creamInk.text,
            surface = creamInk.surface,
            onSurface = creamInk.text,
            surfaceVariant = creamInk.card,
            onSurfaceVariant = creamInk.mutedText,
            outline = creamInk.hairline,
            outlineVariant = creamInk.hairline,
            error = creamInk.redSpark,
            onError = creamInk.onRedSpark
        )
    }

    val effectiveReducedMotion = rememberEffectiveReducedMotion(reducedMotion)

    CompositionLocalProvider(
        LocalCreamInkColors provides creamInk,
        LocalCreamInkExtraType provides CreamInkExtraType,
        LocalReducedMotion provides effectiveReducedMotion,
        LocalHapticsEnabled provides hapticsEnabled
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = CreamInkTypography,
            shapes = CreamInkShapes.MaterialShapes,
            content = content
        )
    }
}
