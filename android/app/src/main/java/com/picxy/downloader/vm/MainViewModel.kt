package com.picxy.downloader.vm

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.picxy.downloader.data.Settings
import com.picxy.downloader.data.SettingsStore
import com.picxy.downloader.engine.Engine
import com.picxy.downloader.model.Job
import com.picxy.downloader.model.JobState
import com.picxy.downloader.model.MediaInfo
import com.picxy.downloader.model.QualityPreset
import com.picxy.downloader.service.DownloadService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.time.LocalDate
import java.net.URL

data class UiState(
    val page: Int = 0,
    val url: String = "",
    val analyzing: Boolean = false,
    val media: MediaInfo? = null,
    val thumbnail: Bitmap? = null,
    val qualityId: String = "best",
    val jobs: List<Job> = emptyList(),
    val engineReady: Boolean = false,
    val engineBusy: Boolean = true,
    val engineStatus: String = "Preparing engine…",
    val engineVersion: String = "",
    val settings: Settings = Settings(),
    val daily: Map<String, Int> = emptyMap(),
    val toast: String? = null,
    val toastError: Boolean = false
) {
    val hasMedia: Boolean get() = media != null
    val activeCount: Int get() = jobs.count { it.isActive }
    val canPaste: Boolean get() = url.isNotBlank()
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val store = SettingsStore(app)

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    /** Jobs actually running right now (guarded: mutated only on the main dispatcher). */
    private var running = 0

    init {
        viewModelScope.launch {
            val (loaded, daily) = withContext(Dispatchers.IO) { store.load() to store.loadDaily() }
            _state.update { it.copy(settings = loaded, daily = daily) }

            val info = withContext(Dispatchers.IO) { Engine.init(getApplication()) }
            _state.update {
                it.copy(
                    engineReady = info.ready,
                    engineBusy = false,
                    engineStatus = if (info.ready) "Engine ready" else (info.error ?: "Engine unavailable"),
                    engineVersion = if (info.ytDlpVersion.isBlank()) "yt-dlp" else "yt-dlp ${info.ytDlpVersion}"
                )
            }
        }
    }

    // ------------------------------------------------------------------ inputs

    fun setUrl(value: String) = _state.update { it.copy(url = value) }

    fun setPage(page: Int) = _state.update { it.copy(page = page) }

    fun setQuality(id: String) = _state.update { it.copy(qualityId = id) }

    fun clearMedia() = _state.update { it.copy(media = null, thumbnail = null) }

    fun toast(message: String, error: Boolean = false) =
        _state.update { it.copy(toast = message, toastError = error) }

    fun dismissToast() = _state.update { it.copy(toast = null) }

    // ------------------------------------------------------------------ resolve

    fun fetch() {
        val current = _state.value
        val link = current.url.trim()
        if (link.isBlank()) return
        if (!current.engineReady) {
            toast(current.engineStatus, true)
            return
        }
        if (current.analyzing) return

        _state.update { it.copy(analyzing = true, media = null, thumbnail = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { Engine.analyze(link) }
            }
            _state.update { it.copy(analyzing = false) }
            result.onSuccess { media ->
                _state.update { it.copy(media = media) }
                loadThumbnail(media.thumbnail)
            }.onFailure { error ->
                toast(friendly(error.message), true)
            }
        }
    }

    private fun loadThumbnail(url: String?) {
        if (url.isNullOrBlank()) return
        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 15000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Android) PICXY")
                    }
                    connection.inputStream.use { BitmapFactory.decodeStream(it) }?.also { connection.disconnect() }
                }.getOrNull()
            }
            _state.update { it.copy(thumbnail = bitmap) }
        }
    }

    // ------------------------------------------------------------------ queue

    fun enqueue() {
        val current = _state.value
        val media = current.media
        if (media == null) {
            toast("Add a link first.", true)
            return
        }
        if (current.settings.outputFolder.isBlank()) {
            toast("Pick an output folder in Settings.", true)
            return
        }

        val preset = QualityPreset.byId(current.qualityId)
        val job = Job(
            url = media.url,
            title = media.title,
            isAudio = preset.isAudio,
            qualityLabel = preset.label,
            selector = preset.selector
        )

        _state.update { it.copy(jobs = it.jobs + job, media = null, thumbnail = null, url = "") }
        pump()
    }

    fun cancel(jobId: String) {
        Engine.cancel(jobId)
        updateJob(jobId) {
            if (it.state == JobState.QUEUED) {
                it.copy(state = JobState.CANCELED, status = "Canceled", started = true)
            } else {
                it.copy(status = "Canceling…")
            }
        }
    }

    fun remove(jobId: String) {
        val job = _state.value.jobs.firstOrNull { it.id == jobId } ?: return
        if (job.isActive) Engine.cancel(jobId)
        _state.update { s -> s.copy(jobs = s.jobs.filterNot { it.id == jobId }) }
    }

    fun retry(jobId: String) {
        updateJob(jobId) {
            it.copy(
                state = JobState.QUEUED,
                progress = 0f,
                status = "Queued",
                speed = "",
                eta = "",
                error = null,
                started = false
            )
        }
        pump()
    }

    fun clearFinished() = _state.update { s ->
        s.copy(jobs = s.jobs.filterNot { it.state == JobState.DONE || it.isFailed })
    }

    fun updateSettings(block: (Settings) -> Settings) {
        val updated = block(_state.value.settings)
        store.save(updated)
        _state.update { it.copy(settings = updated) }
        pump()
    }

    fun resetOutputFolderToDefault() {
        val folder = store.defaultOutputFolder()
        updateSettings { it.copy(outputFolder = folder) }
        toast("Using $folder")
    }

    // ------------------------------------------------------------------ scheduler

    private fun pump() {
        val max = _state.value.settings.maxConcurrent.coerceIn(1, 5)
        while (running < max) {
            val next = _state.value.jobs.lastOrNull {
                it.state == JobState.QUEUED && !it.started
            } ?: return
            start(next)
        }
    }

    private fun start(job: Job) {
        running++
        updateJob(job.id) {
            it.copy(started = true, state = JobState.RUNNING, status = "Connecting…")
        }
        DownloadService.start(getApplication())
        notifyProgress(job.title, 0)

        viewModelScope.launch {
            val settings = _state.value.settings
            val outcome = withContext(Dispatchers.IO) {
                Engine.download(
                    job = job,
                    settings = settings,
                    onProgress = { snap ->
                        updateJob(job.id) { j ->
                            j.copy(
                                state = if (j.state == JobState.POST) JobState.POST else JobState.RUNNING,
                                progress = snap.fraction,
                                status = snap.status,
                                speed = snap.speed,
                                eta = snap.eta,
                                size = if (snap.size.isNotBlank()) snap.size else j.size
                            )
                        }
                        notifyProgress(job.title, snap.percent)
                    },
                    onPostProcessing = {
                        updateJob(job.id) {
                            it.copy(state = JobState.POST, status = "Finishing up", progress = 1f, speed = "", eta = "")
                        }
                    },
                    onProcessId = { }
                )
            }

            running--
            when {
                outcome.success -> {
                    updateJob(job.id) {
                        it.copy(
                            state = JobState.DONE,
                            progress = 1f,
                            status = "Completed",
                            speed = "",
                            eta = "",
                            outputPath = outcome.path
                        )
                    }
                    val today = todayKey()
                    val daily = withContext(Dispatchers.IO) { store.bumpToday(today) }
                    _state.update { it.copy(daily = daily) }
                    val name = outcome.path?.let { File(it).name }
                    toast(if (name != null) "Saved · $name" else "Saved to ${settings.outputFolder}")
                }

                outcome.canceled -> updateJob(job.id) {
                    it.copy(state = JobState.CANCELED, status = "Canceled", speed = "", eta = "")
                }

                else -> {
                    updateJob(job.id) {
                        it.copy(
                            state = JobState.FAILED,
                            status = "Failed",
                            speed = "",
                            eta = "",
                            error = outcome.error
                        )
                    }
                    toast(outcome.error ?: "The download failed.", true)
                }
            }

            val stillBusy = _state.value.jobs.any { it.state == JobState.QUEUED || it.isActive }
            if (!stillBusy) DownloadService.stop(getApplication())
            pump()
        }
    }

    private fun updateJob(id: String, transform: (Job) -> Job) {
        _state.update { s ->
            s.copy(jobs = s.jobs.map { if (it.id == id) transform(it) else it })
        }
    }

    private fun todayKey(): String = LocalDate.now().toString()

    private fun notifyProgress(title: String, percent: Int) {
        runCatching { DownloadService.notifyProgress(getApplication(), title, percent) }
    }

    private fun friendly(message: String?): String {
        if (message.isNullOrBlank()) return "Could not read that link."
        val lower = message.lowercase()
        return when {
            lower.contains("unsupported url") -> "That site is not supported by the engine."
            lower.contains("unable to download") -> "The site blocked the request. Try again later."
            lower.contains("private") -> "This item is private or restricted."
            lower.contains("timed out") || lower.contains("timeout") -> "The site took too long to answer."
            lower.contains("unable to extract") -> "No downloadable media was found on that page."
            lower.contains("network") || lower.contains("unreachable") -> "Network error — check your connection."
            else -> message.take(220)
        }
    }
}
