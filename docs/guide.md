# Magec - Usage Guide

## What is Magec?

Magec is a declarative framework for creating native Android apps by writing a single YAML file. It generates Kotlin/Compose + Room + Koin code, compiles the APK and installs it. No Android Studio.

## Installation

```bash
curl -sSL https://get.magec.dev | bash
magec doctor  # verifica SDK, Java, etc.
```

## Creating an app

```bash
mkdir mi-app && cd mi-app
magec init          # crea app.yaml base
magec build         # generates code + compiles APK
magec run           # build + installs on the connected device
```

Useful `build` flags:

| Flag | What it does |
|------|----------|
| `--target release` | R8-shrunk signable APK (~2 MB) |
| `--no-gradle` | Only validates and generates code; does not compile |
| `--no-codegen-cache` | Regenerates everything even if `app.yaml` did not change |

The codegen is incremental: if `app.yaml` did not change, the existing
generated code is reused and Gradle decides what to recompile.

The only file you edit is `app.yaml`. Everything else is generated in `.android-generated/`.

**Note about `app.id`:** `magec init` and `magec create` default to `id: com.magec.apps.<name>` (the Android `applicationId`). To publish on Google Play, use your own reversed domain (e.g. `com.yourcompany.yourapp`): the Play Store rejects the `com.example.*` prefix and your app should have its own identity.

---

## app.yaml structure

```yaml
schema: "1.0"

app:
  name: Mi App
  id: com.magec.apps.miapp
  version: 1.0.0
  versionCode: 1
  minSdk: 26
  targetSdk: latest
  description: Descripción de la app
  category: productivity

theme:
  primary: "#1B5E20"
  secondary: "#0D47A1"
  surface: "#FFFFFF"
  darkMode: system    # system | always | never
  rounding: medium    # small | medium | large

use:
  - internet          # permisos Android

entities:
  # ... (see Entities section)

screens:
  # ... (see Screens section)

navigation:
  # ... (see Navigation section)

rules:
  # ... (see Rules section)

settings:
  # ... (see Settings section)
```

---

## Entities

Entities are your data models. They are generated as Kotlin data classes + Room Entity + DAO + Repository.

```yaml
entities:
  Task:
    label: Task
    pluralLabel: Tasks
    fields:
      title:
        type: text
        required: true
        label: Title
      description:
        type: longText
        optional: true
        label: Description
      status:
        type: enum
        values: [Todo, InProgress, Done]
        default: Todo
        label: Status
      priority:
        type: enum
        values: [Low, Medium, High, Critical]
        default: Medium
        label: Priority
      dueDate:
        type: date
        optional: true
        label: Due date
      estimatedHours:
        type: int
        optional: true
        min: 0
        label: Estimated hours
      project:
        type: relation
        relationTo: Project
        required: true
        label: Project
      remainingHours:
        type: int
        computed: estimatedHours - spentHours
        label: Remaining hours
```

### Available field types

| Type | Kotlin | Form widget |
|------|--------|----------------|
| `text` | String | TextField |
| `longText` | String | TextField multilinea |
| `int` | Int | Numeric TextField |
| `decimal` | Double | TextField decimal |
| `currency` | Long (centavos) | TextField + CurrencyFormatter |
| `boolean` | Boolean | Switch |
| `date` | LocalDate | DatePicker |
| `datetime` | Instant | DateTimePicker |
| `time` | LocalTime | TimePicker |
| `email` | String | TextField + validation |
| `phone` | String | TextField + validation |
| `url` | String | TextField |
| `enum` | String | Dropdown |
| `image` | String (URI) | ImagePicker |
| `file` | String (URI) | FilePicker |
| `relation` | String (ID) | Entity dropdown |
| `relationList` | List<String> | Multi-select |
| `json` | String | TextField |
| `password` | String | PasswordField |
| `location` | Location(lat,lng) | MapPicker |

### Computed fields

```yaml
total:
  type: currency
  computed: amount * quantity
```

They support basic arithmetic (`+`, `-`, `*`, `/`). Nullable fields are handled automatically with `?: 0`.

### Relations

```yaml
project:
  type: relation
  relationTo: Project
  required: true
```

Generates a String field (ID) with a dropdown in the form to pick the related entity.

---

## Screens

### Screen types

| Tipo | Uso |
|------|-----|
| `list` | Entity list with search, filters, summary |
| `detail` | Entity detail view |
| `form` | Crear/editar entidad |
| `dashboard` | Widgets: stats, charts, listas |
| `settings` | App preferences |
| `login` | Login screen |
| `register` | Registration screen |
| `custom` | Screen personalizada |
| `web` | WebView |
| `wizard` | Formulario multi-paso |

### List

