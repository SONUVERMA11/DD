#!/usr/bin/env bash
# Smoke test on an Android emulator: install, launch, search, add a magnet, visit every tab, check for crashes.
# Leaves screenshots, UI text dumps and logcat in emulator-results/.
set -u
OUT=emulator-results
mkdir -p "$OUT"
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.sonu.dd.debug
ACT=com.sonu.dd.MainActivity
FAIL=0

shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
uitext() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/$1.xml" >/dev/null 2>&1
  grep -o 'text="[^"]*"' "$OUT/$1.xml" | sed 's/text="//;s/"$//' | grep -v '^$' > "$OUT/$1.txt" || true
}
alive() { adb shell pidof "$PKG" >/dev/null 2>&1; }
# Tap the centre of the first node whose text equals $2 in dump $1. Returns 1 when not found.
tap_text() {
  local b
  b=$(grep -o "text=\"$2\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$OUT/$1.xml" | head -n1 | grep -o 'bounds="[^"]*"')
  [ -z "$b" ] && return 1
  read -r X1 Y1 X2 Y2 <<<"$(echo "$b" | grep -o '[0-9]*' | tr '\n' ' ')"
  adb shell input tap $(((X1 + X2) / 2)) $(((Y1 + Y2) / 2))
}

echo "== Device"; adb shell getprop ro.build.version.release; adb shell getprop ro.product.cpu.abi

echo "== Install"
adb install -r -g "$APK" 2>&1 | tee "$OUT/install.txt"
if ! grep -q Success "$OUT/install.txt"; then echo "::error::APK did not install"; exit 1; fi

adb logcat -c
echo "== Launch"
adb shell am start -W -n "$PKG/$ACT" | tee "$OUT/start.txt"
sleep 1; shot 01-splash
sleep 8; shot 02-home; uitext 02-home
alive || { echo "::error::App died after launch"; FAIL=1; }

echo "== Search"
BOUNDS=$(grep -o 'class="android.widget.EditText"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' "$OUT/02-home.xml" | head -n1 | grep -o 'bounds="[^"]*"')
if [ -n "$BOUNDS" ]; then
  read -r X1 Y1 X2 Y2 <<<"$(echo "$BOUNDS" | grep -o '[0-9]*' | tr '\n' ' ')"
  adb shell input tap $(((X1 + X2) / 2)) $(((Y1 + Y2) / 2))
  sleep 1
  adb shell input text "ubuntu"
  sleep 1
  adb shell input keyevent 66
  sleep 4; shot 03-results-early
  sleep 20; shot 04-results; uitext 04-results
  alive || { echo "::error::App died during search"; FAIL=1; }
else
  echo "::warning::Search field not found on home screen"
fi

echo "== Add magnet (Big Buck Bunny, Creative Commons)"
MAGNET='magnet:?xt=urn:btih:dd8255ecdc7ca55fb0bbf81323d87062db1f6d1c&dn=Big+Buck+Bunny&tr=udp%3A%2F%2Fexplodie.org%3A6969&tr=udp%3A%2F%2Ftracker.opentrackr.org%3A1337%2Fannounce&tr=wss%3A%2F%2Ftracker.webtorrent.dev'
adb shell "am start -a android.intent.action.VIEW -d '$MAGNET' -n $PKG/$ACT" | tee -a "$OUT/start.txt"
sleep 10; shot 05-downloads-start; uitext 05-downloads-start
sleep 50; shot 06-downloads-60s; uitext 06-downloads-60s
alive || { echo "::error::App died while downloading"; FAIL=1; }
adb shell dumpsys activity services "$PKG" > "$OUT/services.txt" 2>&1
adb shell ls -la /sdcard/Download/DD > "$OUT/download-dir.txt" 2>&1

echo "== Library tab"
if tap_text 06-downloads-60s Library; then sleep 3; shot 07-library; uitext 07-library; else echo "::warning::Library tab not found"; fi
alive || { echo "::error::App died on Library"; FAIL=1; }

echo "== Settings tab"
if tap_text 06-downloads-60s Settings; then
  sleep 3; shot 08-settings; uitext 08-settings
  # Swipe relative to the real screen size (the emulator may be small).
  read -r W H <<<"$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -n1 | tr x ' ')"
  W=${W:-1080}; H=${H:-1920}
  adb shell input swipe $((W / 2)) $((H * 8 / 10)) $((W / 2)) $((H * 3 / 10)) 400; sleep 2; shot 09-settings-scrolled
  adb shell input swipe $((W / 2)) $((H * 8 / 10)) $((W / 2)) $((H * 3 / 10)) 400; sleep 2; shot 10-settings-scrolled-2
else
  echo "::warning::Settings tab not found"
fi
alive || { echo "::error::App died on Settings"; FAIL=1; }

echo "== Back to Search"
if tap_text 06-downloads-60s Search; then sleep 3; shot 11-home-again; fi

echo "== Logs"
adb logcat -d > "$OUT/logcat.txt"
adb logcat -d -b crash > "$OUT/crash.txt"
grep -E "TorrentEngine|DownloadManager|Aggregator|Search" "$OUT/logcat.txt" | tail -n 200 > "$OUT/app-log.txt" || true
if grep -q "$PKG" "$OUT/crash.txt" || grep -A20 "FATAL EXCEPTION" "$OUT/logcat.txt" | grep -q "$PKG"; then
  echo "::error::Crash found - see crash.txt"
  grep -A40 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -n 80
  FAIL=1
fi

echo "== Summary"
echo "--- home"; head -n 30 "$OUT/02-home.txt" 2>/dev/null
echo "--- results"; head -n 60 "$OUT/04-results.txt" 2>/dev/null
echo "--- downloads after 60s"; cat "$OUT/06-downloads-60s.txt" 2>/dev/null
echo "--- library"; head -n 20 "$OUT/07-library.txt" 2>/dev/null
echo "--- settings"; head -n 30 "$OUT/08-settings.txt" 2>/dev/null
echo "--- engine log"; tail -n 40 "$OUT/app-log.txt"
exit $FAIL
