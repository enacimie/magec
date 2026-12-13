# Attempt log — trial-1-recipes (Recipe Box)

## Anomaly — concurrent external agent in this workspace (logged 10:20)

`ds-runner.sh` in the evaluation harness dispatched a **parallel `opencode run` agent**
(model alibaba/deepseek-v4.1-flash) on this same `trial-1-recipes` workspace with the same
PROMPT.md (confirmed via `ps`). Its `app.yaml` overwrote mine at 10:20:14 (after my attempt-1
fix was applied — their file contained my exact `addedAt` block), dropping my detail-screen
favorite `set` actions. Decision: rather than fight over the file with wholesale rewrites, I
adopted the on-disk version as the base (it validated), re-added the favorite marking actions
required by the brief, and ran all further fixes/builds myself, verifying file content around
each build.

## Attempt 1 — FAIL. Category: invalid sort field (dashboard widget)

```
  app.yaml:screens.RecipeStats.widgets[2].sort: Widget sort field 'createdAt' is not a field of 'Recipe'
  Suggestion: Use 'field' or 'field asc|desc'. Fields: name, ingredients, steps, prepTime, servings, difficulty, photo, favorite.
app.yaml validation failed.
```

Change: added explicit `addedAt` datetime field (`default: "now"`) to Recipe; recent-list
sorts by `addedAt desc`. (Reference claims automatic `createdAt` exists, but the validator
rejects it — reference inaccuracy.)

## (external event) Concurrent agent's build passed validation with the on-disk file;
I added RecipeDetail `set` actions "Mark favorite"/"Remove favorite" (`visibleIf: favorite == false/true`).

## Attempt 2 — FAIL. Category: build environment / project config (gradle)

```
  > Task :app:checkDebugAarMetadata FAILED
  FAILURE: Build failed with an exception.
```

Passed validation + codegen (35 files — favorite set-actions accepted). Gradle error root
cause only visible via MAGEC_DEBUG=1.

## Attempt 3 — FAIL (same, diagnostic rerun with MAGEC_DEBUG=1). Category: sdk config error

Full message: `Dependency 'androidx.core:core:1.15.0' requires ... compile against version 35
or later ... :app is currently compiled against android-34.`

Change: `targetSdk: 34` → `targetSdk: 35` in app.yaml (compileSdk derives from it).

## Attempt 4 — FAIL. Category: codegen bug from missing chart `value` field

```
  e: .../generated/screen/StatsViewModel.kt:43:62 Unresolved reference 'amount'.
```

Pie chart widget without `value:` generated `group.sumOf { (it.amount as? Number)... }`
against a nonexistent field. Changes: added `value: prepTime` to the chart; removed the
stat widget's `value: prepTime` (not documented for stats).

## Attempt 5 — FAIL. Category: widget validation (stat requires value for avg/sum)

```
  app.yaml:screens.Stats.widgets[1].value: Widget with sum/avg requires 'value' (the numeric field to aggregate)
  Suggestion: Add 'value: <numericField>'.
```

Change: restored `value: prepTime` on the average-prep-time stat widget. (Reference gap:
stat widget `value:` is not documented anywhere.)

## Attempt 6 — SUCCESS

```
  BUILD SUCCESSFUL in 19s
[3/3] Done.
Output: .android-generated/app/build/outputs/apk/debug/app-debug.apk
```

APK: 22,408,975 bytes at
`/home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring/trial-1-recipes/.android-generated/app/build/outputs/apk/debug/app-debug.apk`
(app.yaml md5 da223c52741fc61eadae010a95a73331 unchanged at build time; no further external
modifications.)

No environment/gradle-daemon/OOM failures were encountered (rule 7 never triggered).
