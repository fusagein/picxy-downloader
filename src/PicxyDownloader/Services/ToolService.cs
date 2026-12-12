using System.Diagnostics;
using System.IO.Compression;
using System.Net.Http;

namespace PicxyDownloader.Services;

public readonly record struct EngineProgress(string Message, double Fraction);

/// <summary>
/// Owns the local download engine (yt-dlp + ffmpeg). If the binaries are not present it fetches
/// the latest official builds once and caches them under %LOCALAPPDATA%\PICXY Downloader\engine.
/// </summary>
public sealed class ToolService
{
    private const string YtDlpUrl = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe";
    private const string FfmpegUrl = "https://github.com/yt-dlp/FFmpeg-Builds/releases/latest/download/ffmpeg-master-latest-win64-gpl.zip";

    private static readonly HttpClient Http = CreateClient();

    public string YtDlpPath { get; private set; } = "";
    public string FfmpegPath { get; private set; } = "";
    public string? YtDlpVersion { get; private set; }
    public string? FfmpegVersion { get; private set; }
    public bool IsReady { get; private set; }
    public string? LastError { get; private set; }

    public string? FfmpegDirectory => string.IsNullOrEmpty(FfmpegPath) ? null : Path.GetDirectoryName(FfmpegPath);

    private static HttpClient CreateClient()
    {
        var c = new HttpClient { Timeout = TimeSpan.FromMinutes(30) };
        c.DefaultRequestHeaders.UserAgent.ParseAdd("PICXYDownloader/1.1 (+https://github.com/picxy-downloader)");
        return c;
    }

    /// <summary>Locates or installs the engine. Returns true when yt-dlp is usable.</summary>
    public async Task<bool> EnsureAsync(IProgress<EngineProgress>? progress, bool forceReinstall, CancellationToken ct = default)
    {
        LastError = null;
        progress?.Report(new EngineProgress("Locating engine…", 0.02));

        YtDlpPath = ResolveExisting(AppPaths.YtDlpName) ?? "";
        FfmpegPath = ResolveExisting(AppPaths.FfmpegName) ?? "";

        if (forceReinstall || string.IsNullOrEmpty(YtDlpPath))
        {
            YtDlpPath = Path.Combine(AppPaths.EngineDir, AppPaths.YtDlpName);
            try
            {
                await DownloadFileAsync(YtDlpUrl, YtDlpPath, msg => progress?.Report(new EngineProgress(msg.Message, 0.02 + 0.5 * msg.Fraction)), ct);
            }
            catch (Exception ex)
            {
                LastError = "Could not download the yt-dlp engine: " + ex.Message;
                AppPaths.Log(LastError);
                IsReady = false;
                return false;
            }
        }

        var skipFfmpegInstall = !AppPaths.IsWindows && !forceReinstall;
        var failedMarker = Path.Combine(AppPaths.EngineDir, "ffmpeg.install-failed");

        if (!skipFfmpegInstall && (forceReinstall || string.IsNullOrEmpty(FfmpegPath)))
        {
            if (!forceReinstall && File.Exists(failedMarker))
            {
                AppPaths.Log("ffmpeg install previously failed; skipping (press Reinstall to retry).");
                goto ffmpegDone;
            }

            try
            {
                FfmpegPath = await InstallFfmpegAsync(msg => progress?.Report(new EngineProgress(msg.Message, 0.6 + 0.38 * msg.Fraction)), ct);
            }
            catch (Exception ex)
            {
                // ffmpeg is optional: single-file formats still download fine.
                AppPaths.Log("ffmpeg install failed: " + ex.Message);
                try { File.WriteAllText(failedMarker, ex.Message); } catch { /* ignore */ }
                FfmpegPath = "";
            }
        }
        else if (forceReinstall)
        {
            try { File.Delete(failedMarker); } catch { /* ignore */ }
        }

        ffmpegDone:
        progress?.Report(new EngineProgress("Checking versions…", 0.99));
        YtDlpVersion = await GetVersionAsync(YtDlpPath, "--version", ct);
        FfmpegVersion = string.IsNullOrEmpty(FfmpegPath) ? null : await GetVersionAsync(FfmpegPath, "-version", ct);

        IsReady = File.Exists(YtDlpPath);
        progress?.Report(new EngineProgress(IsReady ? "Engine ready" : "Engine unavailable", 1));
        return IsReady;
    }

    /// <summary>Runs `yt-dlp -U` (official self-update channel).</summary>
    public async Task<string> UpdateYtDlpAsync(CancellationToken ct = default)
    {
        if (string.IsNullOrEmpty(YtDlpPath) || !File.Exists(YtDlpPath))
            return "Engine is not installed yet.";

        try
        {
            var (code, stdout, stderr) = await RunAsync(YtDlpPath, new[] { "-U" }, ct);
            var text = (stdout + "\n" + stderr).Trim();
            YtDlpVersion = await GetVersionAsync(YtDlpPath, "--version", ct);
            return string.IsNullOrWhiteSpace(text)
                ? (code == 0 ? "Engine updated." : "Update finished with warnings.")
                : text;
        }
        catch (Exception ex)
        {
            return "Update failed: " + ex.Message;
        }
    }

    private static string? ResolveExisting(string fileName)
    {
        // 1) portable: shipped next to the executable
        var portable = Path.Combine(AppContext.BaseDirectory, fileName);
        if (File.Exists(portable)) return portable;

        var portableEngine = Path.Combine(AppContext.BaseDirectory, "engine", fileName);
        if (File.Exists(portableEngine)) return portableEngine;

        // 2) cached engine
        var cached = Path.Combine(AppPaths.EngineDir, fileName);
        if (File.Exists(cached)) return cached;

        // 3) PATH
        var pathVar = Environment.GetEnvironmentVariable("PATH") ?? "";
        foreach (var dir in pathVar.Split(Path.PathSeparator, StringSplitOptions.RemoveEmptyEntries))
        {
            try
            {
                var candidate = Path.Combine(dir, fileName);
                if (File.Exists(candidate)) return candidate;
            }
            catch { /* ignore malformed PATH entries */ }
        }

        return null;
    }

