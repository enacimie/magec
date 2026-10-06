# Magec — Guía de Uso

## ¿Qué es Magec?

Magec es un framework declarativo para crear apps Android nativas escribiendo un solo archivo YAML. Genera código Kotlin/Compose + Room + Koin, compila el APK y lo instala. Sin Android Studio.

## Instalación

```bash
curl -sSL https://get.magec.dev | bash
magec doctor  # verifica SDK, Java, etc.
```

## Crear una app

```bash
mkdir mi-app && cd mi-app
magec init          # crea app.yaml base
magec build         # genera código + compila APK
magec run           # build + instala en dispositivo conectado
```

Flags útiles de `build`:

| Flag | Qué hace |
|------|----------|
| `--target release` | APK firmable reducido con R8 (~2 MB) |
| `--no-gradle` | Solo valida y genera código; no compila |
| `--no-codegen-cache` | Regenera todo aunque `app.yaml` no cambie |

El codegen es incremental: si `app.yaml` no cambió, se reutiliza lo
generado y Gradle decide qué recompilar.
```

El único archivo que editas es `app.yaml`. Todo lo demás se genera en `.android-generated/`.

**Nota sobre `app.id`:** `magec init` y `magec create` generan por defecto `id: com.magec.apps.<nombre>` (el `applicationId` de Android). Para publicar en Google Play, usa tu propio dominio invertido (p. ej. `com.tuempresa.tuapp`): Play Store rechaza el prefijo `com.example.*` y conviene que la app tenga identidad propia.

---

## Estructura de app.yaml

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
  # ... (ver sección Entidades)

screens:
  # ... (ver sección Screens)

navigation:
  # ... (ver sección Navegación)

rules:
  # ... (ver sección Rules)

settings:
  # ... (ver sección Settings)
```

---

## Entidades

Las entidades son tus modelos de datos. Se generan como data classes Kotlin + Room Entity + DAO + Repository.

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

### Tipos de campo disponibles

| Tipo | Kotlin | Widget en form |
|------|--------|----------------|
| `text` | String | TextField |
| `longText` | String | TextField multilinea |
| `int` | Int | TextField numérico |
| `decimal` | Double | TextField decimal |
| `currency` | Long (centavos) | TextField + CurrencyFormatter |
| `boolean` | Boolean | Switch |
| `date` | LocalDate | DatePicker |
| `datetime` | Instant | DateTimePicker |
| `time` | LocalTime | TimePicker |
| `email` | String | TextField + validación |
| `phone` | String | TextField + validación |
| `url` | String | TextField |
| `enum` | String | Dropdown |
| `image` | String (URI) | ImagePicker |
| `file` | String (URI) | FilePicker |
| `relation` | String (ID) | Dropdown de entidades |
| `relationList` | List<String> | Multi-select |
| `json` | String | TextField |
| `password` | String | PasswordField |
| `location` | Location(lat,lng) | MapPicker |

### Campos computados

```yaml
total:
  type: currency
  computed: amount * quantity
```

Soportan aritmética básica (`+`, `-`, `*`, `/`). Los campos nullable se manejan automáticamente con `?: 0`.

### Relaciones

```yaml
project:
  type: relation
  relationTo: Project
  required: true
```

Genera un campo String (ID) con un dropdown en el form para seleccionar la entidad relacionada.

---

## Screens

### Tipos de screen

| Tipo | Uso |
|------|-----|
| `list` | Lista de entidades con búsqueda, filtros, resumen |
| `detail` | Vista detalle de una entidad |
| `form` | Crear/editar entidad |
| `dashboard` | Widgets: stats, charts, listas |
| `settings` | Preferencias de la app |
| `login` | Pantalla de login |
| `register` | Pantalla de registro |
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
      item.id != null ? "Edit Task" : "New Task"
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

## Navegación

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

### Iconos disponibles

Los iconos se mapean a Material Icons (extended). Nombres en minúscula:

`home`, `dashboard`, `folder`, `settings`, `list`, `checklist`, `chart`, `pie`, `receipt`, `add`, `edit`, `delete`, `check`, `close`, `search`, `menu`, `person`, `group`, `email`, `phone`, `calendar`, `clock`, `star`, `favorite`, `share`, `comment`, `task`, `work`, `timeline`, `trending`, `event`, `assignment`, `business`, `category`, `library`, `description`, `label`, `notifications`, `info`, `warning`, `refresh`, `send`, `place`, `lock`, `account`, `more`, `play`, `shopping`, `done`, `arrow_back`, `arrow_forward`, `schedule`

Cualquier otro nombre se capitaliza: `myIcon` → `Icons.Default.MyIcon`

---

## Actions

