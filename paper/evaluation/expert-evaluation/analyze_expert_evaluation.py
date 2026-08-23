#!/usr/bin/env python3
"""Análisis de la evaluación experta (piloto N=2).

Lee el CSV de recogida (formato largo) y calcula:
  - WCAG: tasa de conformidad por condición (generada vs baseline), acuerdo
    porcentual y kappa de Cohen entre los 2 expertos (item a item).
  - Heurísticas: media Likert por dimensión y condición; ICC(3,1) entre expertos.
  - SUS: puntuación 0-100 por experto×app y media por condición.
  - Problemas: recuento y severidad media por condición; fracción detectable
    automáticamente.

Con N=2 esto es DESCRIPTIVO + fiabilidad inter-evaluador; no se hacen tests de
hipótesis (n insuficiente). Ver README.md.

Uso:  python3 analyze_expert_evaluation.py [data-collection.csv]
"""
from __future__ import annotations

import csv
import sys
from collections import defaultdict
from pathlib import Path


def load(path: Path) -> list[dict]:
    with path.open(newline="", encoding="utf-8") as f:
        return [r for r in csv.DictReader(f) if r.get("expert_id")]


def cohens_kappa(pairs: list[tuple]) -> tuple[float, float]:
    """Kappa de Cohen para pares de categorías (rater1, rater2)."""
    if not pairs:
        return (float("nan"), 0.0)
    cats = sorted({c for p in pairs for c in p})
    n = len(pairs)
    po = sum(1 for a, b in pairs if a == b) / n
    pe = 0.0
    for c in cats:
        p1 = sum(1 for a, _ in pairs if a == c) / n
        p2 = sum(1 for _, b in pairs if b == c) / n
        pe += p1 * p2
    kappa = (po - pe) / (1 - pe) if (1 - pe) != 0 else 1.0
    return (kappa, po)


def icc_31(matrix: list[list[float]]) -> float:
    """ICC(3,1): sujetos x k=2 evaluadores (consistencia, evaluador único)."""
    rows = [r for r in matrix if len(r) == 2 and all(v is not None for v in r)]
    n = len(rows)
    k = 2
    if n < 2:
        return float("nan")
    grand = sum(v for r in rows for v in r) / (n * k)
    row_means = [sum(r) / k for r in rows]
    col_means = [sum(rows[i][j] for i in range(n)) / n for j in range(k)]
    ssr = k * sum((m - grand) ** 2 for m in row_means)
    ssc = n * sum((m - grand) ** 2 for m in col_means)
    sst = sum((v - grand) ** 2 for r in rows for v in r)
    sse = sst - ssr - ssc
    msr = ssr / (n - 1)
    mse = sse / ((n - 1) * (k - 1)) if (n - 1) * (k - 1) > 0 else float("nan")
    return (msr - mse) / (msr + (k - 1) * mse) if (msr + (k - 1) * mse) != 0 else float("nan")


def sus_score(recoded: dict[int, float]) -> float | None:
    """SUS 0-100 a partir de valores crudos sus_1..sus_10."""
    vals = {}
    for i in range(1, 11):
        if i not in recoded:
            return None
        v = recoded[i]
        vals[i] = (v - 1) if i % 2 == 1 else (5 - v)
    return sum(vals.values()) * 2.5


