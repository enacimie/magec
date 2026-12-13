# Attempt log — trial-4-gym-log

## Attempt 1
- Action: initial build of app.yaml as authored from the frozen reference.
- Blocking error (verbatim):
  ```
  ERRORS:
    app.yaml:screens.Stats.widgets[1].value: Widget with sum/avg requires 'value' (the numeric field to aggregate)
    Suggestion: Add 'value: <numericField>'.
  app.yaml validation failed.
  ```
- Error category: dashboard widget schema (sum/avg stat requires a separate `value` property, not documented in the reference's Widget Properties section).
- Changes: added `value: durationMinutes` to the `avg` stat widget in Stats.

## Attempt 2
- Action: rebuild after adding `value` to the avg stat widget.
- Blocking error: NONE — validation passed, codegen produced 47 files, Gradle
  `BUILD SUCCESSFUL in 34s`.
- Output: `.android-generated/app/build/outputs/apk/debug/app-debug.apk`
- Changes: none needed; trial complete (2 attempts total).
