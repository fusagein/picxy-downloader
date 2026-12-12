using System.Diagnostics;
using System.Text;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Media.Imaging;
using Avalonia.Threading;
using PicxyDownloader.Models;
using PicxyDownloader.Services;
using PicxyDownloader.ViewModels;
using PicxyDownloader.Views;

namespace PicxyDownloader.Diagnostics;

/// <summary>
/// Non-UI entry points used by CI (and by anyone who wants a machine-checkable answer):
///
///   PICXYDownloader.exe --selftest &lt;url&gt; [outDir]      analyse + download for real, exit code = verdict
///   PICXYDownloader.exe --screenshot &lt;file.png&gt; [--demo] render the real window and save it
///
/// Both run the shipping binary — the same parsers, the same engine bootstrap, the same XAML.
/// </summary>
internal static class CommandLineMode
{
    private static readonly StringBuilder Report = new();

    /// <summary>Returns an exit code when a CLI mode handled the invocation, otherwise null.</summary>
    public static int? TryRun(string[] args)
    {
        if (args.Length == 0) return null;

        switch (args[0].ToLowerInvariant())
        {
            case "--selftest":
                return SelfTest(args);
            case "--screenshot":
                return Screenshot(args);
            default:
                return null;
        }
    }

    // ------------------------------------------------------------------ selftest

    private static int SelfTest(string[] args)
    {
        var url = args.Length > 1 ? args[1] : "https://download.samplelib.com/mp4/sample-5s.mp4";
        var outDir = args.Length > 2 ? args[2] : Path.Combine(Path.GetTempPath(), "picxy-selftest");
        var reportPath = Path.Combine(AppContext.BaseDirectory, "selftest-report.txt");

        var exit = 1;
        try
        {
            exit = RunSelfTestAsync(url, outDir).GetAwaiter().GetResult();
        }
        catch (Exception ex)
        {
            Line("FAILED with exception: " + ex);
        }
        finally
        {
            Flush(reportPath);
        }

        return exit;
    }

    private static async Task<int> RunSelfTestAsync(string url, string outDir)
    {
        Directory.CreateDirectory(outDir);

        Line($"PICXY Downloader self-test · {DateTime.UtcNow:u}");
        Line($"os: {Environment.OSVersion} · 64-bit: {Environment.Is64BitProcess} · rid: {System.Runtime.InteropServices.RuntimeInformation.RuntimeIdentifier}");
        Line($"url: {url}");
        Line($"out: {outDir}");
        Line("");

        // 1 — engine bootstrap (downloads yt-dlp.exe + ffmpeg.exe if this is a clean machine)
        var tools = new ToolService();
        var sw = Stopwatch.StartNew();
        var ok = await tools.EnsureAsync(new Progress<EngineProgress>(p =>
        {
            if (p.Fraction is > 0 and < 1) ReportProgress(p);
        }), forceReinstall: false);

        Line("");
        Line($"[engine] ready={ok} in {sw.Elapsed.TotalSeconds:0.0}s");
        Line($"[engine] yt-dlp  : {tools.YtDlpPath} ({tools.YtDlpVersion})");
        Line($"[engine] ffmpeg  : {(string.IsNullOrEmpty(tools.FfmpegPath) ? "MISSING" : tools.FfmpegPath)} ({tools.FfmpegVersion})");
        if (!ok)
        {
            Line("[engine] FAIL: yt-dlp is not available");
            return 1;
        }

        var ffmpegOk = !string.IsNullOrEmpty(tools.FfmpegPath);
        if (!ffmpegOk) Line("[engine] WARN: no ffmpeg — merging/remuxing will be unavailable");

        var settings = new AppSettings
        {
            OutputFolder = outDir,
            PreferMp4 = true,
            EmbedMetadata = false,
            EmbedThumbnail = false
        };

        var engine = new DownloadEngine(tools);

        // 2 — analyse
        sw.Restart();
        MediaInfo info;
        try
        {
            info = await engine.AnalyzeAsync(url, settings, CancellationToken.None);
        }
        catch (Exception ex)
        {
            Line($"analyze FAILED ({sw.ElapsedMilliseconds} ms): {ex.Message}");
            return 1;
        }

        Line($"[analyze] {sw.ElapsedMilliseconds} ms → \"{info.Title}\" | {info.UploaderLine}");

        // 3 — download
        var job = new DownloadJob
        {
            Url = info.Url,
            Title = info.Title,
            Selector = "bv*[height<=720]+ba/b[height<=720]/b",
            QualityLabel = "720p"
        };

        var progressEvents = 0;
        var reporter = new Progress<DownloadProgress>(_ => progressEvents++);

        sw.Restart();
        var result = await engine.RunAsync(job, settings, reporter, CancellationToken.None);
        Line($"[download] {sw.ElapsedMilliseconds} ms · success={result.Success} · progress-events={progressEvents}");

        if (!result.Success)
        {
            Line($"[download] FAIL: {result.Error}");
            return 1;
        }

        if (string.IsNullOrWhiteSpace(result.FilePath) || !File.Exists(result.FilePath))
        {
            Line($"[download] FAIL: reported file does not exist: {result.FilePath}");
            return 1;
        }

        var file = new FileInfo(result.FilePath);
        Line($"[download] file: {file.FullName}");
        Line($"[download] size: {file.Length / 1024.0:0.0} KB · ext: {file.Extension}");
        if (file.Length < 10_000)
        {
            Line("[download] FAIL: file is suspiciously small");
            return 1;
        }

        // 4 — screenshot from the same run (proves the UI layer on this machine)
        Line("");
        Line("PASS — engine, analyser and downloader all worked on this machine.");
        return 0;
    }

