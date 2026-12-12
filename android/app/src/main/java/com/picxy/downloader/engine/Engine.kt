package com.picxy.downloader.engine

import android.content.Context
import com.picxy.downloader.data.Settings
import com.picxy.downloader.model.Job
import com.picxy.downloader.model.MediaInfo
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONObject
import java.io.File

data class EngineInfo(
    val ready: Boolean,
    val ytDlpVersion: String = "",
    val error: String? = null
)

data class ProgressSnapshot(
    val fraction: Float,
    val percent: Int,
    val status: String,
    val speed: String = "",
    val eta: String = "",
    val size: String = ""
)

data class DownloadOutcome(
    val success: Boolean,
    val canceled: Boolean,
    val path: String?,
    val error: String?
)

/**
 * Thin wrapper over youtubedl-android — the very same yt-dlp + ffmpeg the Windows build
 * ships, so formats, selectors and post-processing behave identically.
 */
object Engine {

    @Volatile
    var ready: Boolean = false
        private set

    @Volatile
    var ytDlpVersion: String = ""
        private set

    fun init(context: Context): EngineInfo {
        return try {
            YoutubeDL.getInstance().init(context)
            FFmpeg.getInstance().init(context)
            ytDlpVersion = runCatching { YoutubeDL.version(context) }.getOrNull().orEmpty()
            ready = true
            EngineInfo(true, ytDlpVersion, null)
        } catch (t: Throwable) {
            ready = false
            EngineInfo(false, "", t.message ?: t.toString())
        }
    }

    // ---------------------------------------------------------------- analyse

    fun analyze(url: String): MediaInfo {
        val request = YoutubeDLRequest(url)
        request.addOption("--dump-single-json")
        request.addOption("--no-playlist")
        request.addOption("--no-warnings")
        request.addOption("--ignore-config")

        val response = YoutubeDL.getInstance().execute(request, null, null)
        val raw = response.out
        val start = raw.indexOf('{')
        if (start < 0) throw IllegalStateException("The engine returned no metadata for this link.")

        val o = JSONObject(raw.substring(start))
        return MediaInfo(
            url = o.optString("webpage_url").ifBlank { url },
            title = o.optString("title").ifBlank { "Untitled" },
            uploader = o.optString("uploader").ifBlank { o.optString("channel") },
            site = o.optString("extractor_key").ifBlank { o.optString("extractor") },
            durationSeconds = if (o.has("duration") && !o.isNull("duration")) o.optInt("duration") else null,
            thumbnail = if (o.has("thumbnail") && !o.isNull("thumbnail")) o.optString("thumbnail") else null
        )
    }

    // ---------------------------------------------------------------- download

    fun download(
        job: Job,
        settings: Settings,
        onProgress: (ProgressSnapshot) -> Unit,
        onPostProcessing: () -> Unit,
        onProcessId: (String) -> Unit
    ): DownloadOutcome {
        val request = buildRequest(job, settings)
        var outputPath: String? = null
        val processId = job.id
        onProcessId(processId)

        return try {
            YoutubeDL.getInstance().execute(request, processId) { _, _, line ->
                destinationOf(line)?.let { outputPath = it }
                if (isPostProcessing(line)) onPostProcessing()
                parseProgress(line)?.let(onProgress)
            }

            val resolved = outputPath?.takeIf { File(it).exists() }
                ?: newestFileIn(settings.outputFolder)
            DownloadOutcome(true, false, resolved, null)
        } catch (c: YoutubeDL.CanceledException) {
            DownloadOutcome(false, true, outputPath, "Canceled")
        } catch (t: Throwable) {
            if (t is InterruptedException) DownloadOutcome(false, true, outputPath, "Canceled")
            else DownloadOutcome(false, false, outputPath, cleanError(t.message))
        }
    }

    fun cancel(jobId: String): Boolean =
        runCatching { YoutubeDL.getInstance().destroyProcessById(jobId) }.getOrDefault(false)

