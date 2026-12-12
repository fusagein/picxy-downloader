using System.Collections.ObjectModel;
using System.Diagnostics;
using System.Net.Http;
using Avalonia.Controls;
using Avalonia.Input.Platform;
using Avalonia.Media.Imaging;
using Avalonia.Platform.Storage;
using Avalonia.Threading;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using PicxyDownloader.Models;
using PicxyDownloader.Services;

namespace PicxyDownloader.ViewModels;

public sealed partial class MainViewModel : ObservableObject
{
    private readonly SettingsService _settingsService = new();
    private readonly ToolService _tools = new();
    private readonly DownloadEngine _engine;
    private readonly HttpClient _http = new() { Timeout = TimeSpan.FromSeconds(25) };

    private TopLevel? _host;
    private DispatcherTimer? _clipboardTimer;
    private DispatcherTimer? _toastTimer;
    private CancellationTokenSource? _analyzeCts;
    private string _lastClipboardText = "";
    private int _running;

    public AppSettings Settings { get; }

    public MainViewModel()
    {
        _settingsService = new SettingsService();
        Settings = _settingsService.Load();
        _tools = new ToolService();
        _engine = new DownloadEngine(_tools);

        Qualities = new ObservableCollection<QualityPreset>(QualityPreset.CreateDefaults());
        var preferred = Qualities.FirstOrDefault(q => q.Id == Settings.PreferredQuality) ?? Qualities[0];
        preferred.IsSelected = true;

        Jobs.CollectionChanged += (_, _) => RefreshQueueStats();
        RefreshDashboard();

        Browsers = new ObservableCollection<BrowserOption>(BrowserOption.CreateDefaults());
        (Browsers.FirstOrDefault(b => b.Id == Settings.CookiesFromBrowser) ?? Browsers[0]).IsSelected = true;
    }

    // ---------------------------------------------------------------- shell

    [ObservableProperty] private int _currentPage;

    public bool IsDownloadPage => CurrentPage == 0;
    public bool IsSettingsPage => CurrentPage == 1;

    partial void OnCurrentPageChanged(int value)
    {
        OnPropertyChanged(nameof(IsDownloadPage));
        OnPropertyChanged(nameof(IsSettingsPage));
    }

    [RelayCommand] private void ShowDownloadPage() => CurrentPage = 0;
    [RelayCommand] private void ShowSettingsPage() => CurrentPage = 1;

    // ---------------------------------------------------------------- url + analysis

    [ObservableProperty] private string _url = "";
    [ObservableProperty] private bool _isAnalyzing;
    [ObservableProperty] private MediaInfo? _media;
    [ObservableProperty] private Bitmap? _thumbnail;
    [ObservableProperty] private bool _hasMedia;

    public bool CanFetch => !string.IsNullOrWhiteSpace(Url) && !IsAnalyzing;

    partial void OnUrlChanged(string value) => OnPropertyChanged(nameof(CanFetch));
    partial void OnIsAnalyzingChanged(bool value) => OnPropertyChanged(nameof(CanFetch));

    public ObservableCollection<QualityPreset> Qualities { get; }

    public string SelectedQualityLabel =>
        Qualities.FirstOrDefault(q => q.IsSelected)?.Label ?? "Best";

    // ---------------------------------------------------------------- queue

    public ObservableCollection<DownloadJob> Jobs { get; } = new();

    public bool HasJobs => Jobs.Count > 0;
    public bool IsQueueEmpty => Jobs.Count == 0;
    public int ActiveCount => Jobs.Count(j => j.IsActive);

    public string QueueCountText => Jobs.Count == 0
        ? "No downloads yet"
        : ActiveCount > 0
            ? $"{ActiveCount} active · {Jobs.Count} total"
            : $"{Jobs.Count} item{(Jobs.Count == 1 ? "" : "s")}";

    private void RefreshQueueStats()
    {
        OnPropertyChanged(nameof(HasJobs));
        OnPropertyChanged(nameof(IsQueueEmpty));
        OnPropertyChanged(nameof(ActiveCount));
        OnPropertyChanged(nameof(QueueCountText));
        OnPropertyChanged(nameof(VisibleJobs));
        OnPropertyChanged(nameof(HasVisibleJobs));
        RefreshDashboard();
    }