def main() -> None:
    path = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).parent / "data-collection.csv"
    rows = load(path)
    experts = sorted({r["expert_id"] for r in rows})
    print(f"Fichero: {path.name} | filas={len(rows)} | expertos={experts}")
    if len(experts) < 2:
        print("  [aviso] se necesitan 2 expertos para la fiabilidad inter-evaluador")

    # ---- WCAG: conformidad por condición + kappa ----
    # valor 1 = conforme, 0 = no conforme; NA se excluye
    wcag_by_cond = defaultdict(lambda: {"c": 0, "n": 0})
    wcag_pairs = defaultdict(dict)  # (app,item) -> {expert: 0/1}
    for r in rows:
        if r["section"] != "wcag" or r["value"] not in ("0", "1"):
            continue
        cond = r["origin"]
        v = int(r["value"])
        wcag_by_cond[cond]["c" if v == 1 else "n"] += 1
        wcag_pairs[(r["app_id"], r["item"])][r["expert_id"]] = v

    print("\n=== WCAG: conformidad por condición ===")
    for cond, d in sorted(wcag_by_cond.items()):
        tot = d["c"] + d["n"]
        rate = d["c"] / tot if tot else float("nan")
        print(f"  {cond:10s}: {d['c']}/{tot} conformes ({rate:.0%})")

    pairs = []
    for ratings in wcag_pairs.values():
        if len(ratings) >= 2:
            ks = sorted(ratings)
            pairs.append((ratings[ks[0]], ratings[ks[1]]))
    if pairs:
        kappa, po = cohens_kappa(pairs)
        print(f"\n=== Fiabilidad WCAG (2 expertos, {len(pairs)} items emparejados) ===")
        print(f"  Acuerdo porcentual: {po:.0%}")
        print(f"  Kappa de Cohen:     {kappa:.3f}")
    else:
        print("\n  [sin items WCAG emparejados entre los 2 expertos]")

    # ---- Heurísticas: media por dimensión/condición + ICC ----
    heur = defaultdict(list)  # (cond, dim) -> [values]
    heur_matrix = defaultdict(dict)  # (app, dim) -> {expert: value}
    for r in rows:
        if r["section"] != "heuristic" or not r["value"]:
            continue
        v = float(r["value"])
        heur[(r["origin"], r["item"])].append(v)
        heur_matrix[(r["app_id"], r["item"])][r["expert_id"]] = v

    print("\n=== Heurísticas: media Likert (1-5) por condición ===")
    dims = sorted({d for (_, d) in heur})
    conds = sorted({c for (c, _) in heur})
    header = "  {:12s}".format("dim") + "".join(f"{c:>12s}" for c in conds)
    print(header)
    for d in dims:
        line = f"  {d:12s}"
        for c in conds:
            vals = heur.get((c, d), [])
            line += f"{(sum(vals)/len(vals) if vals else float('nan')):>12.2f}"
        print(line)

    matrix = []
    for ratings in heur_matrix.values():
        if len(ratings) >= 2:
            ks = sorted(ratings)
            matrix.append([ratings[ks[0]], ratings[ks[1]]])
    if matrix:
        print(f"\n=== Fiabilidad heurísticas (ICC(3,1), {len(matrix)} items) ===")
        print(f"  ICC(3,1): {icc_31(matrix):.3f}")

    # ---- SUS ----
    sus_raw = defaultdict(dict)  # (expert, app) -> {item_no: value}
    sus_origin = {}
    for r in rows:
        if r["section"] != "sus" or not r["value"]:
            continue
        no = int(r["item"].split("_")[1])
        sus_raw[(r["expert_id"], r["app_id"])][no] = float(r["value"])
        sus_origin[(r["expert_id"], r["app_id"])] = r["origin"]

    print("\n=== SUS (0-100) por experto×app ===")
    sus_by_cond = defaultdict(list)
    for (exp, app), recoded in sorted(sus_raw.items()):
        score = sus_score(recoded)
        if score is None:
            continue
        cond = sus_origin[(exp, app)]
        sus_by_cond[cond].append(score)
        print(f"  {exp}/{app} ({cond}): {score:.1f}")
    print("  Media por condición:")
    for cond, vals in sorted(sus_by_cond.items()):
        print(f"    {cond:10s}: {sum(vals)/len(vals):.1f}")

    # ---- Problemas ----
    prob = defaultdict(lambda: {"count": 0, "sev": [], "auto": 0, "noauto": 0, "unk": 0})
    for r in rows:
        if r["section"] != "problem":
            continue
        cond = r["origin"]
        prob[cond]["count"] += 1
        try:
            prob[cond]["sev"].append(float(r["severity"]))
        except (ValueError, TypeError):
            pass
        ad = (r.get("auto_detectable") or "").strip().lower()
        if ad in ("yes", "sí", "si"):
            prob[cond]["auto"] += 1
        elif ad in ("no",):
            prob[cond]["noauto"] += 1
        else:
            prob[cond]["unk"] += 1

    print("\n=== Problemas detectados por condición ===")
    for cond, d in sorted(prob.items()):
        sev = sum(d["sev"]) / len(d["sev"]) if d["sev"] else float("nan")
        print(
            f"  {cond:10s}: n={d['count']}  severidad_media={sev:.2f}  "
            f"auto-detectables={d['auto']}  solo-humanos={d['noauto']}  ns={d['unk']}"
        )

    print("\n[interpretación] Piloto N=2: resultados descriptivos + fiabilidad.")
    print("Comparación generadas-vs-baseline orientativa; requiere 3-5 expertos para inferencia.")


if __name__ == "__main__":
    main()
