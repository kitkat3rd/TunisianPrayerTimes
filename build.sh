#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

usage() {
    echo "Usage: $0 [android|all]"
    echo ""
    echo "  android   Build Android APK + AAB"
    echo "  all       Build Android APK + AAB (default)"
    exit 1
}

TARGET="${1:-all}"

build_android() {
    echo "══════════════════════════════════════════"
    echo "  Building Android APK + AAB"
    echo "══════════════════════════════════════════"
    cd "$SCRIPT_DIR/android-app"
    ./gradlew assembleRelease bundleRelease --no-daemon

    APK="app/build/outputs/apk/release/app-release.apk"
    AAB="app/build/outputs/bundle/release/app-release.aab"

    echo ""
    if [[ -f "$APK" ]]; then
        echo "✓ APK: $(pwd)/$APK  ($(du -h "$APK" | cut -f1))"
    else
        echo "✗ APK not found" >&2
    fi
    if [[ -f "$AAB" ]]; then
        echo "✓ AAB: $(pwd)/$AAB  ($(du -h "$AAB" | cut -f1))"
    else
        echo "✗ AAB not found" >&2
    fi
}

case "$TARGET" in
    android|all) build_android ;;
    *)  usage ;;
esac

echo ""
echo "══════════════════════════════════════════"
echo "  Done."
echo "══════════════════════════════════════════"
