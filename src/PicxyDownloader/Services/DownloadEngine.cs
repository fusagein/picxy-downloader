using System.Diagnostics;
using System.Globalization;
using System.Text;
using PicxyDownloader.Models;
using PicxyDownloader.ViewModels;

namespace PicxyDownloader.Services;

public readonly record struct DownloadProgress(
    JobState State,
    double Fraction,
    string Status,
    string Speed,
    string Eta,
    string Size);

public sealed record DownloadResult(bool Success, string? FilePath, string? Error, bool Canceled);

/// <summary>Thin, allocation-light wrapper around the yt-dlp executable.</summary>
public sealed class DownloadEngine
{
    private const string ProgressMarker = "OMNIPROG|";
    private const string FileMarker = "OMNIFILE|";

    private readonly ToolService _tools;

    public DownloadEngine(ToolService tools) => _tools = tools;

    public async Task<MediaInfo> AnalyzeAsync(string url, AppSettings settings, CancellationToken ct)
    {
        var args = new List<string>
        {
            "--dump-single-json",
            "--no-playlist",
            "--no-warnings",
            "--ignore-config",
            "--no-check-formats",
            "--socket-timeout", "20",
            "--retries", "5"
        };
        AddNetworkArgs(args, settings);
        args.Add("--");
        args.Add(url);

        var (code,stdout, stderr) = await ToolService.RunAsync(_tools.YtDlpPath, args, ct);

        var json = ExtractJson(stdout);
        if (json is null)
        {
            var detail = CleanError(stderr);
            throw new InvalidOperationException(
                code == 0
                    ? "The engine returned no metadata for this link."
                    : detail ?? "This link could not be resolved.");
        }

        return MediaInfo.FromJson(json);
    }

    private static string? ExtractJson(string stdout)
    {
        if (string.IsNullOrWhiteSpace(stdout)) return null;
        var trimmed = stdout.Trim();

        if (trimmed.StartsWith('{')) return trimmed;

        // yt-dlp may emit leading log lines; the JSON payload is a single (last) line.
        var lines = trimmed.Split('\n');
        for (var i = lines.Length - 1; i >= 0; i--)
        {
            var line = lines[i].Trim();
            if (line.StartsWith('{')) return line;
        }

        return null;
    }

    public async Task<DownloadResult> RunAsync(
        DownloadJob job,
        AppSettings settings,
        IProgress<DownloadProgress> progress,
        CancellationToken ct)
    {
        Directory.CreateDirectory(settings.OutputFolder);

        var args = BuildArgs(job, settings);
        AppPaths.Log("yt-dlp " + string.Join(' ', args));

        var psi = new ProcessStartInfo
        {
            FileName = _tools.YtDlpPath,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            UseShellExecute = false,
            CreateNoWindow = true,
            StandardOutputEncoding = Encoding.UTF8,
            StandardErrorEncoding = Encoding.UTF8
        };
        foreach (var a in args) psi.ArgumentList.Add(a);

        using var process = new Process { StartInfo = psi };
        var errors = new Queue<string>();
        string? finalPath = null;
        var currentState = JobState.Running;

        process.OutputDataReceived += (_, e) =>
        {
            if (e.Data is null) return;
            HandleLine(e.Data);
        };
        process.ErrorDataReceived += (_, e) =>
        {
            if (string.IsNullOrWhiteSpace(e.Data)) return;
            lock (errors)
            {
                errors.Enqueue(e.Data.Trim());
                while (errors.Count > 6) errors.Dequeue();
            }
            HandleLine(e.Data);
        };

        void HandleLine(string line)
        {
            if (line.StartsWith(FileMarker, StringComparison.Ordinal))
            {
                finalPath = line[FileMarker.Length..].Trim();
                return;
            }

            if (line.StartsWith(ProgressMarker, StringComparison.Ordinal))
            {
                ParseProgress(line[ProgressMarker.Length..], ref currentState, progress);
                return;
            }

            if (line.Contains("[Merger]") || line.Contains("[ExtractAudio]") || line.Contains("[Metadata]") ||
                line.Contains("[EmbedThumbnail]") || line.Contains("[SponsorBlock]") || line.Contains("[FixupM3u8]"))
            {
                currentState = JobState.PostProcessing;
                progress.Report(new DownloadProgress(JobState.PostProcessing, 1, "Finishing up", "", "", ""));
            }
        }

        try
        {
            process.Start();
            process.BeginOutputReadLine();
            process.BeginErrorReadLine();

            await using var reg = ct.Register(() =>
            {
                try { if (!process.HasExited) process.Kill(entireProcessTree: true); } catch { /* ignore */ }
            });

            await process.WaitForExitAsync(CancellationToken.None);

            if (ct.IsCancellationRequested)
                return new DownloadResult(false, finalPath, "Canceled", true);

            if (process.ExitCode != 0)
            {
                string detail;
                lock (errors) { detail = string.Join(" ", errors).Trim(); }
                return new DownloadResult(false, finalPath, CleanError(detail) ?? $"The engine exited with code {process.ExitCode}.", false);
            }

            return new DownloadResult(true, finalPath, null, false);
        }
        catch (Exception ex)
        {
            return new DownloadResult(false, finalPath, ex.Message, ct.IsCancellationRequested);
        }
    }

