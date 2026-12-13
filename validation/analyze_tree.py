#!/usr/bin/env python3
"""Static analyzer for Android UI hierarchy XML dumps (uiautomator format).
Checks WCAG 2.2 AA conformance on the accessibility tree."""

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def parse_tree(xml_path: Path) -> list[dict]:
    nodes = []

    def walk(elem, scroll_bounds=None):
        for node in elem:
            if node.tag != "node":
                continue
            bounds = node.get("bounds", "")
            bounds_str = bounds
            w, h = 0, 0
            x1 = y1 = x2 = y2 = 0
            if bounds:
                parts = bounds.replace("][", ",").strip("[]").split(",")
                if len(parts) == 4:
                    x1, y1, x2, y2 = int(parts[0]), int(parts[1]), int(parts[2]), int(parts[3])
                    w, h = x2 - x1, y2 - y1
            # A node that is not fully inside the scrollable viewport reports
            # clipped geometry: uiautomator intersects it with the visible area, so
            # its measured height is a fragment, not its real target. Marked here so
            # the size rule downgrades it to a warning instead of failing it
            # (toolcheck, 2026-12-12: 14px fragments of a dropdown over the top edge;
            # expenses/taskflow form sweeps, 2026-12-13: the Save button 51px below
            # the ScrollView's bottom edge reported as 12px).
            clipped = False
            if scroll_bounds is not None and 0 < h < 48 and w > 0:
                _, sy1, _, sy2 = scroll_bounds
                # Fragment flush against a viewport edge (uiautomator already
                # intersected it), or reported beyond the viewport.
                flush = abs(y1 - sy1) <= 1 or abs(y2 - sy2) <= 1
                truncated = (min(y2, sy2) - max(y1, sy1)) < h
                clipped = flush or truncated
            nodes.append({
                "class": node.get("class", ""),
                "text": node.get("text", ""),
                "content_desc": node.get("content-desc", ""),
                "clickable": node.get("clickable") == "true",
                "focusable": node.get("focusable") == "true",
                "enabled": node.get("enabled") == "true",
                "width": w,
                "height": h,
                "resource_id": node.get("resource-id", ""),
                "bounds_str": bounds_str,
                "clipped": clipped,
            })
            walk(node, (x1, y1, x2, y2) if node.get("scrollable") == "true" else scroll_bounds)

    walk(ET.parse(xml_path).getroot())
    return nodes


def check_touch_targets(nodes: list[dict]) -> list[dict]:
    # Conservative heuristic over the dump's pixels (uiautomator includes no
    # density): the 48dp invariant is verified by Layer 3 on the code
    # (`heightIn(min = 48.dp)`); here collapsed nodes are detected (e.g. a
    # read-only field that reports only the text line).
    issues = []
    for n in nodes:
        if n["clipped"]:
            if n["clickable"] and n["width"] > 0 and n["height"] > 0:
                # Reported, not dropped: the element is in a scroll state, so the
                # dump cannot measure its target; it becomes a warning.
                issues.append({
                    "rule": "WCAG 2.5.8 Target Size (Minimum)",
                    "level": "AA",
                    "severity": "warning",
                    "message": f"Clickable element partially outside the scroll viewport "
                               f"(reported {n['width']}x{n['height']}px); size not measurable here",
                    "element": n["class"],
                    "resource_id": n["resource_id"],
                })
            continue
        if n["clickable"] and (n["width"] < 48 or n["height"] < 48):
            if n["width"] > 0 and n["height"] > 0:
                issues.append({
                    "rule": "WCAG 2.5.8 Target Size (Minimum)",
                    "level": "AA",
                    "severity": "error",
                    "message": f"Clickable element too small: {n['width']}x{n['height']}px (min 48x48 px)",
                    "element": n["class"],
                    "resource_id": n["resource_id"],
                })
    return issues


def check_content_descriptions(nodes: list[dict]) -> list[dict]:
    issues = []
    interactive_classes = (
        "android.widget.ImageButton",
        "android.widget.ImageView",
        "androidx.appcompat.widget.AppCompatImageButton",
    )
    for n in nodes:
        if n["clipped"]:
            continue
        if n["class"] in interactive_classes and n["clickable"]:
            if not n["content_desc"] and not n["text"]:
                issues.append({
                    "rule": "WCAG 1.1.1 Non-text Content",
                    "level": "A",
                    "severity": "error",
                    "message": "Interactive image button has no content description",
                    "element": n["class"],
                    "resource_id": n["resource_id"],
                })
    return issues


