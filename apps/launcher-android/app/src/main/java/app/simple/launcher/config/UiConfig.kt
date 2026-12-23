package app.simple.launcher.config

import androidx.annotation.StringRes
import app.simple.launcher.R

/** What a home tile does. A fixed whitelist: the JSON can reorder and relabel tiles but never run arbitrary code. */
enum class TileAction(val wire: String, @StringRes val defaultLabel: Int, val defaultIcon: TileIcon) {
    CALL("call", R.string.tile_call, TileIcon.CALL),
    MESSAGES("messages", R.string.tile_messages, TileIcon.SMS),
    CAMERA("camera", R.string.tile_camera, TileIcon.CAMERA),
    GALLERY("gallery", R.string.tile_photos, TileIcon.PHOTOS),

    /** The few relatives to call when something is wrong (ADR 0011). Never the emergency services. */
    HELP("help", R.string.tile_help, TileIcon.HELP),

    /** Opens one installed app chosen by the family (its package name is in [TileConfig.app]), with that app's own name and icon. */
    APP("app", R.string.tile_app, TileIcon.APPS);

    companion object {
        fun fromWire(s: String): TileAction? = entries.firstOrNull { it.wire == s }
    }
}

enum class TileIcon(val wire: String) {
    CALL("call"), SMS("sms"), CAMERA("camera"), PHOTOS("photos"),
    FAVORITE("favorite"), HOME("home"), PERSON("person"), MUSIC("music"), TV("tv"), SUN("sun"), APPS("apps"), HELP("help");

    companion object {
        fun fromWire(s: String): TileIcon? = entries.firstOrNull { it.wire == s }
    }
}

/** Colors are ARGB ints. [fontScale] multiplies every text size (never below 1, so text stays at least 24 sp). */
data class ThemeConfig(
    val background: Int,
    val text: Int,
    val primary: Int,
    val onPrimary: Int,
    val tile: Int,
    val accent: Int,
    val fontScale: Float,
) {
    companion object {
        /** The "Châtaigne" palette, a warm brown (not red: red means "hang up" on a phone); even with a colour vision deficiency, text at least 14:1, button 7:1, main colour on a tile 6:1 (see [ThemePreset]). */
        val Default get() = ThemePreset.CHESTNUT.theme
    }
}

private fun rgb(hex: Long) = (hex or 0xFF000000L).toInt()

/**
 * Ready-made palettes the family picks in the settings, without writing JSON. Each one passes the parser's contrast rules
 * with normal vision and with every simulated colour vision deficiency (ThemePresetTest), and none carries
 * information by colour alone.
 */
enum class ThemePreset(@StringRes val label: Int, val theme: ThemeConfig, @StringRes val hint: Int? = null) {
    CHESTNUT(R.string.theme_chestnut, ThemeConfig(rgb(0xFFFBF6), rgb(0x1B1411), rgb(0x7A4419), rgb(0xFFFFFF), rgb(0xF4E6D9), rgb(0xFFE0BF), 1f), R.string.theme_chestnut_hint),
    NIGHT_BLUE(R.string.theme_night_blue, ThemeConfig(rgb(0xFFFFFF), rgb(0x000000), rgb(0x0B3D91), rgb(0xFFFFFF), rgb(0xE3E8F2), rgb(0xDCE6FF), 1f)),
    FIR(R.string.theme_fir, ThemeConfig(rgb(0xF6FAF9), rgb(0x0A1917), rgb(0x0E5A52), rgb(0xFFFFFF), rgb(0xDCEBE7), rgb(0xC7ECE4), 1f)),
    HIGH_CONTRAST(R.string.theme_high_contrast, ThemeConfig(rgb(0x000000), rgb(0xFFFFFF), rgb(0xFFD60A), rgb(0x000000), rgb(0x1C1C1C), rgb(0x3A3300), 1f), R.string.theme_high_contrast_hint),
    SOFT_DARK(R.string.theme_soft_dark, ThemeConfig(rgb(0x121417), rgb(0xF1F2F0), rgb(0x9DBBFF), rgb(0x0A1830), rgb(0x20252C), rgb(0x26344D), 1f), R.string.theme_soft_dark_hint),
    ;

    /** True when [t] uses this palette's colours (the text size is not part of a palette). */
    fun matches(t: ThemeConfig) = theme == t.copy(fontScale = theme.fontScale)
}

/** [app] is the package name of the app to open, present exactly for [TileAction.APP]. */
data class TileConfig(val id: String, val action: TileAction, val label: String?, val icon: TileIcon, val app: String? = null)

data class HomeConfig(val columns: Int, val tiles: List<TileConfig>) {
    companion object {
        val Default = HomeConfig(
            columns = 2,
            // The four built-in rubriques; "À l'aide" and app tiles are added by the family.
            tiles = TileAction.entries.filter { it != TileAction.APP && it != TileAction.HELP }.map { TileConfig(it.wire, it, label = null, icon = it.defaultIcon) },
        )
    }
}

data class UiConfig(val theme: ThemeConfig, val home: HomeConfig) {
    /** The colours of [preset], keeping the tiles and the text size as they are. */
    fun withPreset(preset: ThemePreset) = copy(theme = preset.theme.copy(fontScale = theme.fontScale))

    companion object {
        val Default = UiConfig(ThemeConfig.Default, HomeConfig.Default)
    }
}
