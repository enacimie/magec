#!/usr/bin/env python3
"""Rendered-contrast sweep for a Magec APK on a running device/emulator.

The static checker (check_contrast.py) validates the palette the runtime
computes. This script closes the gap the reviewers pointed at: it measures the
contrast of the colors that are ACTUALLY ON SCREEN, by locating interactive
and text nodes in the uiautomator tree, sampling their rendered pixels, and
computing the WCAG ratio between the dominant background and the dominant
foreground of each node.

Usage:
  python3 rendered_contrast.py --package com.magec.agentfixe2e \
      --label agent-fix-e2e --out ... --night no,yes --walk "shot:00;tap-text:Save|expect:Home"

The walk language (";"-separated steps; args may contain commas) supports:
  tap-desc:<desc>[|expect:<t>]  tap the clickable anchor of a node matching
                                content-desc; retry while <t> is absent
  tap-text:<text>[|expect:<t>]  same, matching by visible text
  scroll:down|up           swipe inside the content area (below-fold controls)
  key:back                 send KEYCODE_BACK
  key:ime                  close the soft keyboard (avoids clipped bottom edge)
  shot:<name>              capture screenshot + tree under <name>
"""
import argparse
import collections
import json
import re
import subprocess
import sys
import time
from pathlib import Path

ADB = str(Path.home() / ".magec/android-sdk/platform-tools/adb")


def adb(*args, binary=False):
    out = subprocess.run([ADB, *args], capture_output=True)
    if out.returncode != 0:
        sys.exit(f"adb {' '.join(args)} failed: {out.stderr[:200]}")
    return out.stdout


def lin(c: float) -> float:
    c /= 255.0
    return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4


def lum(rgb) -> float:
    r, g, b = rgb
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)


def ratio(a, b) -> float:
    l1, l2 = lum(a), lum(b)
    return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)


def clickable_anchor(parent_map, elem):
    """Nearest clickable node at or above elem: the icon inside a button gets the
    button's hit box, which is what a finger actually presses."""
    cur = elem
    while cur is not None:
        if cur.get("clickable") == "true":
            return cur
        cur = parent_map.get(cur)
    return elem


def nodes_from_tree(tree_xml: str):
    """Parsed nodes with the clickable anchor resolved (icon -> button)."""
    import xml.etree.ElementTree as ET
    root = ET.fromstring(tree_xml)
    parent = {c: q for q in root.iter() for c in q}
    out = []
    for elem in root.iter("node"):
        b = elem.get("bounds", "")
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if not m:
            continue
        anchor = clickable_anchor(parent, elem)
        ab = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", anchor.get("bounds", ""))
        out.append({
            "class": elem.get("class", ""),
            "desc": elem.get("content-desc", ""),
            "text": elem.get("text", ""),
            "clickable": elem.get("clickable") == "true",
            "bounds": tuple(int(v) for v in (ab.groups() if ab else m.groups())),
        })
    return out


def nodes(tree_xml: str):
    for raw in re.findall(r"<node[^>]*/>", tree_xml):
        def attr(name):
            m = re.search(rf'{name}="([^"]*)"', raw)
            return m.group(1) if m else ""
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', raw)
        if not b:
            continue
        yield {
            "class": attr("class"),
            "desc": attr("content-desc"),
            "text": attr("text"),
            "clickable": attr("clickable") == "true",
            "bounds": tuple(int(x) for x in b.groups()),
        }