    private async Task<string> InstallFfmpegAsync(Action<EngineProgress> report, CancellationToken ct)
    {
        var existing = Path.Combine(AppPaths.EngineDir, AppPaths.FfmpegName);
        if (File.Exists(existing)) return existing;

        var zipPath = Path.Combine(Path.GetTempPath(), "picxy-ffmpeg.zip");
        await DownloadFileAsync(FfmpegUrl, zipPath, report, ct);

        using (var zip = ZipFile.OpenRead(zipPath))
        {
            foreach (var entry in zip.Entries)
            {
                var name = Path.GetFileName(entry.FullName);
                if (name.Equals(AppPaths.FfmpegName, StringComparison.OrdinalIgnoreCase) ||
                    name.Equals(AppPaths.FfprobeName, StringComparison.OrdinalIgnoreCase))
                {
                    var dest = Path.Combine(AppPaths.EngineDir, name);
                    entry.ExtractToFile(dest, overwrite: true);
                    MakeExecutable(dest);
                }
            }
        }

        try { File.Delete(zipPath); } catch { /* ignore */ }

        return File.Exists(existing) ? existing : throw new FileNotFoundException("ffmpeg binary was not found inside the archive.");
    }

    private static async Task DownloadFileAsync(string url, string destination, Action<EngineProgress> report, CancellationToken ct)
    {
        Directory.CreateDirectory(Path.GetDirectoryName(destination)!);
        var temp = destination + ".part";

        using var response = await Http.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, ct);
        response.EnsureSuccessStatusCode();

        var total = response.Content.Headers.ContentLength ?? -1L;
        await using (var source = await response.Content.ReadAsStreamAsync(ct))
        await using (var target = new FileStream(temp, FileMode.Create, FileAccess.Write, FileShare.None, 81920, useAsync: true))
        {
            var buffer = new byte[81920];
            long read = 0;
            int n;
            var sw = Stopwatch.StartNew();
            while ((n = await source.ReadAsync(buffer, ct)) > 0)
            {
                await target.WriteAsync(buffer.AsMemory(0, n), ct);
                read += n;

                if (sw.ElapsedMilliseconds > 120)
                {
                    sw.Restart();
                    var fraction = total > 0 ? (double)read / total : 0;
                    report(new EngineProgress(
                        $"Downloading runtime… {FormatBytes(read)}{(total > 0 ? " / " + FormatBytes(total) : "")}",
                        fraction));
                }
            }
        }

        if (File.Exists(destination)) File.Delete(destination);
        File.Move(temp, destination);
        MakeExecutable(destination);
    }

    private static void MakeExecutable(string path)
    {
        if (OperatingSystem.IsWindows()) return;
        try
        {
            File.SetUnixFileMode(path, UnixFileMode.UserRead | UnixFileMode.UserWrite | UnixFileMode.UserExecute |
                                       UnixFileMode.GroupRead | UnixFileMode.GroupExecute |
                                       UnixFileMode.OtherRead | UnixFileMode.OtherExecute);
        }
        catch { /* ignore */ }
    }

    public static async Task<(int Code, string StdOut, string StdErr)> RunAsync(string exe, IEnumerable<string> args, CancellationToken ct)
    {
        var psi = new ProcessStartInfo
        {
            FileName = exe,
            RedirectStandardOutput = true,
            RedirectStandardError = true,
            UseShellExecute = false,
            CreateNoWindow = true,
            StandardOutputEncoding = System.Text.Encoding.UTF8,
            StandardErrorEncoding = System.Text.Encoding.UTF8
        };
        foreach (var a in args) psi.ArgumentList.Add(a);

        using var process = new Process { StartInfo = psi };
        process.Start();
        var stdout = process.StandardOutput.ReadToEndAsync(CancellationToken.None);
        var stderr = process.StandardError.ReadToEndAsync(CancellationToken.None);

        try
        {
            await process.WaitForExitAsync(ct);
        }
        catch (OperationCanceledException)
        {
            try { if (!process.HasExited) process.Kill(entireProcessTree: true); } catch { /* ignore */ }
            throw;
        }

        return (process.ExitCode, await stdout, await stderr);
    }

    private static async Task<string?> GetVersionAsync(string exe, string flag, CancellationToken ct)
    {
        try
        {
            var (code, stdout, stderr) = await RunAsync(exe, new[] { flag }, ct);
            var text = (stdout.Length > 0 ? stdout : stderr).Trim();
            if (code != 0 && text.Length == 0) return null;
            var firstLine = text.Split('\n').FirstOrDefault()?.Trim();
            if (string.IsNullOrEmpty(firstLine)) return null;
            // ffmpeg prints "ffmpeg version 7.1 ..." -> keep it short.
            return firstLine.Length > 60 ? firstLine[..60].TrimEnd() : firstLine;
        }
        catch
        {
            return null;
        }
    }

    public static string FormatBytes(double bytes)
    {
        if (bytes < 0 || double.IsNaN(bytes)) return "—";
        string[] units = { "B", "KB", "MB", "GB", "TB" };
        var i = 0;
        while (bytes >= 1024 && i < units.Length - 1) { bytes /= 1024; i++; }
        return i == 0 ? $"{bytes:0} {units[i]}" : $"{bytes:0.0} {units[i]}";
    }
}
