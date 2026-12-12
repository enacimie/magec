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
    {"key": 111}                                      raw KEYCODE_* event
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
    out = adb(serial, "shell", "dumpsys", "window", check=False)
    for line in out.splitlines():
        if "mCurrentFocus" in line and "Window{" in line:
            return line.strip()
    return ""


def resumed(serial):
    out = adb(serial, "shell", "dumpsys", "activity", "activities", check=False)
    for line in out.splitlines():
        if "topResumedActivity" in line or "ResumedActivity" in line:
            return line.strip()
    return ""


def is_ours(serial, package):
    """Compose popups (dropdowns, menus) steal focus with a bare
    'Pop-Up Window' token: the resumed activity is then the app's."""
    return package in foreground(serial) or package in resumed(serial)


def wait_for_package(serial, package, timeout=60):
    """Poll until the app window actually has focus (cold starts on
    swiftshader can take tens of seconds; fixed sleeps miss them and the
    next tap lands on the launcher)."""
    deadline = time.time() + timeout
    while time.time() < deadline:
        if is_ours(serial, package):
            return True
        time.sleep(1)
    return False


def assert_foreground(serial, package):
    if not is_ours(serial, package):
        raise SystemExit(
            f"IDENTITY FAIL: expected {package}, got: {foreground(serial)} / {resumed(serial)}"
        )


def parse_bounds(s):
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", s or "")
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return ((x1 + x2) // 2, (y1 + y2) // 2)


def dump(serial, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    # Borrar el destino: si sobrevive un dump de otra sesión, `exists()` era
    # cierto antes de extraer nada y se archivaba un árbol obsoleto.
    dest.unlink(missing_ok=True)
    for _ in range(5):
        adb(serial, "shell", "uiautomator", "dump", "/sdcard/ui_dump.xml")
        adb(serial, "pull", "/sdcard/ui_dump.xml", str(dest), check=False)
        if dest.exists():
            break
        time.sleep(1)
    else:
        raise RuntimeError(f"could not dump to {dest}")
    adb(serial, "shell", "rm", "/sdcard/ui_dump.xml")
    return dest


def screenshot(serial, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.unlink(missing_ok=True)
    # Un `pull` puede fallar transitoriamente justo tras `screencap` (fichero
    # aún no visible / hipo del server adb): reintentar en vez de abortar la
    # barrida entera (toolcheck b3, 2026-12-12).
    for _ in range(3):
        adb(serial, "shell", "screencap", "-p", "/sdcard/shot.png")
        adb(serial, "pull", "/sdcard/shot.png", str(dest), check=False)
        if dest.exists() and dest.stat().st_size > 0:
            adb(serial, "shell", "rm", "/sdcard/shot.png", check=False)
            return dest
        time.sleep(1)
    raise RuntimeError(f"could not capture screenshot to {dest}")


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
    wait_for_package(serial, allow_pkg or package, timeout=20)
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
            adb(serial, "shell", "am", "start", "-W", "-n", comp, check=False)
            if wait_for_package(serial, package, timeout=60):
                return
            time.sleep(4)
        raise SystemExit(f"IDENTITY FAIL: {package} never reached focus after launch")
    if "input" in step:
        adb(serial, "shell", "input", "text", step["input"].replace(" ", "%s"))
        time.sleep(0.5)
        return
    if "key" in step:
        adb(serial, "shell", "input", "keyevent", str(int(step["key"])))
        time.sleep(1)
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
    target = None
    for attempt in range(4):
        tmp = outdir / "trees" / "_probe.xml"
        dump(serial, tmp)
        if "tap_text" in step:
            target = find_node(tmp, text=step["tap_text"])
        elif "tap_id" in step:
            target = find_node(tmp, rid=step["tap_id"])
        elif "tap_point" in step:
            target = tuple(step["tap_point"])
        tmp.unlink(missing_ok=True)
        if target is not None or "tap_point" in step:
            break
        # offscreen (long forms): scroll the content area and retry
        adb(serial, "shell", "input", "swipe", "540", "1600", "540", "700", "300")
        time.sleep(1.2)
    if target is None:
        FAILED.append(step)
        print(f"  [!!] NOT FOUND: {step} (continuing)")
        tmp.unlink(missing_ok=True)
        return
    adb(serial, "shell", "input", "tap", str(target[0]), str(target[1]))
    time.sleep(1.0)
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
