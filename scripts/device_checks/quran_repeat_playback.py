"""Exercise single-verse repeat on the installed Android app over ADB.

Open the mushaf on an unselected verse with its recitation already downloaded.
Pass the verse's tap coordinates on that screen and its expected number.
"""

import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET


PACKAGE = "com.tunisianprayertimes.dev"
UI_DUMP = "/data/local/tmp/tpt-quran-repeat.xml"
TIMEOUT_EXCEPTION = "ForegroundServiceDidNotStartInTimeException"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True, help="OnePlus ADB serial from adb devices")
    parser.add_argument("--verse-tap", nargs=2, type=int, required=True, metavar=("X", "Y"))
    parser.add_argument("--verse", type=int, required=True)
    args = parser.parse_args()

    def adb(*command):
        return subprocess.check_output(
            ["adb", "-s", args.serial, *command], encoding="utf-8", timeout=15
        ).strip()

    def tap(x, y):
        adb("shell", "input", "tap", str(x), str(y))

    def nodes():
        adb("shell", "uiautomator", "dump", UI_DUMP)
        return ET.fromstring(adb("shell", "cat", UI_DUMP)).iter("node")

    def find(label, *, prefix=False, suffix=False):
        for node in nodes():
            if node.get("package") != PACKAGE:
                continue
            labels = (node.get("text", ""), node.get("content-desc", ""))
            if any(
                (prefix and value.startswith(label))
                or (suffix and value.endswith(label))
                or value == label
                for value in labels
            ):
                return node
        raise AssertionError(f"Missing control or state: {label}")

    def press(label):
        node = find(label)
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.attrib["bounds"]))
        tap((x1 + x2) // 2, (y1 + y2) // 2)

    def pid():
        return adb("shell", f"pidof {PACKAGE} || true")

    device_pid = pid()
    if not device_pid:
        raise AssertionError("Open the Quran reader in the development app first")
    tap(*args.verse_tap)
    press("استمع")
    find("إيقاف مؤقّت")
    press("كرّر")
    press("آيات تختارها")
    heading = find("كرّر الآية ", prefix=True).get("text", "")
    if heading.rsplit(maxsplit=1)[-1] != str(args.verse):
        raise AssertionError(f"Expected single-verse repeat for verse {args.verse}, got {heading}")
    press("بلا توقّف")
    press("ابدأ")
    print(f"Confirmed single-verse repeat for verse {args.verse}, PID {device_pid}", flush=True)

    # A timeout can kill the process well after the audio begins.
    deadline = time.monotonic() + 38
    while time.monotonic() < deadline:
        if pid() != device_pid:
            crash = adb("logcat", "-b", "crash", "-d", "--pid", device_pid, "-v", "threadtime")
            if TIMEOUT_EXCEPTION in crash:
                raise AssertionError(f"Quran playback killed PID {device_pid}: {TIMEOUT_EXCEPTION}\n{crash}")
            raise AssertionError(f"Quran app PID changed during repeat: {device_pid}\n{crash}")
        time.sleep(1)

    find("إيقاف مؤقّت")
    find(f" · الآية {args.verse}", suffix=True)
    press("إيقاف مؤقّت")
    print(f"PASS: Still playing verse {args.verse} after the foreground timeout window")


if __name__ == "__main__":
    main()
