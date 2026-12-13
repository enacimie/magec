# Attempt log — ds-trial-3-plant-care

Build command (exact, from the workspace):

```
flock /home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring/.build-lock -c "/home/x/Escritorio/Code/Simploid/dist/magec build"
```

Attempt 3 is the same command with `MAGEC_DEBUG=1` in front (the wrapper only
prints the underlying Gradle failure under that flag); every other attempt is
the exact command above.

---

## Attempt 1 — FAILED (dependency / compileSdk)

Blocking error (the wrapper hides the Gradle detail unless `MAGEC_DEBUG=1`; the
verbatim text below comes from attempt 3's diagnostic run of the same graph):

```
Execution failed for task ':app:checkDebugAarMetadata'.
> A failure occurred while executing com.android.build.gradle.internal.tasks.CheckAarMetadataWorkAction
   > 2 issues were found when checking AAR metadata:
     1.  Dependency 'androidx.core:core:1.15.0' requires libraries and applications that
         depend on it to compile against version 35 or later of the Android APIs.
         :app is currently compiled against android-34.
     2.  Dependency 'androidx.core:core-ktx:1.15.0' requires libraries and applications that
         depend on it to compile against version 35 or later of the Android APIs.
         :app is currently compiled against android-34.
```

Note: YAML validation and codegen had already succeeded (32 files); this is a
toolchain/platform mismatch, not an authoring error. `targetSdk: 34` made the
generated project compile against android-34 while the bundled runtime pins
androidx.core 1.15.0 (needs API 35+). `$ANDROID_HOME/platforms` contains
android-23, android-33 and android-36 only (no 35).

Changes: none in this attempt.

## Attempt 2 — FAILED (same dependency/compileSdk error)

Identical failure, to rule out a transient Gradle state. `checkDebugAarMetadata`
fails in ~2 s, reproducible.

Changes: none in this attempt.

## Attempt 3 — FAILED (same error, diagnostic run)

`MAGEC_DEBUG=1` run of the same build to obtain the actual message quoted in
attempt 1. Confirmed the cause; also confirmed that app.yaml validation and
codegen pass.

Changes: `targetSdk: 34` → `targetSdk: 36` (the only installed platform that
satisfies the androidx requirement; compileSdk follows targetSdk).

## Attempt 4 — FAILED (generated-code compile error: SEL `today`)

Blocking error (verbatim):

```
> Task :app:kspDebugKotlin
> Task :app:compileDebugKotlin FAILED
e: file:///home/x/Escritorio/Code/Simploid/paper/evaluation/agent-authoring/ds-trial-3-plant-care/.android-generated/app/src/main/java/com/magec/plantcare/generated/screen/PlantDetailScreen.kt:193:78 Unresolved reference 'LocalDate'.
```

Cause: the "Watered today" chain used
`{type: set, field: lastWatered, value: "=today"}` (the documented way to write
today's date). The generator emitted:
`viewModel.setField("lastWatered", (LocalDate.now()))`
with no `import java.time.LocalDate` in the screen file (`CodegenUtils.qualifySelReferences`
is applied only to list filters / summary predicates / entity computed fields).
Attempt 1's error is gone (targetSdk change worked); this is a new, authored
error class: a documented SEL reference producing uncompilable screen code.

Changes: tried to keep the date out of the screen file by computing it in an
entity computed field —
`wateredToday: {type: date, computed: "today"}` — and setting
`lastWatered = "=wateredToday"`.

## Attempt 5 — FAILED (validation rule: computed fields must be numeric)

Blocking error (verbatim):

```
ERRORS:
  app.yaml:entities.Plant.fields.wateredToday: Computed field 'wateredToday' must be numeric (int, decimal or currency): the generated getter is Long
  Suggestion: Declare type: int, decimal or currency, or compute text in the screen instead.
```

The reference describes `computed` as an arbitrary SEL expression and lists
`today` as a SEL reference, but the validator only allows numeric computed
fields — so a date cannot be materialised that way either.

Changes:
- dropped `wateredToday`;
- rebuilt the watering action around the alarms plugin: `title: "=name"`,
  `body` literal, `inMinutes: "=wateringIntervalDays * 1440"` (interval → relative
  trigger; `alarms.schedule` accepts `inMs`/`inMinutes`/`atEpochMs`/`date`+`time`),
  `onSuccess` shows a snackbar instead of writing `lastWatered`;
- added the alarms `reminders` plugin screen (`Reminders`) and a detail button;
- added a `location` chip filter to the list.

## Attempt 6 — SUCCESS (APK produced)

`BUILD SUCCESSFUL in 9s`; `.android-generated/app/build/outputs/apk/debug/app-debug.apk`
(22,420,479 bytes). Generated code spot-checked: the schedule call carries
`"title" to (item.data.name)`, `"inMinutes" to ((item.data.wateringIntervalDays * 1440))`;
the list summary computes `total = items.size.toLong()`; the manifest declares
`POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`.

Change after this point: none in app.yaml — but reading the generated
`NavGraph.kt` showed the `Reminders` plugin screen registered **twice**
(`composable("Reminders")` from the screen itself and again from
`navigation.routes`), which is a duplicated navigation destination at runtime.

## Attempt 7 — SUCCESS (final, duplicate-route fix)

Removed the `Reminders` entry from `navigation.routes` (the screen is already
registered under its own name). Result: `BUILD SUCCESSFUL in 6s`; `NavGraph.kt`
now contains a single `composable("Reminders")`; APK rebuilt at
`.android-generated/app/build/outputs/apk/debug/app-debug.apk`.

Final artifact: `.android-generated/app/build/outputs/apk/debug/app-debug.apk`
(22,420,479 bytes, 473 entries).

Summary: 7 build runs — 5 failures (1 dependency/compileSdk ×3, 1 SEL/codegen
`LocalDate`, 1 validation-rule computed-type) and 2 successes (attempt 7 final).
Nothing under `.android-generated` was edited by hand.