# PICXY Downloader

[![Build](https://github.com/fusagein/picxy-downloader/actions/workflows/build.yml/badge.svg)](https://github.com/fusagein/picxy-downloader/actions/workflows/build.yml)
[![Android APK](https://github.com/fusagein/picxy-downloader/actions/workflows/android.yml/badge.svg)](https://github.com/fusagein/picxy-downloader/actions/workflows/android.yml)
[![Release](https://img.shields.io/github/v/release/fusagein/picxy-downloader?filter=v*&color=white)](https://github.com/fusagein/picxy-downloader/releases/tag/v1.1.0)
[![License: MIT](https://img.shields.io/badge/license-MIT-white.svg)](LICENSE)

A minimal, fast, monochrome media downloader for **Windows and Android**. Paste a link, pick a quality, done.

Windows is **C# / .NET 10** + **Avalonia UI**; Android is **Kotlin** + **Jetpack Compose** with a native
bottom bar. Both are powered by [yt-dlp](https://github.com/yt-dlp/yt-dlp) for extraction and ffmpeg for
merging/remuxing — the desktop app ships it as executables, the Android app runs it on the device.

![PICXY Downloader](preview/picxy-windows-demo.png)

<sub>Captured from the shipping `PICXYDownloader.exe` on a `windows-latest` CI runner (real Win32 window, real
rendering); the media title and queue rows are fixture data injected by `--demo` so the window isn't empty.
See [Proof it runs on Windows](#proof-it-runs-on-windows) for unseeded captures and a real download.</sub>

---

## Install

**[Download the installer](https://github.com/fusagein/picxy-downloader/releases/download/v1.1.0/PICXY-Downloader-Setup-1.1.0.exe)** —
`PICXY-Downloader-Setup-1.1.0.exe` ([all Windows assets](https://github.com/fusagein/picxy-downloader/releases/tag/v1.1.0))

| | |
| --- | --- |
| Install type | per-user — **no admin prompt** (`%LOCALAPPDATA%\Programs\PICXY Downloader`), optionally all-users |
| What's inside | the app **plus the full engine** (`yt-dlp.exe`, `ffmpeg.exe` + DLLs) — **no downloads on first launch**, works offline |
| Shortcuts | Start Menu, optional desktop icon, run-after-install |
| Uninstall | clean entry in *Apps & features*; your downloads and settings are kept |
| Also available | `PICXYDownloader.exe` (portable, single file) and `PICXY-Downloader-portable-win-x64.zip` |

**Android:** grab `PICXY-Downloader-*.apk` from the [releases](https://github.com/fusagein/picxy-downloader/releases)
(`android-v*` tags) — Android 8.0+, arm64-v8a / armeabi-v7a, engine bundled. See [Android](#android).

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

- Shell: a 252 px sidebar (collapsible to a slim rail) — brand, queue search (`Ctrl K`), grouped
  navigation and quick actions — next to a dashboard with a greeting, stat cards and a 7-day chart.
  The Android build keeps the same language but moves navigation to a bottom bar, where thumbs live.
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
├─ android/                      the Android app (Kotlin + Compose, Gradle)
│  ├─ app/src/main/java/com/picxy/downloader/   ui, vm, engine, service, data, model
│  ├─ app/src/main/res/          Inter, Tabler-derived icons, launcher icon
│  ├─ keystore/                  distribution signing key (self-signed)
│  └─ gradlew                    wrapper — `./gradlew assembleRelease`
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

## Android

A native, dependency-free Android front end to the same engine — no web view, no servers, no accounts.

| | |
| --- | --- |
| Stack | Kotlin 2.0 · Jetpack Compose (Material 3) · minSdk 26 · targetSdk 35 |
| Engine | [`youtubedl-android`](https://github.com/yausername/youtubedl-android) 0.18.1 — yt-dlp **+ ffmpeg** running on the device, bundled in the APK (no first-run download) |
| UI | bottom navigation (rail on ≥ 600 dp), Inter, Tabler outline icons, graphite palette — same design language as Windows |
| Queue | 2 downloads at a time (configurable 1–4), live percent / speed / ETA, cancel, retry |
| Output | `Download/PICXY/` by default (falls back to the app folder when unavailable), configurable in Settings |
| Extra | share a link from any app straight into PICXY; foreground-service notification with progress |

Quality presets are the desktop ones: Best, 2160p, 1440p, 1080p, 720p, 480p, or MP3 at the highest VBR.
Format options mirror the desktop app too: prefer MP4, embed metadata, embed thumbnail,
English/Persian subtitles, SponsorBlock trimming.

### Build the APK

Everything runs on GitHub Actions — no local Android SDK needed:

```bash
# push to main builds a signed APK artifact; a tag publishes a release
git tag android-v1.0.0 && git push origin android-v1.0.0
```

Locally, if you do have the SDK:

```bash
cd android
echo "sdk.dir=$ANDROID_HOME" > local.properties
./gradlew assembleRelease   # → app/build/outputs/apk/release/
```

The APK is signed with the self-signed key in `android/keystore/picxy-release.jks` so that upgrades install
over each other. Repository secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`,
`ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) override it if you set them. Because it is self-signed, the
first install needs *Install unknown apps* — there is no Play Store listing.

## Licences

- Application code: MIT (see `LICENSE`).
- [youtubedl-android](https://github.com/yausername/youtubedl-android) (Android engine) — GPL-3.0.
- [yt-dlp](https://github.com/yt-dlp/yt-dlp) — Unlicense · [FFmpeg](https://ffmpeg.org) — GPL (bundled;
  see `installer/THIRD-PARTY-NOTICES.txt`).
- [Inter](https://github.com/rsms/inter) — OFL · [Tabler Icons](https://github.com/tabler/tabler-icons) — MIT
  · [Avalonia UI](https://avaloniaui.net) — MIT.
