#!/bin/bash
set -e

DEVICE="${1:-emulator-5554}"
PACKAGE="${2:-com.example.booking}"
OUTPUT_DIR="${3:-./validation-results}"
ADB="adb -s $DEVICE"

# --- Identity assertions -------------------------------------------------
# Lesson learned: an earlier version audited whatever was on foreground
# (it once scored the phone's Alarms app). Never trust the dump without
# proving WHO is on screen and THAT the tree speaks the app's language.

assert_foreground() {
    local fg=$($ADB shell dumpsys activity activities 2>/dev/null         | grep -m1 -E "topResumedActivity|ResumedActivity" | tr -d "\r")
    [ -z "$fg" ] && fg=$($ADB shell dumpsys window 2>/dev/null | grep -m1 mCurrentFocus | tr -d "\r")
    case "$fg" in
        *"$PACKAGE"*) echo "  [✓] Foreground is $PACKAGE" ;;
        *) echo "  [✗] IDENTITY FAIL: expected $PACKAGE in foreground, got: $fg" >&2; exit 3 ;;
    esac
}

assert_tree_identity() {
    local tree="$1"
    local strings_xml="${PROJECT_DIR:-.}/.android-generated/app/src/main/res/values/strings.xml"
    [ -f "$strings_xml" ] || { echo "  [!] No generated strings.xml — identity check skipped"; return 0; }
    python3 - "$strings_xml" "$tree" <<'PY'
import sys, re
sx, tree = sys.argv[1], sys.argv[2]
s = open(sx, encoding="utf-8").read()
cands = set(re.findall(r'<string name="(?:screen_[a-z0-9_]+_title|entity_[a-z0-9_]+_label)">([^<]{4,})</string>', s))
if not cands:
    print("  [!] No identity candidates in strings.xml"); sys.exit(0)
hay = " ".join(re.findall(r'text="([^"]*)"', open(tree, encoding="utf-8").read()))
hits = sorted(c for c in cands if c in hay)
print(f"  [{'✓' if hits else '✗'}] Tree identity: {len(hits)}/{len(cands)} known app strings present"
      + (f" e.g. {hits[:3]}" if hits else ""))
sys.exit(0 if hits else 3)
PY
}


mkdir -p "$OUTPUT_DIR/screenshots" "$OUTPUT_DIR/trees"

echo "=== Magec Accessibility Validation ==="
echo "Device: $DEVICE"
echo "Package: $PACKAGE"
echo "Output: $OUTPUT_DIR"
echo ""

echo "[0/8] Launching target app on foreground..."
$ADB shell input keyevent KEYCODE_WAKEUP
$ADB shell wm dismiss-keyguard 2>/dev/null || true
LAUNCHABLE=$($ADB shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER "$PACKAGE" 2>/dev/null | tail -1 | tr -d '\r')
if [ -z "$LAUNCHABLE" ] || [ "$LAUNCHABLE" = "No activity found" ]; then
    echo "  [!] Could not resolve launcher activity for $PACKAGE" >&2
    exit 1
fi
$ADB shell am force-stop "$PACKAGE"
sleep 1
$ADB shell am start -W -n "$LAUNCHABLE" | grep -q "Status: ok" || { echo "  [!] Launch failed" >&2; exit 1; }
sleep 3
echo "  [✓] $LAUNCHABLE in foreground"
assert_foreground

echo "[1/8] Checking accessibility services..."
$ADB shell dumpsys accessibility > "$OUTPUT_DIR/accessibility_services.txt"
TALKBACK=$($ADB shell dumpsys accessibility | grep -c "talkback" || true)
if [ "$TALKBACK" -gt 0 ]; then
    echo "  [✓] TalkBack is active"
else
    echo "  [!] TalkBack is NOT active (enabling...)"
    $ADB shell settings put secure enabled_accessibility_services com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService
    $ADB shell settings put secure accessibility_enabled 1
    sleep 2
fi

