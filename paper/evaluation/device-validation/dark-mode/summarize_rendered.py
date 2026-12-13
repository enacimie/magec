#!/usr/bin/env python3
"""Aggregate the rendered-contrast JSON reports into a table.

Usage: python3 summarize_rendered.py [root ...]   (default: this directory)
"""
import json
import sys
from pathlib import Path


def main():
    roots = [Path(a) for a in sys.argv[1:]] or [Path(__file__).parent]
    rows = []
    for root in roots:
        for f in sorted(root.rglob("*-rendered-contrast.json")):
            rep = json.loads(f.read_text())
            for run in rep["runs"]:
                text = [m for s in run["screens"] for m in s["pairs"] if m["kind"] == "text"]
                gfx = [m for s in run["screens"] for m in s["pairs"] if m["kind"] == "graphic"]
                ours = sum(1 for s in run["screens"] if s.get("ours", True))
                rows.append({
                    "app": rep["label"],
                    "theme": run["night"],
                    "screens": ours,
                    "foreign": run.get("foreign_foreground", 0),
                    "text": len(text),
                    "minText": min((m["ratio"] for m in text), default=None),
                    "gfx": len(gfx),
                    "minGfx": min((m["ratio"] for m in gfx), default=None),
                    "below": sum(1 for m in text if m["ratio"] < 7.0)
                            + sum(1 for m in gfx if m["ratio"] < 3.0),
                })
    hdr = ["app", "theme", "screens", "foreign", "text", "minText", "gfx", "minGfx", "below"]
    print(" | ".join(hdr))
    for r in rows:
        print(" | ".join(str(r[h]) for h in hdr))
    total_below = sum(r["below"] for r in rows)
    total_screens = sum(r["screens"] for r in rows)
    total_text = sum(r["text"] for r in rows)
    print(f"\ntotal: {len(rows)} runs, {total_screens} captured screens, "
          f"{total_text} text pairs, {total_below} below threshold, "
          f"{sum(r['foreign'] for r in rows)} foreign-foreground captures")


if __name__ == "__main__":
    main()
