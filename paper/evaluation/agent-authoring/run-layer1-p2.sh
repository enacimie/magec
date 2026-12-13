#!/bin/bash
# Layer-1 structural check on the 8 agent-authored APKs (start screen dump).
set -u
export ANDROID_SDK_ROOT=/home/x/.magec/android-sdk
export ANDROID_HOME=$ANDROID_SDK_ROOT
export PATH="$ANDROID_SDK_ROOT/emulator:$ANDROID_SDK_ROOT/platform-tools:$PATH"
OUT=/home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring/layer1-p2
REPO=/home/x/Escritorio/Code/Simploid
mkdir -p "$OUT"
"$ANDROID_SDK_ROOT/emulator/emulator" -avd magec -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot > "$OUT/emulator.log" 2>&1 &
EMU=$!
echo "emulator pid $EMU"
for i in $(seq 1 36); do [ -n "$(adb devices | sed -n '2p' | grep -w device)" ] && break; sleep 5; done
for i in $(seq 1 60); do
  b=$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')
  [ "$b" = "1" ] && break
  sleep 5
done
echo "boot: $(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')"
[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d "\r")" = "1" ] || { echo "BOOT FAILED, see emulator.log"; tail -5 "$OUT/emulator.log"; exit 1; }
for t in p2-trial-1-recipes p2-trial-2-reading-log p2-trial-3-plant-care p2-trial-4-gym-log \
         p2-ds-trial-1-recipes p2-ds-trial-2-reading-log p2-ds-trial-3-plant-care p2-ds-trial-4-gym-log; do
  apk="$t/.android-generated/app/build/outputs/apk/debug/app-debug.apk"
  pkg=$(grep -m1 '^  id:' "$t/app.yaml" | sed 's/.*: *//; s/"//g')
  echo "=== $t ($pkg)"
  adb install -r -g "$apk" >/dev/null 2>&1 || { echo "install FAIL"; continue; }
  adb shell pm clear "$pkg" >/dev/null 2>&1
  adb shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  sleep 8
  mkdir -p "$OUT/$t"
  adb shell uiautomator dump /sdcard/win.xml >/dev/null 2>&1
  adb pull /sdcard/win.xml "$OUT/$t/tree-00-start.xml" >/dev/null 2>&1
  adb shell input keyevent KEYCODE_HOME >/dev/null 2>&1
  adb shell am force-stop "$pkg" >/dev/null 2>&1
  python3 "$REPO/validation/analyze_tree.py" "$OUT/$t" "$OUT/$t/l1.json" --package "$pkg" >/dev/null 2>&1
  echo "l1: $(python3 -c "import json;d=json.load(open('$OUT/$t/l1.json'));r=d if isinstance(d,list) else d.get('results',d);print(str(r)[:300])" 2>/dev/null || echo 'analyze FAIL')"
done
kill $EMU 2>/dev/null
echo "ALL DONE"
