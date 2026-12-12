package com.picxy.downloader.data

import android.content.Context
import android.os.Environment
import java.io.File

data class Settings(
    val outputFolder: String = "",
    val maxConcurrent: Int = 2,
    val preferMp4: Boolean = true,
    val embedThumbnail: Boolean = true,
    val embedMetadata: Boolean = true,
    val embedSubtitles: Boolean = false,
    val sponsorBlock: Boolean = false
)

class SettingsStore(private val context: Context) {

    private val prefs = context.getSharedPreferences("picxy-settings", Context.MODE_PRIVATE)

    /**
     * Scoped storage allows apps to write to the public Download folder with a plain path,
     * which is what the yt-dlp engine needs. If that is not writable we fall back to the
     * app-specific external folder (always writable, no permissions at all).
     */
    fun defaultOutputFolder(): String {
        return try {
            @Suppress("DEPRECATION")
            val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val candidate = File(downloads, "PICXY")
            if ((candidate.exists() || candidate.mkdirs()) && candidate.canWrite()) {
                candidate.absolutePath
            } else {
                fallbackFolder()
            }
        } catch (t: Throwable) {
            fallbackFolder()
        }
    }

    private fun fallbackFolder(): String {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = File(base, "PICXY")
        dir.mkdirs()
        return dir.absolutePath
    }

    fun load(): Settings {
        val folder = prefs.getString("outputFolder", null)
            ?: defaultOutputFolder().also { prefs.edit().putString("outputFolder", it).apply() }

        return Settings(
            outputFolder = folder,
            maxConcurrent = prefs.getInt("maxConcurrent", 2),
            preferMp4 = prefs.getBoolean("preferMp4", true),
            embedThumbnail = prefs.getBoolean("embedThumbnail", true),
            embedMetadata = prefs.getBoolean("embedMetadata", true),
            embedSubtitles = prefs.getBoolean("embedSubtitles", false),
            sponsorBlock = prefs.getBoolean("sponsorBlock", false)
        )
    }

    fun save(settings: Settings) {
        prefs.edit()
            .putString("outputFolder", settings.outputFolder)
            .putInt("maxConcurrent", settings.maxConcurrent)
            .putBoolean("preferMp4", settings.preferMp4)
            .putBoolean("embedThumbnail", settings.embedThumbnail)
            .putBoolean("embedMetadata", settings.embedMetadata)
            .putBoolean("embedSubtitles", settings.embedSubtitles)
            .putBoolean("sponsorBlock", settings.sponsorBlock)
            .apply()
    }

    // ---- lightweight history for the dashboard chart -------------------------

    fun loadDaily(): Map<String, Int> {
        val raw = prefs.getString("daily", "").orEmpty()
        if (raw.isBlank()) return emptyMap()
        return raw.split(',')
            .mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size != 2) return@mapNotNull null
                val count = parts[1].toIntOrNull() ?: return@mapNotNull null
                parts[0] to count
            }
            .toMap()
    }

    /** Increments the counter for today and trims anything older than 30 days. */
    fun bumpToday(date: String): Map<String, Int> {
        val current = loadDaily().toMutableMap()
        current[date] = (current[date] ?: 0) + 1
        val keep = current.keys.sorted().takeLast(30)
        val trimmed = current.filterKeys { it in keep }
        val encoded = trimmed.entries.joinToString(",") { "${it.key}:${it.value}" }
        prefs.edit().putString("daily", encoded).apply()
        return trimmed
    }
}
