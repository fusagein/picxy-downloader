using System.Text.Json;

namespace PicxyDownloader.Models;

/// <summary>A single downloadable media entry resolved from a URL.</summary>
public sealed class MediaInfo
{
    public string Url { get; init; } = "";
    public string Title { get; init; } = "";
    public string Uploader { get; init; } = "";
    public string Extractor { get; init; } = "";
    public string? ThumbnailUrl { get; init; }
    public double? DurationSeconds { get; init; }
    public bool IsLive { get; init; }
    public long? ViewCount { get; init; }
    public IReadOnlyList<string> AvailableHeights { get; init; } = Array.Empty<string>();

    public string DurationText => DurationSeconds is > 0
        ? TimeSpan.FromSeconds(DurationSeconds.Value) is var t && t.TotalHours >= 1
            ? $"{(int)t.TotalHours}:{t.Minutes:00}:{t.Seconds:00}"
            : $"{t.Minutes}:{t.Seconds:00}"
        : "";

    public string UploaderLine => string.Join("  ·  ", new[]
    {
        string.IsNullOrWhiteSpace(Uploader) ? null : Uploader,
        string.IsNullOrWhiteSpace(Extractor) ? null : Extractor,
        string.IsNullOrWhiteSpace(DurationText) ? null : DurationText,
        IsLive ? "LIVE" : null
    }.Where(x => x is not null));

    public static MediaInfo FromJson(string json)
    {
        using var doc = JsonDocument.Parse(json);
        var root = doc.RootElement;

        // Playlist / multi-entry payloads: take the first entry that has a title.
        if (root.TryGetProperty("entries", out var entries) && entries.ValueKind == JsonValueKind.Array)
        {
            foreach (var entry in entries.EnumerateArray())
            {
                if (entry.ValueKind == JsonValueKind.Object &&
                    entry.TryGetProperty("title", out _))
                {
                    return Parse(entry);
                }
            }
        }

        return Parse(root);
    }

    private static MediaInfo Parse(JsonElement e)
    {
        var heights = new List<string>();
        if (e.TryGetProperty("formats", out var formats) && formats.ValueKind == JsonValueKind.Array)
        {
            foreach (var f in formats.EnumerateArray())
            {
                if (f.TryGetProperty("height", out var h) && h.ValueKind == JsonValueKind.Number)
                {
                    var label = h.GetInt32() + "p";
                    if (!heights.Contains(label)) heights.Add(label);
                }
            }
        }

        return new MediaInfo
        {
            Url = Str(e, "webpage_url") ?? Str(e, "original_url") ?? Str(e, "url") ?? "",
            Title = Str(e, "title") ?? Str(e, "fulltitle") ?? "Untitled",
            Uploader = Str(e, "uploader") ?? Str(e, "channel") ?? Str(e, "uploader_id") ?? "",
            Extractor = (Str(e, "extractor_key") ?? Str(e, "extractor") ?? "").Replace("Generic", "Web"),
            ThumbnailUrl = Str(e, "thumbnail"),
            DurationSeconds = Num(e, "duration"),
            IsLive = Bool(e, "is_live"),
            ViewCount = (long?)Num(e, "view_count"),
            AvailableHeights = heights
        };
    }

    private static string? Str(JsonElement e, string name) =>
        e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() : null;

    private static double? Num(JsonElement e, string name) =>
        e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.Number ? v.GetDouble() : null;

    private static bool Bool(JsonElement e, string name) =>
        e.TryGetProperty(name, out var v) && v.ValueKind == JsonValueKind.True;
}
