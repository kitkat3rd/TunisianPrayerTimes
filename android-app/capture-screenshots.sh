#!/usr/bin/env bash
#
# Capture Play Store screenshots from the installed phone and tablet apps.
# Capture the automatic-silence offer if it is open, then the timetable and Qibla.
# Set SCREENSHOT_SCENE to capture one already-open screen, for example quran.
# Requires adb, Python 3 with Pillow, and a running device for each selected serial.
set -euo pipefail

if [ -n "${ANDROID_HOME:-}" ]; then
    sdk_dir="$ANDROID_HOME"
    if command -v cygpath >/dev/null; then sdk_dir=$(cygpath -u "$sdk_dir"); fi
    export PATH="$sdk_dir/platform-tools:$PATH"
elif [ -d "$HOME/Library/Android/sdk/platform-tools" ]; then
    export PATH="$HOME/Library/Android/sdk/platform-tools:$PATH"
fi
# Android component names and on-device paths are arguments to adb, including in Git Bash.
export MSYS2_ARG_CONV_EXCL='*'

OUT_DIR="${OUT_DIR:-$(cd "$(dirname "$0")" && pwd)/screenshots}"
mkdir -p "$OUT_DIR"
PHONE_SERIAL="${PHONE_SERIAL:-emulator-5554}"
PHONE_PREFIX="${PHONE_PREFIX:-phone}"
TABLET_SERIAL="${TABLET_SERIAL:-emulator-5556}"
TABLET_PREFIX="${TABLET_PREFIX:-tablet}"
CAPTURE_PHONE="${CAPTURE_PHONE:-1}"
CAPTURE_TABLET="${CAPTURE_TABLET:-1}"
SCREENSHOT_SCENE="${SCREENSHOT_SCENE:-}"

if command -v python3 >/dev/null && python3 -c 'import xml.etree.ElementTree' 2>/dev/null; then
    PYTHON=python3
else
    PYTHON=python
fi
"$PYTHON" -c 'from PIL import Image; import sys; assert sys.version_info.major == 3'
if [[ -n $SCREENSHOT_SCENE && ! $SCREENSHOT_SCENE =~ ^[a-z0-9][a-z0-9-]*$ ]]; then
    echo "SCREENSHOT_SCENE must be a filename stem with letters, digits, or hyphens." >&2
    exit 1
fi

detect_package() {
    local serial="$1" installed pkg
    installed=$(adb -s "$serial" shell pm list packages com.tunisianprayertimes | tr -d '\r')
    local candidates=(com.tunisianprayertimes.dev com.tunisianprayertimes)
    if [ -n "${SCREENSHOT_PACKAGE:-}" ]; then candidates=("$SCREENSHOT_PACKAGE"); fi
    for pkg in "${candidates[@]}"; do
        if grep -Fxq "package:$pkg" <<< "$installed"; then
            echo "$pkg"
            return 0
        fi
    done
    echo "No matching installed package on $serial." >&2
    return 1
}

capture() {
    local serial="$1" pkg="$2" name="$3" file
    if ! find_node "$serial" "$pkg" clean >/dev/null; then
        echo "Open the app and resolve any permission notice before capturing $name." >&2
        return 1
    fi
    file=$(mktemp "$OUT_DIR/.capture.XXXXXX")
    if ! adb -s "$serial" exec-out screencap -p | "$PYTHON" -c '
from io import BytesIO
import sys
from PIL import Image

with Image.open(BytesIO(sys.stdin.buffer.read())) as screenshot:
    screenshot.convert("RGB").save(sys.stdout.buffer, "PNG", optimize=True)
' > "$file" || [ ! -s "$file" ]; then
        rm -f "$file"
        return 1
    fi
    mv -f "$file" "$OUT_DIR/$name"
    echo "  ✓ $name"
}

