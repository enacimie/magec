# AGENTS.md — Magec AI Agent Reference

## Overview

Magec generates native Android apps (Kotlin/Compose/Room/Koin) from a single `app.yaml` file. This document is the complete reference for AI agents creating apps with Magec.

## Commands

```bash
magec build              # codegen + compile APK (run from project dir with app.yaml)
magec run                # build + install on connected device
magec doctor             # check environment
```

The CLI jar is at `~/.magec/magec-cli-0.3.0-all.jar`. Build output: `.android-generated/app/build/outputs/apk/debug/app-debug.apk`

## Project Structure

```
my-app/
├── app.yaml              # THE ONLY FILE TO EDIT
├── assets/icon.png       # optional custom app icon
└── .android-generated/   # GENERATED — never edit
```

## app.yaml Complete Schema

### Top-level

```yaml
schema: "1.0"
app: {name, id, version, versionCode, minSdk, targetSdk, description, category}
theme: {primary, secondary, surface, darkMode, rounding}   # darkMode: always|never|system; rounding: none|small|medium|large
use: [internet]              # tokens: internet, camera, microphone, notifications, location, locationBackground, storage, bluetooth, alarms
entities: {EntityName: {label, pluralLabel, fields}}
screens: {ScreenName: {type, entity, ...}}
navigation: {start, type, tabs, routes}
rules: {ruleName: "SEL expression"}
settings: {settingName: {type, default, label, values, min, max}}   # min/max: int/decimal/currency only; the settings screen validates on input and never persists out-of-range values
plugins: [{id, version, source: local, config: {k: v}}]
secrets: [OPENAI_API_KEY]    # values go in .env.local or the environment; NEVER in app.yaml
```

> **Secrets notice:** values are injected as constants into the APK
> (`Secrets.kt`). Any embedded key is extractable from the artifact with
> `strings`/jadx: fine for prototypes and client-side keys with limited
> quota, **not** for server secrets. The APK is also generated with
> `android:allowBackup="true"`.

> **REST sync (`data.backend: rest`)**: **read** synchronization
> (NetworkBoundResource: local cache + `refresh()` from `GET api/<entity>`;
> tombstones via `deleted_at`, identity via `server_id`, `version` round-trips).
> **There is no write-back** (creations/edits/deletions are not pushed to the
> server): if your backend needs that, do it on your own or do not
> declare `rest`. The upload-queue machinery (sync_state/getPendingSync)
> was removed for having no consumer (T19, zero stubs).

### Plugins (compile-by-need)

Each `plugins:` entry compiles **only that module** into the APK (compile-time
gating via `PluginCatalog`). An id outside the catalog is a blocking error.
`push`, `social-auth`, `chat` and `sync` are **not available yet** (they need
FCM/OAuth/backend): declaring them is also a blocking error, with the reason.
Available ids:

