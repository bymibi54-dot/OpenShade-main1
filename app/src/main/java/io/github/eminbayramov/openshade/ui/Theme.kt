@file:SuppressLint("RestrictedApi")

package io.github.eminbayramov.openshade.ui

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.TonalPalette
import io.github.eminbayramov.openshade.AppSettings

/**
 * Picks the panel colors.
 *
 * Some ROMs (XOS included) feed the system Material You palette from their theme engine
 * rather than from the wallpaper, so "wallpaper" mode builds its own Tonal Spot scheme
 * from the wallpaper's dominant color, the same way launchers like Lawnchair do.
 */
fun shadeColors(
    context: Context,
    source: AppSettings.ColorSource = AppSettings(context).colorSource,
    theme: AppSettings.PanelTheme = AppSettings.PanelTheme.MATERIAL,
    materialMode: AppSettings.MaterialMode = AppSettings(context).materialMode,
): ColorScheme {
    when (theme) {
        AppSettings.PanelTheme.IOS -> return iosColors()
        AppSettings.PanelTheme.HYPEROS -> return hyperOsColors()
        AppSettings.PanelTheme.MATERIAL -> Unit
    }
    val dark = when (materialMode) {
        AppSettings.MaterialMode.LIGHT -> false
        AppSettings.MaterialMode.DARK -> true
        AppSettings.MaterialMode.SYSTEM ->
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    if (source == AppSettings.ColorSource.WALLPAPER) {
        val seed = wallpaperSeed(context) ?: DEFAULT_EXPRESSIVE_SEED
        return if (dark) darkSchemeFromSeed(seed) else schemeFromSeed(seed)
    }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) darkSchemeFromSeed(DEFAULT_EXPRESSIVE_SEED) else schemeFromSeed(DEFAULT_EXPRESSIVE_SEED)
    }
}

private const val DEFAULT_EXPRESSIVE_SEED = 0xFF285568.toInt()

private fun wallpaperSeed(context: Context): Int? = runCatching {
    WallpaperManager.getInstance(context)
        .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        ?.primaryColor
        ?.toArgb()
}.getOrNull()

/** Light frosted Material 3 Expressive scheme using the Tonal Spot palette rules. */
fun schemeFromSeed(seed: Int): ColorScheme {
    val hue = Hct.fromInt(seed).hue
    val primary = TonalPalette.fromHueAndChroma(hue, 40.0)
    val secondary = TonalPalette.fromHueAndChroma(hue, 18.0)
    val tertiary = TonalPalette.fromHueAndChroma((hue + 60.0) % 360.0, 24.0)
    val neutral = TonalPalette.fromHueAndChroma(hue, 8.0)
    val neutralVariant = TonalPalette.fromHueAndChroma(hue, 12.0)
    fun TonalPalette.c(tone: Int) = Color(tone(tone))

    return lightColorScheme(
        primary = primary.c(22),
        onPrimary = Color.White,
        primaryContainer = primary.c(90),
        onPrimaryContainer = primary.c(12),
        secondary = secondary.c(35),
        onSecondary = Color.White,
        secondaryContainer = secondary.c(90),
        onSecondaryContainer = secondary.c(15),
        tertiary = tertiary.c(35),
        onTertiary = Color.White,
        tertiaryContainer = tertiary.c(90),
        onTertiaryContainer = tertiary.c(15),
        background = neutral.c(94),
        onBackground = neutral.c(10),
        surface = neutral.c(94),
        onSurface = neutral.c(10),
        surfaceVariant = neutralVariant.c(90),
        onSurfaceVariant = neutralVariant.c(35),
        surfaceContainerLowest = neutral.c(99),
        surfaceContainerLow = Color.White.copy(alpha = 0.78f),
        surfaceContainer = neutral.c(88),
        surfaceContainerHigh = neutral.c(96),
        surfaceContainerHighest = Color.White.copy(alpha = 0.64f),
        outline = neutralVariant.c(50),
        outlineVariant = neutralVariant.c(80),
    )
}

/** Dark frosted Material 3 Expressive scheme using the Tonal Spot palette rules. */
fun darkSchemeFromSeed(seed: Int): ColorScheme {
    val hue = Hct.fromInt(seed).hue
    val primary = TonalPalette.fromHueAndChroma(hue, 36.0)
    val secondary = TonalPalette.fromHueAndChroma(hue, 16.0)
    val tertiary = TonalPalette.fromHueAndChroma((hue + 60.0) % 360.0, 24.0)
    val neutral = TonalPalette.fromHueAndChroma(hue, 8.0)
    val neutralVariant = TonalPalette.fromHueAndChroma(hue, 10.0)
    fun TonalPalette.c(tone: Int) = Color(tone(tone))

    return darkColorScheme(
        primary = primary.c(80),
        onPrimary = primary.c(20),
        primaryContainer = primary.c(30),
        onPrimaryContainer = primary.c(90),
        secondary = secondary.c(80),
        onSecondary = secondary.c(20),
        secondaryContainer = secondary.c(30),
        onSecondaryContainer = secondary.c(90),
        tertiary = tertiary.c(80),
        onTertiary = tertiary.c(20),
        tertiaryContainer = tertiary.c(30),
        onTertiaryContainer = tertiary.c(90),
        background = neutral.c(8),
        onBackground = neutral.c(92),
        surface = neutral.c(8),
        onSurface = neutral.c(92),
        surfaceVariant = neutralVariant.c(30),
        onSurfaceVariant = neutralVariant.c(78),
        surfaceContainerLowest = neutral.c(4),
        surfaceContainerLow = neutral.c(22),
        surfaceContainer = neutral.c(10),
        surfaceContainerHigh = neutral.c(17),
        surfaceContainerHighest = Color.White.copy(alpha = 0.16f),
        outline = neutralVariant.c(60),
        outlineVariant = neutralVariant.c(30),
    )
}

/** Neutral dark "glass" palette inspired by iOS Control Center. Ignores wallpaper colors. */
fun iosColors(): ColorScheme = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF1C1C1E),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFEBEBF5).copy(alpha = 0.6f),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceContainerHighest = Color.White.copy(alpha = 0.16f),
)

/** Dark palette matching Xiaomi HyperOS Control Center. Ignores wallpaper colors. */
fun hyperOsColors(): ColorScheme = darkColorScheme(
    primary = Color(0xFF0D84FF),
    onPrimary = Color(0xFFFFFFFF),
    surface = Color(0xFF0E1014),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFFFFFFF).copy(alpha = 0.62f),
    surfaceContainer = Color(0xFF0E1014),
    surfaceContainerHigh = Color(0xFF1C1E24),
    surfaceContainerHighest = Color.White.copy(alpha = 0.14f),
)
