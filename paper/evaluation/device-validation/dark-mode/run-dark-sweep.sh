#!/usr/bin/env bash
# Rendered-contrast sweep (light + dark) over the study applications and the
# regression fixtures, on the emulator. Evidence for the contrast claim in
# Section 4.3 and for the dark-theme measurement added after review.
#
# For each project: build with the current jar (except the fixture, already
# built), install, clear app data, then walk the screens and measure the
# contrast of the pixels actually on screen (validation/rendered_contrast.py).
set -uo pipefail
REPO=/home/x/Escritorio/Code/Simploid
ADB=$HOME/.magec/android-sdk/platform-tools/adb
LOCK=$REPO/paper/evaluation/agent-authoring/.build-lock
DV=$REPO/paper/evaluation/device-validation

# walk per project: "pkg|project-dir|label|out-subdir|walk"
JOBS=(
  "com.magec.agentfixe2e|$DV/agent-fix-e2e|agentfix|$DV/dark-mode|shot:00-lista,tap-desc:Add new item,shot:10-form,type:AuditRender,key:ime,shot:15-form-filled,tap-text:Save,shot:20-lista-item,tap-desc:AuditRender,shot:30-detail,key:back,tap-text:Panel,shot:40-panel"
  "com.example.booking|$REPO/examples/booking|booking|$DV/dark-mode/booking|shot:00-list,tap-desc:Add new item,shot:10-form,tap-text:Save,shot:20-validation,key:back"
  "com.example.inventory|$REPO/examples/inventory|inventory|$DV/dark-mode/inventory|shot:00-list,tap-desc:Add new item,shot:10-form,tap-text:Save,shot:20-validation,key:back"
  "com.example.expenses|$REPO/examples/expenses|expenses|$DV/dark-mode/expenses|shot:00-start,tap-desc:Add new item,shot:10-form,tap-text:Save,shot:20-validation,key:back"
  "com.example.taskflow|$REPO/examples/taskflow|taskflow|$DV/dark-mode/taskflow|shot:00-dashboard,tap-text:Projects,tap-desc:Add new item,shot:10-pform,type:Atlas,key:ime,type:12,key:ime,tap-text:Save,shot:20-plist,tap-desc:Atlas,shot:30-pdetail,key:back,tap-text:Tasks,key:ime,tap-desc:Add new item,key:ime,shot:40-tform,tap-text:Save,shot:50-tvalidation,key:back,tap-text:Settings,shot:60-settings"
  "com.magec.readinglog|$DV/wizard-settings|wizardsettings|$DV/wizard-settings|shot:00-list,tap-text:Settings,shot:10-settings,tap-text:Authors,shot:20-authors,tap-text:Books,tap-desc:Add new item,shot:30-wizard,type:Dune,key:ime,shot:40-wizard-filled"
CK" -c "timeout 1500 $REPO/dist/magec build" >/tmp/opencode/build-$LABEL.log 2>&1 )
  fi
  APK="$DIR/.android-generated/app/build/outputs/apk/debug/app-debug.apk"
  if [ ! -f "$APK" ]; then echo "  MISSING APK (see /tmp/opencode/build-$LABEL.log)"; continue; fi
  echo "  apk $(stat -c %s "$APK") bytes sha256 $(sha256sum "$APK" | cut -c1-8)"
  $ADB install -r -g "$APK" >/dev/null 2>&1 || { echo "  install failed"; continue; }
  $ADB shell pm clear "$PKG" >/dev/null 2>&1
  sleep 2
  mkdir -p "$OUT"
  python3 "$REPO/validation/rendered_contrast.py" --package "$PKG" \
    --activity "$PKG/${PKG}.generated.MainActivity" \
    --label "$LABEL" --out "$OUT" --night no,yes --walk "$WALK" \
    2>&1 | grep -v "DeprecationWarning\|pixels = list"
done
echo "ALL SWEEPS DONE"
