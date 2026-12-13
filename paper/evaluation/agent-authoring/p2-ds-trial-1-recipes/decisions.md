# Decisions — Recipe Box authoring trial (round 2)

Reference used: `paper/evaluation/agent-authoring/reference/AGENTS-frozen-2.md` (read in full, no examples consulted).

1. **Favorite toggle on the detail screen** — the brief wants recipes "marked favorite".
   The reference never says whether a `set` action is meaningful on a `detail`
   screen (detail has no form state; only an immutable item). To avoid betting on
   unspecified runtime/codegen behaviour, marking favorite is done with the
   `favorite` boolean field in the edit form, plus a `toggle` filter on the list
   (two-state chip) so favorites can be isolated. No `set` action is used at all.
2. **Ingredient list representation** — no list field type exists; `ingredients`
   is a `longText` (one ingredient per line). Consequence: the list subtitle shows
   the raw multi-line text; the generator is responsible for truncation.
3. **Search scope** — brief says "searches by name and ingredients", so
   `search: [name, ingredients]` (both text-like). `steps` is deliberately not
   searchable.
4. **Sort** — `sort: "name asc"` on the list, fixed (the brief specifies sorting by
   name; no user-controlled sort is offered since the reference exposes no
   sort-selector property).
5. **Summary widget placement** — the list `summary` map holds both required
   figures: `count(recipes)` (total) and `avg(recipes, prepTime)` (average prep
   time). `where` clauses are not used because the brief asks for unfiltered totals.
6. **Stats dashboard content** — brief requires count, pie chart by difficulty and
   5 most recent. I added an extra average-prep stat for consistency with the list
   summary; the "most recent" list widget uses the automatic `createdAt` field with
   `sort: "createdAt desc"` and `limit: 5` (the reference explicitly allows
   automatic fields in widget sorts).
7. **Tabs** — `bottomTabs` with two destinations (Recipes, Stats); detail and form
   screens are non-tab entries under `routes:` with `params: {id: string}` so both
   new and existing recipes share the one form.
8. **Delete** — placed on the detail screen (`confirm:` dialog), per the CRUD
   pattern; no `onDelete` block on the form.
9. **`onSave` chain** — `save` (validate: true) followed by `back`, matching the
   reference's CRUD example verbatim, even though the reference also states that
   save auto-navigates back.
10. **Theme colors** — the reference documents `theme` keys but not the accepted
    colour syntax. Chosen: `#RRGGBB` hex strings, with `darkMode: system` and
    `rounding: medium`.
11. **Permissions/plugins** — the brief needs neither camera capture plugin nor
    photo permission (the `image` field type has a built-in system picker), so no
    `use:` tokens and no `plugins:` entries are declared.
12. **App id** — `com.magec.recipebox` (reverse-DNS, app-branded).
13. **Prep time bounds** — `min: "1"`, `max: "1440"` (1 minute to 24 h) since the
    reference validates `min`/`max` on save and the brief gives no bounds.