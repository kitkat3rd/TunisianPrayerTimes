"""Exercise the Android app through real fused locations, prayer alarms and DND on a named test phone.

Build from android-app with gradlew -I ../scripts/device_checks/mosque-qa.init.gradle
:app:assembleDebug :app:assembleDebugAndroidTest :mosque-location-fixture:assembleDebug.
Run python scripts/device_checks/mosque_routes.py --serial SERIAL --out RESULTS.
The fixture runs in a separate package so it can continue sending locations while the app is dead.
"""
import argparse
from datetime import datetime
import hashlib
import json
import math
import os
from pathlib import Path
import re
import subprocess
import time

ROOT = Path(__file__).resolve().parents[2]
ANDROID = ROOT / "android-app"
APK = ANDROID / "app/build/mosque-device-qa/outputs/apk/debug/app-debug.apk"
TEST_APK = ANDROID / "app/build/mosque-device-qa/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
FEED_APK = ANDROID / "build/mosque-location-fixture/outputs/apk/debug/mosque-location-fixture-debug.apk"
APP = "com.tunisianprayertimes.mosqueqa"
FEED = "com.tunisianprayertimes.mosquefixture"
DIAGNOSTICS = "no_backup/silence-diagnostics/silence.jsonl"


class Transect:
    """A perpendicular crossing of a real catalogue outline. Positive depth is indoors."""
    def __init__(self, feature, seat):
        ring = feature["geometry"]["coordinates"][0]
        self.scale = 111320 * math.cos(math.radians(ring[0][1]))
        for a, b in sorted(zip(ring, ring[1:]), key=lambda edge: -math.hypot(
                (edge[1][0] - edge[0][0]) * self.scale, (edge[1][1] - edge[0][1]) * 110900)):
            self.lon, self.lat = (a[0] + b[0]) / 2, (a[1] + b[1]) / 2
            dx, dy = (b[0] - a[0]) * self.scale, (b[1] - a[1]) * 110900
            length = math.hypot(dx, dy)
            for sign in (-1, 1):
                self.nx, self.ny = -sign * dy / length, sign * dx / length
                if all(self.contains(ring, self.point(d)) == (d > 0) for d in (-45, -12, -2, 2, seat)) and all(
                        self.contains(ring, self.point(seat + dx, dy))
                        for dx, dy in ((-seat*.65, 0), (seat*.65, 0), (0, seat*.65), (0, -seat*.65))):
                    return
        raise ValueError(f"No suitable crossing of {feature['id']}")

    @staticmethod
    def contains(ring, point):
        lat, lon = point
        return sum((a[1] > lat) != (b[1] > lat) and
                   lon < a[0] + (b[0] - a[0]) * (lat - a[1]) / (b[1] - a[1])
                   for a, b in zip(ring, ring[1:])) % 2 == 1

    def point(self, depth, along=0):
        return (self.lat + (depth * self.ny + along * self.nx) / 110900,
                self.lon + (depth * self.nx - along * self.ny) / self.scale)