| id | Provides |
|----|----------|
| `analytics` | Real local analytics: `track/screenView/clear` + `dashboard` screen with device data |
| `file-storage` | App-private file store: `upload/download/delete/list` + `picker` screen (import/share/delete) |
| `maps` | Maps via intents: `search/directions/open` (maps app; if absent, browser with OpenStreetMap) |
| `payments` | Payment via external gateway: `checkout` opens `config.checkoutUrl` (**required**; placeholders `{amount}`, `{currency}`, `{description}`, `{reference}`; `currency` from config by default); `checkout` screen with amount/description inputs; does not process cards |
| `i18n` | Per-app language (Android 13+): `setLanguage/getLanguage/languages` + `settings` screen; `config.languages` required |
| `theme` | Real light/dark theme: `set/get` + `settings` screen; persists and recomposes the whole app |
| `keyvalue` | Persistent key-value store (actions `get/set/remove/clearAll`, screen `store`) |
| `tts` | Native speech (actions `speak/stop`, screen `speak`; events `done` and `beforeSpeaking`, both `{text}`) |
| `sensors` | Accelerometer/gyro/magnetic/light/pedometer/proximity/pressure/humidity/temperature (actions `start/stop/read`, screen `live`, events `motion` + `shake`; `config: {rate, smoothing, shakeThreshold, shakeDebounceMs}`) |
| `canvas` | Free drawing + PNG/base64 export (actions `clear/undo/setColor/toBase64`, screen `draw`; require the `draw` screen to be open - honest contract; `toBase64` fails if the canvas is empty) |
| `http` | GET/POST networking with JSONPath extraction (actions `get/post`; no screen). JSONPath supports `.field`, `[n]`, `[*]` and filters `[?(@.campo=='valor')]` / `[?(@.campo!=false)]` (they return an array: chain `[0]` for the first one) |
| `openai` | OpenAI-compatible AI (OpenRouter/Groq/Ollama...): `converse` (text+image+video; `imageMimeType?` - magic-bytes sniff when missing), `transcribe` (`mimeType?` with sniff), `speak`, `generateImage`, `generateVideo` (OpenRouter only, asynchronous; timeout -> Error carrying the jobId, never an empty success), `reset`; `chat` screen; key via `secret.NAME` |
| `speech` | Speech-to-text with the on-device service (actions `listen/isAvailable`, screen `listen`; RECORD_AUDIO permission) |
| `sound` | Synthesized tones + files/URLs + vibration + mic level input (actions `tone/play/stop/vibrate/monitor/stopMonitor`, screen `pad`, event `level`; `monitor` needs `RECORD_AUDIO` via `requestPermission: microphone`) |
| `camera` | Photo with the system camera plus base64 conversion (actions `toBase64/info`, screen `capture`) |
| `media` | Audio/video player on `MediaPlayer`: `play/pause/resume/stop/seek/state` (screen `player`; video with `params: {source: …}`) |
| `translate` | On-device ML Kit translation: `text/model/languages` (the per-language model downloads on first use, then offline) |
| `text` | Pure string operations (all return `{value}`): `trim/upper/lower/after/before/afterLast/beforeLast/replace/replaceRegex/substring/length/contains/startsWith/endsWith/matches/isBlank/orDefault/urlEncode/urlDecode/extract` |
| `webview-plus` | Embedded browser: `load/evalJs/goBack/blockHosts` (screen `browser`; file upload, fullscreen video, WebRTC with `use: [camera, microphone]`; event `webViewString` from `window.Magec.setWebViewString(v)`) |
| `alarms` | Real reminders with `AlarmManager` + notification: `schedule/cancel/cancelAll/list/notify` (screen `reminders`; rescheduled after reboot; receivers declared from the catalog; `schedule` reports `notificationsBlocked` when notify permissions are denied, and the channel uses `config.channelName`) |
| `palette` | Embeddable color picker: `swatches` component for form/detail/wizard `fields:` (writes into the `props.field` field) |
| `arcade` | Minimal 2D engine (1000×1000 arena): `spawn/move/setVelocity/remove/reset/loadLayout/deal/flip` (photo sprites via `image`/`faceImages`/`backImage`: URLs, content, files, assets; screen `arena` with `params: {tickMs, background}`; events `tick/touch/collide/goal/match/mismatch/win`) |
| `timer` | Shared periodic tick (equivalent to `Clock.Timer`): `tick` event (`{t}` ms epoch); the pace is set by the subscription's `throttleMs`; runs only while there are subscribers |
| `miniapps` | Capability: mini-app runtime - `call` actions to host plugins, `type: plugin` screens, `uses:` verified at install, real WebView; packages in `assets/miniapps/`. See "Mini-apps" below |

```yaml
plugins:
  - id: payments
    version: "1.0.0"
    config: {checkoutUrl: "https://pay.example.com/checkout"}
  - id: miniapps
    version: "1.0.0"
```

### Field Types

`text`, `longText`, `int`, `decimal`, `currency`, `boolean`, `date`, `datetime`, `time`, `email`, `phone`, `url`, `enum`, `image`, `file`, `relation`, `relationList`, `json`, `password`, `location`

> `password`: the form masks it (`PasswordVisualTransformation`) with an
> accessible Show/Hide button; the detail never prints it in clear text
> (it shows "Value set (hidden)").
>
> `image`/`file`: real editor in form/wizard (T4) - the field opens the
> system picker (`GetContent`, `image/*` or any type), copies the content to
> private storage (`FormMedia.persist`, 32/128 MB limits) and stores the
> path; the copied file keeps its sanitized original name (unique prefix to
> avoid collisions). Optional offers "Remove". Import failure is announced
> via snackbar (never silence). In detail: `image` is previewed (Coil);
> `file` shows the name (never the path) and an "Open" button with a real
> intent (FileProvider `<appId>.magec.files`, which the pipeline declares only
> when `file` fields or the plugin are needed); with no capable app or a lost
> file, a snackbar states the reason (T27).
>
> `date`/`time`/`datetime`: real editor in form/wizard with the native
> Material 3 pickers (`DatePickerDialog`, `TimePicker`); the field opens the
> picker on tap (accessible "Select date/time" icon), OK writes the value
> and, if the field is optional, "Clear" sets it to null.
> `datetime` asks for the date and then the time (combined in the device's
> time zone).

