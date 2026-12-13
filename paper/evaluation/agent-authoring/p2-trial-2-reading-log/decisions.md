# Decisions — p2-trial-2-reading-log (round 2)

Ambiguities in the brief and the choices made (reference: AGENTS-frozen-2.md only):

1. **Rating type (0–5)**: brief says "optional rating from 0 to 5" without
   specifying whole or fractional. Chose `decimal` with `min: "0"`, `max: "5"`
   (validated on save per the reference). Initially also added `widget: slider`,
   but build attempt 1 failed compiling the generated slider for an *optional*
   (nullable `Double?`) field (Float→Double? mismatch in the generated codegen),
   so the slider was removed; a plain validated numeric input remains.
   `optional: true` so it can be left unset.
2. **Required vs optional fields**: the brief explicitly marks start date,
   rating and notes as optional; title, author and page count are therefore
   `required: true`. Status is also required, with `default: "Unread"` (a
   sensible initial value given the enum Unread/Reading/Finished).
3. **Page count constraint**: added `min: "1"` (a book with 0 pages makes no
   sense); the brief doesn't forbid it, so this is a conservative guard.
4. **Author CRUD beyond the brief**: the brief only describes the author
   *list* ("simple: name and bio"), but the book form needs a dropdown of
   existing authors, which requires creating them. Added an AuthorForm (form
   screen) reachable via the list FAB, and an AuthorDetail (a list item click
   auto-navigates to the entity's detail route per Codegen Behavior, so the
   detail screen/route must exist).
5. **Wizard step contents**: "basic information first, then reading details".
   Split: step 1 "Basic information" = title, author, pageCount; step 2
   "Reading details" = status, startDate, rating, notes. The reference says
   wizards share one value model across steps (nothing is lost when
   navigating), satisfying "move between steps without losing values".
6. **Summary of finished books**: implemented as a list-screen `summary` with
   `expression: 'count(books where status == "Finished")'` — the SEL
   collection-filter form from the reference; enum values compared as quoted
   strings (Pitfall 5). The exact placement of `where` inside summary
   expressions is not exemplified in the reference for `summary:`; the
   documented `count(entities where condition)` form was used.
7. **Status filter UI**: chose `chips` over `select` for the enum filter (not
   specified in the brief; chips are more discoverable on a bottom-tab list).
8. **Settings screen wiring**: `settings.annualGoal` declared with
   `type: int, default: "12", min: "1", max: "365"` (reference: the settings
   screen validates on input and never persists out-of-range values). The
   `settings` screen section `fields:` list references the setting name
   (`annualGoal`) — the reference does not give a concrete example of this
   mapping; inferred from `sections: [{title, fields}]` + top-level
   `settings:` map.
9. **Tabs**: Books → BookList, Authors → AuthorList, Settings → Settings,
   all as direct screen routes in `tabs:`; detail/form/wizard screens under
   `routes:` with `params: {id: string}` per Pitfall 2.
10. **App id/category**: `com.magec.readinglog`, category `books` — invented,
    not specified in the brief.
11. **No plugins / no `use:` needed**: the app is purely local CRUD +
    settings; no permissions or plugins declared.
