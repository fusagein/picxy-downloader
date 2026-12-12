using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.Primitives;
using Avalonia.Media;
using Avalonia.Threading;

namespace PicxyDownloader.Controls;

/// <summary>Tiny rotating arc — ~1 KB of drawing, no image assets.</summary>
public class Spinner : TemplatedControl
{
    public static readonly StyledProperty<IBrush?> TrackBrushProperty =
        AvaloniaProperty.Register<Spinner, IBrush?>(nameof(TrackBrush));

    public static readonly StyledProperty<double> ThicknessProperty =
        AvaloniaProperty.Register<Spinner, double>(nameof(Thickness), 2d);

    public static readonly StyledProperty<double> SpeedProperty =
        AvaloniaProperty.Register<Spinner, double>(nameof(Speed), 1.6);

    private readonly DispatcherTimer _timer;
    private double _angle;

    public Spinner()
    {
        Width = 16;
        Height = 16;
        _timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(16) };
        _timer.Tick += (_, _) =>
        {
            _angle = (_angle + 6 * Speed) % 360;
            InvalidateVisual();
        };
    }

    public IBrush? TrackBrush
    {
        get => GetValue(TrackBrushProperty);
        set => SetValue(TrackBrushProperty, value);
    }

    public double Thickness
    {
        get => GetValue(ThicknessProperty);
        set => SetValue(ThicknessProperty, value);
    }

    public double Speed
    {
        get => GetValue(SpeedProperty);
        set => SetValue(SpeedProperty, value);
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        _timer.Start();
    }

    protected override void OnDetachedFromVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnDetachedFromVisualTree(e);
        _timer.Stop();
    }

    public override void Render(DrawingContext context)
    {
        var t = Thickness;
        var r = Math.Min(Bounds.Width, Bounds.Height) / 2 - t / 2;
        if (r <= 1) return;

        var center = new Point(Bounds.Width / 2, Bounds.Height / 2);
        var track = TrackBrush ?? new SolidColorBrush(Color.FromArgb(40, 255, 255, 255));
        context.DrawEllipse(null, new Pen(track, t), center, r, r);

        var brush = Foreground ?? Brushes.White;
        var start = _angle;
        const double sweep = 110;

        var p1 = PointOnCircle(center, r, start);
        var p2 = PointOnCircle(center, r, start + sweep);

        var geometry = new StreamGeometry();
        using (var ctx = geometry.Open())
        {
            ctx.BeginFigure(p1, isFilled: false);
            ctx.ArcTo(
                p2,
                new Size(r, r),
                rotationAngle: 0,
                isLargeArc: false,
                sweepDirection: SweepDirection.Clockwise);
            ctx.EndFigure(false);
        }

        context.DrawGeometry(null, new Pen(brush, t, lineCap: PenLineCap.Round), geometry);
    }

    private static Point PointOnCircle(Point c, double r, double deg)
    {
        var rad = deg * Math.PI / 180.0;
        return new Point(c.X + r * Math.Cos(rad), c.Y + r * Math.Sin(rad));
    }
}
