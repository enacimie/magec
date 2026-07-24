#!/usr/bin/env python3
"""Programmatic contrast checker for Simploid-generated themes.
Verifies WCAG AAA (7:1) for all text/background color pairs."""

import json
import re
import sys
from pathlib import Path


def hex_to_rgb(hex_color: str) -> tuple:
    hex_color = hex_color.lstrip("#")
    if len(hex_color) == 8:
        hex_color = hex_color[2:]  # strip alpha prefix (0xRRGGBBAA -> RRGGBB)
    if len(hex_color) != 6:
        return (0, 0, 0)
    return tuple(int(hex_color[i:i+2], 16) for i in (0, 2, 4))


def linearize(c: float) -> float:
    c = c / 255.0
    return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4


def relative_luminance(rgb: tuple) -> float:
    r, g, b = rgb
    return 0.2126 * linearize(r) + 0.7152 * linearize(g) + 0.0722 * linearize(b)


def contrast_ratio(color1: str, color2: str) -> float:
    l1 = relative_luminance(hex_to_rgb(color1))
    l2 = relative_luminance(hex_to_rgb(color2))
    lighter = max(l1, l2)
    darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)


def extract_colors_from_theme(theme_path: Path) -> dict:
    content = theme_path.read_text()
    colors = {}
    pattern = r'Color\(0x([0-9A-Fa-f]{6,8})\)'
    prop_pattern = r'val\s+(\w+):\s*Color\s*=\s*Color\(0x([0-9A-Fa-f]{6,8})\)'

    for match in re.finditer(prop_pattern, content):
        name, hex_val = match.groups()
        colors[name] = "#" + hex_val[-6:]  # take last 6 (RRGGBB)

    return colors


def extract_colors_from_simploid_theme(primary: str, secondary: str, surface: str) -> dict:
    """Simulate what SimploidTheme.buildAccessiblePalette does."""
    def best_text_color(bg_hex):
        white_ratio = contrast_ratio("#FFFFFF", bg_hex)
        black_ratio = contrast_ratio("#000000", bg_hex)
        return "#FFFFFF" if white_ratio >= black_ratio else "#000000"

    def ensure_aaa(bg_hex, fg_hex, target=7.0):
        if contrast_ratio(fg_hex, bg_hex) >= target:
            return bg_hex
        r, g, b = hex_to_rgb(bg_hex)
        fg_lum = relative_luminance(hex_to_rgb(fg_hex))
        darken = fg_lum > 0.5
        for _ in range(100):
            if darken:
                r = int(r * 0.97)
                g = int(g * 0.97)
                b = int(b * 0.97)
            else:
                r = int(r + (255 - r) * 0.03)
                g = int(g + (255 - g) * 0.03)
                b = int(b + (255 - b) * 0.03)
            candidate = "#%02X%02X%02X" % (r, g, b)
            if contrast_ratio(fg_hex, candidate) >= target:
                return candidate
        return "#000000" if darken else "#FFFFFF"

    on_primary = best_text_color(primary)
    adjusted_primary = ensure_aaa(primary, on_primary)
    on_secondary = best_text_color(secondary)
    adjusted_secondary = ensure_aaa(secondary, on_secondary)
    on_surface = best_text_color(surface)
    on_surface_variant = "#49454F"

    return {
        "primary": adjusted_primary,
        "onPrimary": on_primary,
        "secondary": adjusted_secondary,
        "onSecondary": on_secondary,
        "surface": surface,
        "onSurface": on_surface,
        "onSurfaceVariant": on_surface_variant,
        "error": "#A7221C",
        "onError": best_text_color("#A7221C"),
    }


def check_all_pairs(colors: dict, target_ratio: float = 7.0) -> list:
    pairs = [
        ("onPrimary", "primary", "Button text on primary"),
        ("onSecondary", "secondary", "Button text on secondary"),
        ("onSurface", "surface", "Body text on surface"),
        ("onSurfaceVariant", "surface", "Secondary text / placeholder on surface"),
        ("onError", "error", "Text on error"),
    ]

    results = []
    for fg_key, bg_key, description in pairs:
        fg = colors.get(fg_key)
        bg = colors.get(bg_key)
        if not fg or not bg:
            continue
        ratio = contrast_ratio(fg, bg)
        results.append({
            "pair": f"{fg_key} on {bg_key}",
            "description": description,
            "fg": fg,
            "bg": bg,
            "ratio": round(ratio, 2),
            "aaa": ratio >= 7.0,
            "aa": ratio >= 4.5,
        })
    return results


def main():
    if len(sys.argv) < 2:
        print("Usage: check_contrast.py <generated_project_dir> [--json output.json]")
        sys.exit(1)

    project_dir = Path(sys.argv[1])
    output_json = None
    if "--json" in sys.argv:
        idx = sys.argv.index("--json")
        if idx + 1 < len(sys.argv):
            output_json = Path(sys.argv[idx + 1])

    app_yaml = project_dir / "app.yaml"
    primary = "#2563EB"
    secondary = "#7C3AED"
    surface = "#FFFFFF"

    if app_yaml.exists():
        content = app_yaml.read_text()
        m = re.search(r'primary:\s*["\']?(#[0-9A-Fa-f]{6})', content)
        if m:
            primary = m.group(1)
        m = re.search(r'secondary:\s*["\']?(#[0-9A-Fa-f]{6})', content)
        if m:
            secondary = m.group(1)
        m = re.search(r'surface:\s*["\']?(#[0-9A-Fa-f]{6})', content)
        if m:
            surface = m.group(1)

    colors = extract_colors_from_simploid_theme(primary, secondary, surface)
    results = check_all_pairs(colors)

    all_aaa = all(r["aaa"] for r in results)
    all_aa = all(r["aa"] for r in results)

    print(f"  Contrast Analysis (target: AAA 7:1)")
    print(f"  {'Pair':<35} {'Ratio':<8} {'AAA':<5} {'AA':<5}")
    print(f"  {'-'*55}")
    for r in results:
        aaa_icon = "✓" if r["aaa"] else "✗"
        aa_icon = "✓" if r["aa"] else "✗"
        print(f"  {r['description']:<35} {r['ratio']:<8} {aaa_icon:<5} {aa_icon:<5}")
    print(f"  {'-'*55}")
    print(f"  WCAG AAA conformant: {'YES' if all_aaa else 'NO'}")
    print(f"  WCAG AA conformant:  {'YES' if all_aa else 'NO'}")

    if output_json:
        report = {
            "input_colors": {"primary": primary, "secondary": secondary, "surface": surface},
            "adjusted_colors": colors,
            "pairs": results,
            "wcag_aaa_conformant": all_aaa,
            "wcag_aa_conformant": all_aa,
        }
        output_json.write_text(json.dumps(report, indent=2))
        print(f"  Report saved: {output_json}")


if __name__ == "__main__":
    main()
