package app.simple.launcher.config

import android.content.Context
import java.io.File

/** Loads the UI config: family override file if valid, else the bundled default, else built-in values. Never throws. */
class UiConfigStore(private val context: Context) {
    private val overrideFile get() = File(context.filesDir, FILE_NAME)

    /** Changes whenever the family's file does: lets the home screen skip reading and checking the same JSON at every return. */
    fun stamp(): String = overrideFile.run { "${lastModified()}:${length()}" }

    fun load(): UiConfig {
        val override = readOverride()
        if (override is ParseResult.Ok) return override.config
        return (bundledDefault() as? ParseResult.Ok)?.config ?: UiConfig.Default
    }

    /**
     * Validates [json] and, if valid, uses it from now on. Returns the result so the caller can explain a refusal;
     * a file that cannot be written (full storage) is reported as a refusal too, never as a crash.
     * [colourBlindSafe] is false only when the colours are kept as they were (editing the tiles): see [UiConfigParser.parse].
     */
    fun import(json: String, colourBlindSafe: Boolean = true): ParseResult {
        val result = UiConfigParser.parse(json, colourBlindSafe)
        if (result is ParseResult.Ok && runCatching { overrideFile.writeText(json) }.isFailure) return ParseResult.Error(WRITE_FAILED)
        return result
    }

    fun reset() {
        overrideFile.delete()
    }

    fun hasOverride(): Boolean = overrideFile.exists()

    private fun readOverride(): ParseResult? =
        if (overrideFile.exists()) runCatching { UiConfigParser.parse(overrideFile.readText(), colourBlindSafe = false) }.getOrNull() else null

    private fun bundledDefault(): ParseResult? =
        runCatching { UiConfigParser.parse(context.assets.open(ASSET).bufferedReader().use { it.readText() }) }.getOrNull()

    private companion object {
        const val FILE_NAME = "ui-config.json"
        const val ASSET = "ui-config.default.json"
        const val WRITE_FAILED = "Le téléphone n'a pas pu l'enregistrer (mémoire pleine ?)."
    }
}