class Phone:
    def __init__(self, serial, out):
        self.serial = serial
        self.exe = str(Path(os.environ["ANDROID_HOME"]) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb"))
        self.out = out
        self.out.mkdir(parents=True, exist_ok=True)
        self.file = self.out / "observations.jsonl"
        features = json.loads((ANDROID / "app/src/main/assets/mosques/tunisia-mosques.geojson").read_text(
            encoding="utf-8"))["features"]
        self.sites = {f["id"]: Transect(f, 6 if f["id"] == "TN05353" else 16)
                      for f in features if f["id"] in {"TN01775", "TN00074", "TN05353"} and
                      f["properties"]["automaticSilencingEligible"]}
        self.footprints = {f["id"]: f["geometry"] for f in features if f["properties"]["automaticSilencingEligible"]}

    def adb(self, *args, timeout=100):
        for attempt in range(3):
            p = subprocess.run([self.exe, "-s", self.serial, *map(str, args)], capture_output=True,
                               encoding="utf-8", errors="replace", timeout=timeout)
            if p.returncode == 0:
                return p.stdout.strip()
            message = p.stderr or p.stdout
            # A refused connection to the host daemon never reached the phone. Do not
            # replay a fix or a package update after an ambiguous device-side failure.
            refused = "cannot connect to daemon at tcp:" in message or (
                "failed to start daemon" in message and "cannot connect to daemon" in message)
            if not refused or attempt == 2:
                raise RuntimeError(f"adb {args[:4]}: {message[-500:]}")
            time.sleep(.4 * (attempt + 1))

    def shell(self, *args):
        return self.adb("shell", *args)

    def record(self, name, **details):
        row = dict(time=time.time(), name=name, **details)
        with self.file.open("a", encoding="utf-8") as f:
            f.write(json.dumps(row) + "\n")
        if name != "fix":
            print(name, details, flush=True)

    def feed(self, action, *extras):
        result = self.shell("am", "broadcast", "--include-stopped-packages", "--receiver-foreground",
                            "-n", FEED + "/.RouteReceiver", "-a", action, *extras)
        if "result=1" not in result:
            raise RuntimeError(result[-400:])

    def fix(self, site, depth, radius=5, along=0):
        lat, lon = self.sites[site].point(depth, along)
        self.send_point(lat, lon, radius)
        self.record("fix", site=site, depth=depth, along=along, radius=radius)

    def send_point(self, lat, lon, radius):
        self.feed("fix", "--es", "lat", f"{lat:.8f}", "--es", "lon", f"{lon:.8f}",
                  "--ef", "radius", str(radius))

    def at_point(self, point, seconds, radius=3):
        start = time.monotonic()
        for i in range(0, seconds, 2):
            time.sleep(max(0, start + i - time.monotonic()))
            self.send_point(*point, radius)

    def between(self, a, b, radius):
        length = math.hypot((a[0]-b[0])*110900, (a[1]-b[1])*111320*math.cos(math.radians(a[0])))
        count = max(1, math.ceil(length / 2.5))
        start = time.monotonic()
        for i in range(1, count + 1):
            time.sleep(max(0, start + 2 * i - time.monotonic()))
            self.send_point(a[0] + (b[0]-a[0])*i/count, a[1] + (b[1]-a[1])*i/count, radius)

    def walk(self, site, depths, radius=5, *, step=2):
        start = time.monotonic()
        for index, depth in enumerate(depths):
            time.sleep(max(0, start + step * index - time.monotonic()))
            self.fix(site, depth, radius)

    def logs(self):
        # A package update can kill a reader running under the app's UID partway
        # through its output. Retry the read without repeating a location or an update.
        for attempt in range(3):
            try:
                lines = self.shell("run-as", APP, "tail", "-n", "450", DIAGNOSTICS).splitlines()
                return [json.loads(line) for line in lines if line.startswith("{") and line.endswith("}")]
            except (RuntimeError, json.JSONDecodeError, subprocess.TimeoutExpired):
                if attempt == 2:
                    raise
                time.sleep(.4 * (attempt + 1))

    def mark(self):
        return int(self.shell("date", "+%s%3N"))

    def wait_event(self, name, since, timeout=16, **fields):
        end = time.monotonic() + timeout
        while time.monotonic() < end:
            for row in reversed(self.logs()):
                if row["event"] == name and datetime.fromisoformat(row["time"].replace("Z", "+00:00")).timestamp() * 1000 >= since and all(
                        row.get(k) == v for k, v in fields.items()):
                    self.record("event", event=name, device_time=row["time"], **fields)
                    return row
            time.sleep(1.5 if timeout > 60 else .4)
        summary = [(r["event"], r.get("state"), r.get("used"), r.get("reason")) for r in self.logs()[-18:]]
        raise AssertionError(f"Missing {name} {fields}: {summary}")

    def ringer_and_zen(self):
        audio = self.shell("dumpsys audio | sed -n '/^Ringer mode:/,+4p'")
        patterns = (r'mode \(internal\) = (\w+)', r'mode \(external\) = (\w+)', r'zen mode:(\w+)')
        return tuple(match[1] if (match := re.search(pattern, audio)) else None for pattern in patterns)

    def sound(self, silent, label, timeout=8, baseline="VIBRATE"):
        end = time.monotonic() + timeout
        expected_ringer = "SILENT" if silent else baseline
        expected_zen = "ZEN_MODE_NO_INTERRUPTIONS" if silent else "ZEN_MODE_OFF"
        while time.monotonic() < end:
            audio = self.ringer_and_zen()
            if audio == (expected_ringer, expected_ringer, expected_zen):
                self.record("sound", label=label, ringer=audio[0], external_ringer=audio[1], zen=audio[2])
                return
            time.sleep(.35)
        raise AssertionError(f"{label}: expected silent={silent}, observed {audio}")

    def setup(self):
        for apk in (APK, TEST_APK, FEED_APK):
            self.adb("install", "-r", apk)
        for package in (APP, FEED):
            for permission in ("ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION", "ACCESS_BACKGROUND_LOCATION"):
                self.shell("pm", "grant", package, "android.permission." + permission)
        self.shell("pm", "grant", APP, "android.permission.POST_NOTIFICATIONS")
        self.shell("cmd", "notification", "allow_dnd", APP)
        self.shell("appops", "set", APP, "SCHEDULE_EXACT_ALARM", "allow")
        self.shell("appops", "set", FEED, "android:mock_location", "allow")

    def window(self, starts=-2, minutes=30, strict=False, areas="TN01775,TN00074,TN05353", split="none", ringer="VIBRATE"):
        result = self.shell("am", "instrument", "-w", "-e", "class",
                            "com.tunisianprayertimes.mosque.MosqueDeviceWindowTest",
                            "-e", "startsIn", str(starts), "-e", "minutes", str(minutes),
                            "-e", "strict", str(strict).lower(), "-e", "areas", areas, "-e", "split", split, "-e", "ringer", ringer,
                            APP + ".test/androidx.test.runner.AndroidJUnitRunner")
        if "OK (1 test)" not in result:
            raise AssertionError(result[-2000:])
        _, start, end = self.shell("run-as", APP, "cat", "files/mosque-qa-window.txt").split()
        self.record("window", start=int(start), end=int(end), strict=strict)
        return int(start), int(end)

    def update(self):
        since = self.mark()
        self.adb("install", "-r", APK)
        trigger = self.wait_event("system_schedule_trigger", since, source="package_replaced")
        return int(datetime.fromisoformat(trigger["time"].replace("Z", "+00:00")).timestamp() * 1000)

    def gps(self, enabled):
        self.shell("cmd", "location", "set-location-enabled", str(enabled).lower())
        assert self.shell("cmd", "location", "is-location-enabled") == str(enabled).lower()
        self.record("gps", enabled=enabled)

    def save_log(self, name):
        for f in ("silence.jsonl", "silence.previous.jsonl"):
            # The shell protocol preserves the remote exit status and separates stderr.
            # A missing rotated log must not be stored as a JSON record.
            result = subprocess.run([self.exe, "-s", self.serial, "shell", "-T", "run-as", APP, "cat",
                                     "no_backup/silence-diagnostics/" + f], capture_output=True)
            if result.returncode == 0:
                (self.out / (name + "-" + f)).write_bytes(result.stdout)


def acquire(phone, site, *, starts=-2, minutes=30, strict=False, ringer="VIBRATE"):
    window = phone.window(starts, minutes, strict, ringer=ringer)
    phone.fix(site, -40)
    phone.shell("input keyevent KEYCODE_SLEEP")
    mark = phone.update()
    phone.wait_event("mosque_provider_accepted", mark)
    return mark, window


def enter(phone, site, mark):
    phone.walk(site, list(range(-40, 17, 4)) + [16] * 11)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "visitor seated")