    // ---------------------------------------------------------------- dashboard

    [ObservableProperty] private bool _isSidebarCollapsed;
    [ObservableProperty] private string _queueFilter = "";

    partial void OnQueueFilterChanged(string value)
    {
        OnPropertyChanged(nameof(VisibleJobs));
        OnPropertyChanged(nameof(HasVisibleJobs));
    }

    partial void OnIsSidebarCollapsedChanged(bool value)
    {
        OnPropertyChanged(nameof(SidebarWidth));
        OnPropertyChanged(nameof(IsSidebarExpanded));
    }

    [RelayCommand] private void ToggleSidebar() => IsSidebarCollapsed = !IsSidebarCollapsed;

    /// <summary>Width of the navigation sidebar, or the slim rail when collapsed.</summary>
    public double SidebarWidth => IsSidebarCollapsed ? 78 : 252;
    public bool IsSidebarExpanded => !IsSidebarCollapsed;

    public string Greeting => DateTime.Now.Hour switch
    {
        < 5 => "Good night",
        < 12 => "Good morning",
        < 18 => "Good afternoon",
        _ => "Good evening"
    };

    public string GreetingSubtitle => ActiveCount > 0
        ? $"{ActiveCount} downloading · {TodayCount} done today"
        : TodayCount > 0
            ? $"{TodayCount} saved today. Ready for more."
            : "Paste a link and the engine takes it from there.";

    public string BreadcrumbMeta => ActiveCount > 0
        ? $"{ActiveCount} live"
        : HasJobs ? $"{Jobs.Count} in queue" : "idle";

    public string ActiveCountText => ActiveCount.ToString("00");
    public string SavedTodayText => TodayCount.ToString("00");
    public string WeekTotalText => WeekTotal.ToString("00");
    public string PeakText => WeekBars.Count == 0 ? "no data" : $"peak {WeekBars.Max(b => b.Value)}";

    public int TodayCount => Settings.DailyDownloads.TryGetValue(DateTime.Today.ToString("yyyy-MM-dd"), out var v) ? v : 0;
    public int WeekTotal => WeekBars.Sum(b => b.Value);

    public ObservableCollection<DayBar> WeekBars { get; } = new();

    public IEnumerable<DownloadJob> VisibleJobs => string.IsNullOrWhiteSpace(QueueFilter)
        ? Jobs
        : Jobs.Where(j => j.Title.Contains(QueueFilter, StringComparison.OrdinalIgnoreCase));

    public bool HasVisibleJobs => VisibleJobs.Any();

    private void RefreshDashboard()
    {
        var today = DateTime.Today;
        var counts = Settings.DailyDownloads;
        var peak = 1;
        var values = new List<int>(7);

        for (var i = 6; i >= 0; i--)
        {
            var key = today.AddDays(-i).ToString("yyyy-MM-dd");
            var value = counts.TryGetValue(key, out var v) ? v : 0;
            values.Add(value);
            if (value > peak) peak = value;
        }

        WeekBars.Clear();
        for (var i = 0; i < 7; i++)
        {
            var day = today.AddDays(-(6 - i));
            var value = values[i];
            WeekBars.Add(new DayBar
            {
                Label = day.ToString("ddd"),
                Value = value,
                Height = value == 0 ? 3 : Math.Max(10, 58.0 * value / peak),
                IsToday = i == 6,
                Tip = $"{day:dddd d MMM} — {value} download{(value == 1 ? "" : "s")}"
            });
        }

        OnPropertyChanged(nameof(TodayCount));
        OnPropertyChanged(nameof(WeekTotal));
        OnPropertyChanged(nameof(WeekTotalText));
        OnPropertyChanged(nameof(SavedTodayText));
        OnPropertyChanged(nameof(ActiveCountText));
        OnPropertyChanged(nameof(PeakText));
        OnPropertyChanged(nameof(GreetingSubtitle));
        OnPropertyChanged(nameof(BreadcrumbMeta));
        OnPropertyChanged(nameof(VisibleJobs));
        OnPropertyChanged(nameof(HasVisibleJobs));
    }