    private List<string> BuildArgs(DownloadJob job, AppSettings settings)
    {
        var args = new List<string>
        {
            "--ignore-config",
            "--no-playlist",
            "--newline",
            "--progress",
            "--no-simulate",
            "--color", "never",
            "--no-mtime",
            "--retries", "20",
            "--fragment-retries", "20",
            "--concurrent-fragments", "8",
            "--socket-timeout", "20",
            "--geo-bypass",
            "-P", settings.OutputFolder,
            "-o", "%(title).150B [%(id)s].%(ext)s",
            "--progress-template",
            "download:" + ProgressMarker + "%(progress.status)s|%(progress.downloaded_bytes)s|%(progress.total_bytes)s|%(progress.total_bytes_estimate)s|%(progress.speed)s|%(progress.eta)s",
            "--print", "after_move:" + FileMarker + "%(filepath)s"
        };

        if (AppPaths.IsWindows) args.Add("--windows-filenames");

        AddNetworkArgs(args, settings);

        if (!string.IsNullOrEmpty(_tools.FfmpegDirectory))
        {
            args.Add("--ffmpeg-location");
            args.Add(_tools.FfmpegDirectory);
        }

        if (job.IsAudio)
        {
            args.Add("-f");
            args.Add("ba/b");
            args.Add("-x");
            args.Add("--audio-format");
            args.Add("mp3");
            args.Add("--audio-quality");
            args.Add("0");
        }
        else
        {
            args.Add("-f");
            args.Add(string.IsNullOrWhiteSpace(job.Selector) ? "bv*+ba/b" : job.Selector);

            if (settings.PreferMp4)
            {
                args.Add("-S");
                args.Add("res,ext:mp4:m4a");
                args.Add("--merge-output-format");
                args.Add("mp4");
            }
            else
            {
                args.Add("-S");
                args.Add("res");
            }
        }

        if (settings.EmbedMetadata) args.Add("--embed-metadata");
        if (settings.EmbedThumbnail && !job.IsAudio)
        {
            args.Add("--embed-thumbnail");
            args.Add("--convert-thumbnails");
            args.Add("jpg");
        }

        if (settings.EmbedSubtitles && !job.IsAudio)
        {
            args.Add("--embed-subs");
            args.Add("--sub-langs");
            args.Add("en.*,fa.*");
            args.Add("--write-auto-subs");
        }

        if (settings.SponsorBlock && !job.IsAudio)
        {
            args.Add("--sponsorblock-remove");
            args.Add("sponsor,selfpromo");
        }

        args.Add("--");
        args.Add(job.Url);
        return args;
    }

    private static void AddNetworkArgs(List<string> args, AppSettings settings)
    {
        if (!string.IsNullOrWhiteSpace(settings.CookiesFromBrowser) &&
            !settings.CookiesFromBrowser.Equals("none", StringComparison.OrdinalIgnoreCase))
        {
            args.Add("--cookies-from-browser");
            args.Add(settings.CookiesFromBrowser);
        }

        if (settings.SpeedLimitKbps > 0)
        {
            args.Add("--limit-rate");
            args.Add(settings.SpeedLimitKbps + "K");
        }
    }

    private static void ParseProgress(string payload, ref JobState state, IProgress<DownloadProgress> progress)
    {
        // status|downloaded|total|total_estimate|speed|eta
        var parts = payload.Split('|');
        if (parts.Length < 6) return;

        var status = parts[0].Trim();
        var downloaded = ParseDouble(parts[1]);
        var total = ParseDouble(parts[2]) ?? ParseDouble(parts[3]);
        var speed = ParseDouble(parts[4]);
        var eta = ParseDouble(parts[5]);

        var fraction = 0d;
        if (total is > 0 && downloaded is not null)
            fraction = Math.Clamp(downloaded.Value / total.Value, 0, 1);
        else if (status is "finished")
            fraction = 1;

        var stateNow = status switch
        {
            "finished" => JobState.PostProcessing,
            "error" => JobState.Failed,
            _ => JobState.Running
        };
        if (stateNow == JobState.PostProcessing && state == JobState.PostProcessing) stateNow = JobState.PostProcessing;
        state = stateNow;

        progress.Report(new DownloadProgress(
            stateNow,
            fraction,
            status is "finished" ? "Merging…" : "Downloading",
            speed is > 0 ? ToolService.FormatBytes(speed.Value) + "/s" : "",
            eta is > 0 ? FormatEta(eta.Value) : "",
            total is > 0 ? ToolService.FormatBytes(total.Value) : ""));
    }

    private static string FormatEta(double seconds)
    {
        var t = TimeSpan.FromSeconds(seconds);
        return t.TotalHours >= 1
            ? $"{(int)t.TotalHours}h {t.Minutes}m left"
            : t.TotalMinutes >= 1 ? $"{t.Minutes}m {t.Seconds}s left" : $"{t.Seconds}s left";
    }

    private static double? ParseDouble(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return null;
        raw = raw.Trim();
        if (raw is "NA" or "None" or "N/A" or "null" or "-") return null;
        return double.TryParse(raw, NumberStyles.Float, CultureInfo.InvariantCulture, out var v) ? v : null;
    }

    private static string? CleanError(string? stderr)
    {
        if (string.IsNullOrWhiteSpace(stderr)) return null;

        var lines = stderr.Split('\n', StringSplitOptions.RemoveEmptyEntries)
            .Select(l => l.Trim())
            .Where(l => l.Length > 0)
            .ToList();
        if (lines.Count == 0) return null;

        var errorLine = lines.FirstOrDefault(l => l.StartsWith("ERROR:", StringComparison.OrdinalIgnoreCase)) ?? lines[^1];
        errorLine = errorLine.Replace("ERROR: ", "").Trim();
        return errorLine.Length > 300 ? errorLine[..300] + "…" : errorLine;
    }
}
