# Decisions — Gym Log trial

1. **Muscle group fixed set.** Implemented as an `enum` field `muscleGroup` on
   `Exercise` with values: Chest, Back, Legs, Shoulders, Arms, Core, Cardio.
   Rationale: a "sensible fixed set" of the standard training groups; `enum`
   gives a real dropdown and lets the exercise list offer chips filtering.
2. **Duration unit.** Stored as `int` field `durationMin` ("Duration (minutes)")
   with `min: 1`, `max: 600` so validation rejects nonsense sessions.
3. **Session fee.** `currency` field `fee` marked `optional: true`, so a workout
   may have no fee at all (null) and it does not corrupt the money total.
4. **Workout datetime.** `datetime` field `performedAt`, `default: "now"` per the
   reference's documented "now" default for date/datetime.
5. **Exercises performed.** `relationList` field `exercises` pointing to
   `Exercise`; the reference states `relationList` renders as a checkbox
   multi-select dropdown, which is exactly the requested multi-select, and it is
   included in the workout edit form (`WorkoutForm.fields`).
6. **Summary syntax.** Used `count(workouts)`, `sum(workouts, durationMin)` and
   `sum(workouts, fee)` in the workouts list `summary`, matching the SEL reference
   form `sum(entities, field)` and the dashboard example `count(tasks)` (entity
   name lowercased + plural `s`).
7. **Dashboard.** Two `stat` widgets (count of workouts, average duration) plus a
   `bar` chart with `groupBy: name`, `value: durationMin` ("minutes per workout").
   Entities lowercased plural used the same way in `avg(workouts, durationMin)`.
8. **List items.** Workout list shows name as title, performedAt as subtitle and
   durationMin as trailing value (the three required summary numbers live in the
   `summary` block instead). Exercise list shows name / muscleGroup.
9. **Navigation shape.** `bottomTabs` with Workouts, Exercises, Stats as tabs;
   detail and form screens are declared as `routes` with `params: {id: string}`
   following the CRUD pattern of the reference (list FAB navigates to the form
   route without an id, as in the reference example).
10. **No plugins declared.** Nothing in the brief needs a plugin; keeping the
    plugin list empty keeps the APK minimal. No network, no permissions beyond
    defaults, so `use:` is omitted.
11. **Delete confirmations.** Both detail screens offer Delete with a `confirm:`
    string so destructive taps get a real dialog.
12. **Exercise list filter.** Added `filter: [{field: muscleGroup, type: chips}]`
    (documented enum chips filter) so the catalog can be browsed per muscle group.
13. **Theme enums.** The reference lists `theme: {primary, secondary, surface,
    darkMode, rounding}` without domains. The validator requires
    `darkMode: always|never|system` and `rounding: none|small|medium|large`, so the
    final values are `darkMode: system` (follow the device) and `rounding: medium`
    (comfortable default). Colors: primary `#1565C0`, secondary `#00796B`,
    surface `#FAFAFA` — MagecTheme enforces AAA contrast on top.
14. **targetSdk 35.** The generated Gradle project sets `compileSdk` equal to the
    declared `targetSdk`; the bundled `androidx.core:core(-ktx):1.15.0` require
    compileSdk 35. Chose `targetSdk: 35` (kept `minSdk: 26`) instead of dropping
    dependencies, which app.yaml cannot control anyway.
15. **Average-duration stat shape.** A `sum`/`avg` stat needs the numeric field in a
    separate `value:` key (`expression: "avg(workouts)", value: durationMin`);
    `avg(workouts, durationMin)` inside `expression` is rejected, while the same
    two-argument shape is accepted in the list `summary` expressions.
16. **Money total.** `sum(workouts, fee)` in the list summary; the fee is optional so
    the aggregate only adds sessions that have a fee.