> `location`: real editor in form/wizard - "lat, lng" text validated (only
> written when both numbers are in range). If the app declares
> `use: [location]`, an extra "Use current location" button (runtime
> permission with a real launcher; without a fix or without permission, the
> error is announced via snackbar).
>
> Note: generated UI texts live in English in `strings.xml` and are
> localized via the translation manifest (TMF); the UI quotes in this
> guide are descriptive, not literal.

### Field Properties

```yaml
fieldName:
  type: <FieldType>
  required: true|false
  optional: true|false    # makes Kotlin type nullable
  label: "Display Label"
  default: "value"        # "now" for date/datetime
  min: "0"            # int/decimal/currency: validated on save (not UI only)
  max: "100"
  values: [A, B, C]      # for enum
  relationTo: EntityName  # for relation
  computed: "expr"        # SEL expression (field becomes read-only getter)
  widget: slider          # numeric fields: Material 3 Slider (uses min/max, default 0..100)
```

### Screen Types

`list`, `detail`, `form`, `wizard`, `dashboard`, `settings`, `login`, `register`, `web`, `plugin`

### Screen Properties (by type)

**list**: `entity`, `label`, `sort` ("field asc|desc"), `search` ([text-like fields]), `filter` ([{field, type}]: `chips`/`select` over an enum with values; `toggle` over a boolean (two-state chip); `dateRange` over a date (two ISO fields, inclusive range; an empty or invalid bound does not hide the list)], `summary` ({name: {label, expression: count/sum/avg with optional `where`}}), `items` ({title, subtitle, trailing, image}), `empty` ({icon, title, message}), `actions` (a single `navigate` -> FAB)

**detail**: `entity`, `label` (field name for title), `fields` ([field names]), `actions`

**form**: `entity`, `label` (SEL expression ok), `fields` ([field names]), `layout` (vertical|horizontal|grid), `onSave` ([actions]), `onDelete` ([actions])

**wizard**: like form, plus `steps:` map (ordered title -> [field names]); fields not grouped land in the final step. Persists via the same save flow

**dashboard**: `label`, `widgets` ([{type: stat|chart|list, ...}])

**settings**: `label`, `sections` ([{title, fields}])

**plugin**: `plugin` (id from the catalog), `screen` (plugin screen id), `params` (optional map). Renders a plugin screen via `PluginScreenRoute`; the plugin must be declared in `plugins:`. Example:

```yaml
screens:
  Sensores:
    type: plugin
    plugin: sensors
    screen: live
```

- A plugin screen that declares `params:` is registered with an **optional
  query-arg route** (`Name?k={k}`): the declared values become the
  `navArgument` defaults, and a `navigate` action can pass **dynamic** values:
  ```yaml
  - type: navigate
    label: Jugar
    route: JuegoWeb
    params: {url: "=url"}      # literal, =SEL, ${result.x}, ${event.x}
  ```
  Keys must match the target screen's declared params (blocking error
  otherwise).
- **Plugin screen results**: a `navigate` action may declare
  `resultField: <field>`. The target plugin screen publishes a value under its
  canonical route (`<pluginId>/<screenId>`, e.g. `camera/capture`) through
  `com.magec.runtime.plugin.PluginResults`; the caller stores it into the field
  and consumes it. Publishers today: `camera/capture` (the photo URI),
  `canvas/draw` (PNG base64 when pressing "Copy base64") and `speech/listen`
  (dictated text). Example: `{type: navigate, route: Foto, resultField: imagen}`.

### Widget Properties (dashboard)

```yaml
- type: stat
  entity: EntityName
  label: "Label"
  expression: "count(entities)" | "sum(...)" | "avg(...)"
  value: fieldName         # REQUIRED for sum/avg; must be numeric (int/decimal/currency)

- type: chart
  kind: pie|bar|line
  entity: EntityName
  groupBy: fieldName
  value: fieldName         # optional; if present must be numeric
  label: "Chart title"

- type: list
  entity: EntityName
  label: "Recent"
  limit: 5
  sort: "field desc"       # field may be a declared field or an automatic one (id/createdAt/updatedAt)
```

Chart `value` semantics: omitting it aggregates the record **count** per group
(`group.size.toLong()`); providing it sums that numeric field per group. A
non-numeric `value` on a chart, or on a `sum`/`avg` stat, is a blocking
validation error (it would otherwise chart zeros silently).

List-screen `sort` and list-widget `sort` accept the automatic entity fields
`id`, `createdAt`, `updatedAt` even though they are absent from the declared
`fields:` map (the entity generator always emits them).

