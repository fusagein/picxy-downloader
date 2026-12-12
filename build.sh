#!/usr/bin/env bash
# Cross-publish PICXY Downloader for Windows x64 from Linux or macOS.
# Usage:  ./build.sh [--framework-dependent]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OUT="$ROOT/publish"
SELF_CONTAINED=true

if [[ "${1:-}" == "--framework-dependent" ]]; then
  SELF_CONTAINED=false
fi

echo "Publishing PICXY Downloader (Release, win-x64, self-contained=$SELF_CONTAINED)…"

dotnet publish "$ROOT/src/PicxyDownloader/PICXYDownloader.csproj" \
  -c Release \
  -r win-x64 \
  --self-contained "$SELF_CONTAINED" \
  -p:PublishSingleFile=true \
  -p:IncludeNativeLibrariesForSelfExtract=true \
  -p:EnableCompressionInSingleFile=true \
  -p:DebugType=none \
  -o "$OUT"

echo
echo "Done -> $OUT/PICXYDownloader.exe"
ls -lh "$OUT"
