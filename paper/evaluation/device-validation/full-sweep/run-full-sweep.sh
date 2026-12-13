#!/usr/bin/env bash
# Full 18-screen structural sweep (light + dark) for the four study applications.
#
# The published claim "all 18 screens pass Layer 1" was supported by partial
# captures; this re-runs it with the current instruments so every screen has a
# committed tree per theme, and verify_coverage.py proves each screen was
# actually reached (a sweep that never opens a screen certifies nothing).
#
# Layout: full-sweep/<app>/night<no|yes>/{*.xml,*.png,*-rendered-contrast.json,
# l1.json,coverage.txt}
set -uo pipefail
REPO=/home/x/Escritorio/Code/Simploid
ADB=$HOME/.magec/android-sdk/platform-tools/adb
DV=$REPO/paper/evaluation/device-validation/full-sweep

# label|project|package|values|walk
JOBS=(
  "booking|$REPO/examples/booking|com.example.booking|ReservationForm:New Reservation|shot:00-home;tap-desc:Add new item|expect:Guest name;shot:10-form;tap-desc:Form field: Guest name;type:Ana;key:ime;scroll:down;tap-text:Save|expect:Ana;shot:20-home-saved"
  "inventory|$REPO/examples/inventory|com.example.inventory|ProductForm:New Product|shot:00-home;tap-desc:Add new item|expect:Barcode;shot:10-form;tap-desc:Form field: Name;type:Widget;key:ime;scroll:down;tap-text:Save|expect:Widget;shot:20-home-saved"
  "expenses|$REPO/examples/expenses|com.example.expenses|ExpenseDetail:Groceries|shot:00-home;tap-desc:Add new item|expect:Amount;shot:10-form;tap-desc:Form field: Amount;type:4250;key:ime;tap-desc:Form field: Note;type:Groceries;key:ime;scroll:down;tap-text:Save|expect:Groceries;shot:20-home-saved;tap-text:Groceries|expect:Delete;shot:30-detail;key:back;tap-text:Summary|expect:Monthly total;shot:40-summary;tap-text:Settings|expect:Monthly budget;shot:50-settings"
  "wizardsettings|$REPO/paper/evaluation/device-validation/wizard-settings|com.magec.readinglog|AuthorDetail:Herbert,BookDetail:Dune|shot:00-books;tap-text:Authors|expect:Add new item;shot:10-authors;tap-desc:Add new item|expect:Form field: Name;shot:20-aform;tap-desc:Form field: Name;type:Herbert;key:ime;scroll:down;tap-text:Save|expect:Herbert;shot:30-alist;tap-text:Herbert|expect:Herbert;scroll:down;shot:35-adetail;tap-text:Books|expect:Add new item;shot:40-blist;tap-desc:Add new item|expect:Form field: Title;shot:50-wizard1;tap-desc:Form field: Title;type:Dune;key:ime;tap-desc:Author, dropdown|expect:Herbert;shot:55-author-dropdown;tap-text:Herbert;key:ime;tap-desc:Form field: Page count;type:400;key:ime;tap-text:Next|expect:Reading status;shot:60-wizard2;tap-text:Save|expect:Dune;shot:70-blist-saved;tap-text:Dune|expect:Edit;shot:80-bdetail;key:back;tap-text:Settings|expect:Annual reading goal;shot:90-settings"
  "taskflow|$REPO/examples/taskflow|com.example.taskflow|ProjectDetail:Atlas,TaskDetail:Draft report|shot:00-dashboard;tap-text:Projects|expect:Add new item;shot:10-projects;tap-desc:Add new item|expect:Project name;shot:20-pform;tap-desc:Form field: Project name;type:Atlas;key:ime;scroll:down;tap-text:Save|expect:Atlas;shot:30-plist;tap-text:Atlas|expect:Atlas;scroll:down;shot:40-pdetail;key:back;tap-text:Tasks|expect:Add new item;shot:50-tasks;tap-desc:Add new item|expect:Form field: Title;shot:60-tform;tap-desc:Form field: Title;type:Draft report;key:ime;tap-desc:Project, dropdown|expect:Atlas;shot:65-project-dropdown;tap-text:Atlas;key:ime;scroll:down;tap-text:Save|expect:Draft report;shot:70-tlist;tap-text:Draft report|expect:Draft report;scroll:down;shot:80-tdetail;tap-text:Add comment|expect:New Comment;shot:90-cform;key:back;key:back;tap-text:Settings|expect:Workspace name;shot:95-settings"
)

mkdir -p "$DV"
for job in "${JOBS[@]}"; do
  IFS='|' read -r LABEL DIR PKG VALUES WALK <<< "$job"
  # ONLY="expenses taskflow" re-runs a subset without touching the rest
  if [ -n "${ONLY:-}" ] && [[ " $ONLY " != *" $LABEL "* ]]; then continue; fi
  echo "=== $LABEL"
  APK="$DIR/.android-generated/app/build/outputs/apk/debug/app-debug.apk"
  [ -f "$APK" ] || { echo "  missing APK"; continue; }
  for NIGHT in no yes; do
    OUT="$DV/$LABEL/night$NIGHT"
    rm -rf "$OUT"; mkdir -p "$OUT"
    $ADB shell cmd uimode night "$NIGHT" >/dev/null
    $ADB install -r -g "$APK" >/dev/null 2>&1
    $ADB shell pm clear "$PKG" >/dev/null 2>&1
    sleep 2
    python3 "$REPO/validation/rendered_contrast.py" --package "$PKG" \
      --activity "$PKG/${PKG}.generated.MainActivity" \
      --label "$LABEL" --out "$OUT" --night "$NIGHT" --walk "$WALK" \
      2>&1 | grep -v "Deprecation\|pixels = list"
    for f in "$OUT"/*-night$NIGHT.*; do [ -e "$f" ] && mv "$f" "${f%-night$NIGHT.*}${f##*-night$NIGHT}"; done
    python3 "$REPO/validation/analyze_tree.py" "$OUT" "$OUT/l1.json" --package "$PKG" >/dev/null 2>&1
    python3 "$REPO/validation/verify_coverage.py" "$DIR" "$OUT" --values="$VALUES" > "$OUT/coverage.txt" 2>&1
    echo "  night$NIGHT: $(tail -1 "$OUT/coverage.txt") | $(python3 "$REPO/validation/l1_summary.py" "$OUT/l1.json" 2>/dev/null)"
  done
done
echo "FULL SWEEP DONE"
