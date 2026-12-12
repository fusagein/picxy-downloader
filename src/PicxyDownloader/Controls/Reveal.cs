using Avalonia;
using Avalonia.Animation;
using Avalonia.Animation.Easings;
using Avalonia.Controls;
using Avalonia.Media;
using Avalonia.Media.Transformation;
using Avalonia.Threading;

namespace PicxyDownloader.Controls;

/// <summary>
/// A Border that plays one short, cheap entrance (fade + 10px rise) whenever it appears.
/// Uses property transitions only — no render transforms or timers left running.
/// </summary>
public class Reveal : Border
{
    private static readonly TimeSpan Duration = TimeSpan.FromMilliseconds(320);
    private bool _played;

    public Reveal()
    {
        Transitions = new Transitions
        {
            new DoubleTransition { Property = OpacityProperty, Duration = Duration, Easing = new CubicEaseOut() },
            new TransformOperationsTransition { Property = RenderTransformProperty, Duration = Duration, Easing = new CubicEaseOut() }
        };
    }

    protected override void OnAttachedToVisualTree(VisualTreeAttachmentEventArgs e)
    {
        base.OnAttachedToVisualTree(e);
        _played = false;
        TryPlay();
    }

    protected override void OnPropertyChanged(AvaloniaPropertyChangedEventArgs change)
    {
        base.OnPropertyChanged(change);
        if (change.Property == IsVisibleProperty)
        {
            if (IsVisible)
            {
                _played = false;
                TryPlay();
            }
        }
    }

    private void TryPlay()
    {
        if (_played || !IsVisible) return;
        _played = true;

        Opacity = 0;
        RenderTransform = TransformOperations.Parse("translateY(10px)");

        Dispatcher.UIThread.Post(() =>
        {
            Opacity = 1;
            RenderTransform = TransformOperations.Parse("translateY(0px)");
        }, DispatcherPriority.Render);
    }
}
