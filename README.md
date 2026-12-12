# PICXY Downloader

[![Build](https://github.com/fusagein/picxy-downloader/actions/workflows/build.yml/badge.svg)](https://github.com/fusagein/picxy-downloader/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/fusagein/picxy-downloader?color=white)](https://github.com/fusagein/picxy-downloader/releases/latest)
[![License: MIT](https://img.shields.io/badge/license-MIT-white.svg)](LICENSE)

A minimal, fast, monochrome media downloader for Windows. Paste a link, pick a quality, done.

Built with **C# / .NET 10** and **Avalonia UI**, powered by [yt-dlp](https://github.com/yt-dlp/yt-dlp) for
extraction and ffmpeg for merging/remuxing.

![PICXY Downloader](preview/picxy-windows-demo.png)

<sub>Captured from the shipping `PICXYDownloader.exe` on a `windows-latest` CI runner (real Win32 window, real
rendering); the media title and queue rows are fixture data injected by `--demo` so the window isn't empty.
See [Proof it runs on Windows](#proof-it-runs-on-windows) for unseeded captures and a real download.</sub>

---

## Install

**[Download the installer](https://github.com/fusagein/picxy-downloader/releases/latest)** —
`PICXY-Downloader-Setup-*.exe`

| | |
| --- | --- |
| Install type | per-user — **no admin prompt** (`%LOCALAPPDATA%\Programs\PICXY Downloader`), optionally all-users |
| What's inside | the app **plus the full engine** (`yt-dlp.exe`, `ffmpeg.exe` + DLLs) — **no downloads on first launch**, works offline |
| Shortcuts | Start Menu, optional desktop icon, run-after-install |
| Uninstall | clean entry in *Apps & features*; your downloads and settings are kept |
| Also available | `PICXYDownloader.exe` (portable, single file) and `PICXY-Downloader-portable-win-x64.zip` |

> The installer is **not code-signed** (a code-signing certificate is the only way to remove this), so the
> first run may show a SmartScreen *“Windows protected your PC”* prompt — choose **More info → Run anyway**.

## What it does

- **Anywhere.** yt-dlp resolves 1,000+ sites — YouTube, Vimeo, X, TikTok, Instagram, Reddit, SoundCloud,
  Twitch, direct MP4/M3U8 links, and everything else yt-dlp supports. New sites arrive with engine updates.
- **Maximum speed.** Parallel fragments (`--concurrent-fragments 8`), 20 retries, several downloads at once,
  optional bandwidth cap.
- **Quality control.** Best / 2160p / 1440p / 1080p / 720p / 480p, or MP3 audio at the highest VBR.
  MP4-friendly codec sorting when “Prefer MP4” is on.
- **Post-processing.** Embedded thumbnail, metadata, soft subtitles (EN/FA), SponsorBlock trimming.
- **Session access.** Cookies straight from Chrome / Edge / Firefox / Brave for private, age-restricted or
  members-only media.
- **Queue.** Concurrent jobs with live percent, speed, ETA, size, cancel / retry / reveal-in-Explorer.
- **Portable engine.** If `yt-dlp.exe` / `ffmpeg.exe` sit next to `PICXYDownloader.exe` (or in `engine\`),
  they are used as-is; otherwise the app fetches the official builds once and caches them.

## Design

- Palette: graphite `#0A0A0B` / `#111113` / `#17171A`, hairline strokes `#232327`, a single white accent.
- Type: bundled **Inter** (Regular / Medium / SemiBold / Bold) + **Inter Display** for headings.
- Icons: original **Tabler Icons** outline geometry (MIT), converted to `StreamGeometry` — zero image assets.
- Motion: 280–340 ms `CubicEaseOut` entrances, brush/transform transitions on interaction, custom
  paint-level `SmoothProgressBar` and `Spinner` (no per-frame layout, no bitmaps).
- UI is entirely English.

## Repository layout

```
picxy-downloader/
├─ src/PicxyDownloader/          the application
│  ├─ Assets/Fonts/              Inter (SIL OFL)
│  ├─ Controls/                  Icon, SmoothProgressBar, Spinner, Reveal
│  ├─ Diagnostics/               --selftest / --screenshot CLI modes (used by CI)
│  ├─ Models/                    MediaInfo, QualityPreset, BrowserOption, AppSettings
│  ├─ Services/                  ToolService (engine), DownloadEngine (yt-dlp), SettingsService
│  ├─ Themes/                    Brushes, Icons (Tabler), Controls, Styles
│  ├─ ViewModels/                MainViewModel, DownloadJob
│  └─ Views/                     MainWindow
├─ installer/                    Inno Setup script + third-party notices
├─ tools/Picxy.Preview/          headless Skia harness: UI snapshots + engine smoke test
├─ build.ps1 / build.sh          publish scripts
└─ preview/                      rendered screenshots
```

## Build

Requires the [.NET 10 SDK](https://dotnet.microsoft.com/download).

### CI (recommended)

`.github/workflows/build.yml`:

| Job | Runner | Produces |
| --- | --- | --- |
| `Windows x64 (portable + installer)` | `windows-latest` | self-contained exe, portable zip, **Inno Setup installer with the engine bundled**, and a GitHub Release on `v*` tags |
| `Headless UI snapshots` | `ubuntu-latest` | PNGs of the real UI (`ui-snapshots`) |
| `Source bundle` | `ubuntu-latest` | `picxy-downloader-source.zip` |

`.github/workflows/runtime.yml` runs the built binary on Windows: engine bootstrap, a **real download**, and
real Win32 window screenshots.

Cut a release by tagging:

```bash
git tag -a v1.1.1 -m "PICXY Downloader 1.1.1" && git push origin v1.1.1
```

### Locally

```powershell
pwsh ./build.ps1     # Windows  → publish/PICXYDownloader.exe
./build.sh           # Linux/macOS cross-publish
```

Framework-dependent (≈6 MB, needs the .NET 10 Desktop Runtime):

```bash
dotnet publish src/PicxyDownloader/PICXYDownloader.csproj -c Release -r win-x64 \
  --self-contained false -p:PublishSingleFile=true
```

### The installer, by hand

```powershell
# 1 — stage the payload
mkdir dist\engine
copy publish\PICXYDownloader.exe dist\
copy LICENSE dist\LICENSE.txt
copy installer\THIRD-PARTY-NOTICES.txt dist\
curl -L -o dist\engine\yt-dlp.exe https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe
curl -L -o ffmpeg.zip https://github.com/yt-dlp/FFmpeg-Builds/releases/latest/download/ffmpeg-master-latest-win64-gpl-shared.zip
tar -xf ffmpeg.zip && copy ffmpeg-*\bin\* dist\engine\ && del dist\engine\ffplay.exe

# 2 — compile the setup
& "C:\Program Files (x86)\Inno Setup 6\ISCC.exe" installer\picxy-downloader.iss
# → publish\PICXY-Downloader-Setup-1.1.0.exe
```

## Verify without Windows

`tools/Picxy.Preview` boots the real `MainWindow` on Avalonia's headless Skia backend, seeds sample data and
writes PNG frames:

```bash
dotnet run --project tools/Picxy.Preview -c Release -- ./preview
```

It also doubles as an engine smoke test (this is what CI runs on Windows):

```bash
dotnet run --project tools/Picxy.Preview -c Release -- engine "https://example.com/video.mp4" /tmp/out
```

The shipping binary exposes the same thing:

```powershell
PICXYDownloader.exe --selftest <url> [outDir]
PICXYDownloader.exe --screenshot out.png [--demo] [--settings]
```

## Proof it runs on Windows

The `Windows runtime` workflow runs the **shipping binary** on a `windows-latest` runner:

```
os: Microsoft Windows NT 10.0.26100.0 · rid: win-x64
[engine] ready=True · yt-dlp 2026.12.06 · ffmpeg N-129923
[analyze] 2263 ms → "x36xhzz" | Web · 10:34
[download] 3904 ms · success=True · 166,270 KB written
PASS — engine, analyser and downloader all worked on this machine.
```

| Unseeded first run | Settings, real engine |
| --- | --- |
| ![first run](preview/picxy-windows-empty.png) | ![settings](preview/picxy-windows-settings.png) |

## Where things are stored

| Path | What |
| --- | --- |
| `%LOCALAPPDATA%\PICXY Downloader\settings.json` | preferences |
| `%LOCALAPPDATA%\PICXY Downloader\engine\` | `yt-dlp.exe`, `ffmpeg.exe` (only used when not bundled) |
| `%LOCALAPPDATA%\PICXY Downloader\picxy.log` | last engine invocations / errors |
| `%USERPROFILE%\Downloads\PICXY Downloader\` | default download folder (changeable) |

## Notes

- Only download content you have the right to download. The app drives yt-dlp; site terms still apply.
- Windows 10 (1809+) / 11, x64. Per-monitor DPI aware, long-path aware.
- Engine updates: Settings → Engine → *Update* (or *Reinstall*).

## Licences

- Application code: MIT (see `LICENSE`).
- [yt-dlp](https://github.com/yt-dlp/yt-dlp) — Unlicense · [FFmpeg](https://ffmpeg.org) — GPL (bundled;
  see `installer/THIRD-PARTY-NOTICES.txt`).
- [Inter](https://github.com/rsms/inter) — OFL · [Tabler Icons](https://github.com/tabler/tabler-icons) — MIT
  · [Avalonia UI](https://avaloniaui.net) — MIT.
