# Attempt log — trial-1b "Recipe Box"

## Attempt 1
Result: **BLOCKING — validation error**
Category: **field reference in a dashboard widget sort — the auto timestamp field
described by the reference (`createdAt`) is not part of the validator's field list.**

Error verbatim:

```
ERRORS:
  app.yaml:screens.Stats.widgets[2].sort: Widget sort field 'createdAt' is not a field of 'Recipe'
  Suggestion: Use 'field' or 'field asc|desc'. Fields: name, ingredients, steps, prepTime, servings, difficulty, photo, favorite.
app.yaml validation failed.
```

Changes made:
- Added an explicit entity field `addedAt: {type: datetime, label: "Added at", default: now}`
  to `Recipe` (the reference promises auto `id`/`createdAt`/`updatedAt`, but the
  validator only accepts declared fields).
- Stats list widget: `sort: "createdAt desc"` → `sort: "addedAt desc"`.
Nothing else touched.

## Attempt 2
Result: **SUCCESS** (validation + codegen 35 files + `BUILD SUCCESSFUL in 12s`).
APK: `.android-generated/app/build/outputs/apk/debug/app-debug.apk`

No changes were required. Post-build inspection of the generated code confirmed:
- list search covers `name` **and** `ingredients`
  (`RecipeListViewModel.kt:47`), difficulty + favorite filters applied,
  summary stats `total` / `avgPrep` rendered;
- detail `set` actions compile to `viewModel.setField("favorite", …)` guarded by
  the `visibleIf` conditions, and persist through `repository.save`;
- bottom `NavigationBar` with the two tabs, `RecipeDetail/{id}` and
  `RecipeForm/{id}` routes present;
- Stats: `groupBy { it.difficulty }` pie data, recent list
  `sortedWith(compareByDescending(nullsLast()) { it.addedAt }).take(5)`.
One quality issue spotted there: `items.subtitle: ingredients` renders as
`supportingContent = { Text(item.ingredients) }` **with no `maxLines`**, so a long
ingredient list would stretch each row.

## Attempt 3 (quality improvement, not an error fix)
Change: `RecipeList.items.subtitle`: `ingredients` → `difficulty` (short value;
ingredients remain searchable through `search:`, which is what the brief asks).
Result: **SUCCESS** (`BUILD SUCCESSFUL in 19s`), APK regenerated.

Final: 3 build attempts, 1 blocking error (widget sort field not declared),
APK produced.