def visit(phone, ringer="VIBRATE"):
    site = "TN01775"
    mark, _ = acquire(phone, site, ringer=ringer)
    phone.sound(False, "original ringer before approaching", baseline=ringer)
    enter(phone, site, mark)
    mark = phone.mark()
    phone.walk(site, [16, 13, 10, 7, 4, 1, -2, -5, -8, -11, -14, -17, -20, -24, -28, -32, -36, -40])
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "visitor outside", baseline=ringer)


def gps_during_visit(phone):
    site = "TN00074"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    mark = phone.mark()
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.sound(True, "still quiet when location is switched off indoors")
    # The whole departure takes place without a single location reading.
    time.sleep(8)
    mark = phone.mark()
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [-75] * 20)
    phone.wait_event("mosque_provider_accepted", mark, timeout=30)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "recovered outdoors after a blind exit")
    mark = phone.mark()
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.sound(True, "scheduled fallback after departure")
    phone.gps(True)


def before_window(phone):
    site = "TN01775"
    phone.gps(False)
    start, _ = phone.window(starts=1, minutes=2)
    phone.sound(False, "GPS off before the silencing period")
    mark = phone.mark()
    phone.wait_event("dnd_rule_write_returned", mark - 500, timeout=max(12, (start - mark) / 1000 + 14),
                     owner="MOSQUE", desired=True)
    phone.sound(True, "actual start alarm while GPS is off")
    mark = phone.mark()
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [12] * 18)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "GPS restored indoors")
    mark = phone.mark()
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    remaining = max(0, (start + 120000 - phone.mark()) / 1000)
    phone.sound(False, "fallback ends at the scheduled cutoff", timeout=remaining + 12)
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [12] * 4)
    phone.sound(False, "restoring GPS after cutoff cannot start a late visit")


def gps_at_door(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    phone.walk(site, [-35, -30, -25, -20, -15, -10, -7, -5, -4])
    phone.wait_event("mosque_decision", mark, state="ENTERING")
    phone.sound(True, "temporary silence on approach")
    mark = phone.mark()
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.sound(True, "GPS disabled before confirmation")
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [16] * 18)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "new indoor evidence after GPS restoration")


def after_window(phone):
    site = "TN00074"
    mark, (_, end) = acquire(phone, site, starts=-1, minutes=4)
    enter(phone, site, mark)
    while phone.mark() < end + 1500:
        phone.fix(site, 16)
        time.sleep(3)
    phone.wait_event("mosque_decision", end - 500, continuing=True)
    phone.sound(True, "confirmed visitor in continuation")
    mark = phone.mark()
    phone.gps(False)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "GPS loss during continuation")
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [16] * 4)
    phone.sound(False, "no reactivation after the final cutoff")


