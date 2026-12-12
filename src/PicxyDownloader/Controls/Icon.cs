using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Media;

namespace PicxyDownloader.Controls;

/// <summary>A monochrome Tabler-style stroke icon rendered from 24×24 geometry.</summary>
public class Icon : TemplatedControl
{
    public static readonly StyledProperty<Geometry?> DataProperty =
        AvaloniaProperty.Register<Icon, Geometry?>(nameof(Data));

    public static readonly StyledProperty<double> ThicknessProperty =
        AvaloniaProperty.Register<Icon, double>(nameof(Thickness), 1.75);

    public static readonly StyledProperty<double> SizeProperty =
        AvaloniaProperty.Register<Icon, double>(nameof(Size), 20d);

    public Geometry? Data
    {
        get => GetValue(DataProperty);
        set => SetValue(DataProperty, value);
    }

    public double Thickness
    {
        get => GetValue(ThicknessProperty);
        set => SetValue(ThicknessProperty, value);
    }

    public double Size
    {
        get => GetValue(SizeProperty);
        set => SetValue(SizeProperty, value);
    }

    public Icon()
    {
        Width = 20;
        Height = 20;
    }

    protected override void OnPropertyChanged(AvaloniaPropertyChangedEventArgs change)
    {
        base.OnPropertyChanged(change);
        if (change.Property == SizeProperty)
        {
            Width = Size;
            Height = Size;
        }
    }
}

/// <summary>A thin, smooth, GPU-friendly progress track (no template overhead).</summary>
public class SmoothProgressBar : Control
{
    public static readonly StyledProperty<double> ValueProperty =
        AvaloniaProperty.Register<SmoothProgressBar, double>(nameof(Value));

    public static readonly StyledProperty<IBrush?> TrackBrushProperty =
        AvaloniaProperty.Register<SmoothProgressBar, IBrush?>(nameof(TrackBrush));

    public static readonly StyledProperty<IBrush?> BarBrushProperty =
        AvaloniaProperty.Register<SmoothProgressBar, IBrush?>(nameof(BarBrush));

    public static readonly StyledProperty<double> BarHeightProperty =
        AvaloniaProperty.Register<SmoothProgressBar, double>(nameof(BarHeight), 4d);

    private double _display;
    private bool _hasValue;
    private Avalonia.Threading.DispatcherTimer? _timer;

    static SmoothProgressBar()
    {
        AffectsRender<SmoothProgressBar>(ValueProperty, TrackBrushProperty, BarBrushProperty, BarHeightProperty);
        AffectsMeasure<SmoothProgressBar>(BarHeightProperty);
    }

    public double Value
    {
        get => GetValue(ValueProperty);
        set => SetValue(ValueProperty, value);
    }

    public IBrush? TrackBrush
    {
        get => GetValue(TrackBrushProperty);
        set => SetValue(TrackBrushProperty, value);
    }

    public IBrush? BarBrush
    {
        get => GetValue(BarBrushProperty);
        set => SetValue(BarBrushProperty, value);
    }

    public double BarHeight
    {
        get => GetValue(BarHeightProperty);
        set => SetValue(BarHeightProperty, value);
    }

    protected override Size MeasureOverride(Size availableSize) =>
        new(double.IsInfinity(availableSize.Width) ? 0 : availableSize.Width, BarHeight);

    protected override void OnPropertyChanged(AvaloniaPropertyChangedEventArgs change)
    {
        base.OnPropertyChanged(change);
        if (change.Property == ValueProperty)
        {
            if (!_hasValue)
            {
                // first value (usually the data-bound state): show it immediately
                _hasValue = true;
                _display = Math.Clamp(Value, 0, 1);
                InvalidateVisual();
                return;
            }

            StartAnimation();
        }
    }

    private void StartAnimation()
    {
        _timer ??= new Avalonia.Threading.DispatcherTimer
        {
            Interval = TimeSpan.FromMilliseconds(16)
        };
        if (_timer is { IsEnabled: false })
        {
            _timer.Tick += (_, _) => Tick();
            _timer.Start();
        }
    }

    private void Tick()
    {
        var target = Math.Clamp(Value, 0, 1);
        var delta = target - _display;

        if (Math.Abs(delta) < 0.0015)
        {
            _display = target;
            _timer?.Stop();
        }
        else
        {
            // critically damped-ish easing: fast start, soft landing
            _display += delta * 0.22;
        }

        InvalidateVisual();
    }

    public override void Render(DrawingContext context)
    {
        var h = BarHeight;
        var w = Bounds.Width;
        if (w <= 0) return;

        // If the animation loop is not running (first paint, or no dispatcher pump),
        // snap straight to the target so the bar is never wrong.
        if (_timer is null || !_timer.IsEnabled)
            _display = Math.Clamp(Value, 0, 1);

        var radius = h / 2;
        var track = TrackBrush ?? Brushes.Transparent;
        context.DrawRectangle(track, null, new Rect(0, 0, w, h), radius, radius);

        var filled = Math.Clamp(_display, 0, 1) * w;
        if (filled > 0.5 && BarBrush is { } bar)
        {
            var drawWidth = Math.Max(filled, h);
            context.DrawRectangle(bar, null, new Rect(0, 0, drawWidth, h), radius, radius);
        }
    }
}
