using Avalonia;
using Avalonia.Media;

namespace Omni;

internal static class Program
{
    [STAThread]
    public static void Main(string[] args) => BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);

    // Avalonia configuration, don't remove; also used by visual designer.
    public static AppBuilder BuildAvaloniaApp()
        => AppBuilder.Configure<App>()
            .UsePlatformDetect()
            .With(new FontManagerOptions
            {
                DefaultFamilyName = "avares://Omni/Assets/Fonts#Inter",
                FontFallbacks = new[]
                {
                    new FontFallback { FontFamily = new FontFamily("avares://Omni/Assets/Fonts#Inter") }
                }
            })
            .LogToTrace();
}