| Tipo | Descripción |
|------|-------------|
| `navigate` | Navega a una ruta |
| `back` | Vuelve atrás |
| `save` | Guarda el form |
| `delete` | Borra la entidad |
| `set` | Cambia un campo (ej: status → Done) |
| `openUrl` | Abre una URL |
| `share` | Compartir contenido |
| `showSnackbar` | Muestra un snackbar |
| `showDialog` | Muestra un diálogo |
| `refresh` | Recarga datos |

Propiedades comunes:
- `label`: texto del botón
- `icon`: icono Material
- `confirm`: mensaje de confirmación antes de ejecutar
- `visibleIf`: condición SEL para mostrar/ocultar
- `enabledIf`: condición SEL para habilitar/deshabilitar

Acciones de plugin (`type: call`, en detail/form/wizard):

```yaml
actions:
  - type: call
    label: Pronunciar
    plugin: tts          # id del catálogo (declarado en plugins:)
    action: speak
    params:
      text: "=title"     # "=expr" evalúa SEL en la pantalla (aquí: campo title)
      rate: "1.2"        # valor literal
    onSuccess:           # cadena con ${result.<clave>} del ActionResult
      - {type: set, field: spoken, value: "${result.text}"}
    onError:             # si se omite, el error se muestra en un snackbar
      - {type: back}
```

- `onSuccess` / `onError`: solo en acciones `call` (por ahora); las cadenas
  admiten `call`, `set`, `navigate`, `back`, `openUrl`, `share` y `showSnackbar`.
- En `params` y en los valores de la cadena: literal, `=expresión SEL`, o
  `${result.<clave>}` (solo dentro de onSuccess/onError).

Eventos en streaming (`events:`, en pantallas detail y form):

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    events:
      - plugin: sensors
        event: motion
        throttleMs: "2000"     # muestreo obligatorio en motion (>= 100)
        onEvent:
          - {type: set, field: lectura, value: "${event.accelerometerX}"}
      - plugin: tts
        event: done             # {text} al terminar de hablar
        onEvent:
          - {type: showSnackbar, message: "Terminó: ${event.text}"}
```

- `${event.<clave>}` (solo dentro de `onEvent`); `onEvent` admite las mismas
  acciones que una cadena `call`. Eventos disponibles: `tts.done`,
  `sensors.motion`, `media.completed` (solo sin `loop`).

---

## Secrets (F6)

Las claves nunca van en `app.yaml`: se declaran y se resuelven en build.

```yaml
secrets: [OPENAI_API_KEY]      # nombres que la app necesita

plugins:
  - id: openai
    version: "1.0.0"
    config:
      apiKey: "secret.OPENAI_API_KEY"   # referencia, no valor
```

El valor se toma de `.env.local` junto a `app.yaml` (queda fuera de git) o de
una variable de entorno del build:

```bash
# .env.local
OPENAI_API_KEY=sk-...
```

- Si falta algún secreto declarado, `magec build` falla listando **todos** los
  que faltan.
- El codegen genera `Secrets.kt` con constantes; `secret.NAME` se puede usar en
  `config:` de plugins y en `params:`/valores de acciones `call`.
- Aviso: en una app cliente la key embebida es extraíble del APK (como en
  cualquier app); para secretos de servidor usa un backend.

## Rules (SEL)

```yaml
rules:
  taskValid: title != empty and project != empty
  overdueAlert: tasks where dueDate < today and status != Done count > 0
```

SEL (Magec Expression Language) se transpila a Kotlin. Soporta:
- Comparaciones: `==`, `!=`, `>`, `<`, `>=`, `<=`
- Lógica: `and`, `or`, `not`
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

Se persisten con DataStore. Accesibles desde rules como `settings.fieldName`.

---

## Icono de la app

- **Custom**: coloca `assets/icon.png` en tu proyecto
- **Fallback**: se genera un adaptive icon con el color `theme.primary` + vector blanco

---

## Accesibilidad (by-construction)

Toda app generada incluye automáticamente:
- Touch targets ≥ 48dp (WCAG 2.5.8)
- `contentDescription` en todos los elementos interactivos
- Contraste AAA 7:1 garantizado (MagecTheme ajusta colores)
- `mergeDescendants` en list items
- `liveRegion` para anuncios de resultados
- Navegación por focus completa
- TalkBack compatible

---

## Validación

```bash
# Pipeline completo (requiere emulador/dispositivo + opencode)
PROJECT_DIR=./mi-app bash validation/validate.sh <serial> <package> ./results

# Solo análisis estático
python3 validation/analyze_tree.py ./results/trees ./results/report.json

# Solo contraste
PROJECT_DIR=./mi-app python3 validation/check_contrast.py ./mi-app
```

---

## Ejemplos completos

Ver `examples/` en el repositorio:
- `booking/` — App de reservas (2 screens)
- `expenses/` — Tracker de gastos (5 screens, charts, computed fields)
- `inventory/` — Inventario (2 screens)
- `taskflow/` — Project manager (9 screens, 3 entidades, relaciones, charts, acciones condicionales)