def interrupted_visit(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    for kind in ("process death", "package replacement"):
        mark = phone.mark()
        if kind == "process death":
            pid = int(phone.shell("pidof", "-s", APP))
            phone.shell("run-as", APP, "kill", "-9", str(pid))
        else:
            phone.update()
        # Keep a worshipper seated through the entire native restart. Android can delay
        # service redelivery; stopping mock fixes at a fixed time changes the scenario.
        arrived = False
        until = time.monotonic() + 115
        while time.monotonic() < until:
            phone.fix(site, 16)
            phone.sound(True, "ringer during " + kind, timeout=.8)
            rows = phone.logs()
            arrived = any(r.get("event") == "mosque_decision" and r.get("state") == "VISIT_CONFIRMED" and
                          datetime.fromisoformat(r["time"].replace("Z", "+00:00")).timestamp() * 1000 >= mark
                          for r in rows)
            if arrived:
                break
            time.sleep(2)
        assert arrived, f"No fresh confirmed visit after {kind}"
        phone.wait_event("mosque_recovery", mark, rechecking_visit=True)
        phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
        phone.sound(True, "confirmed after " + kind)
        off = [r for r in phone.logs() if r["event"] == "dnd_rule_write_returned" and
               r.get("owner") == "MOSQUE" and r.get("desired") is False and
               datetime.fromisoformat(r["time"].replace("Z", "+00:00")).timestamp() * 1000 >= mark]
        assert not off, f"rule withdrawn during {kind}"


def measured_exit(phone, pace):
    site = "TN00074"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    start = phone.mark()
    phone.walk(site, [16 - 2 * pace * i for i in range(math.ceil(31 / (2 * pace)) + 1)])
    crossing = start + 16000 / pace
    released = phone.wait_event("dnd_rule_write_returned", int(crossing), owner="MOSQUE", desired=False)
    at = datetime.fromisoformat(released["time"].replace("Z", "+00:00")).timestamp() * 1000
    phone.record("slow_exit", pace=pace, release_after_crossing_s=round((at - crossing) / 1000, 1))
    assert at - crossing < 60_000
    phone.sound(False, "slow walker outside")


def interrupted_approach(phone):
    site = "TN01775"
    acquire(phone, site)
    phone.walk(site, [-40, -36, -32, -28])
    phone.sound(False, "outside before the interruption")
    mark = phone.mark()
    pid = int(phone.shell("pidof", "-s", APP))
    phone.shell("run-as", APP, "kill", "-9", str(pid))
    phone.walk(site, list(range(-26, 17, 3)) + [16] * 43)
    phone.wait_event("mosque_provider_accepted", mark)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "arrival completed after an interrupted approach")
    at = min(t for row in phone.logs() if row["event"] == "mosque_provider_accepted" and
             (t := datetime.fromisoformat(row["time"]).timestamp() * 1000) >= mark)
    phone.record("approach_recovery", provider_after_kill_s=round((at - mark) / 1000, 1))
    mark = phone.mark()
    phone.walk(site, list(range(16, -45, -3)) + [-45] * 4)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "departed before the second interruption")
    mark = phone.mark()
    pid = int(phone.shell("pidof", "-s", APP))
    phone.shell("run-as", APP, "kill", "-9", str(pid))
    phone.walk(site, [-65] * 35)
    phone.sound(False, "restarting outdoors does not restore the former visit")
    assert not any(row["event"] == "dnd_rule_write_returned" and row.get("owner") == "MOSQUE" and
                   row.get("desired") is True and datetime.fromisoformat(row["time"]).timestamp() * 1000 >= mark
                   for row in phone.logs()), "old visit requested silence outdoors"


def background_permission_loss(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    permission = "android.permission.ACCESS_BACKGROUND_LOCATION"
    mark = phone.mark()
    phone.shell("pm", "revoke", APP, permission)
    try:
        phone.wait_event("mosque_decision", mark, timeout=150, state="SCHEDULE_FALLBACK")
        phone.sound(True, "location permission removed during a confirmed visit")
    finally:
        phone.shell("pm", "grant", APP, permission)
    phone.walk(site, [-80] * 86)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "permission restored after leaving the mosque")


def exact_alarm_access_loss(phone):
    site = "TN01775"
    mark, (_, end) = acquire(phone, site, starts=-1, minutes=4)
    enter(phone, site, mark)
    mark = phone.mark()
    try:
        phone.shell("appops", "set", APP, "SCHEDULE_EXACT_ALARM", "ignore")
        status = phone.shell("appops", "get", APP, "SCHEDULE_EXACT_ALARM")
        assert "ignore" in status, status
        # A visitor is still in the hall. Even if Android kills the process and
        # removes its exact alarms, an owned rule must not outlive this prayer
        # without the ability to manage its expiry.
        # Android can remove the app process before it writes a diagnostic. Measure
        # the actual audio state during the seated visit and keep supplying locations.
        released_at = None
        started = time.monotonic()
        for sample in range(12):
            time.sleep(max(0, started + 2 * sample - time.monotonic()))
            phone.fix(site, 16)
            if released_at is None and phone.ringer_and_zen() == ("VIBRATE", "VIBRATE", "ZEN_MODE_OFF"):
                released_at = phone.mark()
        remaining = max(0, (end - phone.mark()) / 1000)
        phone.sound(False, "loss of exact-alarm authority releases the existing rule", timeout=remaining + 25)
        released_at = released_at or phone.mark()
        phone.record("exact_access_release", checked_after_revocation_s=round((released_at-mark)/1000, 1),
                     release_from_cutoff_s=round((released_at-end)/1000, 1))
    finally:
        phone.shell("appops", "set", APP, "SCHEDULE_EXACT_ALARM", "allow")


