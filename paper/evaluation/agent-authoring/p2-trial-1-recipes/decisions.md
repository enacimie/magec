# Decisions log — p2-trial-1-recipes

Ambiguities in the brief and the choices made (all from the frozen reference AGENTS-frozen-2.md; no example app.yaml was read):

1. **"cooking steps" field name** → `steps` (type `longText`, required). The reference has no special meaning for a field named `steps` outside wizard screens (`steps:` is a wizard screen key, not reserved for field names). Judged safe.
2. **"prep time in minutes"** → field `prepTime`, type `int`, `min: "0"`, label "Prep time (minutes)". Minutes are whole numbers; `int` avoids decimal input noise.
3. **Servings required vs optional** → `int`, required, `min: "1"` (a recipe realistically has at least one serving). Not stated in brief; chosen decision.
4. **Ingredients model** → a single `longText` field, not a separate Ingredient entity/relation list. The brief describes ingredient *list* as a recorded attribute and requires searching "by name and ingredients" — `search:` accepts text-like fields, so one `longText` covers both (a relation to an Ingredient entity could not be searched as text per the reference's `search` definition).
5. **Favorite marking UX** → boolean field `favorite` (default "false") editable in the form, plus two detail-screen quick buttons (`set` value "true"/"false") gated with `visibleIf: "not favorite"` / `visibleIf: "favorite"` so only the relevant one shows. The brief only says recipes "can be marked favorite"; the form alone would satisfy it, the detail buttons make the feature visible.
6. **Summary "total number of recipes and average prep time"** → list-screen `summary` with `count(recipes)` and `avg(recipes, prepTime)`. SEL collection name: the reference example uses the lowercased plural (`count(tasks)` for entity Task), so `recipes` for entity Recipe; `pluralLabel: Recipes` declared to match.
7. **Filter by difficulty** → `filter: [{field: difficulty, type: chips}]` (enum supports chips/select; chips chosen for one-tap filtering).
8. **Dashboard pie chart** → chart without `value` on purpose: per the reference, omitting `value` aggregates the record **count** per group, which is exactly "recipes by difficulty". (Putting `value: servings` etc. would sum instead.)
9. **"5 most recently added"** → dashboard `list` widget with `limit: 5, sort: "createdAt desc"` — `createdAt` is an automatic entity field explicitly accepted by list-widget sort.
10. **Photo** → native `image` field type (system picker, private storage, Coil preview in detail). No `camera` plugin: the brief says "optional photo", not "take a photo"; the image field already imports images without adding a plugin.
11. **Difficulty enum values** → [Easy, Medium, Hard] exactly as brief lists; stored as Strings per reference.
12. **Bottom tabs** → tabs: Recipes (list, icon `list`) and Stats (dashboard, icon `chart`); non-tab routes RecipeDetail/RecipeForm with `params: {id: string}` per Pitfall 2. Start screen RecipeList.
13. **Form onSave** → `[{type: save, validate: true}, {type: back}]` copied from the reference's CRUD pattern; `onDelete` omitted (deletion is a detail-screen action with confirm, matching the reference pattern).
14. **App id / category / theme colors** → not in brief: chose `com.magec.recipebox`, category "lifestyle", a warm primary color, `darkMode: system`, `rounding: medium`. No `use:` permissions and no plugins needed for this feature set.
15. **Detail `label`** → the reference says detail `label` is a *field name* for the title → `name`.