```yaml
screens:
  TaskList:
    type: list
    entity: Task
    label: Tasks
    sort: dueDate asc
    search:
      - title
      - assignee
    filter:
      - field: status
        type: chips       # chips | select | dateRange | toggle
      - field: priority
        type: select
    summary:
      pending:
        label: Pending
        expression: count(tasks where status != Done)
    items:
      title: title
      subtitle: assignee
      trailing: status
    empty:
      icon: checklist
      title: No tasks yet
      message: Add tasks to track your work
    actions:
      - type: navigate
        label: New task
        icon: add
        route: TaskForm
```

### Detail

```yaml
screens:
  TaskDetail:
    type: detail
    entity: Task
    label: title
    fields:
      - title
      - description
      - status
      - dueDate
    actions:
      - type: navigate
        label: Edit
        icon: edit
        route: TaskForm
      - type: set
        label: Mark done
        icon: check
        field: status
        value: Done
        visibleIf: "status != \"Done\""
      - type: delete
        label: Delete
        icon: delete
        confirm: "Delete this task?"
```

### Form

```yaml
screens:
  TaskForm:
    type: form
    entity: Task
    label: >
      title != empty ? "Edit Task" : "New Task"
    fields:
      - title
      - description
      - status
      - dueDate
    layout: vertical    # vertical | horizontal | grid
    onSave:
      - type: save
        validate: true
      - type: showSnackbar
        message: "Task saved"
      - type: back
    onDelete:
      - type: delete
        confirm: "Delete this task?"
      - type: back
```

### Dashboard

```yaml
screens:
  Dashboard:
    type: dashboard
    label: Dashboard
    widgets:
      - type: stat
        entity: Task
        label: Total tasks
        expression: count(tasks)
      - type: chart
        kind: pie         # pie | bar | line
        entity: Task
        groupBy: status
        value: estimatedHours
        label: Tasks by status
      - type: list
        label: Recent tasks
        entity: Task
        limit: 5
        sort: dueDate asc
```

### Settings

```yaml
screens:
  Settings:
    type: settings
    label: Settings
    sections:
      - title: Workspace
        fields:
          - workspaceName
          - defaultPriority
      - title: Account
        fields:
          - email
          - logout
```

---

## Navigation

```yaml
navigation:
  start: Dashboard
  type: bottomTabs      # bottomTabs | drawer | rail | stack
  tabs:
    - label: Dashboard
      icon: dashboard
      route: Dashboard
    - label: Projects
      icon: folder
      route: ProjectList
    - label: Tasks
      icon: checklist
      route: TaskList
    - label: Settings
      icon: settings
      route: Settings
  routes:
    ProjectForm:
      screen: ProjectForm
    ProjectDetail:
      screen: ProjectDetail
      params:
        id: string
    TaskForm:
      screen: TaskForm
    TaskDetail:
      screen: TaskDetail
      params:
        id: string
```

### Available icons

Icons map to Material Icons (extended). Lowercase names:

`home`, `dashboard`, `folder`, `settings`, `list`, `checklist`, `chart`, `pie`, `receipt`, `add`, `edit`, `delete`, `check`, `close`, `search`, `menu`, `person`, `group`, `email`, `phone`, `calendar`, `clock`, `star`, `favorite`, `share`, `comment`, `task`, `work`, `timeline`, `trending`, `event`, `assignment`, `business`, `category`, `library`, `description`, `label`, `notifications`, `info`, `warning`, `refresh`, `send`, `place`, `lock`, `account`, `more`, `play`, `shopping`, `done`, `arrow_back`, `arrow_forward`, `schedule`

Any other name is capitalized: `myIcon` → `Icons.Default.MyIcon`

---

## Actions

| Type | Description |
|------|-------------|
| `navigate` | Navigates to a route |
| `back` | Goes back |
| `save` | Saves the form |
| `delete` | Deletes the entity |
| `set` | Changes a field (e.g. status -> Done) |
| `openUrl` | Opens a URL |
| `share` | Shares content |
| `showSnackbar` | Shows a snackbar |
| `showDialog` | Shows a dialog |
| `refresh` | Reloads data |

Propiedades comunes:
- `label`: button text
- `icon`: icono Material
- `confirm`: confirmation message before executing
- `visibleIf`: SEL condition to show/hide
- `enabledIf`: SEL condition to enable/disable

Plugin actions (`type: call`, in detail/form/wizard):

```yaml
actions:
  - type: call
    label: Pronunciar
    plugin: tts          # id from the catalog (declared in plugins:)
    action: speak
    params:
      text: "=title"     # "=expr" evaluates SEL on the screen (here: the title field)
      rate: "1.2"        # literal value
    onSuccess:           # chain with ${result.<key>} from the ActionResult
      - {type: set, field: spoken, value: "${result.text}"}
    onError:             # if omitted, the error is shown in a snackbar
      - {type: back}
```

