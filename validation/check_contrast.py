#!/usr/bin/env python3
"""Programmatic contrast checker for Magec-generated themes.

Replicates runtime/magec-runtime-android MagecTheme.buildAccessiblePalette
(both branches) and verifies WCAG AAA (7:1) for every text/background pair
the app renders, separately for the light and the dark theme.

Note on wording: passing here means the generated palette's text pairs all
reach 7:1. It is NOT a full WCAG AAA conformance claim (AAA also covers
non-text contrast, resizing, reflow, etc., which are separate checks).
"""

import json
import re
import sys
from pathlib import Path

TARGET = 7.0


def hex_to_rgb(hex_color: str) -> tuple:
    hex_color = hex_color.lstrip("#")
    if len(hex_color) == 8:
        hex_color = hex_color[2:]  # strip alpha prefix (0xRRGGBBAA -> RRGGBB)
    if len(hex_color) != 6:
        return (0, 0, 0)
    return tuple(int(hex_color[i:i+2], 16) for i in (0, 2, 4))


def to_hex(rgb: tuple) -> str:
    return "#%02X%02X%02X" % tuple(max(0, min(255, int(round(c)))) for c in rgb)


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


def best_text_color(bg_hex: str) -> str:
    white_ratio = contrast_ratio("#FFFFFF", bg_hex)
    black_ratio = contrast_ratio("#000000", bg_hex)
    return "#FFFFFF" if white_ratio >= black_ratio else "#000000"


def _move(bg: str, reference: str, target: float, direction: str,
          against: str | None = None, boundary: float = 3.0) -> str:
    r, g, b = hex_to_rgb(bg)
    for _ in range(600):
        if direction == "darken":
            r, g, b = r * 0.98, g * 0.98, b * 0.98
        else:
            r += (255 - r) * 0.02
            g += (255 - g) * 0.02
            b += (255 - b) * 0.02
        c = to_hex((r, g, b))
        text_ok = contrast_ratio(reference, c) >= target
        boundary_ok = against is None or contrast_ratio(c, against) >= boundary
        if text_ok and boundary_ok:
            return c
    return "#000000" if direction == "darken" else "#FFFFFF"


def accessible_brand(bg: str, surface: str, target: float = TARGET,
                     boundary: float = 3.0) -> tuple:
    """Brand pair (background, text). Mirrors ContrastMath.accessibleBrand: keep
    the brand when it hosts its text at 7:1 AND stays 3:1 from the page
    (WCAG 1.4.11); otherwise push it away from the page color."""
    white = contrast_ratio("#FFFFFF", bg)
    black = contrast_ratio("#000000", bg)
    best = "#FFFFFF" if white >= black else "#000000"
    if max(white, black) >= target and contrast_ratio(bg, surface) >= boundary:
        return bg, best
    if relative_luminance(hex_to_rgb(surface)) > 0.5:
        return _move(bg, "#FFFFFF", target, "darken", surface, boundary), "#FFFFFF"
    return _move(bg, "#000000", target, "lighten", surface, boundary), "#000000"


def brand_text_on_surface(brand: str, surface: str, target: float = TARGET) -> str:
    """Mirrors ContrastMath.brandTextOnSurface: the brand is the TEXT here, so
    the loop reference is the surface."""
    if contrast_ratio(brand, surface) >= target:
        return brand
    if relative_luminance(hex_to_rgb(surface)) > 0.5:
        return _move(brand, surface, target, "darken")
    return _move(brand, surface, target, "lighten")


def light_palette(primary: str, secondary: str, surface: str) -> dict:
    ap, on_primary = accessible_brand(primary, surface)
    asec, on_secondary = accessible_brand(secondary, surface)
    return {
        "primary": ap,
        "onPrimary": on_primary,
        "secondary": asec,
        "onSecondary": on_secondary,
        "surface": surface,
        "onSurface": best_text_color(surface),
        "onSurfaceVariant": "#49454F",
        "error": "#A7221C",
        "onError": best_text_color("#A7221C"),
        "primaryText": brand_text_on_surface(ap, surface),
        "secondaryText": brand_text_on_surface(asec, surface),
        "errorText": brand_text_on_surface("#A7221C", surface),
        "inverseSurface": "#1C1B1F",
        "inverseOnSurface": "#E6E1E5",
    }


