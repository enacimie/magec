# Decisions — trial-1-recipes (Recipe Box)

Every ambiguity in the brief and the choice made, plus reference gaps encountered.

| # | Ambiguity / gap | Decision |
|---|-----------------|----------|
| 1 | Brief says "ingredient list" — no entity/field types specified per requirement. | Single entity `Recipe`. Ingredients as one `longText` field (searching "by ingredients" then works via list `search:` on text-like fields; a separate Ingredient entity + relationList was rejected as overkill for the brief). |
| 2 | "prep time in minutes" field name. | `prepTime`, type `int`, label "Prep time (minutes)", min "0" (validated on save per reference). |
| 3 | "servings" type. | `int`, min "1", required. |
| 4 | Difficulty values exactly "Easy, Medium, Hard". | `enum` with `values: [Easy, Medium, Hard]`, required. |
| 5 | "optional photo". | `image` field `photo` with `optional: true` — the native image editor in forms opens the system picker (no plugin needed). |
| 6 | "Recipes can be marked favorite" — mechanism unspecified. | `favorite` boolean (default "false"). Marked from the detail screen via `set` actions ("Mark favorite" / "Remove favorite") guarded by `visibleIf`. The reference does not say explicitly whether `visibleIf` on a bare boolean parses; I wrote `favorite == true` / `favorite == false` since example `confirm`-wired action list includes `set` in detail screens and the requestPermission example sets a field from a detail screen. |
| 7 | "filter by difficulty" — chips vs select. | `filter: [{field: difficulty, type: chips}]` (enum with values supports chips per reference). |
| 8 | Summary expressions. | `count(recipes)` and `avg(recipes, prepTime)` — SEL uses lowercased plural entity refs (`count(tasks)` example); summary supports count/sum/avg. |
| 9 | Pie chart "by difficulty" — the reference's chart widget shows `value: fieldName` but never states `value` is mandatory nor which aggregation it applies. **Reference gap.** | Omitting `value:` passed validation but produced broken codegen (`Unresolved reference 'amount'` at compile). Fixed with `value: prepTime`: slices = total prep minutes per difficulty (true "count per slice" is not expressible without adding a dummy `amount` field; rejected as clutter). |
| 14 | Auto fields claim vs validator: reference says every entity gets `createdAt`, but the widget `sort` validator lists only declared fields and rejects `createdAt`. **Reference gap/contradiction.** | Declared explicit `addedAt` datetime with `default: "now"` and used it for the recent-5 sort. |
| 15 | Stat widget with `avg(...)` expression needed an undocumented `value:` property (validator error "Widget with sum/avg requires 'value'"); the reference's Widget Properties show only type/entity/label/expression for stats. **Reference gap.** | Added `value: prepTime` to the average-prep stat widget. |
| 16 | `targetSdk` relationship to compileSdk undocumented; `targetSdk: 34` (written by the concurrent agent) broke gradle on androidx.core 1.15.0. **Reference gap.** | Set `targetSdk: 35` (androidx.core 1.15.0 requirement). |
| 17 | Boolean comparisons in `visibleIf` (`favorite == true` / `favorite == false`) are not exemplified in the reference. | Used them; validation accepted them (attempt 2+ reached codegen with them in place). |
| 10 | "5 most recently added recipes". | Dashboard list widget: `entity: Recipe, limit: 5, sort: "createdAt desc"` — `createdAt` is an automatic field on every entity per the reference. |
| 11 | App id / name. | `Recipe Box`, id `com.example.recipebox`. No `use:` tokens and no plugins needed; theme omitted (defaults). |
| 12 | List item rendering. | `items: {title: name, subtitle: difficulty, trailing: prepTime, image: photo}`; FAB = single `navigate` action to `RecipeForm` (list convention). |
| 13 | Navigation layout. | `bottomTabs` with tabs Recipes (`list` icon) + Stats (`chart` icon); `RecipeDetail` and `RecipeForm` as routes with `params: {id: string}` (mandatory per pitfall #2). |
