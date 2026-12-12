using CommunityToolkit.Mvvm.ComponentModel;

namespace PicxyDownloader.ViewModels;

public enum JobState
{
    Queued,
    Running,
    PostProcessing,
    Completed,
    Failed,
    Canceled
}

/// <summary>One item in the download queue.</summary>
public sealed partial class DownloadJob : ObservableObject
{
    public Guid Id { get; } = Guid.NewGuid();
    public string Url { get; init; } = "";
    public bool IsAudio { get; init; }
    public string QualityLabel { get; init; } = "Best";
    public string Selector { get; init; } = "bv*+ba/b";
    public string? ThumbnailUrl { get; init; }

    [ObservableProperty] private string _title = "";
    [ObservableProperty] private string _subtitle = "";
    [ObservableProperty] private JobState _state = JobState.Queued;
    [ObservableProperty] private double _progress;
    [ObservableProperty] private string _statusText = "Queued";
    [ObservableProperty] private string _speedText = "";
    [ObservableProperty] private string _etaText = "";
    [ObservableProperty] private string _sizeText = "";
    [ObservableProperty] private string? _outputPath;
    [ObservableProperty] private string? _errorMessage;

    public CancellationTokenSource Cts { get; } = new();
    internal bool Started { get; set; }

    public bool IsActive => State is JobState.Running or JobState.PostProcessing;
    public bool IsCompleted => State == JobState.Completed;
    public bool IsFailed => State is JobState.Failed or JobState.Canceled;
    public bool IsQueued => State == JobState.Queued;
    public bool CanCancel => State is JobState.Queued or JobState.Running or JobState.PostProcessing;
    public bool CanRemove => State is JobState.Completed or JobState.Failed or JobState.Canceled;
    public bool CanRetry => IsFailed;

    public string PercentText => $"{Math.Round(Math.Clamp(Progress, 0, 1) * 100):0}%";

    public string MetaLine
    {
        get
        {
            if (State == JobState.Failed && !string.IsNullOrWhiteSpace(ErrorMessage))
                return ErrorMessage!;

            var parts = new List<string>();
            if (!string.IsNullOrWhiteSpace(StatusText)) parts.Add(StatusText);
            if (!string.IsNullOrWhiteSpace(SizeText)) parts.Add(SizeText);
            if (!string.IsNullOrWhiteSpace(SpeedText)) parts.Add(SpeedText);
            if (!string.IsNullOrWhiteSpace(EtaText)) parts.Add(EtaText);
            return string.Join("  ·  ", parts);
        }
    }

    private void NotifyComputed()
    {
        OnPropertyChanged(nameof(IsActive));
        OnPropertyChanged(nameof(IsCompleted));
        OnPropertyChanged(nameof(IsFailed));
        OnPropertyChanged(nameof(IsQueued));
        OnPropertyChanged(nameof(CanCancel));
        OnPropertyChanged(nameof(CanRemove));
        OnPropertyChanged(nameof(CanRetry));
    }

    partial void OnStateChanged(JobState value) => NotifyComputed();
    partial void OnProgressChanged(double value) => OnPropertyChanged(nameof(PercentText));
    partial void OnErrorMessageChanged(string? value) => OnPropertyChanged(nameof(MetaLine));
    partial void OnStatusTextChanged(string value) => OnPropertyChanged(nameof(MetaLine));
    partial void OnSizeTextChanged(string value) => OnPropertyChanged(nameof(MetaLine));
    partial void OnSpeedTextChanged(string value) => OnPropertyChanged(nameof(MetaLine));
    partial void OnEtaTextChanged(string value) => OnPropertyChanged(nameof(MetaLine));
}
