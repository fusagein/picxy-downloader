using Avalonia;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using PicxyDownloader.Models;
using PicxyDownloader.ViewModels;

namespace PicxyDownloader.Diagnostics;

/// <summary>
/// Fixture data used only by <c>--screenshot</c> so the repo can show the UI populated.
/// Nothing in this file is used during a normal run of the application.
/// </summary>
internal static class DemoData
{
    public static void Seed(MainViewModel vm)
    {
        // a plausible week so the dashboard chart is populated in snapshots
        var today = DateTime.Today;
        var week = new[] { 3, 7, 4, 9, 6, 11, 5 };
        for (var i = 0; i < week.Length; i++)
            vm.Settings.DailyDownloads[today.AddDays(-(6 - i)).ToString("yyyy-MM-dd")] = week[i];

        vm.Url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ";

        vm.Media = new MediaInfo
        {
            Url = vm.Url,
            Title = "The Quiet Architecture of Great Software",
            Uploader = "Veritasium",
            Extractor = "YouTube",
            DurationSeconds = 1123,
            ThumbnailUrl = null
        };
        vm.HasMedia = true;
        vm.Thumbnail = Gradient(456, 256);

        vm.EngineReady = true;
        vm.EngineVersion = "yt-dlp 2026.12.06";
        vm.FfmpegVersion = "ffmpeg 8.1-win64";
        vm.EngineNote = "1,000+ sites supported";

        vm.Jobs.Add(new DownloadJob
        {
            Url = "https://vimeo.com/1",
            Title = "Aperture — cinematic reel 2026",
            QualityLabel = "2160p",
            Subtitle = "2160p · MP4",
            State = JobState.Running,
            Progress = 0.63,
            StatusText = "Downloading",
            SpeedText = "24.8 MB/s",
            EtaText = "41s left",
            SizeText = "1.4 GB"
        });

        vm.Jobs.Add(new DownloadJob
        {
            Url = "https://soundcloud.com/2",
            Title = "Nocturne in Graphite",
            QualityLabel = "Audio",
            IsAudio = true,
            Subtitle = "Audio · MP3",
            State = JobState.Queued,
            StatusText = "Queued",
            SizeText = "12.4 MB"
        });

        vm.Jobs.Add(new DownloadJob
        {
            Url = "https://x.com/3",
            Title = "Studio walkthrough — 4K master",
            QualityLabel = "1080p",
            Subtitle = "1080p · MP4",
            State = JobState.Completed,
            Progress = 1,
            StatusText = "Completed",
            SizeText = "486 MB",
            OutputPath = @"C:\Users\you\Downloads\PICXY Downloader\clip.mp4"
        });
    }

    /// <summary>Cheap stand-in for a video thumbnail (no external assets, no decoder round-trip).</summary>
    private static Bitmap Gradient(int w, int h)
    {
        var bitmap = new WriteableBitmap(new PixelSize(w, h), new Vector(96, 96), PixelFormat.Bgra8888, AlphaFormat.Premul);
        using var fb = bitmap.Lock();

        var row = new byte[w * 4];
        for (var y = 0; y < h; y++)
        {
            var u = (double)y / h;
            for (var x = 0; x < w; x++)
            {
                var t = (double)x / w;
                var v = Math.Clamp(30 + 70 * (1 - t) * (0.4 + 0.6 * u), 0, 255);

                var i = x * 4;
                row[i + 0] = (byte)(v * 0.85); // B
                row[i + 1] = (byte)(v * 0.90); // G
                row[i + 2] = (byte)v;          // R
                row[i + 3] = 255;
            }

            System.Runtime.InteropServices.Marshal.Copy(row, 0, IntPtr.Add(fb.Address, y * fb.RowBytes), row.Length);
        }

        return bitmap;
    }
}
