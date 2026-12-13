# Decisions — Reading Log (round 2)

Ambiguities in the brief and how I resolved them, plus reference gaps I hit.

1. **Wizard save flow.** The brief asks for a two-step book form; the reference
   says a wizard is "like a form, plus `steps:`" and that it persists "via the
   same save flow". I gave the wizard an explicit `onSave: [save(validate),
   back]`, mirroring the documented form pattern, so required-field validation
   is explicit rather than implicit in the built-in Save button.

2. **Wizard steps + `fields:` list.** The reference says ungrouped fields land in
   the final step, but does not say whether `fields:` is required for a wizard.
   I declared both `fields:` (all seven, in reading order) and `steps:`, so the
   field order and the step grouping agree.

3. **Book list subtitle.** The brief only requires title search, status filter,
   title sort and a finished-books summary. Relations are only documented as
   rendered as labels in *detail* screens, so I did not use `author` as the list
   subtitle (risk of showing a raw UUID); `notes` is used instead and the
   relation is shown in the detail screen. `trailing: status` shows the reading
   status, which fits the status filter.

4. **Summary entity plural in SEL.** SEL examples use lowercase plurals
   (`count(tasks)` for `Task`). I used `count(books where status == "Finished")`
   with the entity's `pluralLabel: Books`; the reference does not state the
   exact pluralization contract, so this is the literal-plural assumption.

5. **Settings screen wiring.** The reference documents `settings:` (top-level,
   DataStore-backed) and a `settings` screen type with `sections: [{title,
   fields}]`, but never shows what `fields:` contains. I assumed setting keys
   (so `fields: [annualGoal]`), which is the only reading consistent with the
   settings screen rendering persistent inputs rather than entity fields.
   Goal is `int`, default 12, min 1, max 365 as required.

6. **Rating input.** `rating` is `int`, optional, min 0, max 5. I deliberately
   did not use `widget: slider`: the reference does not state how a slider
   behaves on an optional (nullable) numeric field, and the default numeric
   editor already enforces min/max.

7. **Rating as 0–5 whole number.** The brief says "optional rating from 0 to 5"
   without stating whether halves are allowed; I chose `int` (whole steps) to
   keep the value model simple and to avoid float rounding in the summary.

8. **Tab routes vs. screen names.** Tabs point at screen names directly
   (`BookList`, `AuthorList`, `SettingsScreen`); detail/form/wizard screens are
   declared in `navigation.routes` with `params: {id: string}`, per the reference
   pattern. FAB/detail navigation to `BookWizard` / `AuthorForm` therefore relies
   on the documented id-parameter route behaviour with no id supplied (the FAB
   case is exactly the documented CRUD pattern).

9. **Starting tab.** `navigation.start: BookList` — the library is the primary
   surface of the app.

10. **Optional fields.** `bio`, `startDate`, `rating`, `notes` are `optional:
    true` (nullable); `title`, `author`, `pageCount`, `status` are `required`.
    `status` defaults to `Unread`; `startDate` gets no default (an unstarted book
    has no start date).

11. **Reference gaps encountered (no build-time impact known yet).**
    - The list `filter` entry for `chips` over an enum is described, but not
      whether `filter.field` must also appear in `items`/`fields`; it does not
      need to, so no action taken.
    - The reference does not state whether a `wizard` accepts `onSave` at all
      (only "like form, plus steps"); assumed yes.
    - No documented way to show a related record's label outside detail screens
      (drove decision 3).