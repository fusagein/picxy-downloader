using Avalonia;
using Avalonia.Headless;
using Avalonia.Media;
using Avalonia.Media.Imaging;
using Avalonia.Threading;
using Avalonia.VisualTree;
using PicxyDownloader;
using PicxyDownloader.Controls;
using PicxyDownloader.Models;
using PicxyDownloader.ViewModels;
using PicxyDownloader.Views;

namespace Picxy.Preview;

/// <summary>
/// Developer harness: boots the real Avalonia UI headlessly with Skia and captures PNG frames,
/// so the Windows UI can be verified (and previewed) from a Linux build machine.
/// </summary>
internal static class Program
{
    [STAThread]
    public static void Main(string[] args)
    {
        if (args.Length > 1 && args[0] == "engine")
        {
            EngineTest.RunAsync(args[1], args.Length > 2 ? args[2] : "/tmp/picxy-dl").GetAwaiter().GetResult();
            return;
        }

        var outDir = args.Length > 0 ? args[0] : "preview";
        Directory.CreateDirectory(outDir);

        AppBuilder.Configure<PicxyDownloader.App>()
            .UseSkia()
            .UseHeadless(new AvaloniaHeadlessPlatformOptions { UseHeadlessDrawing = false })
            .With(new FontManagerOptions
            {
                DefaultFamilyName = "avares://PICXYDownloader/Assets/Fonts#Inter",
                FontFallbacks = new[]
                {
                    new FontFallback { FontFamily = new FontFamily("avares://PICXYDownloader/Assets/Fonts#Inter") }
                }
            })
            .SetupWithoutStarting();

        var vm = Seed(new MainViewModel());
        var window = new MainWindow { DataContext = vm, Width = 1180, Height = 790 };
        window.Show();
        Pump();

        vm.CurrentPage = 0;
        Pump();
        Capture(window, Path.Combine(outDir, "picxy-main.png"));
        foreach (var b in window.GetVisualDescendants().OfType<Avalonia.Controls.Button>())
            if (b.Classes.Count > 0) Console.WriteLine($"BTN classes={string.Join(',', b.Classes)}");
        foreach (var bar in window.GetVisualDescendants().OfType<SmoothProgressBar>())
            Console.WriteLine($"BAR value={bar.Value} displayBrush={bar.BarBrush} track={bar.TrackBrush} bounds={bar.Bounds} h={bar.BarHeight}");

        vm.CurrentPage = 1;
        Pump();
        Capture(window, Path.Combine(outDir, "picxy-settings.png"));

        // empty queue + error toast variant
        vm.CurrentPage = 0;
        vm.Jobs.Clear();
        Pump();
        Capture(window, Path.Combine(outDir, "picxy-empty.png"));

        // first-run bootstrap banner
        vm.EngineReady = false;
        vm.EngineProgress = 0.42;
        vm.EngineStatusText = "Downloading runtime… 82.4 MB / 196.7 MB";
        Pump();
        Capture(window, Path.Combine(outDir, "picxy-first-run.png"));

        Console.WriteLine("captured");
    }

    private static void Pump()
    {
        for (var i = 0; i < 40; i++)
        {
            AvaloniaHeadlessPlatform.ForceRenderTimerTick();
            Dispatcher.UIThread.RunJobs();
            Thread.Sleep(16);
        }
    }

    private static void Capture(MainWindow window, string path)
    {
        window.CaptureRenderedFrame()?.Save(path);
        Console.WriteLine("wrote " + path);
    }

    private static MainViewModel Seed(MainViewModel vm)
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
        vm.Thumbnail = MakeThumbnail();
        vm.EngineReady = true;
        vm.EngineVersion = "yt-dlp 2026.11.28";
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

