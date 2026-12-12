namespace PicxyDownloader.Services;

public static class AppPaths
{
    public static string DataDir { get; } = CreateDir(Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "PICXY Downloader"));

    public static string EngineDir => CreateDir(Path.Combine(DataDir, "engine"));

    public static string SettingsFile => Path.Combine(DataDir, "settings.json");

    public static string LogFile => Path.Combine(DataDir, "picxy.log");

    public static bool IsWindows => OperatingSystem.IsWindows();

    public static string YtDlpName => IsWindows ? "yt-dlp.exe" : "yt-dlp";
    public static string FfmpegName => IsWindows ? "ffmpeg.exe" : "ffmpeg";
    public static string FfprobeName => IsWindows ? "ffprobe.exe" : "ffprobe";

    private static string CreateDir(string path)
    {
        try { Directory.CreateDirectory(path); } catch { /* best effort */ }
        return path;
    }

    public static void Log(string message)
    {
        try
        {
            File.AppendAllText(LogFile, $"[{DateTime.Now:yyyy-MM-dd HH:mm:ss}] {message}{Environment.NewLine}");
        }
        catch { /* never crash on logging */ }
    }
}