def center(bounds):
    return ((bounds[0] + bounds[2]) // 2, (bounds[1] + bounds[3]) // 2)


def sample_pair(image, bounds):
    """Dominant background + dominant foreground (text/icon) of a node."""
    x0, y0, x1, y1 = bounds
    crop = image.crop((x0, y0, max(x0 + 1, x1), max(y0 + 1, y1)))
    pixels = list(crop.getdata())
    if not pixels:
        return None
    counts = collections.Counter(pixels)
    bg, _ = counts.most_common(1)[0]
    fg, best = None, 0.0
    for color, n in counts.most_common(24):
        if color == bg:
            continue
        r = ratio(color, bg)
        # ignore anti-aliasing halos (close to bg) and noise (<0.4% coverage)
        if r < 1.6 or n < max(8, len(pixels) * 0.004):
            continue
        if r > best or fg is None:
            fg, best = color, r
        if best > 1.0:
            # keep scanning a few candidates but prefer the strongest real one
            pass
    if fg is None:
        return None
    return {"bg": "#%02X%02X%02X" % bg, "fg": "#%02X%02X%02X" % fg, "ratio": round(ratio(fg, bg), 4)}


def readable_dump(remote="/sdcard/c.xml", tries=6):
    """Return a usable uiautomator dump.

    While a modal popup is animating, uiautomator answers with a placeholder tree
    ("Content is loading") or with almost no nodes. Treating that as the screen
    made walks abandon their path: the expectation failed, the app restarted, and
    the remaining captures measured the start screen. Retry until the dump is real.
    """
    for _ in range(tries):
        subprocess.run([ADB, "shell", "uiautomator", "dump", remote], capture_output=True)
        tree = adb("shell", "cat", remote).decode("utf-8", "replace")
        if "Content is loading" not in tree and tree.count("<node") >= 3:
            return tree
        time.sleep(1.2)
    return tree


def foreground_package(tree_xml: str) -> str:
    """Package of the root window in the dump.

    Testing whether the target package merely APPEARS in the tree is not enough: a
    previous app can still be listed while another one owns the screen, so the
    capture would measure the wrong application while looking valid.
    """
    import xml.etree.ElementTree as ET
    try:
        root = ET.fromstring(tree_xml)
    except ET.ParseError:
        return ""
    first = root.find("node")
    return first.get("package", "") if first is not None else ""


def current_tree():
    return readable_dump("/sdcard/c.xml")


def dismiss_anr():
    """If the system reported a hung process, press 'Wait' and keep going.

    Recording an audit while a system dialog owns the screen measures the
    dialog, not the app; that would be fabricated evidence, so it is detected
    and cleared rather than reported.
    """
    tree = current_tree()
    if "isn\u2019t responding" in tree or "isn't responding" in tree:
        for n in nodes(tree):
            if n["text"] in ("Wait", "Espera", "esperar"):
                cx, cy = center(n["bounds"])
                adb("shell", "input", "tap", str(cx), str(cy))
                time.sleep(4)
                return True
    return False


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--package", required=True)
    ap.add_argument("--activity", default=None)
    ap.add_argument("--label", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--night", default="no,yes")
    ap.add_argument("--walk", default="shot:00-start")
    args = ap.parse_args()

    from PIL import Image
    import io

    outdir = Path(args.out)
    outdir.mkdir(parents=True, exist_ok=True)
    steps = [x for x in args.walk.split(";") if x.strip()]

    def relaunch():
        adb("shell", "am", "force-stop", args.package)
        time.sleep(1)
        if args.activity:
            adb("shell", "am", "start", "-n", args.activity)
        else:
            adb("shell", "monkey", "-p", args.package, "-c",
                "android.intent.category.LAUNCHER", "1")
        time.sleep(5)

    report = {"package": args.package, "label": args.label, "runs": []}

    for night in args.night.split(","):
        adb("shell", "cmd", "uimode", "night", night)
        time.sleep(1.5)
        relaunch()
        time.sleep(1)
        for _ in range(3):
            if not dismiss_anr():
                break
        run = {"night": night, "screens": [], "foreign_foreground": 0}
        for step in steps:
            kind, _, arg = step.partition(":")
            if kind == "key" and arg == "ime":
                # A focused field opens the IME, which clips the last controls at
                # the bottom edge; the tree then reports a 12-44px target that is a
                # viewport artifact, not a generated size. Close it only if it is
                # actually shown: an unconditional BACK press navigates away and
                # the next capture would measure another app.
                shown = b"mInputShown=true" in adb("shell", "dumpsys", "input_method")
                if shown:
                    adb("shell", "input", "keyevent", "KEYCODE_BACK")
                    time.sleep(1.2)
            elif kind == "key" and arg == "back":
                adb("shell", "input", "keyevent", "KEYCODE_BACK")
                time.sleep(1.5)
            elif kind == "type":
                # `adb shell input text "a b"` reaches the device shell split into two
                # arguments, silently typing only the first word. The documented
                # placeholder for a space is %s.
                adb("shell", "input", "text", arg.replace("^", " ").replace(" ", "%s"))
                time.sleep(1)
            elif kind in ("tap-desc", "tap-text"):
                want, _, expect = arg.partition("|expect:")
                for attempt in range(3):
                    tree = readable_dump("/sdcard/w.xml")
                    matches = [n for n in nodes_from_tree(tree)
                               if ((kind == "tap-desc" and want in n["desc"])
                                   or (kind == "tap-text" and n["text"] == want))
                               and (n["bounds"][2] - n["bounds"][0]) > 0
                               and (n["bounds"][3] - n["bounds"][1]) > 0]
                    # A node that is not laid out yet reports zero bounds; tapping
                    # its "center" would hit (0,0). Prefer the largest real match.
                    target = max(matches, key=lambda n: (n["bounds"][2] - n["bounds"][0])
                                 * (n["bounds"][3] - n["bounds"][1]), default=None)
                    if target is None and attempt < 2:
                        # The element may be below the fold or not laid out yet.
                        adb("shell", "input", "swipe", "540", "600", "540", "1700", "300")
                        time.sleep(1.5)
                    if target is None:
                        if attempt == 2:
                            run.setdefault("missed", []).append(step)
                            # A missing target means the app is not where the walk
                            # thinks it is. Continuing would measure a confused
                            # state; restart and let the next steps re-converge.
                            relaunch()
                        continue
                    cx, cy = center(target["bounds"])
                    adb("shell", "input", "tap", str(cx), str(cy))
                    time.sleep(2.5)
                    if not expect:
                        break
                    after = readable_dump("/sdcard/w2.xml")
                    if expect in after:
                        break
                    # The tap had no effect (focus, animation, wrong hit box).
                    # Retrying is honest; recording the state as visited is not.
                    # Record what WAS on screen so a walk that needs fixing can be
                    # diagnosed from the artifact instead of from another re-run.
                    run.setdefault("diagnostics", []).append({
                        "step": step,
                        "attempt": attempt,
                        "app_bar": [n["text"] for n in nodes_from_tree(after)
                                   if n["text"] and 240 <= n["bounds"][1] <= 470][:6],
                        "nodes": after.count("<node"),
                    })
                    run.setdefault("retried", []).append(step)
                    if attempt == 2:
                        run.setdefault("missed", []).append(step)
                        relaunch()
            elif kind == "scroll":
                if arg == "down":
                    adb("shell", "input", "swipe", "540", "1700", "540", "600", "350")
                else:
                    adb("shell", "input", "swipe", "540", "600", "540", "1700", "350")
                time.sleep(1.5)
            elif kind == "shot":
                png = adb("exec-out", "screencap", "-p", binary=True)
                image = Image.open(io.BytesIO(png)).convert("RGB")
                shot = f"{args.label}-{arg}-night{night}"
                image.save(outdir / f"{shot}.png")
                tree = readable_dump("/sdcard/s.xml")
                ours = foreground_package(tree) == args.package
                if not ours:
                    dismiss_anr()
                    tree = readable_dump("/sdcard/s.xml")
                    ours = foreground_package(tree) == args.package
                (outdir / f"{shot}.xml").write_text(tree)
                if tree.count("<node") < 3:
                    run["screens"].append({"name": arg, "ours": ours, "unreadable": True,
                                           "nodes_sampled": 0, "pairs_below_7": 0, "pairs": []})
                    continue
                if not ours:
                    run["foreign_foreground"] += 1
                    run["screens"].append({"name": arg, "ours": False, "nodes_sampled": 0,
                                           "pairs_below_7": 0, "pairs": []})
                    continue
                measured = []
                for n in nodes(tree):
                    if not (n["clickable"] or n["text"] or n["desc"]):
                        continue
                    pair = sample_pair(image, n["bounds"])
                    if pair is None:
                        continue
                    # A node that exposes words is a text pair and owes 7:1;
                    # a clickable node with no label (or a bare view) is a
                    # graphic/boundary and owes the 3:1 of WCAG 1.4.11.
                    is_text = bool(n["text"] or n["desc"])
                    measured.append({
                        "class": n["class"], "desc": n["desc"], "text": n["text"],
                        "kind": "text" if is_text else "graphic",
                        "threshold": 7.0 if is_text else 3.0,
                        "bounds": list(n["bounds"]), **pair,
                    })
                below = [m for m in measured if m["ratio"] < m["threshold"]]
                run["screens"].append({
                    "name": arg, "ours": True, "nodes_sampled": len(measured),
                    "pairs_below_7": len(below), "pairs": measured,
                })
        report["runs"].append(run)

    (outdir / f"{args.label}-rendered-contrast.json").write_text(json.dumps(report, indent=2))
    for run in report["runs"]:
        tot = sum(s["nodes_sampled"] for s in run["screens"])
        text = [m for s in run["screens"] for m in s["pairs"] if m["kind"] == "text"]
        gfx = [m for s in run["screens"] for m in s["pairs"] if m["kind"] == "graphic"]
        bad = sum(s["pairs_below_7"] for s in run["screens"])
        print(f"night={run['night']} screens={len(run['screens'])} nodes={tot} "
              f"(text={len(text)} min={min((m['ratio'] for m in text), default=None)}, "
              f"graphic={len(gfx)} min={min((m['ratio'] for m in gfx), default=None)}) "
              f"belowThreshold={bad} foreignForeground={run['foreign_foreground']}")
        for s in run["screens"]:
            if s["pairs_below_7"]:
                for m in s["pairs"]:
                    if m["ratio"] < m["threshold"]:
                        print("   ", s["name"], m["class"], (m["desc"] or m["text"])[:28],
                              m["bg"], m["fg"], m["ratio"])


if __name__ == "__main__":
    main()
