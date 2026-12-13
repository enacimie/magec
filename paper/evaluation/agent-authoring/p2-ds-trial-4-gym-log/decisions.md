# Decisions — Gym Log (p2-ds-trial-4-gym-log)

Ambiguities found in the brief and the choice made for each.

1. **Target muscle group set.** The brief says "pick a sensible fixed set" and does
   not name one. Chose an 8-value enum on `Exercise.muscleGroup`:
   `Chest, Back, Shoulders, Arms, Core, Legs, Glutes, FullBody`.
   Values are single tokens (no spaces) to keep enum matching/quotes simple; the
   form renders a dropdown, the list a chip filter.

2. **Muscle group cardinality.** "A target muscle group" is singular, so
   `muscleGroup` is a single required `enum`, not a list.

3. **Exercise catalog is a full CRUD entity.** The brief says "The exercise list
   manages the catalog", so `Exercise` gets list + detail + form (create/edit/delete),
   not just a list screen.

4. **Workout duration unit/precision.** "duration in minutes" -> `int`
   `durationMinutes` with `min: 1` / `max: 600` (10 h ceiling catches typos);
   integer because the brief gives no fractional-minute need.

5. **Session fee optionality/type.** "optional session fee stored as a currency
   amount" -> `currency` with `optional: true` (nullable), so a workout without a
   fee is possible. Currency is stored in cents and formatted by the runtime.

6. **Datetime default.** "a datetime (defaulting to now)" -> `datetime` field
   `performedAt`, required, `default: "now"` (the documented keyword form).

7. **Exercise multi-select.** "the list of exercises performed, chosen with a
   multi-select" -> `relationList` with `relationTo: Exercise`, optional (a workout
   without catalogued exercises stays valid). This is the documented multi-select
   renderer, so no plugin/component was needed.

8. **Field/route naming.** `performedAt` (not `date`), screen/route names
   `WorkoutList/WorkoutDetail/WorkoutForm` and `ExerciseList/ExerciseDetail/
   ExerciseForm`, dashboard route `Stats`. Detail and form routes declare
   `params: {id: string}` per the reference.

9. **Main list summary semantics.** The brief asks for "total count, total minutes,
   and total money spent" on the workout list. Implemented as three `summary:`
   entries: `count(workouts)`, `sum(workouts, durationMinutes)`,
   `sum(workouts, sessionFee)`. The reference does not state how `sum` treats an
   optional currency field; this was left as-is for the first build and adjusted
   only if the validator rejected it.

10. **Dashboard: which entity the widgets read.** "number of workouts, average
    duration, and a bar chart of minutes per workout" -> two `stat` widgets on
    `Workout` (`count(workouts)`, `avg(workouts, durationMinutes)`) plus one
    `bar` chart with `groupBy: name` and `value: durationMinutes`. Grouping by the
    workout name means one bar per logged workout, which matches "minutes per
    workout"; grouping by a categorical field would have collapsed workouts
    instead. `entity:` is set explicitly on every widget (reference pitfall #6).

11. **Why `value:` on the average stat.** The reference makes `value` required
    for `sum`/`avg` stats; `durationMinutes` is numeric, so it satisfies that
    requirement.

12. **Bottom tabs.** `navigation.type: bottomTabs` with exactly the three requested
    destinations in the brief's order: Workouts (`list` icon), Exercises
    (`category` icon), Stats (`chart` icon). `start: WorkoutList`. Detail/form
    screens are non-tab `routes`.

13. **Navigation extras.** A `search: [name]` on both lists and a
    `muscleGroup` `chips` filter on the exercise list were added as usability
    affordances: both are supported by the reference and neither changes the
    requested behaviour. Detail screens offer Edit/Delete, forms offer
    save-on-submit plus delete.

14. **No plugins, permissions or secrets.** Nothing in the brief needs them:
    relations, summary aggregates, dashboard widgets and the multi-select are all
    core DSL features. Declaring none keeps the APK minimal.

15. **Theme.** No brand given: primary `#1565C0`, secondary `#00897B`,
    surface `#FAFAFA`, `darkMode: system`, `rounding: medium`.

16. **No seed data.** The reference offers no seeding mechanism, so the app starts
    with an empty catalog and both lists show their declared empty states.