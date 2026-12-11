#!/usr/bin/env python3
"""Analiza un JSON de la matriz formato x granularidad de P6.

Uso: analyze-matrix.py <json> [salida.txt]
"""
import json
import math
import re
import sys
import itertools
from collections import defaultdict

import numpy as np

path = sys.argv[1]
outpath = sys.argv[2] if len(sys.argv) > 2 else None

D = json.load(open(path))
seeds = list(D['runs'].keys())
mods = list(D['runs'][seeds[0]]['float64']['float64']['oracle'])


def L(m):
    return int(re.match(r'h\.(\d+)\.', m).group(1))


def rank(x):
    x = np.asarray(x, float)
    o = np.argsort(x, kind='mergesort')
    out = np.empty(len(x), float)
    i = 0
    while i < len(x):
        j = i
        while j + 1 < len(x) and x[o[j + 1]] == x[o[i]]:
            j += 1
        out[o[i:j + 1]] = (i + j) / 2.0 + 1.0
        i = j + 1
    return out


def spear(a, b):
    a = rank(a)
    b = rank(b)
    a = a - a.mean()
    b = b - b.mean()
    d = math.sqrt(float(a @ a) * float(b @ b))
    return float(a @ b / d) if d > 0 else float('nan')


M = {s: {(c['format'], c['gran_name'], c['double_quant']): c
         for c in D['runs'][s]['float64']['float64']['matrix']['configs']}
     for s in seeds}
keys = list(M[seeds[0]].keys())
refkey = ('nf4', 'block64', False)
lines = []


def p(s=''):
    lines.append(s)
    print(s)


p(f'P6 — matriz formato x granularidad ({path})')
p(f'seeds={seeds} configs={len(keys)} modules={len(mods)}'
  f' eval_rows={D["config"].get("eval_rows")} n_layer={D["config"].get("n_layer")}'
  f' n_embd={D["config"].get("n_embd")}')
for s in seeds:
    bad = [k for k, c in M[s].items() if c['ok'] < len(mods)]
    p(f'seed {s}: configs con error={len(bad)}' + (f' ej={bad[0]}' if bad else ''))

# cross-seed stability
stab = []
for k in keys:
    vals = []
    for a, b in itertools.combinations(seeds, 2):
        x = [M[a][k]['modules'][m]['kl'] for m in mods]
        y = [M[b][k]['modules'][m]['kl'] for m in mods]
        vals.append(spear(x, y))
    stab.append((k, np.mean(vals)))
p('\n== estabilidad entre semillas ==')
p('mediana %.3f  min %.3f  max %.3f'
  % (np.median([v for _, v in stab]), min(v for _, v in stab),
     max(v for _, v in stab)))
p('referencia nf4/block64: %.3f' % dict(stab)[refkey])

# leave-one-out consensus reliability
cons = {k: np.mean([[M[s][k]['modules'][m]['kl'] for m in mods] for s in seeds],
                   axis=0) for k in keys}
loo = []
for k in keys:
    vals = []
    for s in seeds:
        rest = [x for x in seeds if x != s]
        c = np.mean([[M[x][k]['modules'][m]['kl'] for m in mods] for x in rest],
                    axis=0)
        y = [M[s][k]['modules'][m]['kl'] for m in mods]
        vals.append(spear(c, y))
    loo.append((k, np.mean(vals)))
p('\n== fiabilidad leave-one-out del consenso ==')
p('mediana %.3f  min %.3f  max %.3f  (referencia %.3f)'
  % (np.median([v for _, v in loo]), min(v for _, v in loo),
     max(v for _, v in loo), dict(loo)[refkey]))

# consensus vs reference: global, between, within
def layersplit(k, s):
    c = M[s][k]
    o = np.array([M[s][refkey]['modules'][m]['kl'] for m in mods])
    x = np.array([c['modules'][m]['kl'] for m in mods])
    layers = sorted(set(L(m) for m in mods))
    bm = []
    bo = []
    for l in layers:
        idx = [i for i, m in enumerate(mods) if L(m) == l]
        bm.append(np.mean(x[idx]))
        bo.append(np.mean(o[idx]))
    wi = np.mean([spear(x[[i for i, m in enumerate(mods) if L(m) == l]],
                        o[[i for i, m in enumerate(mods) if L(m) == l]])
                  for l in layers])
    return spear(x, o), spear(bm, bo), wi


