# Decisions — trial-4-gym-log

Ambiguities in the brief and the choices made (reference read in full before
authoring; no other app.yaml/example consulted, per protocol):

1. **Fixed set of muscle groups** — the brief says "pick a sensible fixed set".
   Chose a common bodybuilding split as the enum values:
   `Chest, Back, Legs, Shoulders, Arms, Core, Full Body, Cardio`. Made the
   field `required: true` (every exercise should have a target group).

2. **"Bar chart of minutes per workout"** — the reference chart widget
   requires `groupBy: fieldName` and `value: fieldName`. Grouping by a
   datetime field's behavior is unspecified, so I group by the workout `name`
   (one bar per workout label) with `value: durationMinutes`. This is the
   closest documented construct to "minutes per workout".

3. **SEL collection names** — the reference only shows `count(tasks)` /
   `sum(entities, field)`. I infer the collection reference is the lowercased
   plural of the entity name: `workouts` for `Workout`. If validation rejects
   it I'll switch to the declared `pluralLabel`.

4. **List summary "total money spent"** — expressed as
   `sum(workouts, fee)`; `fee` is an optional currency field, so rows without
   a fee are assumed to contribute 0 (undocumented null-handling of sum).

5. **Exercises multi-select optionality** — the brief says a workout has "the
   list of exercises performed, chosen with a multi-select", but doesn't say
   a workout must have at least one exercise. Declared
   `exercises: {type: relationList, relationTo: Exercise, required: false}` so
   a bodyweight/quick session can be logged with none.

6. **Duration** — `int` with `min: "0"` (validated on save per reference).
   Kept required.

7. **Fee** — `currency` type (stored as cents by codegen, displayed via
   CurrencyFormatter) and `optional: true` per the brief ("optional session
   fee").

8. **Navigation** — bottom tabs route directly to the three tab screens
   (`WorkoutList`, `ExerciseList`, `Stats`); detail and form screens are
   stack `routes` with `params: {id: string}` per the documented pattern.
   Start screen: `WorkoutList`.

9. **Workout list ordering** — `sort: "date desc"` so the most recent session
   appears first (not stated in brief; sensible default for a log).

10. **Detail screens** — both entities get a detail screen (the list
    auto-navigates to "the detail route for that entity" on item click, so
    `WorkoutDetail`/`ExerciseDetail` routes must exist). Workout detail offers
    Edit/Delete; Exercise detail offers Edit/Delete with confirmation.

11. **App id / metadata** — not specified: `com.magec.gymlog`, version 1.0.0,
    versionCode 1. No theme/colors required by the brief, so theme is omitted.

12. **Plugins** — none needed: multi-select (relationList), currency, datetime
    pickers, dashboards/charts and list summaries are core DSL features.

## Reference gaps discovered during the trial

- **Dashboard stat `value` requirement (caused the only blocking error)**: the
  reference's "Widget Properties" section shows `stat` widgets with only
  `entity/label/expression`, and reserves `value: fieldName` for `chart`. The
  validator additionally requires `value` (the numeric field) on any
  `sum`/`avg` stat. The reference does not document this, nor does it show
  whether `expression` should then still carry the second argument (I kept
  `avg(workouts, durationMinutes)` + `value: durationMinutes` and it
  validated and compiled).
- **SEL collection names**: the reference only illustrates `count(tasks)`; the
  exact resolution rule (lowercase name + "s" vs. `pluralLabel`) is not
  stated. `count(workouts)` / `sum(workouts, fee)` validated fine, but this
  was guesswork that could have failed on irregular plurals.
- **`sum` over an optional (nullable) currency field** (`fee`): null handling
  in aggregate expressions is not documented; assumed nulls contribute 0.
- **Chart semantics for "per item" bars**: the reference does not explain how
  `groupBy` behaves with unique/continuous fields, so the "minutes per
  workout" chart design (group by `name`) could not be validated against
  documented behavior — accepted by the validator, runtime rendering untested.