### Action Types

`navigate`, `back`, `save`, `delete`, `set`, `call`, `openUrl`, `share`,
`showSnackbar`, `showDialog`, `showChoose`, `requestPermission`, `if`

(`logout`, `startWorker`, `submitForm` and `refresh` were removed from the
vocabulary: they had no real implementation; `showDialog`/`showChoose` do exist.)

### Action Properties

```yaml
- type: navigate|back|save|delete|set|...
  label: "Button text"
  icon: icon_name
  route: ScreenName       # for navigate
  field: fieldName        # for set
  value: "newValue"       # for set
  confirm: "Are you sure?" # real dialog before executing (wired in delete/call/requestPermission/set/back; navigate except in lists; in chains, onSave or other types the validator rejects it)
  visibleIf: "SEL expr"   # condition to show button
  enabledIf: "SEL expr"   # condition to enable button
  message: "text"         # for showSnackbar
```

### Plugin calls (`type: call`)

Parameter names and `${result.<key>}` keys are validated against contracts
derived from the runtime sources (`dsl/magec-dsl-model/src/main/resources/
plugin-contracts.json`, regenerated by `tools/derive-plugin-contracts.py`; run it
with `--check` after touching any plugin). A parameter the implementation never
reads is a blocking error listing the accepted names; a wrong key used to be
dropped silently, and the action ran without what the author asked for. A
`${result.x}` naming a key the enclosing call cannot return is also blocked; the
innermost `call` owns the scope in nested chains.

Calls an action of a declared plugin. Supported in buttons of
**detail, form and wizard** screens:

```yaml
- type: call
  label: "Pronunciar"
  icon: play
  plugin: tts              # id from the catalog + declared in plugins:
  action: speak
  params:
    text: "=title"         # "=expr" -> screen SEL (fields/form state)
    rate: "1.2"            # literal
  onSuccess:               # ${result.<key>} from ActionResult.Success
    - {type: set, field: spoken, value: "${result.text}"}
  onError:                 # if omitted -> snackbar with the error message
    - {type: back}         # explicit `onError: []` -> swallows the error in silence
```

- In `params` and string values: literal, `=SEL expression`, or
  `${result.<key>}` (the latter only inside `onSuccess`/`onError`).
  A lone `=` (`"="`) is literal: the SEL prefix requires content.
- `=settings.<key>` reads the live setting value (DataStore, reactive):
  e.g. `params: {language: "=settings.idiomaEntrada"}`. Valid in actions of
  detail/form/wizard screens (params, `value`, `message`, `url`, `data`,
  `visibleIf`/`enabledIf`, chains and events). Missing leaf, or use in
  computed/summaries/dashboard widgets/plugin screen params: blocking
  validation error.
- Chains (`onSuccess`/`onError`) accept: `call` (nested), `set`, `navigate`,
  `back`, `openUrl`, `share`, `showSnackbar`, `showDialog`, `if`. Nested
  chains: up to 6 levels (`call` -> `call` -> `set`); callbacks are only
  allowed on `call` actions (they are the only async ones with `${result.x}`).
- `showDialog` opens a modal `AlertDialog` (title optional, `message`
  required); usable as a detail/form/wizard button and inside chains/events.
  The dismiss button is "OK". Example:
  `{type: showDialog, label: Ayuda, title: "Cómo usar", message: "Inclina el teléfono…"}`.
- `showChoose` (button-only) opens a two-button `AlertDialog`: `options: [A, B]`
  (exactly two, ordered), `message` required, `title` optional. Choosing A runs
  `then`, B runs `else`; both are chains. Example:
  `{type: showChoose, label: Reiniciar, message: "¿Seguro?", options: ["Sí", "No"], then: [...], else: [...]}`.
- Conditional `if` (chain-only): `left`/`op`/`right` plus `then`/`else`
  branches. `left` and `right` accept a literal, `=SEL`, `${result.x}` or
  `${event.x}`; `op` is one of `eq, neq, gt, gte, lt, lte, contains, startsWith,
  endsWith, matches, isBlank, isNotEmpty, isNull, isNotNull` (numeric compare
  when both sides are numbers, lexicographic otherwise; `right` is optional for
  the unary ops; `matches` is an unanchored search -use `^…$` to anchor). Example:
  ```yaml
  - type: if
    left: "${event.accelerometerX}"
    op: gt
    right: "5"
    then:
      - {type: call, plugin: tts, action: speak, params: {text: "¡Bien!"}}
    else:
      - {type: set, field: estado, value: "sigue"}
  ```
