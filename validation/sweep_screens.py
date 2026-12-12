#!/usr/bin/env python3
"""Device sweep: walk an app through a scripted route and archive, for every
screen state, the uiautomator tree XML and a screenshot.

The output folders are exactly the shape `analyze_tree.py` consumes:

    <outdir>/trees/*.xml  <outdir>/screenshots/*.png

so a full Layer-1 pass over an app is `sweep_screens.py` + `analyze_tree.py`.

A sweep script is a JSON list of steps. Supported steps (executed in order,
each `dump`/`tap_*`/`back` captures one named screen):

    {"tap_text": "Tareas", "name": "tab_tareas"}      tap node whose text or
                                                      content-desc matches
                                                      (substring, case-insens.)
    {"tap_id": "com.x:id/fab", "name": "..."}         tap by resource-id
    {"tap_point": [x, y], "name": "..."}              raw tap (coords)
    {"back": true, "name": "after_back"}              KEYCODE_BACK
    {"dump": "plain_state"}                           capture current screen
    {"input": "Texto"}                                type into focused field
    {"swipe": [x1, y1, x2, y2]}                       drag (lists)
    {"sleep": 1.5}                                     settle time (seconds)
    {"retry_launch": true}                            force-stop + relaunch app

Any capture step may set "allow_pkg" to assert a different foreground package
(e.g. the system document picker opened by an `image`/`file` field).

Identity is asserted before every dump (foreground package), mirroring the
lesson encoded in validate.sh: never trust a dump without proving who is on
screen.

Usage:
    python3 sweep_screens.py <device-serial> <package> <script.json> <outdir>
"""
import json
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ADB = ["adb", "-s", "{d}"]
FAILED = []


def adb(serial, *args, check=True):
    r = subprocess.run(["adb", "-s", serial, *args],
                       capture_output=True, text=True, timeout=60)
    if check and r.returncode != 0:
        raise RuntimeError(f"adb {args}: {r.stderr.strip() or r.stdout.strip()}")
    return r.stdout


def foreground(serial):
    out = adb(serial, "shell", "dumpsys", "activity", "activities")
    for line in out.splitlines():
        if "ResumedActivity" in line or "mCurrentFocus" in line:
            return line
    return ""


def assert_foreground(serial, package):
    fg = foreground(serial)
    if package not in fg:
        raise SystemExit(f"IDENTITY FAIL: expected {package}, got: {fg}")


def parse_bounds(s):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", s or "")
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return ((x1 + x2) // 2, (y1 + y2) // 2)


def dump(serial, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    for _ in range(5):
        adb(serial, "shell", "uiautomator", "dump", "/sdcard/ui_dump.xml")
        if dest.exists() or adb(serial, "pull", "/sdcard/ui_dump.xml", str(dest)) and dest.exists():
            break
        time.sleep(1)
    else:
        raise RuntimeError(f"could not dump to {dest}")
    adb(serial, "shell", "rm", "/sdcard/ui_dump.xml")
    return dest


def screenshot(serial, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    adb(serial, "shell", "screencap", "-p", "/sdcard/shot.png")
    adb(serial, "pull", "/sdcard/shot.png", str(dest))
    adb(serial, "shell", "rm", "/sdcard/shot.png")


def find_node(xml_path, text=None, rid=None):
    root = ET.parse(xml_path).getroot()
    for node in root.iter("node"):
        if text is not None:
            hay = (node.get("text", "") + " " + node.get("content-desc", "")).lower()
            if text.lower() in hay:
                b = parse_bounds(node.get("bounds"))
                if b:
                    return b
        if rid is not None and node.get("resource-id") == rid:
            b = parse_bounds(node.get("bounds"))
            if b:
                return b
    return None


def capture(serial, package, name, outdir, allow_pkg=None):
    assert_foreground(serial, allow_pkg or package)
    tree = outdir / "trees" / f"{name}.xml"
    shot = outdir / "screenshots" / f"{name}.png"
    dump(serial, tree)
    screenshot(serial, shot)
    print(f"  [OK] {name}")
    return tree


def run_step(serial, package, step, outdir):
    if "sleep" in step:
        time.sleep(float(step["sleep"]))
        return
    if "retry_launch" in step:
        adb(serial, "shell", "am", "force-stop", package)
        time.sleep(1)
        act = adb(serial, "shell", "cmd", "package", "resolve-activity",
                  "--brief", "-c", "android.intent.category.LAUNCHER", package)
        comp = [l for l in act.splitlines() if "/" in l][-1].strip()
        for _ in range(4):  # cold start can exceed AMS attach timeout on swiftshader
            out = adb(serial, "shell", "am", "start", "-W", "-n", comp)
            if "Errors" not in out and "Error:" not in out:
                break
            time.sleep(4)
        time.sleep(3)
        return
    if "input" in step:
        adb(serial, "shell", "input", "text", step["input"].replace(" ", "%s"))
        time.sleep(0.5)
        return
    if "swipe" in step:
        x1, y1, x2, y2 = step["swipe"]
        adb(serial, "shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), "400")
        time.sleep(1.5)
        return
    if "back" in step:
        adb(serial, "shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1.5)
        if "name" in step:
            capture(serial, package, step["name"], outdir, step.get("allow_pkg"))
        return
    if "dump" in step:
        capture(serial, package, step["dump"], outdir, step.get("allow_pkg"))
        return

    # tap_* : locate on a fresh dump, then tap and capture under name
    tmp = outdir / "trees" / "_probe.xml"
    dump(serial, tmp)
    target = None
    if "tap_text" in step:
        target = find_node(tmp, text=step["tap_text"])
    elif "tap_id" in step:
        target = find_node(tmp, rid=step["tap_id"])
    elif "tap_point" in step:
        target = tuple(step["tap_point"])
    if target is None:
        FAILED.append(step)
        print(f"  [!!] NOT FOUND: {step} (continuing)")
        tmp.unlink(missing_ok=True)
        return
    adb(serial, "shell", "input", "tap", str(target[0]), str(target[1]))
    time.sleep(1.8)
    tmp.unlink(missing_ok=True)
    if "name" in step:
        capture(serial, package, step["name"], outdir, step.get("allow_pkg"))


def main():
    if len(sys.argv) != 5:
        print(__doc__)
        sys.exit(2)
    serial, package, script_path, outdir = sys.argv[1:5]
    outdir = Path(outdir)
    steps = json.load(open(script_path))
    adb(serial, "shell", "svc", "power", "stayon", "true")
    adb(serial, "shell", "input", "keyevent", "KEYCODE_WAKEUP")
    adb(serial, "shell", "wm", "dismiss-keyguard")
    print(f"=== sweep {package} on {serial} ({len(steps)} steps) ===")
    for step in steps:
        run_step(serial, package, step, outdir)
    if FAILED:
        print(f"=== {len(FAILED)} steps failed to locate their target ===")
        for s in FAILED:
            print("  ", json.dumps(s, ensure_ascii=False))
        sys.exit(1)
    print("=== sweep complete ===")


if __name__ == "__main__":
    main()
