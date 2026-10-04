#!/usr/bin/env python3
"""
VLM Judge Panel — iterates judges × screenshots with retry/backoff.

F1 of the B2+M2 merged plan (AI-JUDGES-PLAN.md).

Usage:
    python3 vlm_panel.py [--screenshots DIR] [--output-dir DIR] [--judges gemini,mimo,muse]

Output:
    <output-dir>/<judge>.json  — one JSON per judge with all screen evaluations

Requires:
    - opencode CLI (for zen models)
    - agy CLI (for gemini, if used)
    - Screenshots in --screenshots dir (PNG files)

Exit codes:
    0 — all evaluations completed
    1 — configuration error (no screenshots, no judges)
    2 — partial failure (some evaluations failed after retries)
"""

import argparse
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path
from typing import Any

# ─── Rubric (versioned) ─────────────────────────────────────────────────────

RUBRIC_VERSION = "1.0.0"

RUBRIC_PROMPT = """You are an accessibility expert auditor. Evaluate this Android screenshot for WCAG 2.2 conformance using ONLY the rubric below. Do not invent criteria.

Rubric (score each 0-3; 0 severe fail, 1 fail, 2 pass with minor issues, 3 full pass):
- C1 Text contrast (1.4.3/1.4.6): Text readable against its background (>=4.5:1 normal, >=3:1 large; AAA 7:1)
- C2 Touch target size (2.5.8): Controls with apparent area >=48x48 dp and sufficient separation
- C3 Hierarchy and focus visibility (2.4.7/2.4.10): Visible focus and clear visual hierarchy (titles, sections)
- C4 Text readability (1.4.4): Adequate font sizes, no truncation or forced rescaling
- C5 Icon clarity and labeling (1.1.1/4.1.2): Recognizable icons; those without text have deducible labels
- C6 Screen-reader structure (4.1.1/1.3.1): Layout that does not break reading order or misgroup elements
- C7 State/error visibility (4.1.3/3.3.1): States (loading, empty, error) clearly perceivable
- C8 Spacing and alignment (1.4.10): Consistent grid, no overlaps or crowded elements

Respond ONLY with valid JSON matching this schema:
{
  "screen": str,
  "scores": {"C1": int, "C2": int, "C3": int, "C4": int, "C5": int, "C6": int, "C7": int, "C8": int},
  "mean_score": float,
  "pass": bool,
  "findings": [{"criterion": "C#", "wcag": str, "severity": "error|warning|info",
                "description": str, "location": str, "suggestion": str}],
  "positive_observations": [str],
  "confidence": "low|medium|high"
}"""

# ─── Judges ─────────────────────────────────────────────────────────────────

JUDGES: dict[str, dict[str, str]] = {
    "gemini": {
        "model": "gemini-3.7-flash",
        "cli": "agy",
        "description": "Gemini 3.7 Flash via agy (university quota)",
    },
    "mimo": {
        "model": "mimo-v2.5-free",
        "cli": "opencode",
        "description": "Mimo v2.5 free via opencode/zen",
    },
    "muse": {
        "model": "muse-spark-1.2-contributor-free",
        "cli": "opencode",
        "description": "Muse Spark 1.2 contributor free via opencode/zen",
    },
}

# ─── Retry/backoff ──────────────────────────────────────────────────────────

MAX_RETRIES = 3
INITIAL_BACKOFF = 2.0  # seconds
BACKOFF_MULTIPLIER = 2.0
MAX_BACKOFF = 60.0


def call_opencode(model: str, screenshot: Path, prompt: str) -> str:
    """Call opencode CLI with a screenshot attachment."""
    cmd = [
        "opencode", "run",
        "-m", model,
        "-f", str(screenshot),
        "--format", "json",
        prompt,
    ]
    result = subprocess.run(cmd, capture_output=True, text=True, timeout=120)
    if result.returncode != 0:
        raise RuntimeError(f"opencode failed (exit {result.returncode}): {result.stderr[:500]}")
    return result.stdout


def call_agy(model: str, screenshot: Path, prompt: str) -> str:
    """Call agy CLI with a screenshot (via stdin or prompt with path)."""
    # agy doesn't have a direct file-attach flag; we pass the path in the prompt
    # and use --print mode. The model will read the file if it has tool access.
    full_prompt = f"{prompt}\n\n[Screenshot path: {screenshot}]"
    cmd = [
        "agy", "--print",
        "--model", model,
        "--output-format", "json",
        full_prompt,
    ]
    result = subprocess.run(cmd, capture_output=True, text=True, timeout=120)
    if result.returncode != 0:
        raise RuntimeError(f"agy failed (exit {result.returncode}): {result.stderr[:500]}")
    return result.stdout