    // ---------------------------------------------------------------- args

    private fun buildRequest(job: Job, settings: Settings): YoutubeDLRequest {
        val request = YoutubeDLRequest(job.url)

        request.addOption("--ignore-config")
        request.addOption("--no-playlist")
        request.addOption("--no-mtime")
        request.addOption("--newline")
        request.addOption("--retries", "20")
        request.addOption("--fragment-retries", "20")
        request.addOption("--concurrent-fragments", "8")
        request.addOption("-o", File(settings.outputFolder, "%(title).150B [%(id)s].%(ext)s").absolutePath)

        if (job.isAudio) {
            request.addOption("-f", "ba/b")
            request.addOption("-x")
            request.addOption("--audio-format", "mp3")
            request.addOption("--audio-quality", "0")
        } else {
            request.addOption("-f", job.selector.ifBlank { "bv*+ba/b" })
            if (settings.preferMp4) request.addOption("--merge-output-format", "mp4")
        }

        if (settings.embedMetadata) request.addOption("--embed-metadata")
        if (settings.embedThumbnail && !job.isAudio) request.addOption("--embed-thumbnail")
        if (settings.embedSubtitles && !job.isAudio) {
            request.addOption("--embed-subs")
            request.addOption("--sub-langs", "en.*,fa.*")
        }
        if (settings.sponsorBlock && !job.isAudio) {
            request.addOption("--sponsorblock-remove", "sponsor,selfpromo")
        }

        return request
    }

    // ---------------------------------------------------------------- output parsing

    private val percentRegex = Regex("""\[download]\s+(\d+(?:\.\d+)?)%""")
    private val speedRegex = Regex("""at\s+([\d.]+\s*[KMG]i?B/s)""")
    private val etaRegex = Regex("""ETA\s+(\d+(?::\d+)*)""")
    private val sizeRegex = Regex("""of\s+~?\s*([\d.]+\s*[KMG]i?B)""")

    private fun parseProgress(line: String): ProgressSnapshot? {
        if (!line.contains("[download]")) return null
        val percentMatch = percentRegex.find(line) ?: return null
        val percent = percentMatch.groupValues[1].toFloatOrNull()?.toInt() ?: return null

        return ProgressSnapshot(
            fraction = (percent / 100f).coerceIn(0f, 1f),
            percent = percent,
            status = if (percent >= 100) "Finishing…" else "Downloading",
            speed = speedRegex.find(line)?.groupValues?.get(1)?.replace(" ", "") ?: "",
            eta = etaRegex.find(line)?.groupValues?.get(1)?.let { "$it left" } ?: "",
            size = sizeRegex.find(line)?.groupValues?.get(1)?.replace(" ", "") ?: ""
        )
    }

    private fun isPostProcessing(line: String): Boolean =
        line.startsWith("[Merger]") || line.startsWith("[ExtractAudio]") ||
            line.startsWith("[Metadata]") || line.startsWith("[EmbedThumbnail]") ||
            line.startsWith("[SponsorBlock]") || line.startsWith("[FixupM3u8]") ||
            line.startsWith("[VideoConvertor]")

    private fun destinationOf(line: String): String? = when {
        line.contains("Merging formats into") -> line.substringAfter("Merging formats into").trim().trim('"')
        line.contains("Destination:") -> line.substringAfter("Destination:").trim()
        else -> null
    }

    private fun newestFileIn(folder: String): String? {
        val dir = File(folder)
        if (!dir.isDirectory) return null
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0 }
            ?.maxByOrNull { it.lastModified() }
            ?.absolutePath
    }

    private fun cleanError(message: String?): String {
        if (message.isNullOrBlank()) return "The download failed."
        val line = message.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("ERROR", ignoreCase = true) }
            ?: message.lineSequence().lastOrNull()?.trim()
            ?: message
        val cleaned = line.removePrefix("ERROR:").trim()
        return if (cleaned.length > 280) cleaned.take(280) + "…" else cleaned
    }
}
