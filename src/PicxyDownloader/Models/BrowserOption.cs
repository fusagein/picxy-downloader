using CommunityToolkit.Mvvm.ComponentModel;

namespace PicxyDownloader.Models;

/// <summary>Browser cookie source used for age-restricted / members-only content.</summary>
public sealed partial class BrowserOption : ObservableObject
{
    public required string Id { get; init; }
    public required string Label { get; init; }

    [ObservableProperty] private bool _isSelected;

    public static IReadOnlyList<BrowserOption> CreateDefaults() => new[]
    {
        new BrowserOption { Id = "none", Label = "None" },
        new BrowserOption { Id = "chrome", Label = "Chrome" },
        new BrowserOption { Id = "edge", Label = "Edge" },
        new BrowserOption { Id = "firefox", Label = "Firefox" },
        new BrowserOption { Id = "brave", Label = "Brave" }
    };
}
