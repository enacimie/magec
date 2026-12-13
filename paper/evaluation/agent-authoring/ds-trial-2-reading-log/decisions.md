# Decisions — Reading Log

Ambiguities in the brief and the choices made (autonomous trial, no human available).

1. **Wizard step split.** The brief says "basic information first, then reading
   details" but does not enumerate which fields belong to each step. Chosen:
   - Step 1 "Basic information": `title`, `author`, `pageCount`.
   - Step 2 "Reading details": `status`, `startDate`, `rating`, `notes`.
   Both steps share the wizard's single form state, so moving back/forward keeps
   entered values (the reference documents this for `wizard` screens).

2. **Rating precision.** "optional rating from 0 to 5" — interpreted as a whole
   number (int) with `min: "0"` and `max: "5"`, not a decimal (e.g. no 3.5).

3. **Rating 0 vs unrated.** `rating` is `optional: true`, so "no rating" is the
   null value; 0 is a legitimate explicit rating. No separate flag added.

4. **Reading status field name.** Named `status` (enum `Unread`, `Reading`,
   `Finished`, default `Unread`) so the list filter uses `{field: status, type: chips}`.

5. **Page count validation.** `pageCount` is required int with `min: "1"` to
   reject zero/negative pages. `max` left unset.

6. **Summary collection reference.** The reference writes summary expressions as
   `count(<collection>)` (e.g. `count(tasks)` for entity `Task`). Used the
   lowercased plural of the entity, `books`, with a `where` clause:
   `count(books where status == "Finished")`. If the validator rejects the plural
   or the inline `where`, the fallback is a plain `count(books)` summary plus a
   `Reading` count, or a separate dashboard; recorded here for traceability.

7. **Author selection.** `author` on `Book` is a `relation` field
   (`relationTo: Author`), which the reference renders as an accessible dropdown
   in forms — satisfying "picked from a dropdown when creating a book" with no
   extra construct.

8. **Author list contents.** "simple (name and bio)": list items show `name` as
   title and `bio` as subtitle, sorted by `name asc`, with search over `name`.
   `bio` is optional, so its subtitle may be null (null-safe rendering is
   automatic).

9. **Settings screen.** Modeled as a `settings`-type screen named
   `SettingsScreen` (not "Settings") to avoid sharing a key with the tab label /
   settings vocabulary. One section, "Reading goal", containing the single
   `annualGoal` int setting with `min: "1"`, `max: "1-365"` bounded as
   `min: "1"`, `max: "365"`, default `"12"`.

10. **Settings route/tab.** Third bottom tab labeled "Settings" pointing at
    `SettingsScreen`; the goal is only persisted/validated (the settings screen
    type does not render progress widgets, and the brief does not ask for one).

11. **Search scope.** "searches by title" — `search: [title]` only; author names
    are not searchable in the library list.

12. **Delete affordances.** Detail screens get Edit (navigate to the form/wizard)
    and Delete (with a confirmation dialog). Delete navigates back automatically
    via the generated save/delete flow.

13. **No plugins declared.** The brief needs no camera, AI, maps, notifications,
    etc.; keeping the plugin list empty keeps the APK minimal. Author dropdown,
    wizard, filter, summary and settings are all core features.

14. **Theme omitted.** The brief says nothing about colors; the default generated
    theme is used rather than guessing at `rounding` / color formats that the
    reference does not specify (contrast AAA is automatic anyway).

15. **App identity.** `id: com.example.readinglog`, `version: 1.0.0`,
    `versionCode: 1`, minimal `app:` block (no minSdk/targetSdk/category, whose
    accepted ranges/casing the reference does not document).

16. **Empty states and labels.** English UI strings, chosen freely (the reference
    notes generated UI text lives in `strings.xml` and is localizable).