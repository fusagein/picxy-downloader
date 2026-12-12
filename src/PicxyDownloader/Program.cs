using Avalonia;
using Avalonia.Media;
using PicxyDownloader.Diagnostics;

namespace PicxyDownloader;

internal static class Program
{
    [STAThread]
    public static int Main(string[] args)
    {
        // CI / automation entry points (--selftest, --screenshot) never touch the normal UI path.
        if (CommandLineMode.TryRun(args) is { } exitCode)
            return exitCode;

        BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
        return 0;
    }

    // Avalonia configuration, don't remove; also used by visual designer.
    public static AppBuilder BuildAvaloniaApp()
        => AppBuilder.Configure<App>()
            .UsePlatformDetect()
            .With(new FontManagerOptions
            {
                DefaultFamilyName = "avares://PICXYDownloader/Assets/Fonts#Inter",
                FontFallbacks = new[]
                {
                    new FontFallback { FontFamily = new FontFamily("avares://PICXYDownloader/Assets/Fonts#Inter") }
                }
            })
            .LogToTrace();
}