- `onSuccess` / `onError`: only on `call` actions (for now); chains
  accept `call`, `set`, `navigate`, `back`, `openUrl`, `share` and `showSnackbar`.
- In `params` and chain values: literal, `=SEL expression`, or
  `${result.<key>}` (only inside onSuccess/onError).

Streaming events (`events:`, in detail and form screens):

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    events:
      - plugin: sensors
        event: motion
        throttleMs: "2000"     # mandatory sampling for motion (>= 100)
        onEvent:
          - {type: set, field: lectura, value: "${event.accelerometerX}"}
      - plugin: tts
        event: done             # {text} when speech finishes
        onEvent:
          - {type: showSnackbar, message: "Terminó: ${event.text}"}
```

- `${event.<key>}` (only inside `onEvent`); `onEvent` accepts the same
  actions as a `call` chain. Available events: `tts.done`,
  `sensors.motion`, `media.completed` (only without `loop`).

---

## Secrets (F6)

Keys never go in `app.yaml`: they are declared and resolved at build time.

```yaml
secrets: [OPENAI_API_KEY]      # names the app needs

plugins:
  - id: openai
    version: "1.0.0"
    config:
      apiKey: "secret.OPENAI_API_KEY"   # reference, not value
```

The value is taken from `.env.local` next to `app.yaml` (kept out of git) or from
a build environment variable:

```bash
# .env.local
OPENAI_API_KEY=sk-...
```

- If a declared secret is missing, `magec build` fails listing **all** the
  missing secrets.
- The codegen generates `Secrets.kt` with constants; `secret.NAME` can be used in
  plugin `config:` and in `call` action `params:`/values.
- Warning: in a client app the embedded key is extractable from the APK (as in
  any app); for server secrets use a backend.

## Rules (SEL)

```yaml
rules:
  taskValid: title != empty and project != empty
  overdueAlert: tasks where dueDate < today and status != Done count > 0
```

SEL (Magec Expression Language) transpiles to Kotlin. It supports:
- Comparaciones: `==`, `!=`, `>`, `<`, `>=`, `<=`
- Logic: `and`, `or`, `not`
- Filtros: `entity where condition`
- Agregaciones: `count()`, `sum()`, `avg()`
- Referencias: `today`, `settings.fieldName`

---

## Settings

```yaml
settings:
  workspaceName:
    type: text
    default: My Workspace
    label: Workspace name
  notifyOverdue:
    type: boolean
    default: true
    label: Notify overdue tasks
  defaultPriority:
    type: enum
    values: [Low, Medium, High, Critical]
    default: Medium
    label: Default priority
```

They persist via DataStore. Accessible from rules as `settings.fieldName`.

---

## App icon

- **Custom**: place `assets/icon.png` in your project
- **Fallback**: an adaptive icon is generated with the `theme.primary` color + a white vector

---

## Accessibility (by-construction)

Every generated app automatically includes:
- Touch targets ≥ 48dp (WCAG 2.5.8)
- `contentDescription` on all interactive elements
- Contraste AAA 7:1 garantizado (MagecTheme ajusta colores)
- `mergeDescendants` on list items
- `liveRegion` for result announcements
- Full focus navigation
- TalkBack compatible

---

## Validation

```bash
# Pipeline completo (requiere emulador/dispositivo + opencode)
PROJECT_DIR=./mi-app bash validation/validate.sh <serial> <package> ./results

# Static analysis only
python3 validation/analyze_tree.py ./results/trees ./results/report.json

# Contrast only (palette model, both themes)
PROJECT_DIR=./mi-app python3 validation/check_contrast.py ./mi-app

# Contrast measured on rendered pixels (needs a running device/emulator)
python3 validation/rendered_contrast.py --package com.example.app \
  --activity com.example.app/com.example.app.generated.MainActivity \
  --label myapp --out ./results/rendered --night no,yes \
  --walk "shot:00-home;tap-desc:Add new item|expect:Save;shot:10-form"

# Did the sweep actually open every screen of app.yaml?
python3 validation/verify_coverage.py ./mi-app ./results/rendered --values=<record titles>
```

Walk steps are separated by `;` (arguments may contain commas): `shot:<name>`,
`tap-desc:<desc>[|expect:<text>]`, `tap-text:<text>[|expect:<text>]`,
`type:<text>`, `scroll:down|up`, `key:back`, `key:ime` (closes the keyboard only
if it is open). A tap whose `expect:` never appears restarts the app instead of
recording a phantom visit, and captures whose tree belongs to another package
are counted in `foreign_foreground` rather than reported as app evidence.

---

## Full examples

See `examples/` in the repository:
- `booking/` - Booking app (2 screens)
- `expenses/` - Expense tracker (5 screens, charts, computed fields)
- `inventory/` - Inventory app (2 screens)
- `taskflow/` - Project manager (9 screens, 3 entities, relations, charts, conditional actions)
