# Decisions — trial-3-plant-care

Ambiguities in the brief (and reference gaps) and the choices made:

1. **Field naming**: `name`, `species`, `location`, `wateringIntervalDays`,
   `lastWatered`, `notes` (camelCase, descriptive; no convention is mandated
   by the reference).
2. **"indoor or outdoor location"** → `type: enum` with `values: [Indoor,
   Outdoor]`, required. Chose the field name `location` despite the
   unrelated `location` field *type*; nothing in the reference suggests a
   name clash. (If the validator objects, rename to `placement`.)
3. **"watering interval in days (at least 1, default 7)"** → `int`,
   `min: "1"`, `default: "7"`, required.
4. **"the date it was last watered"** → `type: date`, **required** with
   `default: "now"` so a newly added plant has a baseline (the reference
   documents `"now"` as a date default). This keeps sorting and reminder
   scheduling well-defined.
5. **List sort direction**: "sorts by last watered date" does not state a
   direction; chose `lastWatered asc` (least recently watered first, the
   plant most in need of water). Sort is null-safe automatically.
6. **"total count summary"** → list `summary` with `count(plants)` (SEL
   convention: lowercase plural of the entity, as in `count(tasks)`).
7. **"searches by name"** → `search: [name]` (species intentionally not
   searched, per the brief wording).
8. **"watered today" action = record today + schedule reminder**: implemented
   as a single detail button. The reference does not document the
   `alarms.schedule` parameter contract (only the action ids
   `schedule/cancel/cancelAll/list/notify`). **Reference gap.** First guess:
   `params: {id, title, message, delayDays}` with `id: "=id"`,
   `delayDays: "=wateringIntervalDays"` (relative scheduling is the only
   expressible option: SEL has no date arithmetic, so "lastWatered +
   interval" as an absolute timestamp cannot be computed; since watering
   happens "today", today + interval is the correct next watering day).
   Will adapt from validator messages.
9. **Action ordering**: requestPermission(notifications) →
   call alarms.schedule → set lastWatered = today. The permission request
   first because POST_NOTIFICATIONS is a runtime permission on Android 13+
   and the alarms plugin reports `notificationsBlocked` when denied; if
   already granted, the reference says onSuccess runs without re-prompting.
   Recording the date happens after a successful schedule (the reminder is
   the brief's headline behavior).
10. **Notification permission declared** via `use: [notifications]` plus the
    `alarms` capability token `use: [alarms]` and
    `plugins: [{id: alarms, version: "1.0.0"}]`.
11. **Reminder text**: static ("Watering reminder" / "Time to water your
    plant") — the reference documents `${result.x}`/`${event.x}`
    interpolation only inside chains, not in plain strings, and payments-style
    `{placeholder}` interpolation only for the payments plugin. (Could add a
    per-plant title later via `=name` in params if params accept SEL — they
    do: `params: {text: "=title"}`.)
12. **Reminders screen**: the alarms plugin provides a `reminders` screen;
    the list's `actions:` allow only a single navigate (FAB), so I exposed
    it from the detail via a `navigate` to a `type: plugin` screen route
    `Reminders`. This fulfills "ships an alarms and reminders capability"
    visibly.
13. **Stack navigation**: `start: PlantList`, routes `PlantDetail` and
    `PlantForm` with `params: {id: string}` (per the common CRUD pattern),
    `Reminders` without params.
14. **Form for new and edited plants**: single `PlantForm` used by both the
    list FAB (new) and the detail Edit button (existing id), with
    `onSave: [save(validate), back]` per the documented pattern.
15. **List item display** (not specified in brief): title=name,
    subtitle=species, trailing=lastWatered (most relevant at a glance).
16. **Icon `localFlorist`** for the empty state: unknown snake_case names are
    blocking errors, but any PascalCase material-icons-extended name maps
    automatically; `LocalFlorist` exists. Fallbacks if rejected: `favorite`,
    `place`.
17. **App id** `com.magec.plantcare`, version 1.0.0, category lifestyle —
    not specified in the brief; arbitrary reasonable values. Omitted
    minSdk/targetSdk (defaults) and theme (not required).
18. **Delete** included on detail (not in the brief but a natural CRUD
    completion, matching the documented common pattern with `confirm`).

## Revisions after build experience (see attempt-log.md)

19. **Decision #9 (requestPermission → call → set chain) was abandoned**:
    Magec 0.3.0 codegen emits the requestPermission branches also inside a
    hoisted launcher where `item` is unbound, so any `=field` SEL in that
    chain fails to compile. The permission request now stands alone as an
    "Enable notifications" button whose branches are literal-only snackbars
    (safe path), and "Watered today" is a direct `call` chain (item-scoped,
    compiles).
20. **"Records today's date"** — the reference implies `=today` is usable in
    action values, but screen files never import `java.time` and the SEL
    parser rejects FQCN calls; computed date fields are forbidden (numeric
    only). No offline, codegen-safe expression of "today" exists in 0.3.0
    (verified against the CLI's transpiler bytecode). Choice: fetch the
    device-local date from `https://worldtimeapi.org/api/ip` via the `http`
    plugin and reduce it to `YYYY-MM-DD` with `text.extract`, then `set`
    `lastWatered` from `${result.value}` (the detail VM parses ISO date
    strings). This deviates from an offline-first reading of the brief
    (adds `use: [internet]`); when the network is unavailable the action
    still schedules the reminder and honestly tells the user to update the
    date via the form. Judged better than silently not recording the date.
21. **Reminder scheduling**: `alarms.schedule` with `title` (required),
    `body: "=name"` (identifies the plant in the notification), and
    `inMinutes: "=wateringIntervalDays * 1440"` — interval days counted from
    the moment of watering (= today), matching "next watering day". The
    plugin's own id generation made an `id` param pointless. The plugin
    config sets `channelName: "Plant watering"`.
22. **`notificationsBlocked` honesty**: the schedule success branch tests
    `${result.notificationsBlocked}` with an `if` action (chain-only, allowed)
    and warns instead of falsely confirming when notifications are off.
23. **Plugin action contracts (`alarms.schedule`, `http.get`, `text.extract`)
    are absent from the reference** — recovered from the plugins' published
    sources jars (API documentation, not from any app.yaml/example).
24. **Reminders plugin screen** kept (reachable from detail) so the shipped
    "alarms and reminders capability" is visible/manageable; the list FAB is
    limited to a single `navigate` (new plant), per the DSL.
