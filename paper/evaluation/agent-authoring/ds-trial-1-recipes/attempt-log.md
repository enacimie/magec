# Attempt log — Recipe Box

## Attempt 1 — validation error (auto/derived field not accepted as sort field)
Command: `flock .../ .build-lock -c "/home/x/Escritorio/Code/Simploid/dist/magec build"`

Verbatim error:

```
ERRORS:
  app.yaml:screens.Stats.widgets[2].sort: Widget sort field 'createdAt' is not a field of 'Recipe'
  Suggestion: Use 'field' or 'field asc|desc'. Fields: name, ingredients, steps, prepTime, servings, difficulty, favorite, photo.
app.yaml validation failed.
```

Change: the reference states every entity gets auto `id`/`createdAt`/`updatedAt`
fields, so attempt 1 sorted the dashboard "Recently added" list by `createdAt desc`.
The validator's field list does not include auto fields. Added an explicit
`addedOn` field (`type: datetime`, `default: "now"`, label "Added on") to `Recipe`,
exposed it in the form, and changed the widget sort to `addedOn desc`.

## Attempt 2 — Kotlin compile error (dashboard chart `value` defaults to `amount`)
Verbatim error (tail):

```
> Task :app:compileDebugKotlin FAILED
e: file:///.../.android-generated/app/src/main/java/com/example/recipebox/generated/screen/StatsViewModel.kt:37:62 Unresolved reference 'amount'.
FAILURE: Build failed with an exception.
BUILD FAILED in 7s
```

Codegen succeeded (35 files) and validation passed; the failure is in the generated
dashboard ViewModel for the second widget (`type: chart, kind: pie, groupBy: difficulty`,
no `value`). The generated aggregation is
`group.sumOf { (it.amount as? Number)?.toLong() ?: 0L }`, i.e. `value` is mandatory and
silently defaults to a field named `amount`.

Change: added a computed numeric field `dishCount` (`type: int`,
`computed: "1"`) to `Recipe` and set `value: dishCount` on the pie chart, so each pie
slice is proportional to the number of recipes in that difficulty group.

## Attempt 3 — SUCCESS (APK produced)
Result: `✓ Codegen complete (35 files)` → `BUILD SUCCESSFUL in 10s` →
`.android-generated/app/build/outputs/apk/debug/app-debug.apk`

Change: cosmetic/product only — added a second list filter
`{field: favorite, type: toggle}` (the reference documents `toggle` over a boolean as a
two-state chip) so saved favorites can be surfaced from the main list. No error.

## Attempt 4 — SUCCESS (final APK, no app.yaml change to fix; verification rebuild)
Result: `✓ Codegen complete (35 files)` → `BUILD SUCCESSFUL in 20s` →
`.android-generated/app/build/outputs/apk/debug/app-debug.apk` (22.4 MB)

Note: attempt numbering above counts the toggle-filter rebuild as attempt 3 and this
final verification build as attempt 4; both succeeded. Only attempts 1 and 2 were
blocking-error iterations.

## Final status
APK produced: yes
Path: `/home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring/ds-trial-1-recipes/.android-generated/app/build/outputs/apk/debug/app-debug.apk`
Total build attempts: 4 (2 failing, 2 succeeding)