- In detail, SEL uses the item's fields (`=title` -> `item.data.title`); in
  form/wizard it uses the form state (`=title` -> `state.form?.entity?.title`).
  In form/wizard, button `visibleIf`/`enabledIf` (`call`,
  `requestPermission`, `showDialog`, `showChoose`) are evaluated against the
  live form state; ordering comparisons with optional fields are emitted
  safely (`campo?.let { it > n } == true`).
- `onSuccess`/`onError` on non-`call` actions is a validation error.
- Missing `onError` -> snackbar with the plugin's message. Explicit
  `onError: []` -> deliberate silence (useful for periodic polling, where a
  transient failure must not spam the user). Same criterion in
  `requestPermission` actions for the denied branch.

### Plugin events (`events:`, F3)

Subscription to streaming events of a declared plugin. Supported in
**detail and form** screens (the ones with the action runtime):

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    events:
      - plugin: sensors          # id from the catalog + declared in plugins:
        event: motion            # catalog event (tts.done/beforeSpeaking, sensors.motion/shake, media.completed, sound.level, timer.tick, webview-plus.webViewString, arcade.tick/touch/collide/goal/match/mismatch/win)
        throttleMs: "2000"       # sampling: minimum interval between runs (0 = every event)
        onEvent:
          - {type: set, field: lectura, value: "${event.accelerometerX}"}
      - plugin: tts
        event: done               # {text} when an utterance finishes (manual stop emits nothing)
        onEvent:
          - {type: showSnackbar, message: "Terminó: ${event.text}"}
```

- `${event.<key>}` works like `${result.<key>}` but with the event data
  (same keys as the actions: `sensors.motion` = `sensors.read`);
  inside nested calls it coexists with the innermost `${result.x}`.
- `onEvent` accepts the same as a `call` chain (up to 6 levels); empty is
  a validation error.
- `sensors.motion` requires `throttleMs >= 100` (sensors emit at tens of
  Hz; without sampling the chain would run non-stop). `media.completed` only
  fires without `loop` (in a loop there is no end).
- Unknown event, plugin not declared, `throttleMs` outside 0..60000 or
  `${event.x}` outside `onEvent`: all are blocking validation errors.
- Mini-apps use the same vocabulary in their screens (`events:` with
  `plugin/event/throttleMs/onEvent`); installation rejects events the
  host does not expose.

### Runtime permissions (`requestPermission`, F5)

Buttons of **detail and form** screens that show the real system
dialog, with granted (`onSuccess`) and denied (`onError`) branches:

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    actions:
      - type: requestPermission
        label: Permitir cámara
        permission: camera          # short name or literal manifest entry
        onSuccess:
          - {type: set, field: estado, value: "concedido"}
        onError:
          - {type: showSnackbar, message: "Sin cámara no hay foto"}
```

- Short names: `camera`, `microphone`, `notifications`, `location`,
  `storage`, `bluetooth`, `activityRecognition` (or the literal requestable
  manifest entry, e.g. `android.permission.CAMERA`).
- If already granted, the tap runs `onSuccess` without asking again;
  `POST_NOTIFICATIONS` on API < 33 is treated as granted (no dialog exists).
- The result callback lives in the composable's unconditional region (outside
  the `when` that binds `item`), so `=field` SEL in a detail-screen `onSuccess`
  chain resolves through the state (`permissionItem = state.item.dataOrNull()`),
  not the conditional `item` binding; the already-granted button shortcut keeps
  using `item.data` inside its own conditional branch.
- Without `onError` -> snackbar `Permission denied: <permission>` (never
  silence); with an explicit `onError: []` the denial is silenced.
- Install-time permission (`INTERNET`, …), unknown permission, permission not
  declared in `use:`/plugins, non-detail/form screen, or `${result.x}` in
  the branches (the permission produces no map): all are blocking errors.
- Mini-apps use the same vocabulary (`type: requestPermission` with
  `permission`/`onSuccess`/`onError`); installation rejects permissions the
  host does not declare in its manifest.

### Embedded components (`fields:` with `component:`, F4)

form/detail/wizard `fields:` accept field names or plugin components, in
render order (in the wizard, the component renders after the `props.field`
field, inside the step where that field lives):

```yaml
screens:
  NotaForm:
    type: form
    entity: Nota
    fields:
      - title
      - component: {plugin: palette, component: swatches, props: {field: color, columns: "6"}}
```

- The component writes its value into the `props.field` field (`select` ->
  form `set`); `selected` tracks the field's live value when editing.
