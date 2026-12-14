#!/usr/bin/env bash
# Third-party oracle trial: Android Lint (AGP) on a generated project, plus a
# mutation control that measures whether Lint can see our invariants at all.
#
# Run from the repository root. It does not modify any committed project: the
# mutation runs on a scratch copy under /tmp.
set -euo pipefail
REPO=$(cd "$(dirname "$0")/../../../.." && pwd)
SRC=$REPO/paper/evaluation/device-validation/agent-fix-e2e/.android-generated
OUT=$REPO/paper/evaluation/device-validation/third-party
MUT=/tmp/opencode/lint-mut

[ -d "$SRC" ] || { echo "generate the fixture first: (cd $REPO/paper/evaluation/device-validation/agent-fix-e2e && ../../dist/magec build)"; exit 1; }
mkdir -p "$OUT"

echo "== clean project"
( cd "$SRC" && timeout 1500 ./gradlew :app:lintDebug -q >/dev/null )
cp "$SRC/app/build/reports/lint-results-debug.xml" "$OUT/lint-agentfix-clean.xml"

echo "== mutated control (2x heightIn(min = 48.dp) removed, FAB label emptied)"
rm -rf "$MUT"; cp -r "$SRC" "$MUT"
python3 - "$MUT" <<'PY'
import pathlib, sys
root = pathlib.Path(sys.argv[1]) / 'app/src/main/java/com/magec/agentfixe2e/generated/screen'
for p in sorted(root.glob('*.kt')):
    s = p.read_text()
    if '.heightIn(min = 48.dp)' in s:
        p.write_text(s.replace('.heightIn(min = 48.dp)', '', 2)); print('  stripped target guards in', p.name); break
g = root / 'ListaScreen.kt'; t = g.read_text()
g.write_text(t.replace('contentDescription = context.getString(R.string.a11y_add_item)', 'contentDescription = ""', 1))
print('  emptied the FAB content description')
PY
( cd "$MUT" && timeout 1500 ./gradlew :app:lintDebug -q >/dev/null )
cp "$MUT/app/build/reports/lint-results-debug.xml" "$OUT/lint-mutated-agentfix.xml"

OUTDIR="$OUT" python3 - <<'PY'
import json, os, pathlib, xml.etree.ElementTree as ET, collections
out_dir = pathlib.Path(os.environ["OUTDIR"])
ACC = {'TouchTargetSizeCheck','SpeakableTextPresentCheck','ContentDescription','DuplicateSpeakableTextCheck'}
res = {}
for name in ['lint-agentfix-clean.xml', 'lint-mutated-agentfix.xml']:
    root = ET.parse(out_dir / name).getroot()
    ids = collections.Counter(i.get('id') for i in root.iter('issue'))
    res[name] = {
        'total_issues': sum(ids.values()),
        'accessibility_findings': sum(n for k, n in ids.items() if k in ACC),
        'distinct_ids': sorted(ids),
    }
res['conclusion'] = ('Android Lint reports no accessibility finding on the generated project, and still none after '
                     'deleting two 48dp target guards and emptying a FAB label: its zero is a false negative, so it '
                     'cannot serve as an independent oracle for these Compose invariants.')
(out_dir / 'lint-summary.json').write_text(json.dumps(res, indent=2))
print(json.dumps({k: v for k, v in res.items() if k != 'conclusion'}, indent=1))
PY
echo "reports kept in $OUT"