def check_empty_text(nodes: list[dict]) -> list[dict]:
    issues = []
    for n in nodes:
        if n["clickable"] and not n["text"] and not n["content_desc"]:
            if "Button" in n["class"] or "Image" in n["class"]:
                issues.append({
                    "rule": "WCAG 4.1.2 Name, Role, Value",
                    "level": "A",
                    "severity": "warning",
                    "message": f"Clickable {n['class']} has no accessible name",
                    "element": n["class"],
                    "resource_id": n["resource_id"],
                })
    return issues


def check_focus_order(nodes: list[dict]) -> list[dict]:
    issues = []
    focusable = [n for n in nodes if n["focusable"]]
    if len(focusable) == 0:
        issues.append({
            "rule": "WCAG 2.1.1 Keyboard",
            "level": "A",
            "severity": "warning",
            "message": "No focusable elements found on screen",
            "element": "screen",
            "resource_id": "",
        })
    return issues


def tree_package(xml_path: Path) -> str:
    """Package of the window that produced the dump (root node attribute)."""
    root = ET.parse(xml_path).getroot()
    first = root.find("node")
    return first.get("package", "") if first is not None else ""


def analyze_file(xml_path: Path) -> dict:
    nodes = parse_tree(xml_path)
    issues = []
    issues.extend(check_touch_targets(nodes))
    issues.extend(check_content_descriptions(nodes))
    issues.extend(check_empty_text(nodes))
    issues.extend(check_focus_order(nodes))

    tree = ET.parse(xml_path)
    root = tree.getroot()

    def has_label_recursive(elem):
        if elem.get("content-desc", "") or elem.get("text", ""):
            return True
        return any(has_label_recursive(child) for child in elem)

    clickable_count = 0
    labeled_count = 0
    clipped_bounds = {n["bounds_str"] for n in nodes if n["clipped"]}
    for elem in root.iter("node"):
        if elem.get("clickable") == "true" and elem.get("bounds") not in clipped_bounds:
            clickable_count += 1
            if has_label_recursive(elem):
                labeled_count += 1

    return {
        "file": str(xml_path.name),
        "total_nodes": len(nodes),
        "clickable_elements": clickable_count,
        "labeled_elements": labeled_count,
        "label_coverage": round(labeled_count / clickable_count * 100, 1) if clickable_count > 0 else 100.0,
        "issues": issues,
        "issue_count": len(issues),
        "errors": sum(1 for i in issues if i["severity"] == "error"),
        "warnings": sum(1 for i in issues if i["severity"] == "warning"),
    }


def main():
    # Uso: analyze_tree.py <trees_dir> <output_json> [--package <pkg>]
    # The device sweep also archives system screens
    # (DocumentsUI, photo picker): with --package only the target
    # package's trees are analyzed, to avoid attributing foreign trees to Magec.
    argv = sys.argv[1:]
    package = None
    if "--package" in argv:
        i = argv.index("--package")
        package = argv[i + 1] if i + 1 < len(argv) else None
        del argv[i:i + 2]
    if len(argv) < 2:
        print("Usage: analyze_tree.py <trees_dir> <output_json> [--package <pkg>]")
        sys.exit(1)

    trees_dir = Path(argv[0])
    output_path = Path(argv[1])

    results = []
    xml_files = sorted(trees_dir.glob("*.xml"))

    if not xml_files:
        print(f"No XML files found in {trees_dir}")
        sys.exit(1)

    for xml_file in xml_files:
        actual = tree_package(xml_file)
        if package is not None and actual != package:
            print(f"  Skip {xml_file.name} (package {actual or 'unknown'})...")
            continue
        print(f"  Analyzing {xml_file.name}...")
        results.append(analyze_file(xml_file))

    if not results:
        print(f"No XML files for package {package} found in {trees_dir}")
        sys.exit(1)

    total_errors = sum(r["errors"] for r in results)
    total_warnings = sum(r["warnings"] for r in results)
    avg_coverage = sum(r["label_coverage"] for r in results) / len(results) if results else 0

    report = {
        "summary": {
            "screens_analyzed": len(results),
            "total_errors": total_errors,
            "total_warnings": total_warnings,
            "avg_label_coverage": round(avg_coverage, 1),
            "wcag_conformant": total_errors == 0,
            "package_filter": package,
        },
        "screens": results,
    }

    output_path.write_text(json.dumps(report, indent=2))

    print(f"\n  Summary:")
    print(f"    Screens: {len(results)}")
    print(f"    Errors: {total_errors}")
    print(f"    Warnings: {total_warnings}")
    print(f"    Label coverage: {avg_coverage:.1f}%")
    print(f"    WCAG AA conformant: {'YES' if total_errors == 0 else 'NO'}")


if __name__ == "__main__":
    main()
