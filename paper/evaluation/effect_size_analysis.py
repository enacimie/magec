#!/usr/bin/env python3
"""Effect sizes and confidence intervals for the Magec accessibility evaluation.

Recomputes the RQ2 comparison (generated vs. Play-Store/F-Droid baseline) from
the contingency tables reported in the paper, adding effect-size estimates and
confidence intervals that complement the Fisher exact test.

Numbers are taken directly from Table "tab:baseline" (screen level) and
Table "tab:apps" / baseline app counts (app level). No device is required.

Run:  python3 effect_size_analysis.py
"""
from __future__ import annotations

import math

from scipy import stats

Z = 1.959963984540054  # 97.5% normal quantile


# ---------------------------------------------------------------------------
# Contingency tables (rows: generated, baseline; cols: fail, pass)
# ---------------------------------------------------------------------------
# Screen level (Table tab:baseline): generated 0/18 fail, baseline 7/20 fail.
SCREEN = {"generated": (0, 18), "baseline": (7, 13)}
# App level: generated 0/4 fail, baseline 5/10 fail (5 of 10 apps non-conformant).
APP = {"generated": (0, 4), "baseline": (5, 5)}


def wilson_ci(successes: int, n: int) -> tuple[float, float]:
    """Wilson score interval for a single proportion."""
    if n == 0:
        return (0.0, 0.0)
    p = successes / n
    denom = 1 + Z * Z / n
    centre = (p + Z * Z / (2 * n)) / denom
    half = (Z / denom) * math.sqrt(p * (1 - p) / n + Z * Z / (4 * n * n))
    return (max(0.0, centre - half), min(1.0, centre + half))


def newcombe_diff_ci(x1: int, n1: int, x2: int, n2: int) -> tuple[float, float]:
    """Newcombe hybrid score interval (method 10) for p1 - p2."""
    p1, p2 = x1 / n1, x2 / n2
    l1, u1 = wilson_ci(x1, n1)
    l2, u2 = wilson_ci(x2, n2)
    low = (p1 - p2) - math.sqrt((p1 - l1) ** 2 + (u2 - p2) ** 2)
    high = (p1 - p2) + math.sqrt((u1 - p1) ** 2 + (p2 - l2) ** 2)
    return (max(-1.0, low), min(1.0, high))


def haldane_or_ci(a: int, b: int, c: int, d: int) -> tuple[float, float, float]:
    """Haldane-Anscombe corrected odds ratio (a*d / b*c) with Woolf log CI.

    Layout: [[a, b], [c, d]] = [[gen_fail, gen_pass], [base_fail, base_pass]].
    Returns OR of *baseline* failure vs *generated* failure (inverted so >1
    means baseline is worse) plus its 95% CI.
    """
    a, b, c, d = a + 0.5, b + 0.5, c + 0.5, d + 0.5
    or_base_vs_gen = (c / d) / (a / b)
    se = math.sqrt(1 / a + 1 / b + 1 / c + 1 / d)
    log_or = math.log(or_base_vs_gen)
    return (
        or_base_vs_gen,
        math.exp(log_or - Z * se),
        math.exp(log_or + Z * se),
    )


def cramers_v_yates(a: int, b: int, c: int, d: int) -> float:
    """Cramer's V (= phi for 2x2) from Yates-corrected chi-square."""
    n = a + b + c + d
    r1, r2 = a + b, c + d
    c1, c2 = a + c, b + d
    cells = [(a, r1 * c1), (b, r1 * c2), (c, r2 * c1), (d, r2 * c2)]
    chi2 = sum((abs(o - e / n) - 0.5) ** 2 / (e / n) for o, e in cells)
    return math.sqrt(chi2 / n)


def cohens_h(p1: float, p2: float) -> float:
    """Cohen's h for two proportions (arcsine transformation)."""
    return 2 * math.asin(math.sqrt(p1)) - 2 * math.asin(math.sqrt(p2))


def analyze(name: str, table: dict) -> None:
    gf, gp = table["generated"]
    bf, bp = table["baseline"]
    n_gen = gf + gp
    n_base = bf + bp
    p_gen = gf / n_gen
    p_base = bf / n_base

    # Fisher exact (one-tailed: baseline fails MORE than generated).
    _, two_sided = stats.fisher_exact([[gf, gp], [bf, bp]], alternative="two-sided")
    _, less = stats.fisher_exact([[gf, gp], [bf, bp]], alternative="less")
    _, greater = stats.fisher_exact([[gf, gp], [bf, bp]], alternative="greater")

    # Risk difference (baseline - generated) + Newcombe CI.
    rd = p_base - p_gen
    rd_lo, rd_hi = newcombe_diff_ci(bf, n_base, gf, n_gen)

    or_val, or_lo, or_hi = haldane_or_ci(gf, gp, bf, bp)
    v = cramers_v_yates(gf, gp, bf, bp)
    h = cohens_h(p_base, p_gen)
    nnt = (1 / rd) if rd > 0 else float("inf")

    print(f"\n=== {name} ===")
    print(f"  generated: {gf} fail / {n_gen}  (p={p_gen:.3f})")
    print(f"  baseline : {bf} fail / {n_base}  (p={p_base:.3f})")
    print(f"  Fisher exact  : two-sided={two_sided:.4f}  less={less:.4f}  greater={greater:.4f}")
    print(f"  Risk diff     : {rd:.3f}  95% CI [{rd_lo:.3f}, {rd_hi:.3f}]")
    print(f"  Odds ratio*   : {or_val:.2f}  95% CI [{or_lo:.2f}, {or_hi:.2f}]  (*Haldane, baseline vs generated)")
    print(f"  Cramer's V    : {v:.3f}  (Yates-corrected phi)")
    print(f"  Cohen's h     : {h:.3f}")
    print(f"  NNT           : {nnt:.2f} screens/apps per failure averted")

    print(f"\n  LaTeX snippet:")
    print(
        f"  The effect is large: risk difference $={rd:.2f}$ "
        f"(95\\% CI [{rd_lo:.2f}, {rd_hi:.2f}], Newcombe), "
        f"Cram\\'er's $V={v:.2f}$, Cohen's $h={h:.2f}$; "
        f"the Haldane--Anscombe-corrected odds ratio is ${or_val:.1f}$ "
        f"(95\\% CI [{or_lo:.1f}, {or_hi:.0f}])."
    )


if __name__ == "__main__":
    analyze("Screen level (RQ2)", SCREEN)
    analyze("App level", APP)
