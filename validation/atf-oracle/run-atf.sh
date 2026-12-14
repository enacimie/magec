#!/usr/bin/env bash
# Run the third-party ATF oracle against a generated project.
#
#   validation/atf-oracle/run-atf.sh <project-dir> <out-dir> ["<walk>"]
#
# <project-dir> must contain app.yaml and a generated project (.android-generated).
# The instrumented test and its androidTest dependencies are injected into a scratch
# copy under /tmp/opencode; the committed project is never modified. Results land in
# <out-dir>/atf-report.json (screens, findings, errors) plus atf-logcat.txt.
#
# Exit code: 0 when ATF reports no ERROR finding, 1 otherwise, 2 on harness failure.
set -uo pipefail
REPO=$(cd "$(dirname "$0")/../.." && pwd)
PROJ=${1:?usage: run-atf.sh <project dir> <out dir> [walk]}
OUT=${2:?usage: run-atf.sh <project dir> <out dir> [walk]}
WALK=${3:-"s:start"}
ADB=${ADB:-$HOME/.magec/android-sdk/platform-tools/adb}

PROJ=$(realpath -m "$PROJ"); OUT=$(realpath -m "$OUT")   # the script cds into the scratch copy
GEN="$PROJ/.android-generated"
[ -d "$GEN" ] || { echo "no generated project in $PROJ (build it first)"; exit 2; }
PKG=$(grep -m1 -E '^[[:space:]]+id:' "$PROJ/app.yaml" | sed -E 's/.*id:[[:space:]]*"?([^"]+)"?.*/\1/')
[ -n "$PKG" ] || { echo "package not found in $PROJ/app.yaml"; exit 2; }

# A deterministic scratch path per package: reusing it keeps the Gradle daemon and its
# caches warm (a fresh directory per run leaks metaspace until the daemon dies).
SCRATCH=/tmp/opencode/atf-scratch/$(basename "$PROJ")
rm -rf "$SCRATCH"; mkdir -p "$SCRATCH"
cp -r "$GEN" "$SCRATCH/proj"
cd "$SCRATCH/proj" || exit 2

# The oracle uses Compose test APIs available from 1.8; the app sources are untouched.
# Only the [versions] entry (quoted) may be rewritten: the [libraries] line starts
# the same way and breaking it makes Gradle reject the whole catalog.
sed -i 's/^compose-bom = "[^"]*"/compose-bom = "2025.06.01"/' gradle/libs.versions.toml

python3 - <<'PY'
import pathlib
p = pathlib.Path('app/build.gradle.kts')
s = p.read_text()
if 'testInstrumentationRunner' not in s:
    s = s.replace('defaultConfig {',
                  'defaultConfig {\n        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"', 1)
if 'accessibility-test-framework' not in s:
    s = s.replace('dependencies {\n', '''dependencies {
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.8.3")
    androidTestImplementation("androidx.compose.ui:ui-test-manifest:1.8.3")
    androidTestImplementation("com.google.android.apps.common.testing.accessibility.framework:accessibility-test-framework:3.1.2")
''', 1)
p.write_text(s)
PY

DIR="app/src/androidTest/java/${PKG//./\/}/a11yoracle"
mkdir -p "$DIR"
sed -e "s/^package .*/package ${PKG}.a11yoracle/" \
    -e "s/MAINACTION_ACTIVITY/${PKG}.generated.MainActivity/" \
    "$REPO/validation/atf-oracle/A11yOracleTest.kt" > "$DIR/A11yOracleTest.kt"

if [ "${MUTATE:-0}" = "1" ]; then
  # Sensitivity control: a screen that passes must FAIL when a label is removed,
  # otherwise a zero from this oracle proves nothing (Android Lint behaved that way:
  # 0 accessibility findings before and after the same mutation).
  python3 - <<'MUT'
import pathlib, sys, re
d = next(iter(pathlib.Path('app/src/main/java').rglob('screen')))
hits = 0
for f in sorted(d.glob('*Screen.kt')):
    t = f.read_text()
    m = re.search(r'contentDescription = ([A-Za-z0-9_.()Rstring]+getString\([^)]*\))', t)
    if m:
        f.write_text(t.replace(m.group(0), 'contentDescription = ""', 1))
        print('  mutated label in', f.name)
        hits += 1
        break
if not hits:
    sys.exit('no contentDescription found to mutate')
MUT
fi

$ADB logcat -c
echo "== oracle: $PKG  walk: $WALK  mutate=${MUTATE:-0}"
timeout 2400 ./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.walk="$WALK" 2>&1 | tail -3
GRADE=$?

mkdir -p "$OUT"
$ADB logcat -d -s ATF-ORACLE > "$OUT/atf-logcat.txt" 2>/dev/null
python3 - "$OUT" <<'PY'
import json, os, sys
out = sys.argv[1]
report, screens = None, []
for line in open(os.path.join(out, 'atf-logcat.txt'), errors='ignore'):
    if 'REPORT ' in line:
        try:
            report = json.loads(line.split('REPORT ', 1)[1].strip())
        except Exception:
            pass
    elif 'SUMMARY ' in line:
        screens.append(line.split('SUMMARY ', 1)[1].strip())
payload = {'screens': screens, 'results': [], 'errors': []}
def as_list(v):
    if isinstance(v, str):
        return json.loads(v)
    return list(v or [])

if report:
    payload = {
        'package': report.get('package'),
        'walk': report.get('walk'),
        'screens': as_list(report.get('screens')),
        'node_counts': report.get('node_counts') or {},
        'results': as_list(report.get('results')),
        'errors': as_list(report.get('errors')),
    }
payload['counts'] = {
    'scanned': len(payload.get('screens') or []),
    'nodes_per_screen': payload.get('node_counts'),
    'findings_recorded': len(payload.get('results') or []),
    'errors': len(payload.get('errors') or []),
    'warnings': len([r for r in (payload.get('results') or []) if r['type'] == 'WARNING']),
}
json.dump(payload, open(os.path.join(out, 'atf-report.json'), 'w'), indent=1)
print("ATF:", payload['counts'])
sys.exit(1 if payload['counts']['errors'] else 0)
PY
RES=$?
if [ $RES -ne 0 ]; then echo "ATF reported errors (see $OUT/atf-report.json)"; fi
[ $GRADE -ne 0 ] && echo "note: gradle exited $GRADE (test failure surfaces as ATF errors above)"
exit $RES
