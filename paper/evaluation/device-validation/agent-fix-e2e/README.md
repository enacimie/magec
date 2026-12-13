# Agent-fix E2E fixture

Regression fixture for the three pipeline defects that the autonomous-authoring
trials surfaced (see `../../agent-authoring/RESULTS.md`). It exercises all of
them in a single `app.yaml` so a plain `magec build` proves the fixes together,
not just under unit tests.

Behaviors covered:

- `Lista.sort: "createdAt desc"` and `Panel` list widget `sort: "updatedAt
  desc"`: sorting by the automatic entity fields, which the validator used to
  reject.
- `Panel` pie chart with `groupBy` but no `value`: record count per group (the
  old code fell through to a non-existent `amount` field and emitted
  non-compiling Kotlin).
- `Panel` bar chart with `value: cantidad`: numeric sum per group, kept working.
- `RegistroDetail` `requestPermission` button whose `onSuccess` chain does a
  `set` with `=nombre` and a nested `alarms.notify` call: the launcher is
  hoisted outside the conditional `item` binding, so the chain must resolve
  through the state (`permissionItem = state.item.dataOrNull()`), not `item.data`.
- `RegistroDetail` `set` with `=today`: SEL date expressions now emit
  fully-qualified `java.time.LocalDate.now()` so they compile on entities
  without a temporal field.

Build and check (from this directory):

```bash
cd paper/evaluation/device-validation/agent-fix-e2e
magec build
```

Expected: `BUILD SUCCESSFUL`, an APK under
`.android-generated/app/build/outputs/apk/debug/`, and generated code containing
`group.size.toLong()` (count chart), `permissionItem = state.item.dataOrNull()`
(hoisted chain), and `java.time.LocalDate.now()` (qualified SEL).

Verified 2026-12-13 with the rebuilt CLI jar (`magec-cli-0.3.0-all.jar`):
`magec build` succeeded; the APK installed on the Android 15 emulator
(`magec` AVD), launched to `MainActivity`, and the Layer-1 structural check on
the start screen reported 0 errors, 0 warnings, and 100 pct label coverage
(`layer1/l1.json`).