- Unknown component, plugin not declared, `field` missing or pointing to a
  nonexistent/computed field, unknown props, components outside
  form/detail/wizard, or in a wizard whose target field appears in no
  step: all are blocking validation errors.
- Mini-apps use the same vocabulary in their `fields:`; installation
  rejects components the host does not expose.

### Mini-apps (the `miniapps` capability)

A mini-app is a **data** package (ZIP with `manifest.json` + `screens/*.yaml`)
that the app installs at runtime; its screens use **the same vocabulary as
`app.yaml`**. The app must declare `plugins: [{id: miniapps}]` **and** the
plugins the mini-app uses (the manifest's `uses:`): if any is missing, the
installation is rejected with the exact reason.

```
mi-miniapp.zip
├── manifest.json        # id, name, version, screens, uses
└── screens/
    ├── inicio.yaml      # list (detail: detalle; actions: navigate…)
    ├── crear.yaml       # form with actions
    └── lienzo.yaml      # type: plugin -> screen of a host plugin
```

```json
{
  "id": "com.ejemplo.notas",
  "name": "Notas",
  "version": "1.0.0",
  "uses": ["canvas", "openai"],
  "screens": ["inicio", "crear", "lienzo"]
}
```

Screens: `type: list|detail|form|wizard|dashboard|settings|web|plugin`.
The list applies `search`/`sort`/`items.image` (same as app.yaml); `settings`
renders persistent inputs (reserved entity `_settings` in the mini-app's
store).

- `web` -> real WebView (`url: "https://…"`).
- `wizard` -> real per-step pagination (progress bar + "step N of M" in a
  live region, only the active step's fields, Back/Next and Save on the last
  one; the value model is shared across steps, nothing is lost when
  navigating). Without declared `steps:` it is a single-step form.
- Mini-app records are **strings only**: the runtime screen model does not
  declare field types, so form/wizard/settings `fields:` are edited as text
  (no date pickers, relation multiselect, etc.). This is
  a format limit, not an open item: whoever needs types defines the
  entity in the host's `app.yaml`.
- `plugin` -> `plugin: canvas`, `screen: draw`, optional `params: {…}`.
- `actions:` -> `call` (to a host plugin), `set`, `navigate` (route
  relative to the mini-app), `back`, `openUrl`, `share`, `showSnackbar`,
  `showDialog`, `showChoose` (button: `message` + two `options` + `then`/`else`),
  `requestPermission`, `if` (`left`/`op`/`right` + `then`/`else`). Buttons
  accept `confirm` (real dialog) and `showChoose` honors `cancelable: false`.
  Params: literal, `=campo` (form or record) and `${result.clave}` in
  `call` -> `call` -> `set` chains (up to 6 levels).

Packages in `assets/miniapps/*.zip` install on startup (trust: they travel
inside the APK). Their screens are real `navigate` destinations and
tabs in the host's `app.yaml` with the route `<miniAppId>/<screenId>` (the
CLI reads the zips' manifests when validating; with no zip declaring the
screen it would still be a blocking error). Installation from the network
(store) requires a SHA-256 hash + ECDSA signature. Full example:
`examples/miniapps/dibujo-ia/`.

### Navigation

```yaml
navigation:
  start: ScreenName       # initial destination
  type: bottomTabs|drawer|rail|stack  # drawer = ModalNavigationDrawer; rail = NavigationRail (all with real UI)
  tabs:                   # for bottomTabs/drawer (the destinations)
    - {label: "Tab", icon: icon_name, route: ScreenName}
  routes:                 # non-tab screens
    RouteName:
      screen: ScreenName
      params: {id: string}  # adds /{id} to route
      deepLinks: ["tasks/{id}"]  # → magec://<appId>/tasks/{id} (intent-filter + navDeepLink)
```

- Every `route` (`navigate` actions and tabs) must exist as a screen or
  route: a nonexistent destination is a blocking error (previously
  `onNavigate("")` at runtime).
- `navigate` requires `route`; `set` requires an existing, non-computed `field`.

### Icon Names (mapped to Material Icons Extended)

`home`, `dashboard`, `folder`, `settings`, `list`, `checklist`, `chart`, `pie`, `receipt`, `add`, `edit`, `delete`, `check`, `close`, `search`, `menu`, `person`, `group`, `email`, `phone`, `calendar`, `clock`, `star`, `favorite`, `share`, `comment`, `task`, `work`, `timeline`, `trending`, `event`, `assignment`, `business`, `category`, `library`, `description`, `label`, `notifications`, `info`, `warning`, `refresh`, `send`, `place`, `lock`, `account`, `more`, `play`, `shopping`, `done`, `arrow_back`, `arrow_forward`, `schedule`, `inbox`

