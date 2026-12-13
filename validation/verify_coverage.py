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
BAND_TOP, BAND_BOTTOM = 240, 470  # app-bar band on the 1080x2400 test device


def snake(name: str) -> str:
    return re.sub(r"(?<!^)(?=[A-Z])", "_", name).lower()


def parse_dump(path: Path):
    """Return (body texts with the tab bar removed, app-bar titles).

    A screen is identified by its app-bar title, but the same word also lives in
    the bottom navigation bar of every screen, so that bar is dropped: otherwise a
    single dump of the dashboard would "cover" every tab. Detail screens are
    matched against the app bar only, because their title is a record value and
    the same value is also visible in the body of the list screen.
    """
    texts, bar = set(), set()
    root = ET.parse(path).getroot()
    for elem in root.iter("node"):
        b = elem.get("bounds", "")
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", b)
        if not m:
            continue
        _, y1, _, y2 = map(int, m.groups())
        if y1 >= BAND_TOP and y2 <= BAND_BOTTOM:
            head = (elem.get("text", "") or "").strip()
            if head:
                bar.add(head)
        if y1 >= BOTTOM_BAR_CUT:
            continue
        for attr in ("text", "content-desc"):
            v = (elem.get(attr, "") or "").strip()
            if v:
                texts.add(v)
    return texts, bar


def titles_for(screen, value_map):
    """Record values that a detail app bar may show. Entries can be scoped to one
    screen (`TaskDetail:Draft report`) or given globally; unscoped values would
    otherwise let one record certify two different detail screens."""
    return value_map.get(screen, []) + value_map.get("*", [])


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
        cands.update(titles_for(screen, values))
    elif label and label not in ("", "None") and not re.search(r'"', label) and any(
        label == (f if isinstance(f, str) else f.get("name", "")) for f in fields
    ):
        cands.update(titles_for(screen, values))
    return {c for c in cands if c}, label


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    values = {}
    for a in sys.argv[1:]:
        if a.startswith("--values") and "=" in a:
            for item in a.split("=", 1)[1].split(","):
                item = item.strip()
                if not item:
                    continue
                screen, sep, val = item.partition(":")
                if sep:
                    values.setdefault(screen, []).append(val)
                else:
                    values.setdefault("*", []).append(item)
    project, trees = Path(args[0]), Path(args[1])
    spec = yaml.safe_load((project / "app.yaml").read_text())
    strings = (project / ".android-generated/app/src/main/res/values/strings.xml").read_text()

    parsed = {f.name: parse_dump(f) for f in sorted(trees.glob("*.xml")) if f.suffix == ".xml"}
    bars = {k: v[0] for k, v in parsed.items()}
    bars_top = {k: v[1] for k, v in parsed.items()}
    detail_screens = {n for n, d in spec["screens"].items() if (d or {}).get("type") == "detail"}
    seen = {t for titles in bars.values() for t in titles}

    missing = []
    print(f"{project.name}: {len(bars)} dumps, {len(spec['screens'])} screens declared")
    print(f"  distinct screen texts: {len(seen)}")
    for screen in spec["screens"]:
        cands, label = expected_titles(spec, strings, screen, values)
        pool = bars_top if screen in detail_screens else bars
        hits = sorted(n for n, titles in pool.items() if titles & cands)
        status = "OK " if hits else "MISSING"
        if not hits:
            missing.append(screen)
        print(f"  {status} {screen:<16} via={'app bar' if screen in detail_screens else 'body   '} "
              f"expected={sorted(cands) or [f'<{label}>']} "
              f"-> {len(hits)} dump(s)" + (f", e.g. {hits[0]}" if hits else ""))
    print("coverage:", "complete" if not missing else f"INCOMPLETE ({', '.join(missing)})")
    return 0 if not missing else 1


if __name__ == "__main__":
    sys.exit(main())
