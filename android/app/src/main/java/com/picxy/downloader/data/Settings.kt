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
}
