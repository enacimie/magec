# Decisions log — trial-2 (Reading Log)

Every ambiguity in the brief and the choice made, recorded before the first build.

1. **Page count requiredness** — The brief marks only start date, rating and notes as
   optional; "a page count" is therefore treated as **required** (`int`, `min: "1"`,
   no upper bound since none was given).
2. **Rating type** — "optional rating from 0 to 5" does not say whether decimals are
   allowed. Chose `int` 0..5 (simplest validated range) with `widget: slider` for a
   pleasant input; the reference supports slider on numeric fields using min/max.
3. **Status default** — Not stated. Chose `Unread` as the natural initial state for a
   newly logged book (`default: "Unread"`).
4. **Author required on a book** — "Books are linked to authors" and the author "is
   picked from a dropdown when creating a book" ⇒ modeled as `type: relation,
   relationTo: Author, required: true`. The reference states relation fields are
   rendered as dropdowns automatically, satisfying "picked from a dropdown" with no
   extra configuration.
5. **Two-step guided form** — Implemented with `type: wizard` and an ordered `steps:`
   map ("Basic information" → title/author/pages, "Reading details" →
   status/startDate/rating/notes). The reference guarantees a wizard persists via the
   same save flow; "move between steps without losing values" is the built-in wizard
   behavior (the mini-app wizard section states the value model is shared across
   steps; the app.yaml wizard is described as "like form, plus steps").
6. **Summary of finished books** — Implemented as the list `summary` with
   `expression: count(books where status == "Finished")` (SEL collection form from the
   reference; plural entity name `books` inferred from the `count(tasks)` example).
7. **Sort / search / filter on the library list** — `sort: "title asc"`,
   `search: [title]`, `filter: [{field: status, type: chips}]` (chips over an enum).
8. **Author list "simple (name and bio)"** — list with `items: {title: name,
   subtitle: bio}`; still added AuthorDetail + AuthorForm because clicking a list item
   auto-navigates to the entity's detail route and the FAB needs a form target.
9. **Book list subtitle** — Chose `status` rather than the `author` relation: the
   reference only guarantees relation *labels* in detail screens, so a relation
   subtitle in a list could show a raw UUID. Displaying the status is safe.
10. **Annual goal setting** — Top-level `settings.annualGoal` (`int`, min 1, max 365,
    default "12"); the reference says the settings screen validates on input and never
    persists out-of-range values. Default written quoted as a string, following the
    `default: "value"` convention in the field-properties example.
11. **Settings screen name** — Named `SettingsScreen` to avoid any confusion with the
    top-level `settings:` map; the Settings tab points at this route.
12. **Bottom tabs** — Books (`library` icon), Authors (`person`), Settings
    (`settings`); all from the icon catalog. `start: BookList`.
13. **No plugins needed** — Everything in the brief (relations, wizard, settings,
    summary) is core DSL; declared no plugins.
14. **App id / name** — `com.magec.readinglog`, "Reading Log"; category "books"
    (free-form string, reference does not constrain values).