Unknown names are capitalized: `myIcon` → `Icons.Default.MyIcon` (any
PascalCase icon from material-icons-extended works). An unknown
`snake_case` (`arrow_up`) is a blocking error: use a name from the catalog.

### SEL (Magec Expression Language)

Used in: `computed`, `rules`, `visibleIf`, `enabledIf`, `summary.expression`,
widget `expression`/`where`, and `=expr` action values/params.

```
# Comparisons
field == "value"
field != empty
field > 0
date <= today

# Logic
expr1 and expr2
expr1 or expr2
not expr

# Arithmetic
field + 1        # + - * / % on int/decimal/currency
due <= today + intervalDays    # date shift by literal or numeric field

# Collections
entities where condition
count(entities where condition)
sum(entities, field)
avg(entities, field)

# Functions (whitelist; an unlisted call is a blocking error)
plusDays(dateExpr, days)  minusDays(dateExpr, days)
upper(s) lower(s) trim(s) length(s) contains(s, sub) startsWith(s, pre)
endsWith(s, suf) toString(x) toInt(x) toDecimal(x)
min(list) max(list) avg(list, field) sum(list, field) count(list)
isEmpty(x) size(list) abs(n) round(n) ceil(n) floor(n)

# References
settings.fieldName
today                # LocalDate.now()
now                  # Instant.now()
item.fieldName
```

Date shifts widen the offset with `.toLong()` (Kotlin does not widen Int
implicitly), so `today + interval` compiles for any int field; guarded
ordering comparisons (`due < today + interval` on optional fields) bind the
unwrapped value to a named lambda parameter, so `it.` still refers to the
element on the other side.

## Codegen Behavior (what gets generated)

For each **entity**: data class + Room @Entity + DAO (getAll, getById, save, delete) + Repository
For each **screen**: Composable + ViewModel + UiState data class
For the **app**: MainActivity + NavGraph + DI modules (Koin) + AppDatabase + strings.xml + theme

### Key Behaviors