p('\n== global / entre / dentro vs NF4 block64 (media de seeds) ==')
groups = defaultdict(list)
for k in keys:
    g, b, w = [np.mean([layersplit(k, s)[i] for s in seeds]) for i in range(3)]
    groups[k[0]].append((g, b, w))
for f in sorted(groups):
    a = np.array(groups[f])
    p('  %-6s global %+.3f entre %+.3f dentro %+.3f'
      % (f, a[:, 0].mean(), a[:, 1].mean(), a[:, 2].mean()))

gl = [np.mean([layersplit(k, s)[0] for s in seeds]) for k in keys]
p('\nglobal rho: mediana %.3f p10 %.3f min %.3f max %.3f'
  % (np.median(gl), np.percentile(gl, 10), min(gl), max(gl)))
p('\n== por granularidad ==')
for g in ['tensor', 'channel', 'block16', 'block32', 'block64', 'block128',
          'block256']:
    v = [np.mean([layersplit(k, s)[0] for s in seeds])
         for k in keys if k[1] == g]
    p('  %-8s %+.3f (n=%d)' % (g, np.mean(v), len(v)))

p('\n== transferencia entre rankings consenso ==')
same_fmt = []
same_gran = []
diff = []
for k1, k2 in itertools.combinations(keys, 2):
    v = spear(cons[k1], cons[k2])
    if k1[0] == k2[0] and k1[1] != k2[1]:
        same_fmt.append(v)
    elif k1[1] == k2[1] and k1[0] != k2[0]:
        same_gran.append(v)
    elif k1[0] != k2[0] and k1[1] != k2[1]:
        diff.append(v)
p('  mismo formato, distinta granularidad: %.3f (n=%d)'
  % (np.mean(same_fmt), len(same_fmt)))
p('  misma granularidad, distinto formato: %.3f (n=%d)'
  % (np.mean(same_gran), len(same_gran)))
p('  distinto formato y granularidad:      %.3f (n=%d)'
  % (np.mean(diff), len(diff)))

# layer 0 share and top-1
p('\n== capa 0 y top-1 ==')
shares = []
tops = defaultdict(int)
for k in keys:
    sh = []
    tp = []
    for s in seeds:
        c = M[s][k]
        x = np.array([c['modules'][m]['kl'] for m in mods])
        sh.append(x[[i for i, m in enumerate(mods) if L(m) == 0]].sum() / x.sum())
        tp.append(mods[int(np.argmax(x))])
    shares.append((k, np.mean(sh), tp))
    for t in tp:
        tops[t] += 1
p('  share capa 0: min %.2f mediana %.2f max %.2f'
  % (min(v for _, v, _ in shares), np.median([v for _, v, _ in shares]),
     max(v for _, v, _ in shares)))
p('  top-1 por modulo (seeds x configs): %s' % dict(tops))
p('  configs con top-1 != h.0.attn.c_attn en alguna semilla:')
for k, sh, tp in shares:
    if any(t != 'h.0.attn.c_attn.weight' for t in tp):
        p('    %-6s %-8s dq=%d share %.2f top %s'
          % (k[0], k[1], k[2], sh, tp))

bs = [M[seeds[0]][k]['effective_bits'] for k in keys]
ss = [np.mean([v for kk, v, _ in shares if kk == k]) for k in keys]
p('\nSpearman(bits efectivos, share capa 0) = %+.3f' % spear(bs, ss))

# pareto
p('\n== Pareto bits vs KL medio (media seeds) ==')
pts = []
for k in keys:
    kl = np.mean([np.mean([M[s][k]['modules'][m]['kl'] for m in mods])
                  for s in seeds])
    pts.append((M[seeds[0]][k]['effective_bits'], kl, k))
pts.sort()
best = 1e9
front = []
for b, kl, k in pts:
    if kl < best:
        best = kl
        front.append((b, kl, k))
for b, kl, k in front[:20]:
    p('  bits %.2f KL %.3e %-6s %-8s dq=%d'
      % (b, kl, k[0], k[1], k[2]))
p('  total frontera %d' % len(front))

if outpath:
    with open(outpath, 'w') as f:
        f.write('\n'.join(lines) + '\n')
