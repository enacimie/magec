# Attempt log — trial-3-plant-care

## Attempt 1 (2026-12-13)
- Initial authoring from AGENTS-frozen.md only.
- Blocking error verbatim:
  `app.yaml: YAML parse error: Value for 'app' is invalid: Property 'versionCode' is required but it is missing.`
- Category: schema/required property (reference lists `versionCode` among app
  keys but never states it is required).
- Changes: added `versionCode: 1` to `app:`.

## Attempt 2 (2026-12-13)
- Category: codegen bug (Kotlin compile failure, not a validation error).
- Blocking error verbatim:
  ```
  e: .../generated/screen/PlantDetailScreen.kt:136:106 Unresolved reference 'item'.
  e: .../generated/screen/PlantDetailScreen.kt:136:210 Unresolved reference 'item'.
  e: .../generated/screen/PlantDetailScreen.kt:139:58 Unresolved reference 'LocalDate'.
  e: .../generated/screen/PlantDetailScreen.kt:203:82 Unresolved reference 'LocalDate'.
  ```
- Diagnosis (read-only inspection of my generated file):
  1. A `call` nested in a `requestPermission` `onSuccess` is emitted twice;
     the copy hoisted into the permission launcher (top of the composable)
     references `item.data.*` outside the `when (val item = state.item)`
     binding → unresolved `item`.
  2. `=today` in an action param/value transpiles to bare `LocalDate.now()`
     and screen files never import `java.time` (the generator's
     qualification pass runs only on the list-summary expression path) →
     unresolved `LocalDate`.
- Changes: "Watered today" became a direct `type: call` button; notifications
  became a separate `requestPermission` button with literal-only branches;
  tried a date carrier via `todayCarrier: {type: date, computed: "today"}`;
  alarms.schedule params corrected from the plugin's published sources
  (`title` required; triggers `inMs`/`inMinutes`/`atEpochMs`/`date`+`time`;
  plugin generates its own id — my `id` param was meaningless); reminder
  offset `inMinutes: "=wateringIntervalDays * 1440"` (SEL arithmetic is
  undocumented in the reference but supported by the transpiler).

## Attempt 3 (2026-12-13)
- Category: schema constraint (undocumented).
- Blocking error verbatim:
  `app.yaml:entities.Plant.fields.todayCarrier: Computed field 'todayCarrier' must be numeric (int, decimal or currency): the generated getter is Long`
  `Suggestion: Declare type: int, decimal or currency, or compute text in the screen instead.`
- Diagnosis: computed fields cannot be dates. Bytecode study of
  SelTranspiler: the only current-time roots are `today` → bare
  `LocalDate.now()` and `now` → bare `Instant.now()`; unknown path roots
  without an entity context pass through raw. Neither class is ever imported
  into screen files → in Magec 0.3.0 the current date is not expressible in
  any screen action code.
- Changes: removed the carrier field; probed
  `value: "=java.time.LocalDate.now()"` for the set action.

## Attempt 4 (2026-12-13)
- Category: SEL syntax (function-call whitelist in the parser).
- Blocking error verbatim:
  `codegen: SEL error in detail screen 'PlantDetail' action 'Watered today'.onSuccess.value: "java.time.LocalDate.now()" (Unexpected character '(' at position 23) — cause: Unexpected character '(' at position 23`
- Diagnosis: `(` is only accepted after whitelisted SEL function names; FQCN
  pass-through is impossible. Confirmed: no offline, codegen-safe way to
  obtain today's date in a detail action. The only remaining "today" source
  is an action-result string (`${result.x}` compiles as concatenation, and
  the detail VM parses ISO date strings for `date` fields).
- Changes: "Watered today" = `http.get https://worldtimeapi.org/api/ip`
  (jsonpath `.datetime`) → `text.extract` regex `[0-9]{4}-[0-9]{2}-[0-9]{2}`
  → `set lastWatered = ${result.value}` + `alarms.schedule`
  (`inMinutes = interval*1440`); `onError` fallback still schedules the
  reminder and instructs the user to update the date in the form (honest
  offline degradation). Declared `use: [internet]` + plugins `http`, `text`
  (result contracts `{status, body, value, url}` and `{value}` taken from the
  plugins' published sources — neither is documented in the reference).

## Attempt 5 (2026-12-13)
- Blocking error: none. `BUILD SUCCESSFUL`.
- Output: `.android-generated/app/build/outputs/apk/debug/app-debug.apk`
  (22,436,919 bytes).
- Note: no change was needed; the YAML compiled as authored.

## Attempt 6 (2026-12-13)
- Not error-driven: hardening pass. The alarms plugin returns
  `notificationsBlocked=true` in the schedule Success map when notification
  permission is denied (documented in the reference); the old snackbar
  claimed success regardless. Added `if left: "${result.notificationsBlocked}"
  eq "true"` branching both snackbars.
- Blocking error: none. `BUILD SUCCESSFUL`. Fresh APK at the same path
  (10:43). Generated line 203 confirms the branch:
  `if (ConditionEval.compare(((pluginResult2.data["notificationsBlocked"]...)), "eq", "true"))`