# Look up the actual accessible node, within the app's window only. Each key has
# a visible-label fallback for installs that don't export Compose test tags.
# Output is the matched key and the centre of the node's current visible bounds.
find_node() {
    local serial="$1" pkg="$2"
    shift 2
    local dump="/data/local/tmp/tpt-capture-$$.xml"
    adb -s "$serial" shell "rm -f $dump && uiautomator dump $dump >/dev/null 2>&1 && test -s $dump && cat $dump && rm -f $dump" |
        "$PYTHON" -c '
import re
import sys
import xml.etree.ElementTree as ET

try:
    root = ET.fromstring(sys.stdin.buffer.read())
except ET.ParseError:
    sys.exit(1)
package, *keys = sys.argv[1:]
labels = {
    "picker": ("ابحث عن مدينة أو حيّ…",),
    "use_location": ("استخدام موقعي",),
    "silence": ("إسكات الهاتف وقت الصلاة", "الإسكات وقت الصلاة"),
    "continue": ("المواقيت دون إسكات", "المتابعة دون إسكات تلقائي", "المتابعة بدون إسكات تلقائي", "لاحقًا، عرض المواقيت"),
    "today": ("اليوم السابق", "الصلاة القادمة"),
    "prayers": ("الصلاة",),
    "worship": ("عباداتي",),
    "qibla": ("القبلة",),
}
tags = {
    "picker": ("locality_search",),
    "use_location": ("onboarding_use_location",),
    "silence": ("onboarding_silence", "onboarding_silence_title", "onboarding_silence_continue"),
    "continue": ("onboarding_silence_continue",),
}
place_sources = ("حسب الموقع المختار", "حسب آخر موقع معروف", "حسب موقعك الحالي")
nodes = [node.attrib for node in root.iter("node") if node.get("package") == package
         and node.get("visible-to-user") != "false"]
if keys == ["clean"]:
    has_notice = any(a.get(field, "").startswith("مراجعة أذون")
                     for a in nodes for field in ("text", "content-desc"))
    sys.exit(0 if nodes and not has_notice else 1)

for key in keys:
    for a in nodes:
        label, desc = a.get("text", ""), a.get("content-desc", "")
        tag = a.get("resource-id", "").rsplit("/", 1)[-1]
        if key == "direction":
            matches = label.startswith(place_sources) or desc.startswith(place_sources)
        elif key == "scroll":
            matches = a.get("scrollable") == "true"
        else:
            matches = label in labels[key] or desc in labels[key] or tag in tags.get(key, ())
        if matches:
            bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", a.get("bounds", ""))
            if bounds:
                left, top, right, bottom = map(int, bounds.groups())
                if right > left and bottom > top:
                    x = (left + right) // 2
                    if key == "scroll":
                        margin = (bottom - top) // 5
                        print(key, x, bottom - margin, top + margin)
                    else:
                        print(key, x, (top + bottom) // 2)
                    sys.exit(0)
sys.exit(1)
' "$pkg" "$@"
}

wait_node() {
    local serial="$1" pkg="$2" attempt node
    shift 2
    for ((attempt=0; attempt<8; attempt++)); do
        if node=$(find_node "$serial" "$pkg" "$@"); then
            printf '%s\n' "$node"
            return 0
        fi
        sleep 1
    done
    echo "No visible $* control in $pkg on $serial." >&2
    return 1
}

tap_node() {
    local serial="$1" node="$2" key x y
    read -r key x y <<< "$node"
    adb -s "$serial" shell input tap "$x" "$y"
}

capture_device() {
    local serial="$1" prefix="$2" pkg first step action area attempt key x lower upper worship qibla
    pkg=$(detect_package "$serial")
    echo "Capturing $pkg on $serial."
    if [[ -n $SCREENSHOT_SCENE ]]; then
        capture "$serial" "$pkg" "$prefix-$SCREENSHOT_SCENE.png"
        return
    fi
    adb -s "$serial" shell am start -W -n "$pkg/com.tunisianprayertimes.MainActivity" >/dev/null
    first=$(wait_node "$serial" "$pkg" picker use_location silence today prayers)
    # Back can close the picker or, if open, its keyboard first.
    for attempt in 1 2; do
        [[ $first == picker\ * ]] || break
        adb -s "$serial" shell input keyevent KEYCODE_BACK
        first=$(wait_node "$serial" "$pkg" picker use_location silence today prayers)
    done
    if [[ $first == picker\ * ]]; then
        echo "Could not identify which screen owns the open city picker on $serial." >&2
        return 1
    fi

    if [[ $first == prayers\ * || $first == use_location\ * ]]; then
        tap_node "$serial" "$first"
    fi
    step=$(wait_node "$serial" "$pkg" silence today)
    if [[ $step == silence\ * ]]; then
        capture "$serial" "$pkg" "${prefix}-onboarding-silence.png"
        # At large font sizes the secondary action can be below the fold.
        for attempt in 1 2 3 4 5; do
            if action=$(find_node "$serial" "$pkg" continue); then break; fi
            area=$(find_node "$serial" "$pkg" scroll) || break
            read -r key x lower upper <<< "$area"
            adb -s "$serial" shell input swipe "$x" "$lower" "$x" "$upper" 400
        done
        action=$(wait_node "$serial" "$pkg" continue)
        tap_node "$serial" "$action"
    fi
    wait_node "$serial" "$pkg" today >/dev/null
    capture "$serial" "$pkg" "${prefix}-main-screen.png"

    # The compass can use the selected locality or an existing device fix.
    # An unavailable direction is not a publishable compass screenshot.
    worship=$(wait_node "$serial" "$pkg" worship)
    tap_node "$serial" "$worship"
    qibla=$(wait_node "$serial" "$pkg" direction qibla)
    if [[ $qibla == qibla\ * ]]; then
        tap_node "$serial" "$qibla"
    fi
    if wait_node "$serial" "$pkg" direction >/dev/null; then
        capture "$serial" "$pkg" "${prefix}-qibla.png"
    else
        echo "  Skipping Qibla screenshot because a location is unavailable on $serial." >&2
    fi
}

devices=$(adb devices | tr -d '\r')
pids=()
capture_if_connected() {
    local enabled="$1" serial="$2" prefix="$3"
    if [[ $enabled != 0 ]] && awk -v id="$serial" '$1==id && $2=="device" { found=1 } END { exit !found }' <<< "$devices"; then
        capture_device "$serial" "$prefix" &
        pids+=($!)
    fi
}
capture_if_connected "$CAPTURE_PHONE" "$PHONE_SERIAL" "$PHONE_PREFIX"
capture_if_connected "$CAPTURE_TABLET" "$TABLET_SERIAL" "$TABLET_PREFIX"
if (( ${#pids[@]} == 0 )); then
    echo "No selected device is connected." >&2
    exit 1
fi
status=0
for pid in "${pids[@]}"; do
    wait "$pid" || status=1
done
exit "$status"