    private static void ReportProgress(EngineProgress p)
    {
        // one line per 10% to keep CI logs readable
        var bucket = (int)(p.Fraction * 10);
        if (bucket == _lastBucket) return;
        _lastBucket = bucket;
        Line($"[engine] {p.Fraction * 100,3:0}% {p.Message}");
    }

    private static int _lastBucket = -1;

    // ------------------------------------------------------------------ screenshot

    private static int Screenshot(string[] args)
    {
        var path = Path.GetFullPath(args.Length > 1 ? args[1] : "picxy-window.png");
        var demo = args.Any(a => a.Equals("--demo", StringComparison.OrdinalIgnoreCase));
        Directory.CreateDirectory(Path.GetDirectoryName(path)!);

        try
        {
            Program.BuildAvaloniaApp().SetupWithoutStarting();

            var settingsPage = args.Any(a => a.Equals("--settings", StringComparison.OrdinalIgnoreCase));

            var vm = new MainViewModel();
            if (demo) DemoData.Seed(vm);

            var window = new MainWindow { DataContext = vm, Width = 1180, Height = 790 };
            window.Show();

            if (!demo)
            {
                // real, unseeded run: let the engine bootstrap exactly like a user's first launch
                _ = vm.InitializeAsync();
            }

            // pump the UI thread until the window has settled (and, for real runs, the engine is up)
            var sw = Stopwatch.StartNew();
            var limit = demo ? 2500 : 90_000;
            while (sw.ElapsedMilliseconds < limit)
            {
                Dispatcher.UIThread.RunJobs(DispatcherPriority.Background);
                Thread.Sleep(16);

                if (!demo && (vm.EngineReady || !vm.IsEngineBusy) && sw.ElapsedMilliseconds > 1500)
                    break;
            }

            if (settingsPage) vm.CurrentPage = 1;

            // let the final layout + entrance transitions land
            var settle = Stopwatch.StartNew();
            while (settle.ElapsedMilliseconds < 900)
            {
                Dispatcher.UIThread.RunJobs(DispatcherPriority.Background);
                Thread.Sleep(16);
            }

            // CI runners have small virtual desktops, so the OS may clamp the window.
            // Arrange the root visual at the intended design size and render that — deterministic
            // regardless of screen size or DPI scaling.
            var width = 1180d;
            var height = 790d;
            if (window.Content is Control root)
            {
                root.Measure(new Size(width, height));
                root.Arrange(new Rect(0, 0, width, height));
            }

            var size = new PixelSize((int)width, (int)height);
            using var frame = new RenderTargetBitmap(size, new Vector(96, 96));
            frame.Render(window.Content as Visual ?? window);
            frame.Save(path);

            Console.WriteLine($"[screenshot] {path} ({size.Width}×{size.Height}, demo={demo})");
            Line($"[screenshot] {path} ({size.Width}×{size.Height}, demo={demo})");
            Flush(Path.Combine(AppContext.BaseDirectory, "screenshot-report.txt"));

            window.Close();
            return 0;
        }
        catch (Exception ex)
        {
            Console.WriteLine("[screenshot] FAILED: " + ex);
            Line("[screenshot] FAILED: " + ex);
            Flush(Path.Combine(AppContext.BaseDirectory, "screenshot-report.txt"));
            return 1;
        }
    }

    // ------------------------------------------------------------------ io

    private static void Line(string message)
    {
        Console.WriteLine(message);
        Report.AppendLine(message);
    }

    private static void Flush(string path)
    {
        try { File.WriteAllText(path, Report.ToString()); } catch { /* ignore */ }
    }
}
