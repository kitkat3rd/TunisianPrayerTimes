#!/usr/bin/env bash
set -euo pipefail

rehearsal=com.tunisianprayertimes.tv.github.rehearsal
apk_root=tv-app/app/build/outputs/apk
port=8788
logs="$RUNNER_TEMP/tv-date-logs"
mkdir -p "$logs"

python3 -m http.server "$port" --bind 127.0.0.1 --directory "$RUNNER_TEMP/tv-date-feed" > "$logs/feed.log" 2>&1 &
server_pid=$!
cleanup() {
  adb reverse --remove "tcp:$port" || true
  kill "$server_pid" || true
}
trap cleanup EXIT
curl --fail --silent --show-error --retry 5 --retry-connrefused \
  "http://127.0.0.1:$port/empty/data/official-islamic-dates/v2/1448.json" > /dev/null
adb reverse "tcp:$port" "tcp:$port"

adb install "$apk_root/github/debug/app-github-debug.apk"
adb install -t "$apk_root/androidTest/github/debug/app-github-debug-androidTest.apk"

for stage in sequence restart withdrawn-restart; do
  adb shell am force-stop "$rehearsal"
  adb shell am instrument -w \
    -e class com.tunisianprayertimes.tv.OfficialDateRehearsalTest \
    -e stage "$stage" -e port "$port" \
    "$rehearsal.test/androidx.test.runner.AndroidJUnitRunner" | tee "$logs/$stage.log"
  grep -q '^OK (1 test)' "$logs/$stage.log"
done