echo "[2/8] Dumping UI hierarchy..."
$ADB shell uiautomator dump /sdcard/ui_dump.xml 2>/dev/null
$ADB pull /sdcard/ui_dump.xml "$OUTPUT_DIR/trees/screen_home.xml" 2>/dev/null
assert_foreground
assert_tree_identity "$OUTPUT_DIR/trees/screen_home.xml"
$ADB shell rm /sdcard/ui_dump.xml 2>/dev/null
echo "  [✓] Home screen tree saved"

echo "[3/8] Taking screenshot..."
$ADB shell screencap -p /sdcard/screenshot.png
$ADB pull /sdcard/screenshot.png "$OUTPUT_DIR/screenshots/screen_home.png" 2>/dev/null
$ADB shell rm /sdcard/screenshot.png 2>/dev/null
echo "  [✓] Screenshot saved"

echo "[4/8] Second capture (current state after step 3)..."
$ADB shell uiautomator dump /sdcard/ui_dump.xml 2>/dev/null
$ADB pull /sdcard/ui_dump.xml "$OUTPUT_DIR/trees/screen_form.xml" 2>/dev/null
assert_tree_identity "$OUTPUT_DIR/trees/screen_form.xml"
$ADB shell rm /sdcard/ui_dump.xml 2>/dev/null
$ADB shell screencap -p /sdcard/screenshot.png
$ADB pull /sdcard/screenshot.png "$OUTPUT_DIR/screenshots/screen_form.png" 2>/dev/null
$ADB shell rm /sdcard/screenshot.png 2>/dev/null
echo "  [✓] Form screen captured"

echo "[5/8] Running structural tree analysis (Layer 1)..."
python3 "$(dirname "$0")/analyze_tree.py" "$OUTPUT_DIR/trees" "$OUTPUT_DIR/report.json"

echo "[6/8] Running static source-code conformance (Layer 3)..."
PROJECT_DIR="${PROJECT_DIR:-.}"
GEN_SRC="$PROJECT_DIR/.android-generated"
if [ -d "$GEN_SRC/app/src/main/java" ]; then
    python3 "$(dirname "$0")/static_conformance.py" "$GEN_SRC" ${RUNTIME_SRC:+--capability "$RUNTIME_SRC"} --json "$OUTPUT_DIR/static_report.json"
    echo "  [✓] Static conformance: $(python3 -c "import json;r=json.load(open('$OUTPUT_DIR/static_report.json'));print(len(r['generated']['errors'])+len(r['capability']['errors']))" ) errors"
else
    echo "  [!] No generated sources at $GEN_SRC (run magec build first)" >&2; exit 4
fi

echo "[7/8] Running contrast analysis (WCAG AAA 7:1)..."
python3 "$(dirname "$0")/check_contrast.py" "$PROJECT_DIR" --json "$OUTPUT_DIR/contrast_report.json"

echo "[8/8] Running VLM analysis..."
VLM_MODEL="${VLM_MODEL:-alibaba/qwen3.7-plus}"
SCRIPT_DIR="$(dirname "$0")"
for screenshot in "$OUTPUT_DIR"/screenshots/*.png; do
    [ -f "$screenshot" ] || continue
    base=$(basename "$screenshot" .png)
    tree_file="$OUTPUT_DIR/trees/${base}.xml"
    [ -f "$tree_file" ] || tree_file=""
    bash "$SCRIPT_DIR/vlm_analyze.sh" "$screenshot" "$tree_file" "$OUTPUT_DIR/vlm_${base}.json" "$VLM_MODEL"
done

echo ""
echo "=== Validation Complete ==="
echo "Results: $OUTPUT_DIR/report.json"
echo "Contrast: $OUTPUT_DIR/contrast_report.json"
echo "VLM: $OUTPUT_DIR/vlm_*.json"
echo "Screenshots: $OUTPUT_DIR/screenshots/"
echo "Trees: $OUTPUT_DIR/trees/"
