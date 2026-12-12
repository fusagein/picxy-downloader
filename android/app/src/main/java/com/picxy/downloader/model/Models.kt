package com.picxy.downloader.model

import java.util.UUID

enum class JobState { QUEUED, RUNNING, POST, DONE, FAILED, CANCELED }

/** A resolved link, mirroring the desktop app's MediaInfo. */
data class MediaInfo(
    val url: String,
    val title: String,
    val uploader: String = "",
    val site: String = "",
    val durationSeconds: Int? = null,
    val thumbnail: String? = null
) {
    val durationText: String
        get() {
            val d = durationSeconds ?: return ""
            if (d <= 0) return ""
            val h = d / 3600
            val m = (d % 3600) / 60
            val s = d % 60
            return if (h > 0) "$h:${pad(m)}:${pad(s)}" else "$m:${pad(s)}"
        }

    val metaLine: String
        get() = listOf(uploader, site, durationText)
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")

    private fun pad(v: Int) = if (v < 10) "0$v" else "$v"
}

/** Quality / format presets — identical selectors to the Windows build. */
data class QualityPreset(
    val id: String,
    val label: String,
    val hint: String,
    val isAudio: Boolean = false,
    val selector: String = ""
) {
    companion object {
        val ALL: List<QualityPreset> = listOf(
            QualityPreset("best", "Best", "Highest available", false, "bv*+ba/b"),
            QualityPreset("2160", "2160p", "4K", false, "bv*[height<=2160]+ba/b[height<=2160]/b"),
            QualityPreset("1440", "1440p", "2K", false, "bv*[height<=1440]+ba/b[height<=1440]/b"),
            QualityPreset("1080", "1080p", "Full HD", false, "bv*[height<=1080]+ba/b[height<=1080]/b"),
            QualityPreset("720", "720p", "HD", false, "bv*[height<=720]+ba/b[height<=720]/b"),
            QualityPreset("480", "480p", "SD", false, "bv*[height<=480]+ba/b[height<=480]/b"),
            QualityPreset("audio", "Audio", "MP3 · best bitrate", true, "")
        )

        fun byId(id: String): QualityPreset = ALL.firstOrNull { it.id == id } ?: ALL[0]
    }
}

/** One item in the download queue. */
data class Job(
    val id: String = UUID.randomUUID().toString(),
    val url: String,
    val title: String,
    val isAudio: Boolean,
    val qualityLabel: String,
    val selector: String,
    val state: JobState = JobState.QUEUED,
    val progress: Float = 0f,
    val status: String = "Queued",
    val speed: String = "",
    val eta: String = "",
    val size: String = "",
    val outputPath: String? = null,
    val error: String? = null,
    val started: Boolean = false
) {
    val isActive: Boolean get() = state == JobState.RUNNING || state == JobState.POST
    val isDone: Boolean get() = state == JobState.DONE
    val isFailed: Boolean get() = state == JobState.FAILED || state == JobState.CANCELED
    val canCancel: Boolean get() = state == JobState.QUEUED || isActive
    val canRetry: Boolean get() = isFailed
    val percentText: String get() = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%"

    val metaLine: String
        get() = if (state == JobState.FAILED && !error.isNullOrBlank()) error!!
        else listOf(status, size, speed, eta).filter { it.isNotBlank() }.joinToString("  ·  ")
}
