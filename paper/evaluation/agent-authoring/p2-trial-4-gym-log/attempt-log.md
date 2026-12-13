# Attempt log — p2-trial-4-gym-log

## Attempt 1 — SUCCESS (no blocking errors)

- Command: `cd .../p2-trial-4-gym-log && flock .../.build-lock -c ".../dist/magec build"`
- Result: codegen passed validation ("Codegen complete (47 files)"), Gradle
  `BUILD SUCCESSFUL in 11s`, APK at
  `.android-generated/app/build/outputs/apk/debug/app-debug.apk` (22,464,060 bytes).
- Blocking error verbatim: none.
- Changes made: none (first and only attempt).

## Error categories encountered

| Attempt | Category | Notes |
|---------|----------|-------|
| 1       | none     | Built clean on first try |

## Reference sufficiency notes (non-blocking)

The reference was sufficient to author everything without an iteration, but a few
points are only inferable, not stated explicitly, and were risk areas:

1. **SEL entity references in `summary`/widget expressions** — the doc shows
   `count(tasks)` for a `Task` entity (lowercase plural) but never states the
   resolution rule (entity name vs `pluralLabel`). I used lowercase plural and it
   validated.
2. **"One bar per record" charts** — the brief's "bar chart of minutes per workout"
   has no documented direct equivalent; the chart widget is groupBy-based. I mapped it
   to `groupBy: name, value: durationMinutes` (documented sum-per-group semantics).
   Whether `groupBy` accepts a non-enum text field is not stated; it validated.
3. **`relationList` with `required`/`optional`** — the doc explains the multi-select
   rendering but not nullability semantics of the field; I left both flags off.
4. **List `items.trailing` semantics** — the doc names the property but not whether it
   accepts a bare field name vs SEL; I used a plain field name (`durationMinutes`),
   consistent with `title`/`subtitle` in the CRUD example. It validated.
5. **Summary on `currency` optional field** — `sum(workouts, fee)` over a nullable
   currency is not explicitly addressed (only "must be numeric"); it validated.
