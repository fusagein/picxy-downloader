using System.Diagnostics;
using PicxyDownloader.Models;
using PicxyDownloader.Services;
using PicxyDownloader.ViewModels;

namespace Picxy.Preview;

/// <summary>End-to-end check of the yt-dlp wrapper (analyze → download → progress parsing).</summary>
internal static class EngineTest
{
    public static async Task RunAsync(string url, string outDir)
    {
        Directory.CreateDirectory(outDir);
        var tools = new ToolService();
        var engine = new DownloadEngine(tools);

        var progress = new Progress<EngineProgress>(p => Console.WriteLine($"[engine] {p.Fraction:0.00} {p.Message}"));
        var ok = await tools.EnsureAsync(progress, forceReinstall: false);
        Console.WriteLine($"yt-dlp: {tools.YtDlpPath} ({tools.YtDlpVersion})");
        Console.WriteLine($"ffmpeg: {(string.IsNullOrEmpty(tools.FfmpegPath) ? "not found" : tools.FfmpegPath)}");
        Console.WriteLine($"ready: {ok}");
        if (!ok) return;

        var settings = new AppSettings { OutputFolder = outDir, PreferMp4 = true, EmbedMetadata = false, EmbedThumbnail = false };

        var sw = Stopwatch.StartNew();
        var info = await engine.AnalyzeAsync(url, settings, CancellationToken.None);
        Console.WriteLine($"analyze {sw.ElapsedMilliseconds} ms → \"{info.Title}\" | {info.UploaderLine}");

        var job = new DownloadJob
        {
            Url = info.Url,
            Title = info.Title,
            Selector = "bv*[height<=480]+ba/b[height<=480]/b",
            QualityLabel = "480p"
        };

        var lastShown = -1;
        var reporter = new Progress<DownloadProgress>(p =>
        {
            var pct = (int)(p.Fraction * 100);
            if (pct == lastShown) return;
            lastShown = pct;
            Console.WriteLine($"[job] {pct,3}% {p.State,-14} {p.Status} {p.Size} {p.Speed} {p.Eta}".TrimEnd());
        });

        sw.Restart();
        var result = await engine.RunAsync(job, settings, reporter, CancellationToken.None);
        Console.WriteLine($"result success={result.Success} canceled={result.Canceled} err={result.Error}");
        Console.WriteLine($"file: {result.FilePath}");
        if (result.FilePath is not null && File.Exists(result.FilePath))
            Console.WriteLine($"size: {new FileInfo(result.FilePath).Length / 1024.0:0.0} KB in {sw.ElapsedMilliseconds} ms");
    }
}