        return vm;
    }

    private static Bitmap MakeThumbnail()
    {
        const int w = 456, h = 256;
        var pixels = new byte[w * h * 4];
        for (var y = 0; y < h; y++)
        {
            for (var x = 0; x < w; x++)
            {
                var t = (double)x / w;
                var u = (double)y / h;
                var v = (byte)Math.Clamp(30 + 70 * (1 - t) * (0.4 + 0.6 * u), 0, 255);
                var i = (y * w + x) * 4;
                pixels[i + 0] = (byte)(v * 0.85);
                pixels[i + 1] = (byte)(v * 0.9);
                pixels[i + 2] = (byte)v;
                pixels[i + 3] = 255;
            }
        }
        return new Bitmap(new MemoryStream(EncodePng(pixels, w, h)));
    }

    // Minimal PNG writer (no extra dependencies): fully opaque RGB gradient.
    private static byte[] EncodePng(byte[] rgba, int w, int h)
    {
        using var ms = new MemoryStream();
        using var bw = new BinaryWriter(ms);
        bw.Write(new byte[] { 137, 80, 78, 71, 13, 10, 26, 10 });

        using (var ihdr = new MemoryStream())
        {
            var bw2 = new BinaryWriter(ihdr);
            WriteBE(bw2, w);
            WriteBE(bw2, h);
            ihdr.WriteByte(8);   // bit depth
            ihdr.WriteByte(6);   // RGBA
            ihdr.WriteByte(0);
            ihdr.WriteByte(0);
            ihdr.WriteByte(0);
            WriteChunk(bw, "IHDR", ihdr.ToArray());
        }

        using (var idatRaw = new MemoryStream())
        {
            for (var y = 0; y < h; y++)
            {
                idatRaw.WriteByte(0);
                idatRaw.Write(rgba, y * w * 4, w * 4);
            }
            WriteChunk(bw, "IDAT", Zlib(idatRaw.ToArray()));
        }

        WriteChunk(bw, "IEND", Array.Empty<byte>());
        bw.Flush();
        return ms.ToArray();
    }

    private static void WriteBE(BinaryWriter w, int v)
    {
        w.Write((byte)(v >> 24));
        w.Write((byte)(v >> 16));
        w.Write((byte)(v >> 8));
        w.Write((byte)v);
    }

    private static void WriteChunk(BinaryWriter w, string type, byte[] data)
    {
        WriteBE(w, data.Length);
        var typeBytes = System.Text.Encoding.ASCII.GetBytes(type);
        w.Write(typeBytes);
        w.Write(data);
        var crc = Crc32.Compute(typeBytes, data);
        WriteBE(w, (int)crc);
    }

    private static byte[] Zlib(byte[] data)
    {
        using var outMs = new MemoryStream();
        outMs.WriteByte(0x78);
        outMs.WriteByte(0x01);
        using (var ds = new System.IO.Compression.DeflateStream(outMs, System.IO.Compression.CompressionLevel.Fastest, leaveOpen: true))
            ds.Write(data);
        var adler = Adler32(data);
        outMs.WriteByte((byte)(adler >> 24));
        outMs.WriteByte((byte)(adler >> 16));
        outMs.WriteByte((byte)(adler >> 8));
        outMs.WriteByte((byte)adler);
        return outMs.ToArray();
    }

    private static uint Adler32(byte[] data)
    {
        uint a = 1, b = 0;
        foreach (var t in data) { a = (a + t) % 65521; b = (b + a) % 65521; }
        return (b << 16) | a;
    }

    private static class Crc32
    {
        private static readonly uint[] Table = Build();

        private static uint[] Build()
        {
            var table = new uint[256];
            for (uint i = 0; i < 256; i++)
            {
                var c = i;
                for (var k = 0; k < 8; k++) c = (c & 1) != 0 ? 0xEDB88320 ^ (c >> 1) : c >> 1;
                table[i] = c;
            }
            return table;
        }

        public static uint Compute(params byte[][] chunks)
        {
            var c = 0xFFFFFFFFu;
            foreach (var chunk in chunks)
                foreach (var b in chunk)
                    c = Table[(c ^ b) & 0xFF] ^ (c >> 8);
            return c ^ 0xFFFFFFFFu;
        }
    }
}
