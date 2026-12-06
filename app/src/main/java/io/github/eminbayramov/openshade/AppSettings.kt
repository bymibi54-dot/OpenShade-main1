package io.github.eminbayramov.openshade

import android.content.Context
import android.content.SharedPreferences

/** User-facing appearance options, shared between the setup screen and the service. */
class AppSettings(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    enum class ColorSource { WALLPAPER, SYSTEM }

    /** Visual style of the panel. [MATERIAL] is the original OpenShade look. */
    enum class PanelTheme { MATERIAL, IOS, HYPEROS }

    /** Light/dark appearance for the Default (Material) panel. */
    enum class MaterialMode { LIGHT, DARK, SYSTEM }

    var panelTheme: PanelTheme
        get() = runCatching { PanelTheme.valueOf(prefs.getString(KEY_THEME, null)!!) }
            .getOrDefault(PanelTheme.MATERIAL)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var materialMode: MaterialMode
        get() = runCatching { MaterialMode.valueOf(prefs.getString(KEY_MATERIAL_MODE, null)!!) }
            .getOrDefault(MaterialMode.SYSTEM)
        set(value) = prefs.edit().putString(KEY_MATERIAL_MODE, value.name).apply()

    var colorSource: ColorSource
        get() = runCatching { ColorSource.valueOf(prefs.getString(KEY_COLORS, null)!!) }
            .getOrDefault(ColorSource.WALLPAPER)
        set(value) = prefs.edit().putString(KEY_COLORS, value.name).apply()

    /** Panel background opacity, 0.4..1.0. */
    var opacity: Float
        get() = prefs.getFloat(KEY_OPACITY, 0.85f)
        set(value) = prefs.edit().putFloat(KEY_OPACITY, value.coerceIn(MIN_OPACITY, 1f)).apply()

    /** Blur the content behind the panel where the device supports it. */
    var blur: Boolean
        get() = prefs.getBoolean(KEY_BLUR, true)
        set(value) = prefs.edit().putBoolean(KEY_BLUR, value).apply()

    /** Hide the stock quick settings panel while OpenShade runs (needs Shizuku). */
    var hideStockQuickSettings: Boolean
        get() = prefs.getBoolean(KEY_HIDE_STOCK_QS, true)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_STOCK_QS, value).apply()

    /** Ordered list of tiles and their column spans (1 = circle/squircle, 2 = wide card) for Default style. */
    var materialTileLayout: List<TileLayoutEntry>
        get() {
            val raw = prefs.getString(KEY_MATERIAL_LAYOUT, null)
            if (raw.isNullOrBlank()) return DEFAULT_MATERIAL_LAYOUT
            val parsed = raw.split(',').mapNotNull { token ->
                val parts = token.split(':')
                val id = parts.getOrNull(0)?.trim().orEmpty()
                if (id.isEmpty()) return@mapNotNull null
                val span = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 2) ?: 1
                TileLayoutEntry(id, span)
            }
            return parsed.ifEmpty { DEFAULT_MATERIAL_LAYOUT }
        }
        set(value) {
            val serialized = value.joinToString(",") { "${it.id}:${it.span.coerceIn(1, 2)}" }
            prefs.edit().putString(KEY_MATERIAL_LAYOUT, serialized).apply()
        }

    fun resetMaterialTileLayout() {
        prefs.edit().remove(KEY_MATERIAL_LAYOUT).apply()
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    data class TileLayoutEntry(val id: String, val span: Int = 1)

    companion object {
        const val MIN_OPACITY = 0.4f
        private const val KEY_THEME = "panel_theme"
        private const val KEY_MATERIAL_MODE = "material_mode"
        private const val KEY_COLORS = "color_source"
        private const val KEY_OPACITY = "opacity"
        private const val KEY_BLUR = "blur"
        private const val KEY_HIDE_STOCK_QS = "hide_stock_qs"
        private const val KEY_MATERIAL_LAYOUT = "material_tile_layout"

        val DEFAULT_MATERIAL_LAYOUT: List<TileLayoutEntry> = listOf(
            TileLayoutEntry("wifi", 2),
            TileLayoutEntry("data", 2),
            TileLayoutEntry("bluetooth", 1),
            TileLayoutEntry("dark_mode", 1),
            TileLayoutEntry("airplane", 1),
            TileLayoutEntry("battery_saver", 1),
            TileLayoutEntry("location", 1),
            TileLayoutEntry("flashlight", 1),
            TileLayoutEntry("rotate", 1),
            TileLayoutEntry("auto_brightness", 1),
            TileLayoutEntry("dnd", 1),
            TileLayoutEntry("screenshot", 1),
            TileLayoutEntry("hotspot", 1),
            TileLayoutEntry("sync", 1),
            TileLayoutEntry("calculator", 1),
            TileLayoutEntry("ringer", 1),
            TileLayoutEntry("alarm", 1),
            TileLayoutEntry("camera", 1),
        )
    }
}
