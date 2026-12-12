using System.Text.Json;
using PicxyDownloader.Models;

namespace PicxyDownloader.Services;

public sealed class SettingsService
{
    private static readonly JsonSerializerOptions Options = new()
    {
        WriteIndented = true,
        PropertyNameCaseInsensitive = true
    };

    public AppSettings Load()
    {
        try
        {
            if (File.Exists(AppPaths.SettingsFile))
            {
                var json = File.ReadAllText(AppPaths.SettingsFile);
                var s = JsonSerializer.Deserialize<AppSettings>(json, Options);
                if (s is not null)
                {
                    if (string.IsNullOrWhiteSpace(s.OutputFolder))
                        s.OutputFolder = AppSettings.DefaultOutputFolder;
                    s.DailyDownloads ??= new Dictionary<string, int>();
                    return s;
                }
            }
        }
        catch (Exception ex)
        {
            AppPaths.Log("settings load failed: " + ex.Message);
        }

        return new AppSettings();
    }

    public void Save(AppSettings settings)
    {
        try
        {
            File.WriteAllText(AppPaths.SettingsFile, JsonSerializer.Serialize(settings, Options));
        }
        catch (Exception ex)
        {
            AppPaths.Log("settings save failed: " + ex.Message);
        }
    }
}
