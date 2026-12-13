#!/usr/bin/env python3
"""Recompute coverage.txt and l1.json for every captured theme directory.

Coverage and Layer-1 analysis are pure post-processing over the committed trees,
so they can be re-run after the instrument changes without touching a device.

Usage: python3 rerun_checks.py [root]   (default: this directory)
"""
import subprocess
import sys
from pathlib import Path

import yaml

REPO = Path("/home/x/Escritorio/Code/Simploid")
# app label -> (project with app.yaml, package)
PROJECTS = {
    "booking": (REPO / "examples/booking", "com.example.booking"),
    "inventory": (REPO / "examples/inventory", "com.example.inventory"),
    "expenses": (REPO / "examples/expenses", "com.example.expenses"),
    "taskflow": (REPO / "examples/taskflow", "com.example.taskflow"),
    "wizardsettings": (REPO / "paper/evaluation/device-validation/wizard-settings",
                       "com.magec.readinglog"),
}
# record values rendered in detail app bars (scoped so one record cannot
# certify two different detail screens)
VALUES = {
    "expenses": "ExpenseDetail:Groceries",
    "taskflow": "ProjectDetail:Atlas,TaskDetail:Draft report",
    "wizardsettings": "AuthorDetail:Herbert,BookDetail:Dune",
    "booking": "ReservationForm:New Reservation",
    "inventory": "ProductForm:New Product",
}


def main():
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).parent
    for project, (dirpath, pkg) in PROJECTS.items():
        for theme_dir in sorted((root / project).glob("night*")):
            trees = list(theme_dir.glob("*.xml"))
            if not trees:
                continue
            subprocess.run([sys.executable, str(REPO / "validation/analyze_tree.py"),
                            str(theme_dir), str(theme_dir / "l1.json"),
                            "--package", pkg], capture_output=True)
            cmd = [sys.executable, str(REPO / "validation/verify_coverage.py"),
                   str(dirpath), str(theme_dir)]
            if VALUES.get(project):
                cmd.append(f"--values={VALUES[project]}")
            out = subprocess.run(cmd, capture_output=True, text=True)
            (theme_dir / "coverage.txt").write_text(out.stdout + out.stderr)
            print(f"{project}/{theme_dir.name}: {out.stdout.strip().splitlines()[-1]}")


if __name__ == "__main__":
    main()