def cold_fallback_loses_alarm_access(phone):
    mark, (_, end) = acquire(phone, "TN01775", starts=-1, minutes=4)
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.wait_event("mosque_service_destroyed", mark)
    phone.sound(True, "location-off fallback before loss of the parked process")
    pid = int(phone.shell("pidof", "-s", APP))
    phone.shell("run-as", APP, "kill", "-9", str(pid))
    assert not phone.shell(f"pidof {APP} || true"), "expected a cold app before revocation"
    try:
        mark = phone.mark()
        phone.shell("appops", "set", APP, "SCHEDULE_EXACT_ALARM", "ignore")
        assert "ignore" in phone.shell("appops", "get", APP, "SCHEDULE_EXACT_ALARM")
        remaining = max(0, (end - phone.mark()) / 1000)
        phone.sound(False, "cold fallback releases with location and exact alarms unavailable", timeout=remaining + 25)
        observed = phone.mark()
        phone.record("cold_exact_release", after_revocation_s=round((observed-mark)/1000, 1),
                     release_from_cutoff_s=round((observed-end)/1000, 1))
    finally:
        phone.shell("appops", "set", APP, "SCHEDULE_EXACT_ALARM", "allow")
        phone.gps(True)


def pavement(phone):
    site = "TN01775"
    for strict in (False, True):
        mark, _ = acquire(phone, site, strict=strict)
        phone.walk(site, [-36, -31, -26, -21, -16, -11, -8, -5])
        phone.sound(not strict, "pause at the wall")
        phone.walk(site, [-5] * 25)
        phone.sound(False, "pavement pause expires")
        assert not any(r.get("state") == "VISIT_CONFIRMED" for r in phone.logs()
                       if datetime.fromisoformat(r["time"].replace("Z", "+00:00")).timestamp() * 1000 >= mark)


def small_hall(phone):
    site = "TN05353"
    mark, _ = acquire(phone, site)
    phone.walk(site, [3] * 66, radius=31)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "already seated in a small real footprint with 31 m uncertainty")
    mark = phone.mark()
    phone.walk(site, [-35] * 21, radius=5)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "outside the small hall")


def parked_approach(phone):
    site = "TN01775"
    phone.window()
    phone.fix(site, -500)
    phone.shell("input keyevent KEYCODE_SLEEP")
    mark = phone.update()
    phone.wait_event("mosque_geofence_registered", mark)
    phone.walk(site, [-500] * 11)
    phone.wait_event("mosque_service_idle", mark)
    phone.sound(False, "parked outside all wake circles")
    # Approach by vehicle, then get out and walk the last 190 m at 1.5 m/s.
    phone.walk(site, range(-500, -189, 14))
    mark = phone.mark()
    phone.walk(site, range(-190, 18, 3))
    phone.walk(site, [16] * 18)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "arrival from a parked service without opening the app")


def gps_flicker(phone):
    site = "TN00074"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    for _ in range(3):
        phone.gps(False)
        phone.sound(True, "rule kept on during GPS outage")
        phone.gps(True)
        time.sleep(1.2)
    mark = phone.mark()
    phone.feed("on")
    phone.walk(site, [-60] * 20)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "last restored provider can release the rule")


def cold_fallback(phone):
    site = "TN00074"
    mark, _ = acquire(phone, site)
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.sound(True, "GPS-off fallback before update")
    mark = phone.update()
    phone.wait_event("mosque_recovery", mark - 5000, rechecking_fallback=True)
    phone.sound(True, "GPS still off after package update")
    rows = phone.logs()
    recovered = next(r for r in reversed(rows) if r.get("rechecking_fallback") is True)
    assert not any(r["pid"] == recovered["pid"] and r["event"] == "dnd_rule_write_returned" and
                   r.get("owner") == "MOSQUE" and r.get("desired") is False for r in rows)
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [-80] * 19)
    phone.sound(False, "GPS-off recovery releases on new outside readings")


