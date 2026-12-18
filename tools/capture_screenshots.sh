#!/usr/bin/env bash
# Regenerates deterministic documentation screenshots for Speakr for Android
# using Roborazzi + Robolectric Native Graphics (no physical device required).
#
# Usage:
#   ./tools/capture_screenshots.sh           # Render via Docker SDK and update docs/assets/screenshots/
#   ./tools/capture_screenshots.sh --all     # Also keep full matrix in app/screenshots/
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

OUT_DIR="$ROOT/docs/assets/screenshots"
RAW_DIR="$ROOT/app/screenshots"

echo "==> Rendering deterministic UI screenshots via Roborazzi (DeviceShotsTest)..."
rm -rf "$RAW_DIR"
./build.sh :app:recordRoborazziDebug --tests io.github.murtazanasir.speakr.DeviceShotsTest

mkdir -p "$OUT_DIR"

# Curated gallery of screenshots published in README.md and docs/screenshots.md.
# Every image is rendered from synthetic demo fixtures in DeviceShotsTest.kt.
CURATED=(
  "phone-light-recordings.png"
  "phone-dark-recordings.png"
  "phone-light-detail.png"
  "phone-dark-detail-transcript.png"
  "phone-light-record.png"
  "phone-light-inquire.png"
  "phone-light-onboarding.png"
  "phone-light-settings.png"
  "fold-open-light-recordings.png"
  "fold-open-light-detail-expanded.png"
  "fold-open-dark-detail-expanded.png"
  "fold-open-light-record-tabletop.png"
  "fold-open-light-inquire.png"
  "tablet-light-recordings.png"
)

echo "==> Publishing curated screenshots to docs/assets/screenshots/..."
rm -f "$OUT_DIR"/*.png
missing=0
for name in "${CURATED[@]}"; do
  src="$RAW_DIR/$name"
  if [[ ! -f "$src" ]]; then
    echo "ERROR: expected screenshot missing: $src" >&2
    missing=1
    continue
  fi
  cp "$src" "$OUT_DIR/$name"
done

if [[ "$missing" -ne 0 ]]; then
  echo "One or more expected screenshots were not generated." >&2
  exit 1
fi

echo "==> Generated $(ls -1 "$OUT_DIR"/*.png | wc -l) screenshots:"
ls -lh "$OUT_DIR"/*.png
