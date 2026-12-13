# Attempt log — Gym Log trial

## Attempt 1
Command: `flock .build-lock -c "/home/x/Escritorio/Code/Simploid/dist/magec build"`

Blocking error (verbatim):
```
[1/3] Ensuring runtime bundle + SDK...
  ✓ SDK ready
ERRORS:
  app.yaml: YAML parse error: Value for 'theme' is invalid: Value for 'darkMode' is invalid: Value 'false' is not a valid option, permitted choices are: always, never, system
app.yaml validation failed.
```

Category: schema/value error — undocumented enum domain (`theme.darkMode`).
Change: `theme.darkMode: false` -> `theme.darkMode: system`.
Note: the reference top-level schema lists `theme: {primary, secondary, surface, darkMode, rounding}`
without stating that `darkMode` is an enum of `always|never|system` (a boolean is the
natural guess). Recorded in decisions.md.

## Attempt 2
Command: same as attempt 1.

Blocking error (verbatim):
```
[1/3] Ensuring runtime bundle + SDK...
  ✓ SDK ready
ERRORS:
  app.yaml: YAML parse error: Value for 'theme' is invalid: Value for 'rounding' is invalid: Value '8' is not a valid option, permitted choices are: large, medium, none, small
app.yaml validation failed.
```

Category: schema/value error — undocumented enum domain (`theme.rounding`).
Change: `theme.rounding: 8` (dp, the natural reading) -> `theme.rounding: medium`.
Note: second undocumented theme enum in a row; the reference gives no domain for
either `darkMode` or `rounding`.

## Attempt 3
Command: same as attempt 1.

Blocking error (verbatim):
```
[1/3] Ensuring runtime bundle + SDK...
  ✓ SDK ready
ERRORS:
  app.yaml:screens.Stats.widgets[1].value: Widget with sum/avg requires 'value' (the numeric field to aggregate)
  Suggestion: Add 'value: <numericField>'.
app.yaml validation failed.
```

Category: dashboard widget / SEL argument shape.
Change: stat widget `expression: "avg(workouts, durationMin)"` ->
`expression: "avg(workouts)", value: durationMin`. The reference's Widget Properties
block documents `expression` as `count(entities) | sum(...) | avg(...)` and separately
documents `value: fieldName` only for `chart`, so the numeric field for a sum/avg stat
was not documented (validator requires it as a separate `value` key).
Note: the list `summary` expressions with the same `sum(workouts, durationMin)` shape were
accepted by the validator, so summary and widget accept different syntaxes.

## Attempt 4
Command: same as attempt 1.

Result: **failure, environmental/toolchain**.
```
  > Task :app:checkDebugAarMetadata FAILED
  FAILURE: Build failed with an exception.
  BUILD FAILED in 1s
Build failed with exit code 1
```
No app.yaml diagnostic was printed (magic hint: `set MAGEC_DEBUG=1`).

## Attempt 5
Command: same as attempt 1 (identical setup, to see whether attempt 4 was flaky).

Result: **failure, same as attempt 4** (identical `checkDebugAarMetadata` failure, 625ms).

Diagnostic run (not counted as a separate authoring attempt, same build command plus
`MAGEC_DEBUG=1`, used only to read the suppressed Gradle error):
```
* What went wrong:
Execution failed for task ':app:checkDebugAarMetadata' (registered by plugin 'com.android.internal.application').
> A failure occurred while executing com.android.build.gradle.internal.tasks.CheckAarMetadataWorkAction
   > 2 issues were found when checking AAR metadata:

       1.  Dependency 'androidx.core:core:1.15.0' requires libraries and applications that
           depend on it to compile against version 35 or later of the Android APIs.

           :app is currently compiled against android-34.

       2.  Dependency 'androidx.core:core-ktx:1.15.0' requires libraries and applications that
           depend on it to compile against version 35 or later of the Android APIs.
```
Category: toolchain/SDK level (not the app model): the generated Gradle project sets
`compileSdk` = the declared `targetSdk`, and the bundled AndroidX deps need API 35.
Change: `app.targetSdk: 34` -> `35` (SDK platform android-35 is present in `~/.magec/android-sdk`).
Reference gap: the reference never mentions `compileSdk` or a minimum `targetSdk` for the
runtime bundle, and its sample metadata gives no guidance.

## Attempt 6
Command: same as attempt 1, with `app.targetSdk: 35`.

Result: **SUCCESS**
```
[1/3] Ensuring runtime bundle + SDK...
  ✓ SDK ready
  ✓ Codegen complete (47 files)
[2/3] Building debug...
  ...
  > Task :app:assembleDebug
  BUILD SUCCESSFUL in 7s
[3/3] Done.
Output: .android-generated/app/build/outputs/apk/debug/app-debug.apk
```
APK present: `.android-generated/app/build/outputs/apk/debug/app-debug.apk` (22,464,792 bytes).

Total: 6 build shell invocations (one of which was the `MAGEC_DEBUG=1` diagnostic
re-run of the mandated command), 5 distinct app.yaml iterations, 1 successful build.