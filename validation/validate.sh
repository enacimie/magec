#!/bin/bash
set -e

DEVICE="${1:-emulator-5554}"
PACKAGE="${2:-com.example.booking}"
OUTPUT_DIR="${3:-./validation-results}"
ADB="adb -s $DEVICE"

mkdir -p "$OUTPUT_DIR/screenshots" "$OUTPUT_DIR/trees"

echo "=== Simploid Accessibility Validation ==="
echo "Device: $DEVICE"
echo "Package: $PACKAGE"
echo "Output: $OUTPUT_DIR"
echo ""

echo "[1/5] Checking accessibility services..."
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

echo "[2/5] Dumping UI hierarchy..."
$ADB shell uiautomator dump /sdcard/ui_dump.xml 2>/dev/null
$ADB pull /sdcard/ui_dump.xml "$OUTPUT_DIR/trees/screen_home.xml" 2>/dev/null
$ADB shell rm /sdcard/ui_dump.xml 2>/dev/null
echo "  [✓] Home screen tree saved"

echo "[3/5] Taking screenshot..."
$ADB shell screencap -p /sdcard/screenshot.png
$ADB pull /sdcard/screenshot.png "$OUTPUT_DIR/screenshots/screen_home.png" 2>/dev/null
$ADB shell rm /sdcard/screenshot.png 2>/dev/null
echo "  [✓] Screenshot saved"

echo "[4/5] Navigating to form screen..."
$ADB shell input tap 900 1700
sleep 1
$ADB shell uiautomator dump /sdcard/ui_dump.xml 2>/dev/null
$ADB pull /sdcard/ui_dump.xml "$OUTPUT_DIR/trees/screen_form.xml" 2>/dev/null
$ADB shell rm /sdcard/ui_dump.xml 2>/dev/null
$ADB shell screencap -p /sdcard/screenshot.png
$ADB pull /sdcard/screenshot.png "$OUTPUT_DIR/screenshots/screen_form.png" 2>/dev/null
$ADB shell rm /sdcard/screenshot.png 2>/dev/null
echo "  [✓] Form screen captured"

echo "[5/6] Running static analysis..."
python3 "$(dirname "$0")/analyze_tree.py" "$OUTPUT_DIR/trees" "$OUTPUT_DIR/report.json"

echo "[6/6] Running VLM analysis..."
VLM_MODEL="${VLM_MODEL:-alibaba/qwen3-vl-235b-a22b}"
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
echo "VLM: $OUTPUT_DIR/vlm_*.json"
echo "Screenshots: $OUTPUT_DIR/screenshots/"
echo "Trees: $OUTPUT_DIR/trees/"
