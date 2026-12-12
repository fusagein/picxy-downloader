# Build PICXY Downloader for Windows x64 (self-contained, single file)
# Usage:  pwsh ./build.ps1
#         pwsh ./build.ps1 -FrameworkDependent

param(
    [switch]$FrameworkDependent,
    [string]$Configuration = "Release"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$out = Join-Path $root "publish"

$selfContained = if ($FrameworkDependent) { "false" } else { "true" }

Write-Host "Publishing PICXY Downloader ($Configuration, win-x64, self-contained=$selfContained)..." -ForegroundColor Cyan

dotnet publish (Join-Path $root "src/PicxyDownloader/PICXYDownloader.csproj") `
    -c $Configuration `
    -r win-x64 `
    --self-contained $selfContained `
    -p:PublishSingleFile=true `
    -p:IncludeNativeLibrariesForSelfExtract=true `
    -p:EnableCompressionInSingleFile=true `
    -p:DebugType=none `
    -o $out

Write-Host ""
Write-Host "Done -> $out\PICXYDownloader.exe" -ForegroundColor Green
Get-ChildItem $out | Format-Table Name, @{ n = "Size (MB)"; e = { [math]::Round($_.Length / 1MB, 1) } }
