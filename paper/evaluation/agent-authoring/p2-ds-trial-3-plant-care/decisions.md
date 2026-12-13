# Decisions — Plant Care trial (round 2)

Ambiguities in the brief and how they were resolved.

1. **Entity shape.** One entity, `Plant`, with `name` (text, required), `species`
   (text, optional), `location` (enum `Indoor`/`Outdoor`, required, default
   `Indoor`), `wateringIntervalDays` (int, required, default `7`, `min: "1"`,
   `max: "365"`), `lastWatered` (date, required, default `now`) and `notes`
   (longText, optional). The `max: 365` cap is my own choice: the brief only
   requires "at least 1"; an unbounded value is a plausible typo risk.
2. **"at least 1" enforcement.** Implemented with `min: "1"` on the int field
   (the reference states min/max are validated on save, not only in the UI).
3. **`lastWatered` for brand-new plants.** The brief does not say what a new
   plant's last-watered date is. Chose `default: "now"` so a newly added plant
   sorts at the top and is immediately coherent with the "watered today" flow.
   The form still lets the user pick any date.
4. **List sort direction.** "sorts by last watered date" — chosen `desc`
   (most recently watered first), which matches "recently watered" tracking.
5. **Summary form.** A single count summary labelled "Total plants" with
   `expression: "count(plants)"` (lowercased plural of the entity, following
   the reference's `count(tasks)` example for `Task`).
6. **"watered today" action implementation.** A single detail-screen button
   implemented as a `call` to the `alarms` plugin (`schedule`), with
   `onSuccess` and `onError` chains that both write `lastWatered = today` via a
   `set` action, so the date is recorded even if the OS refuses to schedule the
   notification, and the two outcomes are distinguished by the snackbar text.
   `set` on a detail screen is used exactly as the reference's
   `requestPermission` example does.
7. **Reminder scheduling parameters — UNDOCUMENTED IN THE REFERENCE.**
   FINAL: `{title: "Time to water", body: "=name",
   inMinutes: "=wateringIntervalDays * 1440"}`.
   The reference lists the `alarms` actions (`schedule/cancel/cancelAll/list/
   notify`), the `reminders` screen and `config.channelName`, but documents
   **no param names, no trigger semantics and no return keys for `schedule`**.
   Two consequences, both resolved by a decision I had to make:
   - *Trigger.* "The next watering day" = today + `wateringIntervalDays`. SEL
     has no documented date arithmetic, so a concrete `date` cannot be
     computed; a relative trigger is the only honest encoding. My first
     version used a made-up `delayDays` key, which compiled but is not part of
     the real contract. After the first build I read the shipped plugin source
     (`~/.magec/runtime/plugins/magec-plugin-alarms/.../AlarmsPlugin.kt`) to
     check the contract, and switched to `inMinutes:
     "=wateringIntervalDays * 1440"` (minutes = days x 24h). This also
     confirmed `body` is the notification-body key (`message` is only a
     fallback title), and that `inMs`/`inMinutes`/`atEpochMs`/`date`+`time` are
     the only accepted triggers.
   - *SEL arithmetic.* `*` is not mentioned anywhere in the reference's SEL
     grammar; I used it in an action param value and the build transpiled it
     to `(wateringIntervalDays * 1440)`, so it works, but it had to be
     discovered by trial.
   The `if` on `${result.notificationsBlocked}` likewise relies on a result key
   the reference never lists (`{id, triggerAt, when, exact,
   notificationsBlocked}`), discovered from the plugin source.
8. **"Reminder for the next watering day" granularity.** Encoded as "N days and
   0 minutes from the tap", i.e. the reminder fires at the same wall-clock time
   the plant was watered. A fixed 09:00 reminder is impossible without date
   arithmetic, so this was the closest defensible reading.
8. **Notification permission.** Declared through `use: [notifications, alarms]`
   (manifest gets `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`,
   `RECEIVE_BOOT_COMPLETED` and the alarm/boot receivers) and exposed to the
   user through the alarms plugin's `reminders` screen, which is the surface
   that launches the Android 13+ notification-permission dialog. That screen is
   reached from the detail view ("Reminders" button) — see point 9.
   The `Watered today` chain also branches on `${result.notificationsBlocked}`
   so a denied permission is reported honestly instead of silently promising a
   notification.
9. **Reminders screen.** The brief says the app "ships an alarms and reminders
   capability", so in addition to declaring the plugin I added a
   `type: plugin` screen (`Reminders`, `plugin: alarms`, `screen: reminders`)
   and a detail action that navigates to it. Reading the shipped plugin showed
   that its `reminders` screen is also the only place that requests
   `POST_NOTIFICATIONS`, so without it the permission would be unreachable
   from inside the app.
10. **Navigation.** `type: stack`, `start: PlantList`, with `PlantDetail` and
    `PlantForm` as routes carrying `params: {id: string}` (both are
    detail/form routes, and the reference is explicit that they need the id),
    plus a parameterless `Reminders` route for the plugin screen.
11. **Form save flow.** Followed the reference's CRUD example verbatim:
    `onSave: [save(validate: true), back]`. Delete lives on the detail screen
    (with `confirm:`), matching the same example.
12. **Trailing text in list rows.** `items.trailing: lastWatered` (the date),
    since the brief emphasises last-watered ordering; subtitle is `species`
    (optional, so null-safe rendering is generated by the tool).
13. **`set` on a detail screen.** The reference's `requestPermission` example
    uses `set` in a detail `onSuccess`, but never states whether a detail
    `set` persists. Verified after the build that it does
    (`PlantDetailViewModel.setField` -> `repository.save`), which is what makes
    "Watered today" actually record the date rather than only change the
    on-screen value.