DARK_SURFACE = "#1C1B1F"


def dark_palette(primary: str, secondary: str) -> dict:
    surface = DARK_SURFACE
    ap, on_primary = accessible_brand(primary, surface)
    asec, on_secondary = accessible_brand(secondary, surface)
    return {
        "primary": ap,
        "onPrimary": on_primary,
        "secondary": asec,
        "onSecondary": on_secondary,
        "surface": surface,
        "onSurface": "#E6E1E5",
        "onSurfaceVariant": "#CAC4D0",
        "error": "#A7221C",
        "onError": best_text_color("#A7221C"),
        "primaryText": brand_text_on_surface(ap, surface),
        "secondaryText": brand_text_on_surface(asec, surface),
        "errorText": brand_text_on_surface("#A7221C", surface),
        "inverseSurface": "#E6E1E5",
        "inverseOnSurface": "#1C1B1F",
    }


PAIRS = [
    ("onPrimary", "primary", "Button label on primary container"),
    ("onSecondary", "secondary", "Button label on secondary container"),
    ("onSurface", "surface", "Body text on surface"),
    ("onSurfaceVariant", "surface", "Secondary text / placeholder on surface"),
    ("onError", "error", "Text on solid error surface"),
    ("primaryText", "surface", "Brand text / dialog button on surface"),
    ("secondaryText", "surface", "Secondary brand text on surface"),
    ("errorText", "surface", "Validation message on surface"),
    ("inverseOnSurface", "inverseSurface", "Snackbar text on snackbar"),
]


def check_all_pairs(colors: dict, target_ratio: float = TARGET) -> list:
    results = []
    for fg_key, bg_key, description in PAIRS:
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
            "ratio_exact": round(ratio, 4),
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

    themes = {
        "light": light_palette(primary, secondary, surface),
        "dark": dark_palette(primary, secondary),
    }

    report = {
        "input_colors": {"primary": primary, "secondary": secondary, "surface": surface},
        "themes": {},
        "target": "text/background pairs >= 7:1 (contrast criterion only; "
                  "not a full WCAG AAA conformance claim)",
    }
    overall_ok = True
    for theme, colors in themes.items():
        results = check_all_pairs(colors)
        ok = all(r["aaa"] for r in results)
        overall_ok = overall_ok and ok
        worst = min(results, key=lambda r: r["ratio_exact"])
        report["themes"][theme] = {
            "adjusted_colors": colors,
            "pairs": results,
            "all_pairs_ge_7": ok,
            "min_pair": worst["description"],
            "min_ratio": worst["ratio_exact"],
        }
        print(f"  Contrast Analysis ({theme} theme, target: text pairs >= 7:1)")
        print(f"  {'Pair':<35} {'Ratio':<9} {'AAA':<5} {'AA':<5}")
        print(f"  {'-'*57}")
        for r in results:
            aaa_icon = "PASS" if r["aaa"] else "FAIL"
            aa_icon = "PASS" if r["aa"] else "FAIL"
            print(f"  {r['description']:<35} {r['ratio']:<9} {aaa_icon:<5} {aa_icon:<5}")
        print(f"  {'-'*57}")
        print(f"  Text-pair contrast target met: {'YES' if ok else 'NO'} "
              f"(min pair: {worst['description']} {worst['ratio_exact']:.4f}:1)")

    if output_json:
        report["overall_all_pairs_ge_7"] = overall_ok
        output_json.write_text(json.dumps(report, indent=2))
        print(f"  Report saved: {output_json}")


if __name__ == "__main__":
    main()
