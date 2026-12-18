#!/usr/bin/env bash
# Build and run the Android Compose instrumentation QA suite on a connected USB device.
#
# Usage:
#   ./tools/run_device_qa.sh             # Runs offline deterministic Compose UI tests + live server E2E QA
#   ./tools/run_device_qa.sh --offline   # Runs only offline deterministic Compose UI tests
#   ./tools/run_device_qa.sh --live      # Runs only live server E2E QA (requires signed-in debug app)
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
MODE="all"
if [[ "${1:-}" == "--offline" ]]; then MODE="offline"; fi
if [[ "${1:-}" == "--live" ]]; then MODE="live"; fi

if ! adb devices | awk 'NR>1 && $2=="device" {found=1} END {exit !found}'; then
    echo "ERROR: No unlocked Android device attached over adb." >&2
    exit 1
fi

if adb shell dumpsys window | grep -q "mDreamingLockscreen=true"; then
    echo "ERROR: Phone screen is locked. Unlock the screen and re-run." >&2
    exit 1
fi

echo "==> Building debug APK and androidTest APK..."
(cd "$ROOT_DIR" && ./build.sh :app:assembleDebug :app:assembleDebugAndroidTest)

echo "==> Installing debug APK and test APK on device..."
adb install -r "$ROOT_DIR/app/build/outputs/apk/debug/app-debug.apk"
adb install -r -t "$ROOT_DIR/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"

# Clear logcat so we can check for uncaught AndroidRuntime crashes after the run
adb logcat -c || true

TEST_RUNNER="io.github.murtazanasir.speakr.debug.test/androidx.test.runner.AndroidJUnitRunner"

run_instrument() {
    local label="$1"
    shift
    echo "==> Running $label..."
    local out
    out="$(adb shell am instrument -w "$@" "$TEST_RUNNER" 2>&1)"
    echo "$out"
    if echo "$out" | grep -q "FAILURES!!!\|INSTRUMENTATION_FAILED\|Process crashed"; then
        echo "ERROR: $label failed." >&2
        return 1
    fi
    if ! echo "$out" | grep -q "^OK ("; then
        echo "ERROR: $label did not report OK." >&2
        return 1
    fi
}

if [[ "$MODE" == "all" || "$MODE" == "offline" ]]; then
    run_instrument "SpeakrOfflineUiTest" \
        -e class io.github.murtazanasir.speakr.SpeakrOfflineUiTest
fi

if [[ "$MODE" == "all" || "$MODE" == "live" ]]; then
    run_instrument "LiveServerDeviceQaTest" \
        -e liveServer true \
        -e class io.github.murtazanasir.speakr.LiveServerDeviceQaTest
fi

echo "==> Checking logcat for uncaught app crashes..."
if adb logcat -d -s AndroidRuntime:E | grep -q "io.github.murtazanasir.speakr"; then
    echo "WARNING: Uncaught exception detected in logcat:" >&2
    adb logcat -d -s AndroidRuntime:E
    exit 1
fi

echo "==> On-device QA passed with zero crashes."
