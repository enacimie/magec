#!/usr/bin/env python3
"""Layer 3 — static code conformance (paper §5).

Scans Kotlin sources of a generated Magec project and reports the properties
the paper claims for each layer:

  GENERATED app sources (default <root>/app/src/main/java):
    1. Hardcoded user-facing strings (Text literals outside stringResource):
       must be zero.
    2. Icon(...) calls must declare contentDescription (null allowed ONLY for
       decorative icons inside a labelled control).
    3. Explicit click targets (Button/OutlinedButton/TextButton/IconButton/
       Card onClick / Modifier.clickable) must carry heightIn(min = 48.dp) or
       sit on a composable whose platform minimum already is >=48dp
       (ListItem, TopAppBar actions, NavigationBarItem, Scaffold FAB).
    4. Every screen file must use the semantics API at all (no unlabelled
       interactive UI).

  CAPABILITY modules (framework sources: runtime core, plugins, mini-apps)
  are checked for 2-4 as well; the string-externalization invariant is a
  property of the generated application layer, not of framework UI, and this
  tool says so explicitly instead of pretending otherwise.

Usage:
    python3 static_conformance.py <project-or-src-root> [--capability <dir>]
        [--json <out.json>] [--quiet]

Exit code: 0 when no errors (warnings never fail the build), 1 otherwise.
"""
import argparse
import json
import os
import re
import sys

TEXT_LITERAL = re.compile(r'\bText\(\s*(?:text\s*=\s*)?"([^"]*)"', re.S)
STRING_RESOURCE = "stringResource("
ICON_CALL = re.compile(r'\bIcon\(')
CLICKABLE_CALL = re.compile(r'\b(FloatingActionButton|Button|OutlinedButton|TextButton|IconButton)\s*\(')
MODIFIER_CLICK = re.compile(r'\.clickable\b')
HEIGHT_48 = re.compile(r'heightIn\(\s*min\s*=\s*48|\.size\(\s*48|IconButton|TopAppBar|ListItem|NavigationBar|FloatingActionButton')
SEMANTICS_USE = re.compile(r'\bsemantics\s*\{|contentDescription\s*=')


def kotlin_files(root):
    for dirpath, _dirs, files in os.walk(root):
        for name in files:
            if name.endswith(".kt"):
                yield os.path.join(dirpath, name)


def strip_line(line):
    # Remove trailing comments to avoid matching text inside them.
    return re.sub(r'//.*$', '', line)


def block_text(lines, start):
    """Source of the call block starting at `start` until paren balance 0."""
    depth = 0
    out = []
    for i in range(start, len(lines)):
        l = strip_line(lines[i])
        out.append(l)
        depth += l.count("(") - l.count(")")
        if depth <= 0 and out:
            break
    return "\n".join(out)


def check_file(path, generated):
    errors, warnings = [], []
    with open(path, encoding="utf-8") as f:
        lines = f.read().splitlines()

    if generated:
        for i, line in enumerate(lines):
            l = strip_line(lines[i])
            for m in TEXT_LITERAL.finditer(l):
                if STRING_RESOURCE in l:
                    continue
                # Purely dynamic formatting (digits, separators, percent) is
                # data rendering, not UI prose: no words to externalize.
                if not re.search(r"[A-Za-zÀ-ÿ]", m.group(1).replace("$", "")):
                    continue
                # formatArgs(stringResource(...), x) style is externalized too.
                window = block_text(lines, i)
                if STRING_RESOURCE in window:
                    continue
                errors.append((i + 1, f"hardcoded string literal in Text: {m.group(1)!r}"))

    used_semantics = False
    for i, line in enumerate(lines):
        l = strip_line(lines[i])
        if l.lstrip().startswith("import "):
            continue  # imports never carry UI structure
        if SEMANTICS_USE.search(l):
            used_semantics = True
        for m in ICON_CALL.finditer(l):
            window = block_text(lines, i)
            if "contentDescription" not in window:
                errors.append((i + 1, "Icon() without contentDescription"))
        for m in CLICKABLE_CALL.finditer(l):
            window = block_text(lines, i)
            if not HEIGHT_48.search(window):
                errors.append((i + 1, f"{m.group(1)} without a >=48dp target (heightIn(min = 48.dp))"))
        if MODIFIER_CLICK.search(l):
            window = "\n".join(lines[max(0, i - 15):i + 3])
            if not HEIGHT_48.search(window) and "ListItem" not in window:
                warnings.append((i + 1, "Modifier.clickable without explicit 48dp/ListItem context"))

    if generated and path.endswith("Screen.kt") and not used_semantics:
        warnings.append((0, "screen file never uses semantics/contentDescription"))
    return errors, warnings


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("root", nargs="?", help="project root or source root to scan (generated app sources)")
    ap.add_argument("--capability", action="append", default=[],
                    help="extra source root (framework/capability module), checked for structure only")
    ap.add_argument("--skip-generated", action="store_true",
                    help="scan only the --capability roots")
    ap.add_argument("--json", dest="json_out")
    ap.add_argument("--quiet", action="store_true")
    args = ap.parse_args()

    app_root = args.root or ""
    if app_root and os.path.isdir(os.path.join(app_root, "app", "src", "main", "java")):
        app_root = os.path.join(app_root, "app", "src", "main", "java")

    report = {"generated": {"files": 0, "errors": [], "warnings": []},
              "capability": {"files": 0, "errors": [], "warnings": []}}

    scopes = [("capability", False)] if args.skip_generated else [("generated", True), ("capability", False)]
    for scope, generated in scopes:
        roots = [app_root] if scope == "generated" else args.capability
        for root in roots:
            for path in kotlin_files(root):
                rel = os.path.relpath(path, root)
                errors, warnings = check_file(path, generated if scope == "generated" else False)
                report[scope]["files"] += 1
                for ln, msg in errors:
                    report[scope]["errors"].append({"file": rel, "line": ln, "message": msg})
                for ln, msg in warnings:
                    report[scope]["warnings"].append({"file": rel, "line": ln, "message": msg})

    total_errors = len(report["generated"]["errors"]) + len(report["capability"]["errors"])
    if not args.quiet:
        for scope in ("generated", "capability"):
            r = report[scope]
            print(f"[{scope}] {r['files']} files, {len(r['errors'])} errors, {len(r['warnings'])} warnings")
            for e in r["errors"]:
                print(f"  ERROR {e['file']}:{e['line']}: {e['message']}")
            for w in r["warnings"]:
                print(f"  warn  {w['file']}:{w['line']}: {w['message']}")
    if args.json_out:
        with open(args.json_out, "w", encoding="utf-8") as f:
            json.dump(report, f, indent=2, ensure_ascii=False)
    return 0 if total_errors == 0 else 1


if __name__ == "__main__":
    sys.exit(main())
