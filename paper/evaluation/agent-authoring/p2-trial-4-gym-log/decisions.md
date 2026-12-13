# Decisions — p2-trial-4-gym-log (round 2, post-fix)

Authoring done exclusively from `reference/AGENTS-frozen-2.md`. No other app.yaml or
example was read.

## Ambiguities in the brief and chosen resolutions

1. **"Target muscle group (pick a sensible fixed set)"** → `enum` field
   `Exercise.muscleGroup` with values `[Chest, Back, Legs, Shoulders, Arms, Core]`.
   Classic 6-way split; enum renders as a select in forms and enables `chips`
   filtering in the exercise list.

2. **"Dashboard ... bar chart of minutes per workout"** → the reference chart widget
   requires `entity` + `groupBy` (+ optional numeric `value`); there is no "one bar per
   record" mode documented. Chose `{kind: bar, entity: Workout, groupBy: name,
   value: durationMinutes}`: each workout name becomes a group and its minutes are
   summed, i.e. total minutes per workout (name). Semantics ("providing `value` sums
   that numeric field per group") are explicitly documented, so this is faithful.

3. **"List of exercises performed, chosen with a multi-select"** → `relationList`
   field `Workout.exercises` with `relationTo: Exercise`. The reference states
   `relationList` renders as a real multi-select dropdown (checkbox per option) in
   forms, and detail shows related labels. Including the field in the edit form's
   `fields:` is the multi-select.

4. **"Optional session fee stored as a currency amount"** → `fee: {type: currency,
   optional: true, min: "0"}`. The reference confirms currency is numeric-valid for
   `sum`, stored as Long cents. Optional makes it nullable; the list summary uses
   `sum(workouts, fee)`.

5. **"A workout has a datetime (defaulting to now)"** → `performedAt: {type: datetime,
   default: "now"}` — the reference documents `"now"` as the date/datetime default.

6. **Summary on the main list** → list-screen `summary:` map with three entries:
   `count(workouts)`, `sum(workouts, durationMinutes)`, `sum(workouts, fee)`. SEL
   collection references use the lowercase plural of the entity name (`count(tasks)`
   for Task in the reference examples), so `workouts` for Workout.

7. **"The exercise list manages the catalog"** → full CRUD for Exercise: list with FAB
   → form, item click → detail, detail with Edit/Delete. Added `filter:
   [{field: muscleGroup, type: chips}]` and `search: [name]` as a reasonable extra for
   a catalog (documented, low risk).

8. **Bottom tabs order** → Workouts (start), Exercises, Stats — the brief lists them
   in that order. Tab routes point directly at the list/dashboard screens (routes must
   exist as screens or routes; screens with those names exist).

9. **Detail/Form routes** → registered as `WorkoutDetail/WorkoutForm/ExerciseDetail/
   ExerciseForm` with `params: {id: string}` per the reference (required so list-item
   click and Edit navigation receive the entity id).

10. **Icons** → all from the catalog: `list`, `category`, `chart`, `add`, `edit`,
    `delete`.

11. **No plugins / no `use:` tokens** → everything (Room persistence, charts, multi-
    select) is core DSL; declaring nothing keeps the APK minimal.

12. **Form `onSave`** → `[{type: save, validate: true}, {type: back}]` exactly as the
    reference's CRUD pattern.
