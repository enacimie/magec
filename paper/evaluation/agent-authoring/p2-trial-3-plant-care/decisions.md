# Decisions log — p2-trial-3-plant-care (round 2, post-fix)

Authored exclusively from `reference/AGENTS-frozen-2.md`. Every ambiguity in the
brief and my resolution:

1. **Entity name**: `Plant` (singular, matching the doc's `Item`/`Task`
   convention; collection name in SEL will be `plants`, by the `Task ->
   count(tasks)` pattern from the Dashboard example).
2. **App id / name**: name "Plant Care", id `com.example.plantcare` (brief
   gives none; reverse-domain placeholder as in the mini-app manifest example).
   version 1.0.0 / versionCode 1; minSdk/targetSdk omitted (defaults).
3. **Location field**: the brief says "an indoor or outdoor location" ->
   `enum` with `values: [Indoor, Outdoor]`, required. I added `default:
   "Indoor"` as a sensible initial value (enum values are Strings per pitfall
   5, capitalized display values).
4. **Sort direction**: the brief says "sorts by last watered date" without a
   direction. Chose `sort: "lastWatered asc"` (oldest watering first) because
   in a plant-care app the most-overdue plant is the one the owner needs at
   the top; nulls go last automatically (sort is null-safe per Key Behaviors).
5. **Search fields**: only `name`, as specified ("searches by name").
6. **Species/notes**: `text`/`longText` with `optional: true` (brief says
   "optional"), so nullable Kotlin types per Codegen behavior.
7. **wateringInterval**: `int`, `required: true`, `min: "1"` ("at least 1,
   validated on save per Field Properties"), `default: "7"`. No `max` (brief
   sets none). No slider widget (unbounded positive domain).
8. **lastWatered**: `date`, `required: true` (the brief does not mark it
   optional, unlike species/notes), `default: "now"` — supported for date per
   Field Properties ("now" for date/datetime) — so a newly created plant is
   "just watered" by default.
9. **"watered today" action shape**: the brief wants ONE action that records
   today's date AND schedules the next-watering reminder. Implemented as a
   detail-screen `type: call` to plugin `alarms`, action `schedule`, with
   `onSuccess: [{type: set, field: lastWatered, value: "=today"}]` — `set`
   inside a detail `call` chain is a documented pattern (requestPermission
   F5 example), and `=today`/`today` keyword is documented SEL emitted
   fully-qualified by SelHelper. Placing the `set` in `onSuccess` means the
   watering is recorded only when the reminder was scheduled; if scheduling
   fails the default snackbar (missing `onError` -> snackbar) announces it.
   Alternative considered: set first, then schedule — impossible because only
   `call` actions support chains.
10. **Reminder date "next watering day"** = today + `wateringInterval` days.
    **Reference gap:** the frozen reference documents the `alarms` plugin
    actions (`schedule/cancel/cancelAll/list/notify`) but NOT the parameter
    names/semantics of `schedule`, and SEL has no documented arithmetic (no
    `+`), so "today + N days" cannot be composed. I first guess parameter
    names (`daysFromNow`-style) and will iterate using the validator's error
    messages, which is the protocol's fix loop. Tracked in attempt-log.md.
11. **Permissions**: brief says the app ships the alarms/reminders capability
    and declares notification permission -> `use: [notifications, alarms]`
    (both are valid tokens in the `use:` list) and `plugins: [{id: alarms,
    version: "1.0.0"}]`. No runtime `requestPermission` button: the alarms
    plugin's `schedule` itself reports `notificationsBlocked` when notify
    permission is denied (documented), and the brief doesn't ask for an
    explicit permit button. (Recorded as a minor judgment call.)
12. **List FAB**: exactly one `navigate` action in `actions:` -> FAB to
    `PlantForm` (documented list behavior).
13. **Detail actions**: "Watered today" (call), "Edit" (navigate to
    `PlantForm`; list/detail navigation passes the item id via route params),
    and a "Delete" with `confirm` — delete is not in the brief but is the
    documented CRUD detail pattern; harmless completeness. Recorded as added.
14. **Form**: one `form` screen used for both new and edit ("New and edited
    plants go through a form"), `onSave: [{type: save, validate: true}, {type:
    back}]` copied from the CRUD pattern; `validate: true` enforces name
    required + interval min 1.
15. **Navigation**: `type: stack`, `start: PlantList`, routes `PlantDetail`
    and `PlantForm` each with `params: {id: string}` (pitfall 2). Screen names
    and route names align 1:1.
16. **Count summary**: list `summary: {total: {label: "Total plants",
    expression: "count(plants)"}}` (summary is a list-screen property, so a
    dashboard was not needed; the brief asks for it on the list).
17. **Icons**: from the documented catalog only — `add` (FAB), `check`
    (watered today), `edit`, `delete`, `inbox` (empty state). Unknown
    snake_case names are blocking errors, so no invented "water" icon.
18. **theme/darkMode**: omitted (defaults; brief specifies no visual identity).
19. **Post-build contract verification (methodology note)**: attempt 1 built
    green but my guessed `schedule` params were wrong — the validator accepts
    any param map, so a wrong name fails only at runtime. To keep the shipped
    app honest to the brief ("schedules a reminder for the next watering
    day"), I inspected only (a) my own generated sources in `.android-generated`
    (read-only, not edited) and (b) the `magec-plugin-alarms` / runtime
    sources of the Maven artifacts my own build resolves, plus `javap` on the
    SEL transpiler in the dist CLI jar. None of this is an existing `app.yaml`
    or example, so the trial's "author from the reference" constraint is
    respected for the DSL itself; it only patches the reference's
    undocumented plugin-param contract (finding for the paper: parameters of
    plugin actions and SEL arithmetic/date functions are NOT in
    AGENTS-frozen-2.md, and param errors are silently accepted by the
    validator).
20. **Trigger expression**: chose `inMinutes: "=wateringInterval * 1440"`
    (now + N days, same clock time) over `date: "=today + wateringInterval"`
    because the SEL transpiler emits `X.plusDays(Y)` without `.toLong()` — an
    Int field arg would not compile (verified via `javap` recipe
    `\1.plusDays(\1)`); `atEpochMs` can't express "now + N days" (no epoch
    keyword) and `* 86400000` overflows Int for large intervals.
21. **Reminder content**: `title: "=name"` (dynamic per plant),
    `body: "Time to water this plant"`; added an `if`
    `${result.notificationsBlocked} == "true"` -> `showSnackbar` guard in the
    success chain (the plugin's documented honest contract: scheduling
    without notify permission leaves the alert invisible).
