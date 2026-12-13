# Decisions — ds-trial-3-plant-care

Ambiguities in the brief / reference, and the choice taken for each. Items 12–17
were forced by build errors (see `attempt-log.md`).

1. **"Indoor or outdoor location" modelling.** The brief does not say whether
   location is free text, a relation or a fixed set. Chosen: `enum` field
   `location` with values `Indoor` / `Outdoor`, required, default `"Indoor"`
   (a dropdown avoids typo-prone free text).

2. **Watering interval field name and bounds.** `wateringIntervalDays`,
   `min: "1"` (brief: "at least 1", enforced on save) and `max: "365"` as a
   sanity bound invented for the trial.

3. **`lastWatered` on a new plant.** `required: true` with `default: "now"`
   (the documented `date` default), so a new plant starts with today's date.

4. **How "watered today" is expressed — and its limit.** The action vocabulary
   has no "update this record's field" button and `detail` exposes no `save`.
   The documented way is a `call` whose `onSuccess` chain runs
   `set lastWatered = "=today"`, and that is what attempt 3 used. It does not
   compile: the generator emits `viewModel.setField("lastWatered", (LocalDate.now()))`
   in `PlantDetailScreen.kt` with no `import java.time.LocalDate`, so the build
   fails with "Unresolved reference 'LocalDate'". Entity computed fields cannot
   help either (attempt 4: the validator only allows *numeric* computed fields,
   so `computed: "today"` on a `date` field is rejected).
   Shipped instead: the action schedules the next reminder (see #5) and shows a
   confirmation; the watering date is written through the plant form's date
   picker (the Edit button). This is the one brief requirement the shipped DSL
   cannot implement from a button.

5. **`alarms.schedule` parameters are not in the reference.** The reference lists
   the actions (`schedule/cancel/cancelAll/list/notify`) and `config.channelName`
   but no parameter or result schema, and SEL has no documented date arithmetic.
   To get a working trigger I inspected the shipped plugin contract
   (`runtime/plugins/magec-plugin-alarms/AlarmsPlugin.kt`): params are
   `title`, `body?`, and one of `inMs` / `inMinutes` / `atEpochMs` /
   `date`+`time`; the result is `{id, triggerAt, when, exact, notificationsBlocked}`.
   Chosen: `inMinutes: "=wateringIntervalDays * 1440"` — SEL multiplication
   (also undocumented in the reference) turns the interval into a relative
   trigger N days from now, which is exactly "next watering day" without needing
   a date literal. `title` is the plant name (`"=name"`); `body` is a literal.

6. **Notification permission.** `use: [notifications, alarms]` **and** an explicit
   `requestPermission` (`notifications`) button with concrete text in both
   branches, because on Android 13+ the reminder cannot be posted without the
   runtime grant.

7. **`summary` expression for the total count.** The reference shows only
   `count(tasks)` / `count(entities)`. Chosen `count(plants)` (lowercase plural),
   which codegen resolves to the filtered item list size.

8. **Sort direction.** "Sorts by last watered date" has no direction. Chosen
   `lastWatered desc` (most recently watered first).

9. **List columns.** `items: {title: name, subtitle: species, trailing: lastWatered}`
   so the sort key is visible per row and the optional species is shown.

10. **Theme values.** `darkMode: system` and `rounding: medium` (not enumerated
    in the reference; `system` follows the device). Green Material hex colours.

11. **Extra list filter.** Added `filter: [{field: location, type: chips}]`
    (documented for enums) — the brief did not ask for it, but "indoor vs
    outdoor" is the obvious axis for a plant owner.

12. **`targetSdk`.** First build failed in `checkDebugAarMetadata`: the bundled
    runtime pins `androidx.core:core:1.15.0`, which requires compiling against
    API 35+, while `targetSdk: 34` made the project compile against android-34.
    The machine only has platforms 23/33/36 installed, so `targetSdk` was raised
    to `36` (valid compile platform, satisfies the dependency). This coupling
    (compileSdk follows targetSdk; the runtime needs 35+) is not mentioned in
    the reference.

13. **Alarms reminders screen.** Declared `Reminders` (`type: plugin`,
    `plugin: alarms`, `screen: reminders`) plus a detail button, so scheduled
    alarms can be inspected. First version also listed it under
    `navigation.routes`, which generated the same `composable("Reminders")`
    twice (a screen is already registered under its own name); the `routes`
    entry was removed (attempt 5). The reference does not warn about this
    duplication.

14. **Label of the watering action.** Kept "Watered today" (the brief's wording);
    the snackbar says "Next watering reminder scheduled." rather than claiming
    the date was stored, to avoid lying about what the button does.

15. **`config.channelName`.** "Plant watering reminders" (key is listed in the
    reference without a schema; verified as a plain string in the plugin).

16. **`lastWatered` type and precision.** Kept as `date` (not `datetime`): the
    brief says "the date it was last watered", and the alarms `date`/`time`
    form expects a `YYYY-MM-DD` date field.

17. **Build-attempt counting.** Seven build runs are logged in `attempt-log.md`:
    attempts 1–3 are the same `checkDebugAarMetadata` failure (attempt 2 was a
    rerun to rule out a transient failure, attempt 3 was the same build with
    `MAGEC_DEBUG=1` to read the hidden Gradle message), attempt 4 was the
    `LocalDate` codegen error, attempt 5 the computed-field validation error,
    attempt 6 succeeded and attempt 7 repeated the success after removing the
    duplicated `Reminders` route. All runs went through the shared `flock` lock.