def cold_gps_restored(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.sound(True, "owned fallback before the process dies")
    phone.shell("input keyevent KEYCODE_SLEEP")
    pid = int(phone.shell("pidof", "-s", APP))
    phone.shell("run-as", APP, "kill", "-9", str(pid))
    mark = phone.mark()
    phone.gps(True)
    phone.wait_event("mosque_recovery", mark - 500, timeout=45, rechecking_fallback=True)
    phone.sound(True, "restored location before the first new position")
    phone.feed("on")
    phone.walk(site, [16] * 16)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    assert not any(r["event"] == "dnd_rule_write_returned" and r.get("owner") == "MOSQUE" and
                   r.get("desired") is False and datetime.fromisoformat(r["time"]).timestamp() * 1000 >= mark
                   for r in phone.logs()), "cold GPS restoration withdrew the owned fallback before rechecking the visit"
    phone.walk(site, list(range(16, -45, -3)) + [-45] * 6)
    phone.sound(False, "visitor leaves after cold GPS restoration")


def gps_during_recovery(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    # Keep the new process uncertain until the actual system location switch goes off.
    # A previous reliable indoor fix is available only in the same-boot checkpoint.
    phone.walk(site, [4, 4], radius=150)
    mark = phone.update()
    phone.wait_event("mosque_observation_started", mark, restoring_visit=True)
    phone.fix(site, 4, radius=150)
    phone.sound(True, "existing rule during an uncertain restart")
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, state="SCHEDULE_FALLBACK")
    phone.sound(True, "GPS off during restart verification")
    assert not any(r["event"] == "dnd_rule_write_returned" and r.get("owner") == "MOSQUE" and
                   r.get("desired") is False and datetime.fromisoformat(r["time"]).timestamp() * 1000 >= mark
                   for r in phone.logs()), "restart-to-fallback handoff withdrew DND"
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [-65] * 19)
    phone.sound(False, "outside after restart-to-fallback handoff")


