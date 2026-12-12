using CommunityToolkit.Mvvm.ComponentModel;

namespace PicxyDownloader.Models;

/// <summary>A quality / format preset shown as a pill in the UI.</summary>
public sealed partial class QualityPreset : ObservableObject
{
    public required string Id { get; init; }
    public required string Label { get; init; }
    public required string Hint { get; init; }
    public bool IsAudio { get; init; }

    /// <summary>yt-dlp -f selector. Empty for audio presets (handled separately).</summary>
    public string Selector { get; init; } = "";

    [ObservableProperty] private bool _isSelected;

    public static IReadOnlyList<QualityPreset> CreateDefaults() => new[]
    {
        new QualityPreset { Id = "best", Label = "Best",       Hint = "Highest available quality", Selector = "bv*+ba/b" },
        new QualityPreset { Id = "2160", Label = "2160p",      Hint = "4K",                        Selector = "bv*[height<=2160]+ba/b[height<=2160]/b" },
        new QualityPreset { Id = "1440", Label = "1440p",      Hint = "2K",                        Selector = "bv*[height<=1440]+ba/b[height<=1440]/b" },
        new QualityPreset { Id = "1080", Label = "1080p",      Hint = "Full HD",                   Selector = "bv*[height<=1080]+ba/b[height<=1080]/b" },
        new QualityPreset { Id = "720",  Label = "720p",       Hint = "HD",                        Selector = "bv*[height<=720]+ba/b[height<=720]/b" },
        new QualityPreset { Id = "480",  Label = "480p",       Hint = "SD",                        Selector = "bv*[height<=480]+ba/b[height<=480]/b" },
        new QualityPreset { Id = "audio",Label = "Audio",      Hint = "MP3 · best bitrate",        IsAudio = true }
    };
}
