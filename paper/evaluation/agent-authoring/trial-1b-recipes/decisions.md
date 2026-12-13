# Decisions log — trial-1b "Recipe Box"

Ambiguities in the brief and the choice made, with the reference justification.

1. **"ingredient list" → one text field vs. an `Ingredient` entity with `relationList`**
   The brief only requires searching "by name and ingredients", not managing
   ingredients as records. Chose `ingredients: longText` so it is a *text-like*
   field and can be listed in `search:` (the reference says `search` applies to
   "[text-like fields]"). An entity + relationList would complicate search
   (relation ids are stored, not labels) and is not required.

2. **"cooking steps" → `steps: longText`** (multi-paragraph free text).

3. **"prep time in minutes" → `prepTime: int`** with `min: "0"`. The brief says
   minutes, so an integer count of minutes (not a `time` type, which is a
   clock-of-day picker).

4. **"servings" → `servings: int`** with `min: "1"`.

5. **difficulty → `enum` with values [Easy, Medium, Hard]**, `required: true`,
   `default: Medium`. Enum is what the list `filter` supports (`chips`/`select`
   over an enum with values), which the brief needs.

6. **"optional photo" → `photo: image`, `optional: true`**. The reference states
   `image` fields have a real editor in form/wizard (system picker, copies to
   private storage) and are previewed in detail — no plugin or permission is
   needed, so no `camera` plugin was declared.

7. **"can be marked favorite" → `favorite: boolean` with `default: "false"`**.
   Chosen over a `tags`/enum approach. Surfaced in the UI as:
   - a `toggle` filter on the list (boolean → two-state chip),
   - `trailing` text in list items,
   - a `set` action in the detail screen to toggle it,
   - a field in the detail/form.

8. **"the main list … shows a summary" → `summary:` map on the list screen** with
   two entries: `total` → `count(recipes)` and `avgPrep` → `avg(recipes, prepTime)`.
   The reference's summary expressions are "count/sum/avg with optional `where`".
   Plural-lowercase collection names follow the `count(tasks)` /
   `sum(entities, field)` examples.

9. **average prep time in the summary vs. a computed field**: kept only in the
   summary (computed fields are per-record getters, not aggregates), matching
   pitfall #4 (computed fields can't be in form fields).

10. **sorting "by name" → `sort: "name asc"`** on the list screen.

11. **Stats tab dashboard widgets**
    - stat: `count(recipes)` (number of recipes)
    - chart: `kind: pie`, `groupBy: difficulty`. For `value:` the schema lists it
      as a property; a pie of *recipe counts* has no natural numeric field, so I
      used `prepTime` (documented as a risk: if the renderer needs a numeric
      field, this is it — see attempt-log).
    - list: `limit: 5`, `sort: "createdAt desc"` for "the 5 most recently added".
      `createdAt` is an auto-added field on every entity per the reference.

12. **Bottom tab navigation**: `navigation.type: bottomTabs` with two tabs
    (Recipes → RecipeList, Stats → Stats). Tab destinations are screens, so they
    are not repeated under `routes:`; only the id-param screens (detail/form)
    are non-tab routes, each with `params: {id: string}` (pitfall #2).
    `start: RecipeList`.

13. **Adding recipes from the list**: the list has a single `navigate` action
    (`icon: add`) → becomes the FAB per "FAB on list → navigates to the form
    route (first navigate action)".

14. **Edit form**: `RecipeForm` reused for create and edit (the reference's CRUD
    pattern uses one form route with an optional `id` param), `onSave` =
    `[save(validate), back]`.

15. **Delete**: kept on the detail screen with `confirm:` (the brief implies
    managing recipes; a destructive action always gets a confirm dialog).

16. **App identity/theme**: `id: com.magec.recipebox` (my choice; the brief gives
    no package id), `name: "Recipe Box"`, version 1.0.0 / versionCode 1. A warm
    `theme` with `darkMode: system` and `rounding: medium`. No `use:` tokens are
    needed (no internet/camera/etc. capability), so `use` is declared empty.
    Both theme values accepted by the validator (the reference never lists the
    legal values for `darkMode`/`rounding` — see "reference gaps").

17. **"most recently added" needed a real timestamp field** (learned in build
    attempt 1): the validator rejects `createdAt` in a widget `sort` even though
    the reference says every entity gets auto `createdAt`. Declared an explicit
    `addedAt: datetime` with `default: now` and sorted on it. I did **not** name it
    `createdAt`, to avoid colliding with the framework's own auto field.
    `addedAt` is deliberately excluded from the form and detail `fields:` so the
    cook never edits it.

18. **Form title**: I first wrote `label: "> favorite ? 'Edit recipe' : 'New recipe'"`
    (pitfall #8 hints at a ternary in a form label), but the SEL grammar in the
    reference has no conditional/ternary operator, so that would be a guess. Used
    the literal `label: "Recipe"` for create+edit.

19. **No delete button on the form**: I first added
    `onDelete: [{type: delete, …}]`, but the reference describes `onSave`/`onDelete`
    as *chains that run after* a save/delete, so nesting `delete` inside `onDelete`
    is not the documented shape. Delete lives on the detail screen (with `confirm:`).

20. **Icons restricted to the documented catalog** (an unknown `snake_case` name is a
    blocking error and unknown PascalCase names resolve blindly): `add`, `edit`,
    `delete`, `star`, `favorite`, `list`, `chart`, `inbox`.

21. **List row content** (attempt 3): `title: name`, `subtitle: difficulty`,
    `trailing: prepTime`, `image: photo`. Initially the subtitle was `ingredients`,
    but the generated row renders supporting text without a line cap, so a full
    ingredient list would stretch the row. Ingredients stay reachable via search and
    the detail screen, which is what the brief requires.

## Where the frozen reference proved insufficient

1. **Auto timestamp fields vs. validation.** "Key Behaviors" states every entity
   gets auto `id`, `createdAt`, `updatedAt`, but the dashboard/list `sort`
   validator only accepts *declared* fields (attempt 1 error). The reference does
   not say whether the auto fields are usable by name in `sort`, `search`,
   `filter`, `items` or SEL — my trial says `sort` is not.
2. **`theme` value domains.** `darkMode` and `rounding` keys are listed with no
   legal values (`true/false/system`? `none/small/medium/large`?). I guessed
   `system` / `medium`.
3. **`app.category` and `app.minSdk/targetSdk` allowed values** are never
   enumerated; I used a plausible `category: lifestyle` and omitted the SDK keys.
4. **SEL has no conditional**, yet pitfall #8 tells the author to write a ternary
   in a form `label` ("use `>` YAML multiline for ternary"). Undecidable from the
   reference; avoided.
5. **`items.subtitle`/`trailing` rendering** is not described (line caps, numeric
   formatting, whether `=SEL` is allowed or only a bare field name). I used bare
   field names only.
6. **Semantics of `set` on a detail screen** (does it persist?) is not stated; the
   generated code shows it saves through the repository, which confirms the
   favorite toggle approach — but the reference alone did not guarantee it.
7. **Pie chart `value:`** — the widget schema requires `value: fieldName` yet a pie
   of record counts has no natural measure; the reference gives no guidance on what
   the slices represent (count vs. sum of `value`).
8. **`filter` entry `type` names**: `chips`/`select`/`toggle`/`dateRange` are listed,
   but whether one filter or many are supported, and whether a `select` needs
   `values`, is not specified. I declared two filters (`difficulty: chips`,
   `favorite: toggle`), which validated.