def ambiguous_after_gps_restore(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    phone.gps(False)
    phone.sound(True, "GPS off during the visit")
    mark = phone.mark()
    phone.gps(True)
    phone.feed("on")
    # The network centre stays just outside the wall. Its 85 m circle covers both
    # the hall and the street, so it can prove neither a new arrival nor an exit.
    phone.walk(site, [-2] * 69, radius=85)
    rows = [r for r in phone.logs() if datetime.fromisoformat(r["time"]).timestamp() * 1000 >= mark]
    first = next((r for r in rows if r["event"] == "mosque_fix" and r.get("used") and
                  r.get("accuracy_m") == 85 and r.get("state") == "SCHEDULE_FALLBACK"), None)
    assert first is not None, "no ambiguous network position was accepted during recovery"
    released = phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    elapsed = (datetime.fromisoformat(released["time"]) - datetime.fromisoformat(first["time"])).total_seconds()
    phone.record("ambiguous_recovery", elapsed_s=round(elapsed, 1))
    assert 115 <= elapsed <= 135, elapsed
    phone.sound(False, "ambiguous restored GPS expires at the recovery deadline")


def silent_provider(phone):
    site = "TN01775"
    phone.window()
    # Entering mock mode clears cached positions. The system switch stays on but
    # the accepted native location request receives no fixes until the feed resumes.
    phone.feed("off")
    phone.feed("on")
    mark = phone.update()
    accepted = phone.wait_event("mosque_provider_accepted", mark)
    fallback = phone.wait_event("mosque_decision", mark, timeout=115, state="SCHEDULE_FALLBACK")
    elapsed = (datetime.fromisoformat(fallback["time"]) - datetime.fromisoformat(accepted["time"])).total_seconds()
    phone.record("no_fix_fallback", elapsed_s=round(elapsed, 1))
    assert elapsed >= 85
    phone.sound(True, "accepted provider with no usable position")
    # No geofence near this location. Observe recovery using the provider itself.
    resumed = phone.mark()
    phone.walk(site, [-700] * 89)
    phone.sound(False, "provider resumed well outside")
    release = phone.wait_event("dnd_rule_write_returned", resumed, owner="MOSQUE", desired=False)
    phone.record("outdoor_signal_restored", release_s=round(datetime.fromisoformat(release["time"]).timestamp() - resumed/1000, 1))


def parked_gps_off(phone, settled=False):
    site = "TN01775"
    phone.window()
    phone.fix(site, -700)
    phone.shell("input keyevent KEYCODE_SLEEP")
    mark = phone.update()
    phone.wait_event("mosque_geofence_registered", mark)
    phone.walk(site, [-700] * 11)
    phone.wait_event("mosque_service_idle", mark)
    phone.sound(False, "parked outside before GPS loss")
    if settled:
        # Consume the old acquisition deadline before killing the now-cached process.
        # Only the parked settings check or an actual geofence can recover this case.
        time.sleep(96)
    pid = phone.shell("pidof", "-s", APP)
    if pid:
        phone.shell("run-as", APP, "kill", "-9", str(int(pid)))
    mark = phone.mark()
    phone.gps(False)
    phone.wait_event("mosque_decision", mark, timeout=160, state="SCHEDULE_FALLBACK")
    phone.sound(True, "GPS disabled after the parked process was removed")
    phone.gps(True)
    phone.feed("on")
    phone.walk(site, [-700] * 20)
    phone.sound(False, "parked GPS outage ends outdoors")


def interior_point(rings):
    ring = rings[0]
    west, east = min(x for x, y in ring), max(x for x, y in ring)
    south, north = min(y for x, y in ring), max(y for x, y in ring)
    scale = 111320 * math.cos(math.radians(south))
    best = None
    for i in range(1, 24):
        for j in range(1, 24):
            point = (south + (north - south) * i / 24, west + (east - west) * j / 24)
            if not Transect.contains(ring, point) or any(Transect.contains(h, point) for h in rings[1:]):
                continue
            distances = []
            for outline in rings:
                for a, b in zip(outline, outline[1:]):
                    dx, dy = (b[0] - a[0]) * scale, (b[1] - a[1]) * 110900
                    x, y = (point[1] - a[0]) * scale, (point[0] - a[1]) * 110900
                    t = min(1, max(0, (x * dx + y * dy) / (dx * dx + dy * dy))) if dx or dy else 0
                    distances.append(math.hypot(x - t * dx, y - t * dy))
            choice = (min(distances), point)
            if best is None or choice > best:
                best = choice
    assert best is not None and best[0] > 4, best
    return best[1]


def neighbouring_halls(phone):
    site = "TN02621"
    parts = phone.footprints[site]["coordinates"]
    a, b = [interior_point(part) for part in parts]
    phone.window(areas=site, split=site)
    phone.send_point(*a, 2)
    mark = phone.update()
    phone.at_point(a, 36, 2)
    phone.wait_event("mosque_fix", mark, confirmed_area_id="hall-0")
    phone.sound(True, "first hall")
    # No fixes during the walk between halls, as can happen between balanced updates.
    distance = math.hypot((a[0]-b[0])*110900, (a[1]-b[1])*111320*math.cos(math.radians(a[0])))
    time.sleep(distance / 1.25)
    mark = phone.mark()
    phone.at_point(b, 72, 2)
    phone.wait_event("mosque_fix", mark, confirmed_area_id="hall-1")
    phone.sound(True, "second separately saved hall")
    mark = phone.update()
    phone.at_point(b, 22, 2)
    phone.wait_event("mosque_recovery", mark - 5000, rechecking_visit=True)
    phone.wait_event("mosque_fix", mark, confirmed_area_id="hall-1")
    phone.sound(True, "second hall after update")


def excluded_courtyard(phone):
    site = "TN06160"
    rings = phone.footprints[site]["coordinates"]
    courtyard = interior_point([rings[1]])
    hall = interior_point(rings)
    phone.window(areas=site)
    phone.send_point(*courtyard, 2)
    mark = phone.update()
    phone.at_point(courtyard, 70, 2)
    phone.sound(False, "seated in the excluded courtyard")
    phone.between(courtyard, hall, 2)
    phone.at_point(hall, 48, 2)
    phone.wait_event("mosque_decision", mark, state="VISIT_CONFIRMED")
    phone.sound(True, "entered the protected hall from its courtyard")
    mark = phone.mark()
    phone.between(hall, courtyard, 2)
    phone.at_point(courtyard, 85, 2)
    phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
    phone.sound(False, "returned to the excluded courtyard")


def idle_visit(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    previous = phone.shell("settings get global device_idle_constants")
    previous_device_config = None
    settings = [item for item in previous.split(",")
                if item not in ("", "null") and not item.startswith("min_time_to_alarm=")]
    try:
        # A charging phone and an imminent alarm clock normally keep Android out of
        # deep idle. The short test prayer deliberately has an imminent end alarm.
        # Keep the actual while-idle delivery quotas and location provider in force.
        phone.shell("dumpsys battery unplug")
        phone.shell("settings", "put", "global", "device_idle_constants", ",".join(settings + ["min_time_to_alarm=0"]))
        for _ in range(12):
            if re.search(r"min_time_to_alarm=0(?:ms)?\s", phone.shell("dumpsys deviceidle")):
                break
            time.sleep(.25)
        else:
            # Android 14 also has a DeviceConfig-backed idle controller. The actual
            # deep state before and after departure decides whether the trial is valid.
            previous_device_config = phone.shell("device_config get device_idle min_time_to_alarm")
            phone.shell("device_config put device_idle min_time_to_alarm 0")
            for _ in range(12):
                if re.search(r"min_time_to_alarm=0(?:ms)?\s", phone.shell("dumpsys deviceidle")):
                    break
                time.sleep(.25)
        result = phone.shell("cmd deviceidle force-idle deep")
        idle = phone.shell("cmd deviceidle get deep")
        assert idle == "IDLE", (result, idle)
        phone.record("forced_idle", state=idle)
        mark = phone.mark()
        phone.walk(site, list(range(16, -45, -2)) + [-45] * 8)
        phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
        phone.sound(False, "walk out during forced idle")
        idle = phone.shell("cmd deviceidle get deep")
        assert idle == "IDLE", idle
        phone.record("forced_idle_after_departure", state=idle)
    finally:
        phone.shell("cmd deviceidle unforce")
        if previous_device_config == "null":
            phone.shell("device_config delete device_idle min_time_to_alarm")
        elif previous_device_config is not None:
            phone.shell("device_config", "put", "device_idle", "min_time_to_alarm", previous_device_config)
        if previous == "null":
            phone.shell("settings delete global device_idle_constants")
        else:
            phone.shell("settings", "put", "global", "device_idle_constants", previous)
        phone.shell("dumpsys battery reset")


def independent_dnd(phone):
    site = "TN01775"
    mark, _ = acquire(phone, site)
    enter(phone, site, mark)
    try:
        phone.shell("cmd notification set_dnd priority")
        mark = phone.mark()
        phone.walk(site, list(range(16, -45, -3)) + [-45] * 6)
        phone.wait_event("dnd_rule_write_returned", mark, owner="MOSQUE", desired=False)
        audio = phone.shell("dumpsys audio | sed -n '/^Ringer mode:/,+4p'")
        assert "ZEN_MODE_IMPORTANT_INTERRUPTIONS" in audio, audio
        phone.record("independent_dnd", owner_released=True, zen="PRIORITY")
    finally:
        phone.shell("cmd notification set_dnd all")
    # Zen and the internal/external ringer settle separately. Preserve both observations
    # after the user clears their own mode, without changing the global ringer for them.
    initial = phone.ringer_and_zen()
    time.sleep(10)
    settled = phone.ringer_and_zen()
    assert initial[2] == settled[2] == "ZEN_MODE_OFF", (initial, settled)
    phone.record("external_dnd_removed", zen="OFF", ringer=initial[0],
                 initial_external=initial[1], settled_internal=settled[0], settled_external=settled[1])


CASES = {
    "visit": visit,
    "normal-ringer": lambda phone: visit(phone, "NORMAL"),
    "slow-exit": lambda phone: measured_exit(phone, .30),
    "slow-shuffle": lambda phone: measured_exit(phone, .15),
    "pavement": pavement,
    "small-hall": small_hall,
    "parked-approach": parked_approach,
    "halls": neighbouring_halls,
    "courtyard": excluded_courtyard,
    "gps-window": before_window,
    "gps-door": gps_at_door,
    "gps-visit": gps_during_visit,
    "gps-continuation": after_window,
    "gps-flicker": gps_flicker,
    "parked-gps-off": parked_gps_off,
    "long-park-gps-off": lambda phone: parked_gps_off(phone, settled=True),
    "gps-off-restart": cold_fallback,
    "cold-gps-restored": cold_gps_restored,
    "restart-gps-off": gps_during_recovery,
    "ambiguous-restoration": ambiguous_after_gps_restore,
    "provider-outage": silent_provider,
    "background-permission": background_permission_loss,
    "exact-alarm-access": exact_alarm_access_loss,
    "cold-fallback-alarm-loss": cold_fallback_loses_alarm_access,
    "restart": interrupted_visit,
    "interrupted-approach": interrupted_approach,
    "idle-visit": idle_visit,
    "independent-dnd": independent_dnd,
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--case", choices=CASES, action="append")
    parser.add_argument("--skip-install", action="store_true")
    args = parser.parse_args()
    phone = Phone(args.serial, args.out)
    with APK.open("rb") as apk:
        phone.record("device", model=phone.shell("getprop ro.product.model"),
                     api=phone.shell("getprop ro.build.version.sdk"), build_id=phone.shell("getprop ro.build.id"),
                     apk_sha256=hashlib.file_digest(apk, "sha256").hexdigest())
    if not args.skip_install:
        phone.setup()
    # A simulated trip between countries can make Android send TIMEZONE_CHANGED.
    # Hold the test zone fixed so it cannot masquerade as a location-switch recovery.
    phone.shell("settings put global auto_time_zone 0")
    phone.shell("cmd alarm set-timezone Africa/Tunis")
    failures = []
    try:
        for name in args.case or CASES:
            phone.gps(True)
            phone.feed("on")
            phone.record("start", case=name)
            try:
                CASES[name](phone)
                phone.record("pass", case=name)
            except (AssertionError, RuntimeError, subprocess.TimeoutExpired) as error:
                try:
                    audio = phone.ringer_and_zen()
                except (RuntimeError, subprocess.TimeoutExpired):
                    audio = None
                phone.record("fail", case=name, error=str(error), sound=audio)
                failures.append(name)
            finally:
                phone.save_log(name)
    finally:
        phone.gps(True)
        phone.feed("off")
    if failures:
        raise SystemExit("Failed device cases: " + ", ".join(failures))


if __name__ == "__main__":
    main()
