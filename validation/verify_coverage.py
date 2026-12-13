#!/usr/bin/env python3
"""Check that a capture set reaches every screen of a specification.

For each dump the app-bar title is read from the accessibility tree (a text node
inside the top-bar band, i.e. the row that also holds the navigation icon), and a
screen counts as reached when one of its titles matches a captured app bar
EXACTLY. Substring matching is deliberately avoided: tab labels appear on every
screen, and a detail label like `name` would otherwise match "Guest name".

Expected titles:
  * list / dashboard / settings: the generated `screen_<snake>_title` resource;
  * form / wizard: that resource plus the literals quoted in the screen `label`
    expression (the generator renders the expression, e.g. "New Reservation");
  * detail: the label is a FIELD name, so the app bar shows the record's value:
    pass those values with --values.

Without this check a sweep can capture the same screen three times and still
report "zero errors", which is evidence about one screen, not about the app.

Usage: python3 verify_coverage.py <project-dir> <trees-dir> [--values a,b,c]
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

import yaml

BOTTOM_BAR_CUT = 2150  # nodes below this are the navigation bar, not the screen


def snake(name: str) -> str:
    return re.sub(r"(?<!^)(?=[A-Z])", "_", name).lower()


def parse_dump(path: Path):
    """Texts visible on the screen body (tab-bar labels excluded).

    A screen is identified by its app-bar title, but the same word also lives in
    the bottom navigation bar of every screen, so the bar is dropped: otherwise a
    single dump of the dashboard would "cover" every tab.
    """
    texts = set()
    root = ET.parse(path).getroot()
    for elem in root.iter("node"):
        b = elem.get("bounds", "")
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if not m:
            continue
        _, y1, _, y2 = map(int, m.groups())
        if y1 >= BOTTOM_BAR_CUT:
            continue
        for attr in ("text", "content-desc"):
            v = (elem.get(attr, "") or "").strip()
            if v:
                texts.add(v)
    return texts


def expected_titles(spec, strings, screen, values):
    cands = set()
    m = re.search(rf'<string name="screen_{snake(screen)}_title">(.*?)</string>', strings, re.S)
    if m:
        cands.add(m.group(1).strip())
    label = str((spec["screens"][screen] or {}).get("label") or "")
    cands.update(v.strip('"') for v in re.findall(r'"([^"]+)"', label))
    fields = (spec["screens"][screen] or {}).get("fields") or []
    is_detail = (spec["screens"][screen] or {}).get("type") == "detail"
    if is_detail:
        # `label: name` means the app bar shows the record's value for that field
        cands.update(values)
    elif label and label not in ("", "None") and not re.search(r'"', label) and any(
        label == (f if isinstance(f, str) else f.get("name", "")) for f in fields
    ):
        cands.update(values)
    return {c for c in cands if c}, label


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    values = []
    for a in sys.argv[1:]:
        if a.startswith("--values"):
            values = [v for v in a.split("=", 1)[1].split(",")] if "=" in a else []
    project, trees = Path(args[0]), Path(args[1])
    spec = yaml.safe_load((project / "app.yaml").read_text())
    strings = (project / ".android-generated/app/src/main/res/values/strings.xml").read_text()

    bars = {f.name: parse_dump(f) for f in sorted(trees.glob("*.xml")) if f.suffix == ".xml"}
    seen = {t for titles in bars.values() for t in titles}

    missing = []
    print(f"{project.name}: {len(bars)} dumps, {len(spec['screens'])} screens declared")
    print(f"  distinct screen texts: {len(seen)}")
    for screen in spec["screens"]:
        cands, label = expected_titles(spec, strings, screen, values)
        hits = sorted(n for n, titles in bars.items() if titles & cands)
        status = "OK " if hits else "MISSING"
        if not hits:
            missing.append(screen)
        print(f"  {status} {screen:<16} expected={sorted(cands) or [f'<{label}>']} "
              f"-> {len(hits)} dump(s)" + (f", e.g. {hits[0]}" if hits else ""))
    print("coverage:", "complete" if not missing else f"INCOMPLETE ({', '.join(missing)})")
    return 0 if not missing else 1


if __name__ == "__main__":
    sys.exit(main())