    private void RecordDownload()
    {
        var today = DateTime.Today;
        var key = today.ToString("yyyy-MM-dd");
        Settings.DailyDownloads[key] = (Settings.DailyDownloads.TryGetValue(key, out var c) ? c : 0) + 1;

        foreach (var stale in Settings.DailyDownloads.Keys.Where(k =>
                     DateTime.TryParse(k, out var d) && (today - d).TotalDays > 60).ToList())
        {
            Settings.DailyDownloads.Remove(stale);
        }

        _settingsService.Save(Settings);
        RefreshDashboard();
    }

    // ---------------------------------------------------------------- engine

    [ObservableProperty] private bool _engineReady;
    [ObservableProperty] private bool _isEngineBusy;
    [ObservableProperty] private string _engineStatusText = "Starting engine…";
    [ObservableProperty] private double _engineProgress;
    [ObservableProperty] private string _engineVersion = "";
    [ObservableProperty] private string _ffmpegVersion = "";
    [ObservableProperty] private string _engineNote = "";

    // ---------------------------------------------------------------- toast

    [ObservableProperty] private string _toastText = "";
    [ObservableProperty] private bool _hasToast;
    [ObservableProperty] private bool _toastIsError;

    // ---------------------------------------------------------------- settings surface

    public ObservableCollection<BrowserOption> Browsers { get; }

    public string OutputFolder
    {
        get => Settings.OutputFolder;
        set
        {
            if (Settings.OutputFolder == value) return;
            Settings.OutputFolder = value;
            _settingsService.Save(Settings);
            OnPropertyChanged();
        }
    }

    public int MaxConcurrentDownloads
    {
        get => Settings.MaxConcurrentDownloads;
        set
        {
            var clamped = Math.Clamp(value, 1, 6);
            if (Settings.MaxConcurrentDownloads == clamped) return;
            Settings.MaxConcurrentDownloads = clamped;
            _settingsService.Save(Settings);
            OnPropertyChanged();
            PumpQueue();
        }
    }

    public int SpeedLimitKbps
    {
        get => Settings.SpeedLimitKbps;
        set
        {
            var clamped = Math.Clamp(value, 0, 1_000_000);
            if (Settings.SpeedLimitKbps == clamped) return;
            Settings.SpeedLimitKbps = clamped;
            _settingsService.Save(Settings);
            OnPropertyChanged();
        }
    }

    public bool PreferMp4
    {
        get => Settings.PreferMp4;
        set { Settings.PreferMp4 = value; _settingsService.Save(Settings); OnPropertyChanged(); }
    }

    public bool EmbedThumbnail
    {
        get => Settings.EmbedThumbnail;
        set { Settings.EmbedThumbnail = value; _settingsService.Save(Settings); OnPropertyChanged(); }
    }

    public bool EmbedMetadata
    {
        get => Settings.EmbedMetadata;
        set { Settings.EmbedMetadata = value; _settingsService.Save(Settings); OnPropertyChanged(); }
    }

    public bool EmbedSubtitles
    {
        get => Settings.EmbedSubtitles;
        set { Settings.EmbedSubtitles = value; _settingsService.Save(Settings); OnPropertyChanged(); }
    }

    public bool SponsorBlock
    {
        get => Settings.SponsorBlock;
        set { Settings.SponsorBlock = value; _settingsService.Save(Settings); OnPropertyChanged(); }
    }

    public bool AutoPasteFromClipboard
    {
        get => Settings.AutoPasteFromClipboard;
        set { Settings.AutoPasteFromClipboard = value; _settingsService.Save(Settings); OnPropertyChanged(); }
    }

    // ---------------------------------------------------------------- lifecycle

