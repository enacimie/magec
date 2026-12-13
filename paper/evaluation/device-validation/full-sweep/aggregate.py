#!/usr/bin/env python3
"""Aggregate the committed sweep evidence into the numbers cited by the paper.

Reads every rendered-contrast JSON under device-validation (full-sweep per app and
theme, plus the agent-fix fixture) and every l1.json next to it, and prints the
totals: captures, screens, text pairs with their minimum ratio, graphic pairs,
pairs below threshold, Layer-1 errors/warnings, and label coverage.

Usage: python3 aggregate.py
"""
import json
from pathlib import Path

ROOT = Path("/home/x/Escritorio/Code/Simploid/paper/evaluation/device-validation")
SOURCES = [ROOT / "full-sweep", ROOT / "dark-mode"]


def main():
    runs = 0
    captures = 0
    unreadable = 0
    foreign = 0
    text_pairs = []
    gfx_pairs = []
    below = 0
    l1_errors = 0
    l1_warnings = 0
    coverages = []
    lines = []
    for base in SOURCES:
        if not base.exists():
            continue
        for rep in sorted(base.rglob("*-rendered-contrast.json")):
            j = json.loads(rep.read_text())
            for run in j["runs"]:
                runs += 1
                for scr in run["screens"]:
                    if not scr.get("ours", True) or scr.get("unreadable"):
                        unreadable += 1
                        continue
                    captures += 1
                    for m in scr["pairs"]:
                        (text_pairs if m["kind"] == "text" else gfx_pairs).append(m["ratio"])
                        if m["ratio"] < m["threshold"]:
                            below += 1
                foreign += run.get("foreign_foreground", 0)
            l1 = rep.parent / "l1.json"
            if l1.exists():
                summ = json.loads(l1.read_text())["summary"]
                l1_errors += summ["total_errors"]
                l1_warnings += summ["total_warnings"]
                coverages.append(summ["avg_label_coverage"])
            lines.append(
                f"{rep.parent.name:<14} {j['label']:<14} screens={len(run['screens'])} "
                f"text={len([m for s in run['screens'] for m in s['pairs'] if m['kind'] == 'text'])}"
            )
    print("\n".join(lines))
    print(f"\nruns={runs} captures={captures} unreadable={unreadable} foreign={foreign}")
    if text_pairs:
        print(f"text pairs={len(text_pairs)} min={min(text_pairs):.4f} "
              f"below7={sum(1 for r in text_pairs if r < 7.0)}")
    if gfx_pairs:
        print(f"graphic pairs={len(gfx_pairs)} min={min(gfx_pairs):.4f} "
              f"below3={sum(1 for r in gfx_pairs if r < 3.0)}")
    print(f"pairs below own threshold={below}")
    print(f"L1 errors={l1_errors} warnings={l1_warnings} "
          f"min label coverage={min(coverages) if coverages else None}")


if __name__ == "__main__":
    main()
