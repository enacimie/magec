# Decisions — Recipe Box

Every point where the brief was ambiguous and the choice made (authoring only from
`reference/AGENTS-frozen.md`).

1. **Favorite marking.** The brief says "Recipes can be marked favorite" but does not
   say where. A `boolean` field `favorite` is declared on `Recipe`, shown in the form
   (checkbox, so it is set when creating/editing a recipe) and shown in the detail
   screen. I did **not** add a one-tap `set` toggle on the detail screen: the reference
   gives no evidence that `set` on a detail screen persists to the database (it only
   documents `set` writing to a field / form state), so persisting favorite through the
   form is the honest route.

2. **Detail screen fields.** `label: name` is used as the detail title (the reference
   says `label` is "field name for title"). `photo` is placed first because the
   reference says `image` fields are previewed in detail (Coil). `favorite` is included
   so the state is visible without opening the form.

3. **List → detail navigation.** The reference only says "List item click → navigates to
   the detail route for that entity"; the screen property that names a `detail:` target
   is documented only for mini-apps, not for the host list screen. I therefore named the
   detail route `RecipeDetail` and mapped it in `navigation.routes` with
   `params: {id: string}`, following the reference's CRUD pattern exactly.

4. **List item `trailing`.** `trailing` is documented only as a property, without a type.
   A field name is assumed; `difficulty` (enum → String) is used rather than the numeric
   `prepTime`, to avoid depending on number formatting in a list row. `subtitle` is
   `ingredients` (the brief wants search by ingredients, so showing them is useful).
   Search is `[name, ingredients]` as the brief requires.

5. **Summary expressions.** The reference shows `count(entities)` and `avg(entities, field)`
   in SEL and uses a lowercase plural entity token in its dashboard example
   (`count(tasks)` for entity `Task`). I used `count(recipes)` and
   `avg(recipes, prepTime)`. Ambiguity: whether the collection token is the entity name,
   the plural label, or a lowercased plural is not stated.

6. **Pie chart without a numeric value.** The widget schema lists `value: fieldName` but
   the brief asks for a pie chart *by difficulty* (i.e. counting recipes per group). No
   numeric field is meaningful here, so `value` is omitted and the generator is expected
   to count group members. If this is rejected, the fallback would be `value: servings`.

7. **`confirm` on delete.** `confirm` is allowed in `detail` actions (reference lists
   `delete` as wired) but the reference explicitly says `confirm` is rejected inside
   `onSave` / chains. So the detail screen's Delete has `confirm: "Delete this recipe?"`
   and the form's `onDelete: [{type: delete}]` has none.

8. **Form route reuse for new + edit.** The reference's CRUD pattern routes both the list
   FAB and the detail Edit button to the same form route declared with
   `params: {id: string}`; that pattern is copied verbatim, assuming the generator
   tolerates a missing id (new record) on that route.

9. **`onSave` = save + back.** Both actions are written explicitly (as in the reference
   pattern) even though the reference also says save navigates back automatically;
   duplicating `back` is the pattern shown, so it is kept.

10. **Theme.** Only `primary`, `secondary` and `surface` are set (hex colors, as no value
    format is documented); `darkMode` and `rounding` are omitted because their accepted
    values (boolean vs enum, dp vs int) are not documented and defaults are assumed.

11. **No plugins.** The photo is a plain `image` field, which the reference says uses the
    system picker (`GetContent`) with no permission or plugin needed. Stats are pure
    dashboard widgets, so no plugin is declared.

12. **`use:` omitted.** No runtime permission is needed for any implemented feature.

13. **Tab icons.** Catalog names only (`list`, `pie`) to avoid the snake_case blocking
    error.
14. **"Recently added" ordering (reference gap).** The reference says every entity gets an
    auto `createdAt` field, so the first version sorted the dashboard list by
    `createdAt desc`. The validator rejected it ("Widget sort field 'createdAt' is not a
    field of 'Recipe'") and listed only the explicitly declared fields. I therefore
    declared an explicit `addedOn` (`datetime`, `default: "now"`, editable in the form)
    and sort the dashboard list by `addedOn desc`. This is a reference insufficiency:
    the auto fields are documented as existing on the entity but are not usable as
    list/widget sort fields.

15. **Pie chart `value` (reference gap).** The dashboard schema shows `value: fieldName`
    as an ordinary chart property and the brief asks for a pie *by difficulty* (a
    count), so attempt 2 omitted `value`. Codegen then emitted
    `(it.amount as? Number)` — a hard-coded fallback name that does not exist — and the
    Kotlin build failed. Fix: a computed field `dishCount` (`type: int`, `computed: "1"`)
    used as `value`, so every recipe contributes 1 and each pie slice equals the number
    of recipes in that difficulty group. The reference never says `value` is mandatory
    for `pie`, nor that a computed constant is accepted there.

16. **Favorite filter.** After the successful build I added a `toggle` filter on
    `favorite` (documented feature) so favorites are reachable from the main list. The
    brief only requires difficulty filtering; this is additive.

17. **Form fields for `addedOn`.** The field is exposed in the form (with the native
    datetime picker) rather than hidden, so a cook can backdate a recipe; new recipes
    default to `now` in the entity (`Instant.now()`), so the "recently added" order is
    correct even if the picker is never touched.