    public void AttachHost(TopLevel host)
    {
        _host = host;
        _clipboardTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(1400) };
        _clipboardTimer.Tick += async (_, _) => await PollClipboardAsync();
        _clipboardTimer.Start();
    }

    public async Task InitializeAsync()
    {
        await BootstrapEngineAsync(force: false);
    }

    [RelayCommand]
    private async Task ReinstallEngineAsync()
    {
        await BootstrapEngineAsync(force: true);
    }

    private async Task BootstrapEngineAsync(bool force)
    {
        IsEngineBusy = true;
        EngineStatusText = force ? "Reinstalling engine…" : "Preparing engine…";
        EngineProgress = 0;

        var progress = new Progress<EngineProgress>(p =>
        {
            EngineStatusText = p.Message;
            EngineProgress = p.Fraction;
        });

        try
        {
            EngineReady = await _tools.EnsureAsync(progress, force);
            EngineStatusText = EngineReady ? "Engine ready" : _tools.LastError ?? "Engine unavailable";
            EngineVersion = _tools.YtDlpVersion is { } v ? $"yt-dlp {v}" : "yt-dlp —";
            FfmpegVersion = _tools.FfmpegVersion is { } f ? $"ffmpeg {f.Replace("ffmpeg version", "").Trim()}" : "ffmpeg not found";
            EngineNote = EngineReady
                ? "1,000+ sites supported"
                : "Check your connection and press Reinstall";
        }
        catch (Exception ex)
        {
            EngineReady = false;
            EngineStatusText = ex.Message;
            EngineNote = ex.Message;
        }
        finally
        {
            IsEngineBusy = false;
            EngineProgress = EngineReady ? 1 : EngineProgress;
        }
    }

    [RelayCommand]
    private async Task UpdateEngineAsync()
    {
        IsEngineBusy = true;
        EngineStatusText = "Updating engine…";
        try
        {
            var result = await _tools.UpdateYtDlpAsync();
            EngineVersion = _tools.YtDlpVersion is { } v ? $"yt-dlp {v}" : "yt-dlp —";
            EngineStatusText = "Engine ready";
            ShowToast(result.Length > 120 ? result[..120] + "…" : result);
        }
        finally
        {
            IsEngineBusy = false;
        }
    }

    // ---------------------------------------------------------------- fetch

    [RelayCommand]
    private async Task FetchAsync()
    {
        var url = (Url ?? "").Trim();
        if (string.IsNullOrWhiteSpace(url)) return;

        if (!EngineReady)
        {
            ShowToast("The download engine is still starting. One moment…", true);
            return;
        }

        _analyzeCts?.Cancel();
        _analyzeCts = new CancellationTokenSource();
        var ct = _analyzeCts.Token;

        IsAnalyzing = true;
        HasMedia = false;
        Thumbnail = null;

        try
        {
            var info = await _engine.AnalyzeAsync(url, Settings, ct);
            if (ct.IsCancellationRequested) return;

            Media = info;
            HasMedia = true;
            _ = LoadThumbnailAsync(info.ThumbnailUrl, ct);
        }
        catch (OperationCanceledException)
        {
            // superseded by a newer request
        }
        catch (Exception ex)
        {
            ShowToast(FriendlyError(ex.Message), true);
        }
        finally
        {
            IsAnalyzing = false;
        }
    }

    private static string FriendlyError(string message)
    {
        if (message.Contains("Unsupported URL", StringComparison.OrdinalIgnoreCase))
            return "That site is not supported yet. Try another link.";
        if (message.Contains("Private video", StringComparison.OrdinalIgnoreCase) ||
            message.Contains("Sign in", StringComparison.OrdinalIgnoreCase) ||
            message.Contains("login", StringComparison.OrdinalIgnoreCase))
            return "This link needs a signed-in session. Pick your browser under Settings → Cookies.";
        if (message.Contains("Video unavailable", StringComparison.OrdinalIgnoreCase) ||
            message.Contains("404", StringComparison.Ordinal))
            return "That media is not available anymore.";
        return message;
    }

    private async Task LoadThumbnailAsync(string? url, CancellationToken ct)
    {
        if (string.IsNullOrWhiteSpace(url)) return;
        try
        {
            var bytes = await _http.GetByteArrayAsync(url, ct);
            if (ct.IsCancellationRequested) return;
            using var stream = new MemoryStream(bytes);
            Thumbnail = new Bitmap(stream);
        }
        catch
        {
            Thumbnail = null;
        }
    }

    // ---------------------------------------------------------------- download

    [RelayCommand]
    private void EnqueueDownload()
    {
        if (Media is null) return;

        var preset = Qualities.FirstOrDefault(q => q.IsSelected) ?? Qualities[0];
        Settings.PreferredQuality = preset.Id;
        _settingsService.Save(Settings);

        var job = new DownloadJob
        {
            Url = Media.Url,
            Title = Media.Title,
            IsAudio = preset.IsAudio,
            QualityLabel = preset.Label,
            Selector = preset.Selector,
            ThumbnailUrl = Media.ThumbnailUrl,
            Subtitle = $"{preset.Label}  ·  {(preset.IsAudio ? "MP3" : Settings.PreferMp4 ? "MP4" : "Auto")}",
            StatusText = "Queued"
        };

        Jobs.Insert(0, job);
        RefreshQueueStats();
        PumpQueue();
        ShowToast("Added to the queue");
    }

    [RelayCommand]
    private void ClearFinished()
    {
        foreach (var job in Jobs.Where(j => j.CanRemove).ToList())
            Jobs.Remove(job);
        RefreshQueueStats();
    }

    [RelayCommand]
    private void CancelJob(DownloadJob? job)
    {
        if (job is null) return;
        try { job.Cts.Cancel(); } catch { /* ignore */ }
        if (!job.Started)
        {
            job.State = JobState.Canceled;
            job.StatusText = "Canceled";
            RefreshQueueStats();
        }
    }

    [RelayCommand]
    private void RemoveJob(DownloadJob? job)
    {
        if (job is null) return;
        CancelJob(job);
        Jobs.Remove(job);
        RefreshQueueStats();
    }

    [RelayCommand]
    private void RetryJob(DownloadJob? job)
    {
        if (job is null) return;
        var clone = new DownloadJob
        {
            Url = job.Url,
            Title = job.Title,
            IsAudio = job.IsAudio,
            QualityLabel = job.QualityLabel,
            Selector = job.Selector,
            ThumbnailUrl = job.ThumbnailUrl,
            Subtitle = job.Subtitle,
            StatusText = "Queued"
        };
        Jobs.Insert(0, clone);
        RefreshQueueStats();
        PumpQueue();
    }

    [RelayCommand]
    private void OpenJob(DownloadJob? job)
    {
        if (job is null) return;
        if (!string.IsNullOrWhiteSpace(job.OutputPath) && File.Exists(job.OutputPath))
            OpenPath(job.OutputPath, select: true);
        else
            OpenFolder();
    }

    [RelayCommand]
    private void OpenFolder()
    {
        Directory.CreateDirectory(Settings.OutputFolder);
        OpenPath(Settings.OutputFolder, select: false);
    }

    private static void OpenPath(string path, bool select)
    {
        try
        {
            if (AppPaths.IsWindows)
            {
                var args = select ? $"/select,\"{path}\"" : $"\"{path}\"";
                Process.Start(new ProcessStartInfo("explorer.exe", args) { UseShellExecute = true });
            }
            else
            {
                Process.Start(new ProcessStartInfo(select ? "xdg-open" : "xdg-open",
                    select ? Path.GetDirectoryName(path) ?? path : path) { UseShellExecute = true });
            }
        }
        catch (Exception ex)
        {
            AppPaths.Log("open path failed: " + ex.Message);
        }
    }

    private void PumpQueue()
    {
        while (_running < Settings.MaxConcurrentDownloads)
        {
            var next = Jobs.LastOrDefault(j => j.State == JobState.Queued && !j.Started);
            if (next is null) break;
            next.Started = true;
            _running++;
            _ = RunJobAsync(next);
        }
    }

    private async Task RunJobAsync(DownloadJob job)
    {
        job.State = JobState.Running;
        job.StatusText = "Connecting…";
        RefreshQueueStats();

        var progress = new Progress<DownloadProgress>(p =>
        {
            if (p.State == JobState.PostProcessing && job.State != JobState.PostProcessing)
                job.State = JobState.PostProcessing;

            job.Progress = Math.Max(job.Progress, p.Fraction);
            if (!string.IsNullOrEmpty(p.Status)) job.StatusText = p.Status;
            if (!string.IsNullOrEmpty(p.Speed)) job.SpeedText = p.Speed;
            if (!string.IsNullOrEmpty(p.Eta)) job.EtaText = p.Eta;
            if (!string.IsNullOrEmpty(p.Size)) job.SizeText = p.Size;
        });

        DownloadResult result;
        try
        {
            result = await _engine.RunAsync(job, Settings, progress, job.Cts.Token);
        }
        catch (Exception ex)
        {
            result = new DownloadResult(false, null, ex.Message, false);
        }

        if (result.Success)
        {
            job.State = JobState.Completed;
            RecordDownload();
            job.Progress = 1;
            job.OutputPath = result.FilePath;
            job.StatusText = "Completed";
            job.SpeedText = "";
            job.EtaText = "";
        }
        else if (result.Canceled)
        {
            job.State = JobState.Canceled;
            job.StatusText = "Canceled";
            job.SpeedText = "";
            job.EtaText = "";
        }
        else
        {
            job.State = JobState.Failed;
            job.ErrorMessage = result.Error;
            job.StatusText = "Failed";
            job.SpeedText = "";
            job.EtaText = "";
            ShowToast(FriendlyError(result.Error ?? "Download failed."), true);
        }

        _running--;
        RefreshQueueStats();
        PumpQueue();
    }

    // ---------------------------------------------------------------- clipboard

    private async Task PollClipboardAsync()
    {
        if (!AutoPasteFromClipboard || _host?.Clipboard is null) return;
        if (IsAnalyzing || HasMedia) return;

        try
        {
            var text = await _host.Clipboard.TryGetTextAsync();
            if (string.IsNullOrWhiteSpace(text)) return;
            text = text.Trim();
            if (text == _lastClipboardText) return;

            _lastClipboardText = text;
            if (!LooksLikeUrl(text)) return;
            if (!string.IsNullOrWhiteSpace(Url) && Url != _lastAutoPasted) return;

            _lastAutoPasted = text;
            Url = text;
        }
        catch
        {
            // clipboard can be locked by another app — ignore
        }
    }

    private string _lastAutoPasted = "";

    private static bool LooksLikeUrl(string text) =>
        !text.Contains(' ') && text.Contains('.') &&
        (text.StartsWith("http://", StringComparison.OrdinalIgnoreCase) ||
         text.StartsWith("https://", StringComparison.OrdinalIgnoreCase));

    // ---------------------------------------------------------------- misc commands

    [RelayCommand]
    private async Task PasteFromClipboardAsync()
    {
        if (_host?.Clipboard is null) return;
        try
        {
            var text = await _host.Clipboard.TryGetTextAsync();
            if (!string.IsNullOrWhiteSpace(text)) Url = text.Trim();
        }
        catch { /* ignore */ }
    }

    [RelayCommand]
    private void CloseToast() => HasToast = false;

    [RelayCommand]
    private void IncConcurrency() => MaxConcurrentDownloads++;

    [RelayCommand]
    private void DecConcurrency() => MaxConcurrentDownloads--;

    [RelayCommand]
    private async Task BrowseOutputFolderAsync()
    {
        if (_host?.StorageProvider is null) return;
        var folders = await _host.StorageProvider.OpenFolderPickerAsync(new FolderPickerOpenOptions
        {
            Title = "Choose a download folder",
            AllowMultiple = false
        });

        var folder = folders.FirstOrDefault()?.TryGetLocalPath();
        if (!string.IsNullOrWhiteSpace(folder))
            OutputFolder = folder;
    }

    public void SaveBrowserSelection(BrowserOption option)
    {
        foreach (var b in Browsers) b.IsSelected = ReferenceEquals(b, option);
        Settings.CookiesFromBrowser = option.Id;
        _settingsService.Save(Settings);
    }

    private void ShowToast(string message, bool isError = false)
    {
        ToastText = message;
        ToastIsError = isError;
        HasToast = true;

        _toastTimer?.Stop();
        _toastTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(isError ? 7 : 3.5) };
        _toastTimer.Tick += (_, _) =>
        {
            HasToast = false;
            _toastTimer?.Stop();
        };
        _toastTimer.Start();
    }
}