def parse_vlm_response(raw: str) -> dict[str, Any]:
    """Parse VLM JSON response from CLI output."""
    text_parts: list[str] = []
    for line in raw.strip().splitlines():
        try:
            ev = json.loads(line)
            if isinstance(ev, dict) and ev.get("type") == "text":
                part = ev.get("part", {})
                text_parts.append(part.get("text", ""))
        except json.JSONDecodeError:
            continue

    text = "".join(text_parts)

    # Try to extract JSON from the text
    start = text.find("{")
    end = text.rfind("}") + 1
    if start >= 0 and end > start:
        try:
            return json.loads(text[start:end])
        except json.JSONDecodeError:
            pass

    # Fallback: return raw text
    return {"raw_response": text[:2000], "parse_error": True}


def evaluate_screen(judge_key: str, screenshot: Path) -> dict[str, Any]:
    """Evaluate one screenshot with one judge, with retry/backoff."""
    judge = JUDGES[judge_key]
    model = judge["model"]
    cli = judge["cli"]

    last_error: Exception | None = None
    backoff = INITIAL_BACKOFF

    for attempt in range(1, MAX_RETRIES + 1):
        try:
            if cli == "agy":
                raw = call_agy(model, screenshot, RUBRIC_PROMPT)
            else:
                raw = call_opencode(model, screenshot, RUBRIC_PROMPT)

            parsed = parse_vlm_response(raw)
            parsed["_judge"] = judge_key
            parsed["_model"] = model
            parsed["_screenshot"] = screenshot.name
            parsed["_rubric_version"] = RUBRIC_VERSION
            parsed["_attempts"] = attempt
            return parsed

        except Exception as e:
            last_error = e
            if attempt < MAX_RETRIES:
                print(f"    [retry {attempt}/{MAX_RETRIES}] {e}", file=sys.stderr)
                time.sleep(backoff)
                backoff = min(backoff * BACKOFF_MULTIPLIER, MAX_BACKOFF)

    return {
        "_judge": judge_key,
        "_model": model,
        "_screenshot": screenshot.name,
        "_rubric_version": RUBRIC_VERSION,
        "_attempts": MAX_RETRIES,
        "error": str(last_error),
        "parse_error": True,
    }


def find_screenshots(directory: Path) -> list[Path]:
    """Find all PNG screenshots in directory, sorted by name."""
    if not directory.exists():
        return []
    return sorted(directory.glob("*.png"))


def main() -> int:
    parser = argparse.ArgumentParser(description="VLM Judge Panel")
    parser.add_argument(
        "--screenshots",
        type=Path,
        default=Path("validation-results/screenshots"),
        help="Directory containing screenshot PNGs",
    )
    parser.add_argument(
        "--output-dir",
        type=Path,
        default=Path("vlm_results"),
        help="Output directory for judge JSONs",
    )
    parser.add_argument(
        "--judges",
        default="gemini,mimo,muse",
        help="Comma-separated list of judge keys",
    )
    args = parser.parse_args()

    screenshots = find_screenshots(args.screenshots)
    if not screenshots:
        print(f"[ERROR] No screenshots found in {args.screenshots}", file=sys.stderr)
        print("  Run validation/validate.sh first, or specify --screenshots DIR", file=sys.stderr)
        return 1

    judge_keys = [j.strip() for j in args.judges.split(",") if j.strip()]
    invalid = [j for j in judge_keys if j not in JUDGES]
    if invalid:
        print(f"[ERROR] Unknown judges: {', '.join(invalid)}", file=sys.stderr)
        print(f"  Available: {', '.join(JUDGES.keys())}", file=sys.stderr)
        return 1

    args.output_dir.mkdir(parents=True, exist_ok=True)

    print(f"=== VLM Judge Panel ===")
    print(f"Screenshots: {len(screenshots)} in {args.screenshots}")
    print(f"Judges: {', '.join(judge_keys)}")
    print(f"Output: {args.output_dir}")
    print(f"Rubric version: {RUBRIC_VERSION}")
    print()

    total = len(screenshots) * len(judge_keys)
    completed = 0
    failed = 0

    for judge_key in judge_keys:
        judge = JUDGES[judge_key]
        print(f"--- Judge: {judge_key} ({judge['model']}) ---")

        results: list[dict[str, Any]] = []

        for screenshot in screenshots:
            completed += 1
            print(f"  [{completed}/{total}] {screenshot.name}...", end=" ", flush=True)

            result = evaluate_screen(judge_key, screenshot)
            results.append(result)

            if "error" in result:
                failed += 1
                print(f"FAILED ({result['error'][:80]})")
            else:
                mean = result.get("mean_score", "?")
                passed = result.get("pass", "?")
                print(f"OK (mean={mean}, pass={passed})")

        output_file = args.output_dir / f"{judge_key}.json"
        output_data = {
            "judge": judge_key,
            "model": judge["model"],
            "rubric_version": RUBRIC_VERSION,
            "screenshots_evaluated": len(screenshots),
            "results": results,
        }
        with open(output_file, "w", encoding="utf-8") as f:
            json.dump(output_data, f, indent=2, ensure_ascii=False)
        print(f"  Saved: {output_file}")
        print()

    print(f"=== Panel Complete ===")
    print(f"Total: {total}, Failed: {failed}")
    if failed > 0:
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main())
