namespace PicxyDownloader.Models;

/// <summary>Persisted user preferences (%LOCALAPPDATA%\PICXY Downloader\settings.json).</summary>
public sealed class AppSettings
{
    public string OutputFolder { get; set; } = DefaultOutputFolder;

    public int MaxConcurrentDownloads { get; set; } = 2;

    public bool PreferMp4 { get; set; } = true;
    public bool EmbedThumbnail { get; set; } = true;
    public bool EmbedMetadata { get; set; } = true;
    public bool EmbedSubtitles { get; set; }
    public bool SponsorBlock { get; set; }
    public bool AutoPasteFromClipboard { get; set; } = true;

    /// <summary>none | chrome | edge | firefox | brave | opera | vivaldi | chromium</summary>
    public string CookiesFromBrowser { get; set; } = "none";

    /// <summary>0 = unlimited.</summary>
    public int SpeedLimitKbps { get; set; }

    public string PreferredQuality { get; set; } = "best";

    /// <summary>Downloads finished per day (yyyy-MM-dd → count) — powers the dashboard chart.</summary>
    public Dictionary<string, int> DailyDownloads { get; set; } = new();

    public static string DefaultOutputFolder => Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads", "PICXY Downloader");
}
