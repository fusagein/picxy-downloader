namespace PicxyDownloader.Models;

/// <summary>One column of the dashboard's seven-day chart.</summary>
public sealed class DayBar
{
    public string Label { get; init; } = "";
    public int Value { get; init; }
    public double Height { get; init; }
    public bool IsToday { get; init; }
    public string Tip { get; init; } = "";
}
