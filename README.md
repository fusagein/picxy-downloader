# Omni

[![Build](https://github.com/fusagein/omni-downloader/actions/workflows/build.yml/badge.svg)](https://github.com/fusagein/omni-downloader/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/fusagein/omni-downloader?color=white)](https://github.com/fusagein/omni-downloader/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-white.svg)](LICENSE)

A minimal, fast, monochrome media downloader for Windows. Paste a link, pick a quality, done.

Built with **C# / .NET 10** and **Avalonia UI** (so it also cross-builds from Linux/macOS CI), powered by
[yt-dlp](https://github.com/yt-dlp/yt-dlp) for extraction and ffmpeg for merging/remuxing.

![Omni — downloads](preview/omni-windows-demo.png)

<sub>Rendered by the **shipping Windows binary** (`Omni.exe --screenshot --demo`) on a `windows-latest` CI
runner — a real Win32 window, real Inter/Tabler rendering, real layout. The media title and queue rows are
fixture data injected by `--demo` so the window isn't empty. See [Proof it runs on Windows](#proof-it-runs-on-windows)
for unseeded captures and a real download test.</sub>

---

## Download

Grab the latest build from **[Releases](https://github.com/fusagein/omni-downloader/releases/latest)**:

| File | Notes |
| --- | --- |
| `Omni.exe` | ready to run — Windows 10/11 x64, self-contained, no runtime install |
| `Omni-win-x64.zip` | the same binary, zipped |

Every push to `main` is compiled on a **real `windows-latest` runner** by GitHub Actions, and every `v*`
tag publishes a release with the freshly built binary.

## What it does

- **Anywhere.** yt-dlp resolves 1,000+ sites — YouTube, Vimeo, X, TikTok, Instagram, Reddit, SoundCloud,
  Twitch, direct MP4/M3U8 links, and everything else yt-dlp supports. New sites arrive with engine updates.
- **Maximum speed.** Fragments are downloaded in parallel (`--concurrent-fragments 8`), 20 retries,
  several downloads at once, and an optional bandwidth cap.
- **Quality control.** Best / 2160p / 1440p / 1080p / 720p / 480p, or MP3 audio at the highest VBR.
  MP4-friendly codec sorting (`res,ext:mp4:m4a`) when “Prefer MP4” is on.
- **Post-processing.** Embedded thumbnail, metadata, soft subtitles (EN/FA), SponsorBlock trimming.
- **Session access.** Cookies can be pulled straight from Chrome / Edge / Firefox / Brave for private,
  age-restricted or members-only media.
- **Queue.** Concurrent jobs with live percent, speed, ETA, size, cancel / retry / reveal-in-Explorer.
- **Self-provisioning engine.** First launch downloads the latest official `yt-dlp.exe` and a static
  ffmpeg build into `%LOCALAPPDATA%\Omni\engine` (progress shown in Settings → Engine). Portable mode:
  drop `yt-dlp.exe` / `ffmpeg.exe` next to `Omni.exe` and they are used instead.

## Design

- Palette: graphite `#0A0A0B` / `#111113` / `#17171A`, hairline strokes `#232327`, a single white accent.
- Type: bundled **Inter** (Regular / Medium / SemiBold / Bold) + **Inter Display** for headings.
- Icons: original **Tabler Icons** outline geometry (MIT), converted to `StreamGeometry` — zero image assets.
- Motion: 280–340 ms `CubicEaseOut` entrances, brush/transform transitions on interaction, custom
  paint-level `SmoothProgressBar` and `Spinner` (no per-frame layout, no bitmaps).
- UI is entirely English.

## Repository layout

```
omni/
├─ src/Omni/                 the application
│  ├─ Assets/Fonts/          Inter (SIL OFL)
│  ├─ Controls/              Icon, SmoothProgressBar, Spinner, Reveal
│  ├─ Models/                MediaInfo, QualityPreset, BrowserOption, AppSettings
│  ├─ Services/              ToolService (engine bootstrap), DownloadEngine (yt-dlp), SettingsService
│  ├─ Themes/                Brushes, Icons (Tabler), Controls (themes), Styles
│  ├─ ViewModels/            MainViewModel, DownloadJob
│  └─ Views/                 MainWindow
├─ tools/Omni.Preview/       headless Skia harness: renders the real UI to PNG + engine smoke test
├─ publish/Omni.exe          ready-to-run Windows x64 build (self-contained, single file)
├─ build.ps1 / build.sh      publish scripts
└─ preview/                  rendered screenshots of the real UI
```

## Build

Requires the [.NET 10 SDK](https://dotnet.microsoft.com/download).

### CI (recommended)

`.github/workflows/build.yml` runs three jobs on every push, PR and tag:

| Job | Runner | What it produces |
| --- | --- | --- |
| `Windows x64` | `windows-latest` | `Omni.exe` + zip → workflow artifact, and a GitHub Release on `v*` tags |
| `Headless UI snapshots` | `ubuntu-latest` | renders the real UI to PNG (`ui-snapshots` artifact) |
| `Source bundle` | `ubuntu-latest` | `omni-source.zip` |
| `Windows runtime` | `windows-latest` | runs the built `Omni.exe`: real download self-test + real window screenshots (`windows-runtime-proof`) |

Trigger a release by hand: **Actions → Build → Run workflow → release = true**, or push a tag:

```bash
git tag -a v1.0.1 -m "Omni 1.0.1" && git push origin v1.0.1
```

### Locally

```powershell
# Windows
pwsh ./build.ps1
```

```bash
# Linux / macOS cross-compiling for Windows
./build.sh
```

Both produce `publish/Omni.exe`:

```
dotnet publish src/Omni/Omni.csproj -c Release -r win-x64 --self-contained true \
  -p:PublishSingleFile=true -p:IncludeNativeLibrariesForSelfExtract=true \
  -p:EnableCompressionInSingleFile=true -p:DebugType=none
```

Framework-dependent (≈6 MB, needs the .NET 10 Desktop Runtime):

```bash
dotnet publish src/Omni/Omni.csproj -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true
```

## Verify the UI without Windows

`tools/Omni.Preview` boots the real `MainWindow` on Avalonia's headless Skia backend, seeds sample data
and writes PNG frames — handy on a Linux build machine:

```bash
dotnet run --project tools/Omni.Preview -c Release -- ./preview
```

It also doubles as an engine smoke test (this is exactly what CI runs on Windows):

```bash
dotnet run --project tools/Omni.Preview -c Release -- engine "https://example.com/video.mp4" /tmp/omni-dl
```

## Where things are stored

| Path | What |
| --- | --- |
| `%LOCALAPPDATA%\Omni\settings.json` | preferences |
| `%LOCALAPPDATA%\Omni\engine\` | `yt-dlp.exe`, `ffmpeg.exe` |
| `%LOCALAPPDATA%\Omni\omni.log` | last engine invocations / errors |
| `%USERPROFILE%\Downloads\Omni\` | default download folder (changeable) |

## Notes

- Only download content you have the right to download. The app just drives yt-dlp; site terms still apply.
- Windows 10/11, x64. Per-monitor DPI aware, long-path aware.
- yt-dlp is updated from Settings → Engine → *Update* (or *Reinstall* to re-fetch everything).

## Licences

- Application code: MIT (see `LICENSE`).
- [Inter](https://github.com/rsms/inter) — SIL Open Font License 1.1.
- [Tabler Icons](https://github.com/tabler/tabler-icons) — MIT.
- [Avalonia UI](https://avaloniaui.net) — MIT.
- yt-dlp (Unlicense) and ffmpeg (GPL/LGPL) are downloaded at runtime, not bundled.
