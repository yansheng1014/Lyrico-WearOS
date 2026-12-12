package com.yansheng.lyrico.wear.data

import android.content.Context
import com.yansheng.lyrico.wear.model.AppSettings
import com.yansheng.lyrico.wear.model.LangMode
import com.yansheng.lyrico.wear.model.ScanMode
import com.yansheng.lyrico.wear.model.SourceId
import com.yansheng.lyrico.wear.model.WriteOptions

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("lyrico_wear_prefs", Context.MODE_PRIVATE)

    fun load(): AppSettings {
        val rawOrder = prefs.getString("source_order", null)
        val parsedOrder = rawOrder
            ?.split(",")
            ?.mapNotNull { SourceId.fromId(it.trim()) }
            ?.distinct()
            .orEmpty()
        val fullOrder = (parsedOrder + SourceId.DEFAULT_ORDER).distinct()

        val customDirs = prefs.getString("custom_scan_dirs", "")
            .orEmpty()
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        return AppSettings(
            sourceOrder = fullOrder,
            wordSync = prefs.getBoolean("word_sync", true),
            langMode = LangMode.fromId(prefs.getString("lang_mode", LangMode.BILINGUAL.id)),
            writeOptions = WriteOptions(
                writeTags = prefs.getBoolean("write_tags", true),
                writeCover = prefs.getBoolean("write_cover", true),
                writeEmbeddedLyrics = prefs.getBoolean("write_embedded_lyrics", true),
                writeSidecarLrc = prefs.getBoolean("write_sidecar_lrc", true),
                forceOverwrite = prefs.getBoolean("force_overwrite", false)
            ),
            scanMode = ScanMode.fromId(prefs.getString("scan_mode", ScanMode.COMMON_DIRS.id)),
            customScanDirs = customDirs,
            excludeShortTracks = prefs.getBoolean("exclude_short_tracks", true),
            disclaimerAccepted = prefs.getBoolean("disclaimer_accepted", false)
        )
    }

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString("source_order", settings.sourceOrder.joinToString(",") { it.id })
            .putBoolean("word_sync", settings.wordSync)
            .putString("lang_mode", settings.langMode.id)
            .putBoolean("write_tags", settings.writeOptions.writeTags)
            .putBoolean("write_cover", settings.writeOptions.writeCover)
            .putBoolean("write_embedded_lyrics", settings.writeOptions.writeEmbeddedLyrics)
            .putBoolean("write_sidecar_lrc", settings.writeOptions.writeSidecarLrc)
            .putBoolean("force_overwrite", settings.writeOptions.forceOverwrite)
            .putString("scan_mode", settings.scanMode.id)
            .putString("custom_scan_dirs", settings.customScanDirs.joinToString("\n"))
            .putBoolean("exclude_short_tracks", settings.excludeShortTracks)
            .putBoolean("disclaimer_accepted", settings.disclaimerAccepted)
            .apply()
    }
}
