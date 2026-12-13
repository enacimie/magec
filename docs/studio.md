# Magec Studio - User Guide

**Magec Studio** is a visual editor for creating Android apps with Magec **without
writing code**. You design your app with forms and previews, and Studio
generates the `app.yaml` that Magec compiles into a native APK.

If you prefer editing YAML by hand, see the [CLI Usage Guide](./guide.md).
Studio and the CLI use exactly the same format: you can open any existing
`app.yaml` in Studio and keep editing it with the CLI afterwards.

---

## 1. Opening Studio

Ask whoever administers the project to start the server and open the URL
in your browser (by default <http://localhost:8000>):

```bash
cd studio
npm run build                 # builds the UI (first time only / after changes)
cd server
.venv/bin/uvicorn main:app --port 8000
```

> **Development mode** (with hot reload): `cd studio && npm run dev`
> and open <http://localhost:5173>.

On entry you see a blank app ready to design.

---

## 2. The interface

Studio has three zones:

```
┌──────────────────────────────────────────────────────────────┐
│  Top bar: validation · New · Import · Copy · Download         │
├─────────────┬───────────────────────────┬────────────────────┤
│             │                           │  Validation         │
│  OUTLINE    │      INSPECTOR            │  Build APK          │
│  (left)     │      (center)             │  Preview │ YAML     │
│             │                           │  (right)            │
└─────────────┴───────────────────────────┴────────────────────┘
```

- **Outline (left):** the skeleton of your app - *App*, *Theme*, your
  *Entities*, your *Screens*, and *Navigation / Settings / Rules*. The
  **+** buttons add new entities and screens.
- **Inspector (center):** the form for whatever is selected.
- **Right panel:**
  - **Validation:** real-time errors against the Magec schema. The
    schema does not cover all semantic rules (entity references,
    navigation routes, plugin ids, computed fields): those are validated
    at compile time and the **Build APK** log shows the exact CLI message.
  - **Build APK:** compiles your app and downloads the APK (see section 6).
  - **Preview / YAML:** a phone preview and the generated `app.yaml`,
    always in sync with what you edit.

Orderable elements (navigation tabs, form/detail fields, actions, widgets
and settings sections) can be **dragged** by the `⠿` handle or moved with
the `↑`/`↓` buttons; the order is written into the `app.yaml` and announced
to the screen reader. Components embedded in `fields:` are preserved when
reordering. There is no absolute positioning: the editor is structural,
not a free canvas.

Actions with logic (`call`, `if`, `showChoose`, `requestPermission`) show
their branches (`onSuccess`/`onError`, `then`/`else`) as nested lists, also
orderable, with a 6-level limit like the DSL. Branches written as a single
loose action are normalized to a list when edited.

### Why not a free canvas?

A drag-and-drop builder that places controls at arbitrary positions
(App Inventor or Voiceflow style) would be **less accessible** and fit Magec
worse:

- **It depends on pointer precision and spatial vision.** Placing, resizing
  and connecting nodes requires exact dragging and understanding a
  two-dimensional layout. It cannot be operated with keyboard alone
  (WCAG 2.1.1), nor with a switch control, nor with a screen reader that
  receives a linear list of nodes.
- **Information travels only through position and lines.** In a graph, the
  relation between two nodes is expressed with an arrow and a coordinate; a
  screen reader does not perceive it. To make it accessible you would have
  to duplicate every relation in a parallel tree or list, which is exactly
  the structured editor we already have.
- **WCAG 2.5.7 (Dragging Movements)** requires a single-pointer alternative
  for any drag action; in a canvas, almost all editing *is* dragging, so
  the alternative would be another full editor.
- **The DSL has no absolute positioning.** Magec generates adaptive layouts
  (vertical/grid, RTL, screen sizes, adaptive typography). A canvas would
  introduce a position model the generator cannot honor without breaking
  those guarantees; the result would be a view that lies about what will be
  generated.
- **Position is not semantic; order is.** Which fields come first, which
  tab appears first, or in which order the steps of a chain run do change
  the app. That is what gets edited with dragging (the handle) and with
  the up/down buttons, without needing coordinates.

That is why the editor uses forms, orderable lists and an action tree:
everything is reachable by keyboard, announced by the screen reader and
validated against the same `app.yaml` the CLI compiles.

Every change is reflected instantly in the YAML and in the validation. There
is no "save" button: the state lives in the browser until you export or
compile.

### Top bar

| Button | What it does |
|--------|--------------|
| **Valid** / **N error(s)** | Spec status; press to see the detail below |
| **New** | Starts a blank app |
| **Import YAML** | Opens an existing `app.yaml` for editing |
| **Copy YAML** | Copies the YAML to the clipboard |
| **Download** | Downloads `app.yaml` to your machine |
| **? Guide** | Opens this same guide inside Studio (with a navigable index) |
| **Hide/Show panel** | Hides or shows the right panel |

> **Built-in help:** press **? Guide** at any time to open this guide inside
> the interface, with a side index and section navigation.
> It closes with `Esc`.

---

## 3. Tutorial: your first app (Notes)

We are going to create a notes app with a list, a form and a detail.

### Step 1 - App identity

In the Outline press **App**. In the Inspector:

- **App name:** `Notas`
- **Application ID:** `com.tuempresa.notas` (reversed domain; avoid
  `com.example.*` if you are going to publish)
- Leave `Version 1.0.0`, `Min SDK 26`, `Target SDK latest`.
- In **Permissions**, tick `internet` only if the app needs it.

### Step 2 - Theme

Press **Theme** and pick your **Primary** and **Secondary** colors (and optional
**Surface**). Magec automatically adjusts contrast to meet accessibility AAA,
so you do not have to worry about legibility.

### Step 3 - Create the entity (your data)

In the Outline, under **Entities**, press **+**. `Entity` gets created. In the Inspector:

- **Entity name:** `Nota`
- **Singular label:** `Nota`, **Plural label:** `Notas`

You will see a default `name` field. Adapt it and add more with **+ Add field**:

| Field name | Type | Label | Required |
|------------|------|-------|----------|
| `titulo` | `text` | Título | ☑ |
| `contenido` | `longText` | Contenido | ☐ |
| `fecha` | `date` | Fecha | ☐ (set `Default = now`) |
| `favorita` | `boolean` | Favorita | ☐ |

> Each field shows only the options relevant to its type: `enum`
> asks for **Values**; `relation` asks for **Relation to entity**; numeric
> fields show **Min/Max**; and **Computed expression** turns the field into a
> read-only computation (e.g. `cantidad * 1.21`).

### Step 4 - Create the screens

In **Screens**, press **+** three times and configure each one:

**List** (created as `list`):
- **Screen name:** `NotaList` · **Label:** `Notas` · **Entity:** `Nota`
- **Title field:** `titulo`, **Subtitle field:** `fecha`
- In **Actions**, **+ Add action** -> type `navigate`, label `Nueva nota`,
  icon `add`, route `NotaForm`.

**Form** (change **Type** to `form`):
- **Screen name:** `NotaForm` · **Entity:** `Nota`
- **Fields:** `titulo, contenido, fecha, favorita` (comma-separated names)
- **On save** already ships `save` + `back` by default.

**Detail** (change **Type** to `detail`):
- **Screen name:** `NotaDetail` · **Label:** `titulo` · **Entity:** `Nota`
- **Fields:** `titulo, contenido, fecha, favorita`
- **Actions:** one `navigate` to `NotaForm` (label `Editar`, icon `edit`) and a
  `delete` (label `Borrar`, with a **Confirm message**).

### Step 5 - Navigation

Press **Navigation**:

- **Start screen:** `NotaList`
- **Type:** `bottomTabs` (or `stack` if you do not want tabs)
- In **Tabs**, add one with label `Notas`, icon `list`, route `NotaList`.
- In **Routes**, **+ Add route** for `NotaForm` (screen `NotaForm`) and another
  for `NotaDetail` (screen `NotaDetail`, ticking **Has id param** so it receives
  the note to show).

### Step 6 - Review and compile

- Look at the **Preview** tab: you will see a phone with your start screen and
  your tabs.
- Check that the top shows **Valid**. If there are errors, the
  **Validation** section tells you which and where.
- Press **Build APK**. The log shows progress; when it finishes you get
  **Build succeeded** and a **Download APK** button. If the schema is valid
  but the CLI rejects a semantic rule, the build log shows the exact
  message and path.

Done! Install the APK on your phone (over USB with `adb install notas-debug.apk`
or by transferring it to the device).

---

## 4. Editing an existing app.yaml

1. Press **Import YAML** and select your file.
2. The Outline fills with your entities and screens; edit them normally.
3. Export with **Download** (or **Copy YAML**) and keep working with the CLI:

```bash
magec build      # or `magec run` to install
```

> On import, Studio normalizes the format and may reorder keys or drop
> comments: while you edit in Studio, it is the source of truth.

---

## 5. Quick section reference

| Section | What it is for |
|---------|----------------|
| **App** | Name, ID, version, SDKs, category and permissions (`use`) |
| **Theme** | Colors, dark mode and rounding |
| **Entities** | Data models and their fields (types, enums, relations, computed) |
| **Screens** | Screens: `list`, `detail`, `form`, `dashboard`, `settings`, etc. |
| **Navigation** | Start screen, type (tabs/drawer/stack), tabs and routes |
| **Settings** | User preferences (text, number, boolean, enum...) |
| **Rules** | SEL expressions for validation and derived state |

### Screens by type

- **list:** search, ordering, per-row title/subtitle, empty state and
  actions (buttons).
- **detail:** fields to show and actions (edit, delete, `set`...).
- **form:** form fields, layout and **On save / On delete** actions.
- **dashboard:** `stat` (metric), `chart` and `list` widgets.
- **settings:** sections with Settings keys.

### Available actions

`navigate`, `back`, `save`, `delete`, `set`, `call`, `openUrl`, `share`,
`showSnackbar`, `showDialog`, `showChoose`, `requestPermission`, `if`. Each one
shows the fields it needs (route, field/value, message/title, options,
plugin/action, permission, `left`/`op`/`right` condition, confirmation,
`visibleIf`...).

> The `onSuccess` / `onError` / `then` / `else` branches of an action are
> preserved on import, but cannot yet be edited from the interface (edit them
> in the YAML if you need them).

### Rules (SEL)

In **Rules** you write expressions like `titulo != empty` or
`count(notas where favorita) > 0`. It is the only place with "logic"; the
rest of the app is 100% declarative. See syntax in the
[CLI Guide - Rules](./guide.md#rules-sel).

---

## 6. Compiling and installing (Build APK)

The **Build APK** panel compiles your app on the server:

1. Press **Build APK**. The state changes to *Building...* and the log shows
   Gradle progress in real time.
2. When it finishes: **Build succeeded** + **Download APK** button, or
   **Build failed** with the reason.
3. Download the APK and install it:

```bash
adb install notas-debug.apk          # with the phone connected over USB
```

The first build can take several minutes (Gradle downloads dependencies);
subsequent ones are much faster thanks to the cache.

---

## 6b. Autosave and undo

- **Autosave**: your spec is saved automatically in the browser every
  time you edit. On reopening Studio the last draft is restored and a
  notice tells you so.
- **Undo**: `Ctrl+Z` / `Cmd+Z` undoes structural changes
  (outside text fields, which have their own browser undo). Importing or
  starting fresh are also undoable.
- If you close with unsaved downloads, the browser asks for confirmation
  before leaving.

---

## 7. Troubleshooting

| Symptom | What to do |
|---------|------------|
| The top shows **N error(s)** | Read the **Validation** section: it states the path and the message. Usually an empty required field or a repeated name. |
| **Build failed** | Expand the build log and find the first line with `e:` or `error`. Fix the spec and compile again. |
| **Build finished but produced no APK** | The build ended but compilation failed; the log has the detail. |
| The **Preview** does not show what I expect | The preview reflects the start screen (`Navigation -> Start`); make sure it exists and has content. |
| I renamed an entity/screen and something broke | Studio updates the known references (relations, routes, screen `entity`), but review actions and rules that mention it. |
| The YAML does not download | Check the browser is not blocking downloads; use **Copy YAML** as an alternative. |

---

## 8. Accessibility

Studio's own interface follows the same rules as the apps it generates:
high contrast, visible focus, controls at least 44 px, labels on all
fields, status announcements (`aria-live`) and `prefers-reduced-motion`
support. You can navigate it entirely with keyboard and screen reader.

---

## 9. For developers

Architecture, build API and technical details: see the
[Studio README](../studio/README.md).
