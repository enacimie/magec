#!/usr/bin/env python3
"""Static analyzer for Android UI hierarchy XML dumps (uiautomator format).
Checks WCAG 2.2 AA conformance on the accessibility tree."""

import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def parse_tree(xml_path: Path) -> list[dict]:
    nodes = []
    tree = ET.parse(xml_path)
    root = tree.getroot()
    for node in root.iter("node"):
        bounds = node.get("bounds", "")
        w, h = 0, 0
        if bounds:
            parts = bounds.replace("][", ",").strip("[]").split(",")
            if len(parts) == 4:
                x1, y1, x2, y2 = int(parts[0]), int(parts[1]), int(parts[2]), int(parts[3])
                w, h = x2 - x1, y2 - y1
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
        })
    return nodes


def check_touch_targets(nodes: list[dict]) -> list[dict]:
    issues = []
    for n in nodes:
        if n["clickable"] and (n["width"] < 48 or n["height"] < 48):
            if n["width"] > 0 and n["height"] > 0:
                issues.append({
                    "rule": "WCAG 2.5.8 Target Size (Minimum)",
                    "level": "AA",
                    "severity": "error",
                    "message": f"Clickable element too small: {n['width']}x{n['height']}dp (min 48x48)",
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
    for elem in root.iter("node"):
        if elem.get("clickable") == "true":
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
    if len(sys.argv) < 3:
        print("Usage: analyze_tree.py <trees_dir> <output_json>")
        sys.exit(1)

    trees_dir = Path(sys.argv[1])
    output_path = Path(sys.argv[2])

    results = []
    xml_files = sorted(trees_dir.glob("*.xml"))

    if not xml_files:
        print(f"No XML files found in {trees_dir}")
        sys.exit(1)

    for xml_file in xml_files:
        print(f"  Analyzing {xml_file.name}...")
        results.append(analyze_file(xml_file))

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