- `optional: true` → nullable Kotlin type (String?, Int?, etc.)
- `computed` fields → read-only getter property (not stored in DB)
- `relation` fields → stored as String (ID), rendered as an accessible dropdown in forms listing the related entities (label = title/name/label field, fallback id); `relationList` → `List<String>` rendered as a **multi-select** dropdown (checkbox per option; tap toggles membership). Detail shows the **labels** of both (comma-joined; ids only as fallback if the related record no longer exists). Converters persist `relationList` as JSON via `Json.encodeToString<List<String>>`
- Every entity gets auto `id` (UUID), `createdAt`, `updatedAt` fields (unless explicitly defined)
- All UI text in generated screens (actions, dialogs, permission prompts, tabs) references `string_resource` keys — never literals; action button text uses `Action.buttonLabel()` (the author's label or a deterministic per-type fallback), shared by ScreenGenerator and ResourceGenerator so the `screen_<screen>_action_<snake>` key always exists
- Forms auto-initialize with `initNew()` via LaunchedEffect
- Save/delete auto-navigate back via `saveSuccess` state observation
- Detail screens load via `LaunchedEffect(id) { viewModel.loadItem(id) }`
- Navigation "back" → `navController.popBackStack()`
- List item click → navigates to the detail route for that entity
- FAB on list → navigates to the form route (first `navigate` action)
- Sort is null-safe (`compareBy(nullsLast())`)
- Currency stored as Long (cents), displayed via CurrencyFormatter
- SEL temporal keywords (`today`, `now`) and the `LocalDate`/`LocalTime`/
  `Instant` types they resolve to are emitted fully-qualified in every
  transpiled snippet (`SelHelper`), so `=today`/`=now` in action values and
  conditions compile on entities without a temporal field.

## Accessibility (automatic, no config needed)

- All touch targets ≥ 48dp
- contentDescription on all interactive elements
- Contrast AAA 7:1 enforced by MagecTheme in BOTH themes: `accessibleBrand`
  keeps a brand color when it already hosts its text at 7:1 and stays 3:1 from
  the page (WCAG 1.4.11); otherwise it pushes the brand away from the page
  color until both hold. Text-role slots (dialog/text buttons, validation
  messages, headings, chart marks) are resolved against the surface separately
  via `brandTextOnSurface`, and button/FAB/chip containers are bound to the
  verified palette pair through `MagecDefaults` instead of Compose's tonal
  defaults
- mergeDescendants on list items
- liveRegion for result count announcements
- Full focus navigation + TalkBack support

## Common Patterns

### CRUD app (list + detail + form)

```yaml
entities:
  Item:
    fields:
      name: {type: text, required: true}
      notes: {type: longText, optional: true}

screens:
  ItemList:
    type: list
    entity: Item
    items: {title: name, subtitle: notes}
    actions: [{type: navigate, icon: add, route: ItemForm}]
  ItemDetail:
    type: detail
    entity: Item
    fields: [name, notes]
    actions:
      - {type: navigate, label: Edit, icon: edit, route: ItemForm}
      - {type: delete, label: Delete, icon: delete, confirm: "Delete?"}
  ItemForm:
    type: form
    entity: Item
    fields: [name, notes]
    onSave: [{type: save, validate: true}, {type: back}]
navigation:
  start: ItemList
  type: stack
  routes:
    ItemDetail: {screen: ItemDetail, params: {id: string}}
    ItemForm: {screen: ItemForm, params: {id: string}}
```

`onSave`/`onDelete` additionally accept `call` actions (T11): after a
successful save/delete they run in order (with their `onSuccess`/`onError`
chains and `${result.x}`) BEFORE navigating back; the back is automatic.
`set` inside those chains is forbidden (the screen is destroyed);
`requestPermission` does not apply either (it requires prior interaction).

### Multi-entity with relations

```yaml
entities:
  Project:
    fields:
      name: {type: text, required: true}
  Task:
    fields:
      title: {type: text, required: true}
      project: {type: relation, relationTo: Project, required: true}
      done: {type: boolean, default: "false"}
```

### Photo -> AI analysis (nested chain)

```yaml
plugins: [{id: camera, version: "1.0.0"}, {id: openai, version: "1.0.0", config: {apiKey: "secret.OPENAI_API_KEY"}}]
entities:
  Nota:
    fields:
      title: {type: text, required: true}
      foto: {type: image, optional: true}
      respuesta: {type: longText, optional: true}

screens:
  NotaForm:
    type: form
    entity: Nota
    fields: [title, foto, respuesta]
    actions:
      - type: call
        label: Analizar foto con IA
        plugin: camera
        action: toBase64
        params: {source: "=foto", maxSize: "768"}
        onSuccess:
          - type: call                 # second level: uses ${result.base64} from the previous level
            plugin: openai
            action: converse
            params: {message: "Describe esta foto en una frase.", imageBase64: "${result.base64}"}
            onSuccess:
              - {type: set, field: respuesta, value: "${result.reply}"}   # ${result} = the innermost
```

Dictation -> field, and synthesized speech:

```yaml
      - type: call
        label: Dictar título
        plugin: speech
        action: listen
        onSuccess: [{type: set, field: title, value: "${result.text}"}]
      - type: call
        label: Tocar nota
        plugin: sound
        action: tone
        params: {note: "A4", durationMs: "400", waveform: "triangle"}
```

### Dashboard with charts

```yaml
screens:
  Stats:
    type: dashboard
    widgets:
      - {type: stat, entity: Task, label: Total, expression: "count(tasks)"}
      - {type: chart, kind: pie, entity: Task, groupBy: status, value: estimatedHours}
```

## Pitfalls to Avoid

1. **Screen names in routes must match exactly** — `routes.TaskDetail.screen` must be a key in `screens:`
2. **Detail/Form routes need `params: {id: string}`** — otherwise they won't receive the entity ID
3. **`visibleIf` expressions use field names directly** — write `status != "Done"`, NOT `item.status != Done`
4. **Computed fields can't be in form `fields:` list** — they're read-only getters
5. **Enum values are Strings** — compare with quotes: `status == "Active"`
6. **Don't put `entity:` on stat widgets without it** — stats default to the first entity if omitted
7. **`sort` field must exist on the entity** — and null-safe sorting is automatic
8. **The `label` on form screens can be a SEL expression** — use `>` YAML multiline for ternary

## Validation Pipeline

```bash
# Full 7-step validation (requires device + opencode CLI)
PROJECT_DIR=./my-app bash validation/validate.sh <device-serial> <package-id> ./results-dir

# Steps: TalkBack → UI dump → screenshot → navigation → static analysis → contrast AAA → VLM
```

## Build & Test (for contributors)

```bash
./gradlew test                    # run all tests
python3 tools/derive-plugin-contracts.py --check   # plugin contracts table vs runtime
./gradlew :cli:magec-cli:shadowJar  # rebuild CLI fat jar
cp cli/magec-cli/build/libs/magec-cli-0.3.0-all.jar ~/.magec/
```
