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
theme: {primary, secondary, surface, darkMode, rounding}
use: [internet]              # tokens: internet, camera, microphone, notifications, location, locationBackground, storage, bluetooth, alarms
entities: {EntityName: {label, pluralLabel, fields}}
screens: {ScreenName: {type, entity, ...}}
navigation: {start, type, tabs, routes}
rules: {ruleName: "SEL expression"}
settings: {settingName: {type, default, label, values, min, max}}   # min/max: solo int/decimal/currency; la pantalla de ajustes valida al escribir y no persiste fuera de rango
plugins: [{id, version, source: local, config: {k: v}}]
secrets: [OPENAI_API_KEY]    # valores en .env.local o entorno; NUNCA en app.yaml
```

> **Aviso de secretos:** los valores se inyectan como constantes en el APK
> (`Secrets.kt`). Cualquier key embebida es extraíble del artefacto con
> `strings`/jadx: válido para prototipos y keys de cliente con cuota
> limitada, **no** para secretos de servidor. El APK también se genera con
> `android:allowBackup="true"`.

> **Sync REST (`data.backend: rest`)**: sincronización de **lectura**
> (NetworkBoundResource: cache local + `refresh()` desde `GET api/<entidad>`;
> tombstones por `deleted_at`, identidad por `server_id`, `version` ida y
> vuelta). **No hay write-back** (no se suben creaciones/ediciones/borrados
> al servidor): si tu backend lo necesita, hazlo por cuenta propia o no
> declares `rest`. La maquinaria de cola de subida (sync_state/getPendingSync)
> se retiró por no tener consumidor (T19, cero stubs).

### Plugins (compilación por necesidad)

Cada entrada de `plugins:` compila en el APK **solo ese módulo** (gating en
tiempo de compilación vía `PluginCatalog`). Un id fuera del catálogo es error
bloqueante. `push`, `social-auth`, `chat` y `sync` **no están disponibles
todavía** (necesitan FCM/OAuth/backend): declararlos también es error
bloqueante, con el motivo. Ids disponibles:

| id | Aporta |
|----|--------|
| `analytics` | Analítica local real: `track/screenView/clear` + pantalla `dashboard` con datos del dispositivo |
| `file-storage` | Almacén de ficheros app-private: `upload/download/delete/list` + pantalla `picker` (importar/compartir/borrar) |
| `maps` | Mapas por intents: `search/directions/open` (app de mapas; si no hay, navegador con OpenStreetMap) |
| `payments` | Pago por pasarela externa: `checkout` abre `config.checkoutUrl` (**obligatoria**; placeholders `{amount}`, `{currency}`, `{description}`, `{reference}`; config `currency` por defecto); pantalla `checkout` con inputs de importe/concepto; no procesa tarjetas |
| `i18n` | Idioma por app (Android 13+): `setLanguage/getLanguage/languages` + pantalla `settings`; `config.languages` obligatoria |
| `theme` | Tema claro/oscuro real: `set/get` + pantalla `settings`; persiste y recompone toda la app |
| `keyvalue` | Almacén clave→valor persistente (acciones `get/set/remove/clearAll`, pantalla `store`) |
| `tts` | Voz nativa (acciones `speak/stop`, pantalla `speak`; eventos `done` y `beforeSpeaking`, ambos `{text}`) |
| `sensors` | Accelerometer/gyro/magnetic/light/pedometer/proximity/pressure/humidity/temperature (actions `start/stop/read`, screen `live`, events `motion` + `shake`; `config: {rate, smoothing, shakeThreshold, shakeDebounceMs}`) |
| `canvas` | Dibujo libre + export PNG/base64 (acciones `clear/undo/setColor/toBase64`, pantalla `draw`; requieren la pantalla `draw` abierta — contrato honesto; `toBase64` falla si el lienzo está vacío) |
| `http` | Red GET/POST con extracción JSONPath (acciones `get/post`; sin pantalla). JSONPath admite `.campo`, `[n]`, `[*]` y filtros `[?(@.campo=='valor')]` / `[?(@.campo!=false)]` (devuelven array: encadena `[0]` para el primero) |
| `openai` | IA compatible OpenAI (OpenRouter/Groq/Ollama…): `converse` (texto+imagen+vídeo; `imageMimeType?` —sniff de magic bytes si falta—), `transcribe` (`mimeType?` con sniff), `speak`, `generateImage`, `generateVideo` (solo OpenRouter, asíncrono; timeout → Error con jobId, nunca success vacío), `reset`; pantalla `chat`; key vía `secret.NOMBRE` |
| `speech` | Voz→texto con el servicio del dispositivo (acciones `listen/isAvailable`, pantalla `listen`; permiso RECORD_AUDIO) |
| `sound` | Synthesized tones + files/URLs + vibration + mic level input (actions `tone/play/stop/vibrate/monitor/stopMonitor`, screen `pad`, event `level`; `monitor` needs `RECORD_AUDIO` via `requestPermission: microphone`) |
| `camera` | Foto con la cámara del sistema y conversión a base64 (acciones `toBase64/info`, pantalla `capture`) |
| `media` | Reproductor audio/vídeo con `MediaPlayer`: `play/pause/resume/stop/seek/state` (pantalla `player`; vídeo con `params: {source: …}`) |
| `translate` | Traducción on-device ML Kit: `text/model/languages` (el modelo por idioma se descarga la primera vez, luego offline) |
| `text` | Operaciones de cadena puras (todas devuelven `{value}`): `trim/upper/lower/after/before/afterLast/beforeLast/replace/replaceRegex/substring/length/contains/startsWith/endsWith/matches/isBlank/orDefault/urlEncode/urlDecode/extract` |
| `webview-plus` | Navegador embebido: `load/evalJs/goBack/blockHosts` (pantalla `browser`; subida de ficheros, vídeo a pantalla completa, WebRTC con `use: [camera, microphone]`; evento `webViewString` desde `window.Magec.setWebViewString(v)`) |
| `alarms` | Recordatorios reales con `AlarmManager` + notificación: `schedule/cancel/cancelAll/list/notify` (pantalla `reminders`; se reprograman tras reiniciar; receivers declarados desde el catálogo; `schedule` informa `notificationsBlocked` si los permisos de notificar están denegados, y el canal usa `config.channelName`) |
| `palette` | Selector de color embebible: componente `swatches` para `fields:` de form/detail/wizard (escribe en el campo de `props.field`) |
| `arcade` | Minimal 2D engine (1000×1000 arena): `spawn/move/setVelocity/remove/reset/loadLayout/deal/flip` (photo sprites via `image`/`faceImages`/`backImage`: URLs, content, files, assets; screen `arena` with `params: {tickMs, background}`; events `tick/touch/collide/goal/match/mismatch/win`) |
| `timer` | Tic periódico compartido (equivalente a `Clock.Timer`): evento `tick` (`{t}` ms epoch); el ritmo lo marca el `throttleMs` de la suscripción; corre solo mientras hay suscriptores |
| `miniapps` | Capacidad: runtime de mini-apps — acciones `call` a los plugins del anfitrión, pantallas `type: plugin`, `uses:` verificado al instalar, WebView real; paquetes en `assets/miniapps/`. Ver «Mini-apps» abajo |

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

> `password`: el form la enmascara (`PasswordVisualTransformation`) con un
> botón accesible Mostrar/Ocultar; el detail nunca la imprime en claro
> (muestra «Valor establecido (oculto)»).
>
> `image`/`file`: editor real en form/wizard (T4) — el campo abre el picker
> del sistema (`GetContent`, `image/*` o cualquier tipo), copia el contenido a
> almacenamiento privado (`FormMedia.persist`, límites 32/128 MB) y guarda la
> ruta; el fichero copiado conserva el nombre original saneado (prefijo único
> anti-colisión). Opcional ofrece «Quitar». El fallo de importación se anuncia
> por snackbar (nunca silencio). En detail: `image` se previsualiza (Coil);
> `file` muestra el nombre (nunca la ruta) y botón «Abrir» con intent real
> (FileProvider `<appId>.magec.files`, que el pipeline declara solo cuando
> hacen falta campos `file` o el plugin); sin app capaz o fichero perdido,
> snackbar con el motivo (T27).
>
> `date`/`time`/`datetime`: editor real en form/wizard con los selectores
> nativos de Material 3 (`DatePickerDialog`, `TimePicker`); el campo abre el
> selector al tocarlo (icono accesible «Seleccionar fecha/hora»), Aceptar
> escribe el valor y, si el campo es opcional, «Limpiar» lo pone a null.
> `datetime` pide fecha y luego hora (combinadas en la zona del dispositivo).

> `location`: editor real en form/wizard — texto «lat, lng» validado (solo
> se escribe cuando ambos números están en rango). Si la app declara
> `use: [location]`, además botón «Usar ubicación actual» (permiso en runtime
> con launcher real; sin fix o sin permiso, error anunciado por snackbar).
>
> Nota: los textos de UI generados viven en inglés en `strings.xml` y se
> localizan vía el translation manifest (TMF); las citas en español de esta
> guía son descriptivas, no literales.

### Field Properties

```yaml
fieldName:
  type: <FieldType>
  required: true|false
  optional: true|false    # makes Kotlin type nullable
  label: "Display Label"
  default: "value"        # "now" for date/datetime
  min: "0"            # int/decimal/currency: validado al guardar (no solo UI)
  max: "100"
  values: [A, B, C]      # for enum
  relationTo: EntityName  # for relation
  computed: "expr"        # SEL expression (field becomes read-only getter)
  widget: slider          # numeric fields: Material 3 Slider (uses min/max, default 0..100)
```

### Screen Types

`list`, `detail`, `form`, `wizard`, `dashboard`, `settings`, `login`, `register`, `web`, `plugin`

### Screen Properties (by type)

**list**: `entity`, `label`, `sort` ("field asc|desc"), `search` ([campos text-like]), `filter` ([{field, type}]: `chips`/`select` sobre enum con values; `toggle` sobre boolean (chip de dos estados); `dateRange` sobre date (dos campos ISO, rango inclusivo; bound vacío o inválido no oculta la lista)], `summary` ({name: {label, expression: count/sum/avg con `where` opcional}}), `items` ({title, subtitle, trailing, image}), `empty` ({icon, title, message}), `actions` (un solo `navigate` → FAB)

**detail**: `entity`, `label` (field name for title), `fields` ([field names]), `actions`

**form**: `entity`, `label` (SEL expression ok), `fields` ([field names]), `layout` (vertical|horizontal|grid), `onSave` ([actions]), `onDelete` ([actions])

**wizard**: like form, plus `steps:` map (ordered title -> [field names]); fields not grouped land in the final step. Persists via the same save flow

**dashboard**: `label`, `widgets` ([{type: stat|chart|list, ...}])

**settings**: `label`, `sections` ([{title, fields}])

**plugin**: `plugin` (id del catálogo), `screen` (id de pantalla del plugin), `params` (map opcional). Renderiza una pantalla del plugin vía `PluginScreenRoute`; el plugin debe estar declarado en `plugins:`. Ej:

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
  and consumes it. Publishers today: `camera/capture` (URI de la foto),
  `canvas/draw` (PNG base64 al pulsar «Copiar base64») y `speech/listen`
  (texto dictado). Example: `{type: navigate, route: Foto, resultField: imagen}`.

### Widget Properties (dashboard)

```yaml
- type: stat
  entity: EntityName
  label: "Label"
  expression: "count(entities)" | "sum(...)" | "avg(...)"

- type: chart
  kind: pie|bar|line
  entity: EntityName
  groupBy: fieldName
  value: fieldName
  label: "Chart title"

- type: list
  entity: EntityName
  label: "Recent"
  limit: 5
  sort: "field desc"
```

### Action Types

`navigate`, `back`, `save`, `delete`, `set`, `call`, `openUrl`, `share`,
`showSnackbar`, `showDialog`, `showChoose`, `requestPermission`, `if`

(`logout`, `startWorker`, `submitForm` y `refresh` se eliminaron del vocabulario:
no tenían implementación real; `showDialog`/`showChoose` sí existen.)

### Action Properties

```yaml
- type: navigate|back|save|delete|set|...
  label: "Button text"
  icon: icon_name
  route: ScreenName       # for navigate
  field: fieldName        # for set
  value: "newValue"       # for set
  confirm: "Are you sure?" # diálogo real antes de ejecutar (wireado en delete/call/requestPermission/set/back; navigate salvo en list; en cadenas, onSave u otros tipos el validador lo rechaza)
  visibleIf: "SEL expr"   # condition to show button
  enabledIf: "SEL expr"   # condition to enable button
  message: "text"         # for showSnackbar
```

### Plugin calls (`type: call`)

Llama a una acción de un plugin declarado. Soportado en botones de pantallas
**detail, form y wizard**:

```yaml
- type: call
  label: "Pronunciar"
  icon: play
  plugin: tts              # id del catálogo + declarado en plugins:
  action: speak
  params:
    text: "=title"         # "=expr" → SEL de la pantalla (campos/form state)
    rate: "1.2"            # literal
  onSuccess:               # ${result.<clave>} del ActionResult.Success
    - {type: set, field: spoken, value: "${result.text}"}
  onError:                 # si se omite → snackbar con el mensaje de error
    - {type: back}         # `onError: []` explícito → se traga el error en silencio
```

- En `params` y valores de cadena: literal, `=expresión SEL`, o
  `${result.<clave>}` (esto último solo dentro de `onSuccess`/`onError`).
  Un `=` suelto (`"="`) es literal: el prefijo SEL exige contenido.
- `=settings.<clave>` lee el valor vivo del ajuste (DataStore, reactivo):
  p. ej. `params: {language: "=settings.idiomaEntrada"}`. Vale en acciones
  de pantallas detail/form/wizard (params, `value`, `message`, `url`, `data`,
  `visibleIf`/`enabledIf`, cadenas y eventos). Hoja inexistente, o uso en
  computed/summaries/widgets de dashboard/params de pantalla plugin: error
  bloqueante de validación.
- Cadena (`onSuccess`/`onError`) admite: `call` (anidado), `set`, `navigate`,
  `back`, `openUrl`, `share`, `showSnackbar`, `showDialog`, `if`. Cadenas
  anidadas: hasta 6 niveles (`call` → `call` → `set`); los callbacks solo se
  permiten en acciones `call` (son las únicas asíncronas con `${result.x}`).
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
  the unary ops; `matches` is an unanchored search —use `^…$` to anchor). Example:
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
- En detail el SEL usa los campos del item (`=title` → `item.data.title`); en
  form/wizard usa el estado del formulario (`=title` → `state.form?.entity?.title`).
  En form/wizard, `visibleIf`/`enabledIf` de los botones (`call`,
  `requestPermission`, `showDialog`, `showChoose`) se evalúan contra el estado
  vivo del formulario; las comparaciones de orden con campos opcionales se
  emiten seguras (`campo?.let { it > n } == true`).
- `onSuccess`/`onError` en acciones que no son `call` es error de validación.
- `onError` ausente → snackbar con el mensaje del plugin. `onError: []`
  explícito → silencio deliberado (útil para sondeos periódicos, donde un
  fallo transitorio no debe spamear al usuario). Mismo criterio en acciones
  `requestPermission` para la rama denegada.

### Plugin events (`events:`, F3)

Suscripción a eventos en streaming de un plugin declarado. Soportado en
pantallas **detail y form** (las que tienen runtime de acciones):

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    events:
      - plugin: sensors          # id del catálogo + declarado en plugins:
        event: motion            # evento del catálogo (tts.done/beforeSpeaking, sensors.motion/shake, media.completed, sound.level, timer.tick, webview-plus.webViewString, arcade.tick/touch/collide/goal/match/mismatch/win)
        throttleMs: "2000"       # muestreo: intervalo mínimo entre ejecuciones (0 = cada evento)
        onEvent:
          - {type: set, field: lectura, value: "${event.accelerometerX}"}
      - plugin: tts
        event: done               # {text} al terminar una locución (stop manual no emite)
        onEvent:
          - {type: showSnackbar, message: "Terminó: ${event.text}"}
```

- `${event.<clave>}` funciona como `${result.<clave>}` pero con los datos del
  evento (mismas claves que las acciones: `sensors.motion` = `sensors.read`);
  dentro de llamadas anidadas convive con el `${result.x}` más interno.
- `onEvent` admite lo mismo que una cadena `call` (hasta 6 niveles); vacío es
  error de validación.
- `sensors.motion` exige `throttleMs >= 100` (los sensores emiten a decenas de
  Hz; sin muestreo la cadena correría sin parar). `media.completed` solo se
  dispara sin `loop` (en bucle no hay final).
- Evento desconocido, plugin sin declarar, `throttleMs` fuera de 0..60000 o
  `${event.x}` fuera de `onEvent`: todo es error de validación bloqueante.
- Las mini-apps usan el mismo vocabulario en sus pantallas (`events:` con
  `plugin/event/throttleMs/onEvent`); la instalación rechaza eventos que el
  anfitrión no expone.

### Permisos runtime (`requestPermission`, F5)

Botones de pantallas **detail y form** que muestran el diálogo real del
sistema, con ramas de concedido (`onSuccess`) y denegado (`onError`):

```yaml
screens:
  NotaDetail:
    type: detail
    entity: Nota
    actions:
      - type: requestPermission
        label: Permitir cámara
        permission: camera          # nombre corto o manifiesto literal
        onSuccess:
          - {type: set, field: estado, value: "concedido"}
        onError:
          - {type: showSnackbar, message: "Sin cámara no hay foto"}
```

- Nombres cortos: `camera`, `microphone`, `notifications`, `location`,
  `storage`, `bluetooth`, `activityRecognition` (o el manifiesto literal
  solicitable, p. ej. `android.permission.CAMERA`).
- Si ya está concedido, el tap ejecuta `onSuccess` sin pedir de nuevo;
  `POST_NOTIFICATIONS` en API < 33 se trata como concedido (no hay diálogo).
- Sin `onError` → snackbar `Permission denied: <permiso>` (nunca silencio);
  con `onError: []` explícito la denegación se silencia.
- Permiso de instalación (`INTERNET`, …), permiso desconocido, permiso sin
  declarar en `use:`/plugins, pantalla no detail/form, o `${result.x}` en
  las ramas (el permiso no produce mapa): todo es error bloqueante.
- Las mini-apps usan el mismo vocabulario (`type: requestPermission` con
  `permission`/`onSuccess`/`onError`); la instalación rechaza permisos que
  el anfitrión no declara en su manifiesto.

### Componentes embebidos (`fields:` con `component:`, F4)

`fields:` de form/detail/wizard acepta nombres de campo o componentes de
plugin, en orden de renderizado (en el wizard, el componente se renderiza tras
el campo de `props.field`, dentro del paso donde ese campo vive):

```yaml
screens:
  NotaForm:
    type: form
    entity: Nota
    fields:
      - title
      - component: {plugin: palette, component: swatches, props: {field: color, columns: "6"}}
```

- El componente escribe su valor en el campo de `props.field` (`select` →
  `set` del formulario); `selected` sigue el valor vivo del campo al editar.
- Componente desconocido, plugin sin declarar, `field` ausente o con campo
  inexistente/computed, props desconocidas, componentes fuera de
  form/detail/wizard, o en un wizard cuyo campo-objetivo no aparece en ningún
  paso: todo es error de validación bloqueante.
- Las mini-apps usan el mismo vocabulario en sus `fields:`; la instalación
  rechaza componentes que el anfitrión no expone.

### Mini-apps (capacidad `miniapps`)

Una mini-app es un paquete de **datos** (ZIP con `manifest.json` + `screens/*.yaml`)
que la app instala en runtime; sus pantallas usan **el mismo vocabulario que
`app.yaml`**. La app debe declarar `plugins: [{id: miniapps}]` **y** los plugins
que la mini-app use (`uses:` del manifiesto): si falta alguno, la instalación
se rechaza con el motivo exacto.

```
mi-miniapp.zip
├── manifest.json        # id, name, version, screens, uses
└── screens/
    ├── inicio.yaml      # list (detail: detalle; actions: navigate…)
    ├── crear.yaml       # form con actions
    └── lienzo.yaml      # type: plugin → pantalla de un plugin del anfitrión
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

Pantallas: `type: list|detail|form|wizard|dashboard|settings|web|plugin`.
La lista aplica `search`/`sort`/`items.image` (igual que app.yaml); `settings`
renderiza inputs persistentes (entidad reservada `_settings` del store de la
mini-app).

- `web` → WebView real (`url: "https://…"`).
- `wizard` → paginación real por paso (barra de progreso + «paso N de M» en
  región viva, campos del paso activo únicamente, Atrás/Siguiente y Guardar en
  el último; el modelo de valores es compartido entre pasos, nada se pierde al
  navegar). Sin `steps:` declarados es un formulario de un solo paso.
- Registros de mini-app son **solo cadenas**: el modelo runtime de pantalla no
  declara tipos de campo, así que los `fields:` de form/wizard/settings se
  editan como texto (sin pickers de fecha, multiselección relation, etc.). Es
  un límite del formato, no un pendiente: quien necesite tipos define la
  entidad en el `app.yaml` del anfitrión.
- `plugin` → `plugin: canvas`, `screen: draw`, `params: {…}` opcional.
- `actions:` → `call` (a un plugin del anfitrión), `set`, `navigate` (ruta
  relativa a la mini-app), `back`, `openUrl`, `share`, `showSnackbar`,
  `showDialog`, `showChoose` (botón: `message` + dos `options` + `then`/`else`),
  `requestPermission`, `if` (`left`/`op`/`right` + `then`/`else`). Los botones
  aceptan `confirm` (diálogo real) y `showChoose` honra `cancelable: false`.
  Params: literal, `=campo` (formulario o registro) y `${result.clave}` en
  cadenas `call` → `call` → `set` (hasta 6 niveles).

Los paquetes en `assets/miniapps/*.zip` se instalan al arrancar (confianza:
viajan dentro del APK). Sus pantallas son destinos reales de `navigate` y
tabs en el `app.yaml` del anfitrión con la ruta `<miniAppId>/<screenId>` (el
CLI lee los manifiestos de los zips al validar; sin zip que declare la
pantalla, seguiría siendo error bloqueante). La instalación desde red (store)
exige hash SHA-256 + firma ECDSA. Ejemplo completo: `examples/miniapps/dibujo-ia/`.

### Navigation

```yaml
navigation:
  start: ScreenName       # initial destination
  type: bottomTabs|drawer|rail|stack  # drawer = ModalNavigationDrawer; rail = NavigationRail (todos con UI real)
  tabs:                   # for bottomTabs/drawer (the destinations)
    - {label: "Tab", icon: icon_name, route: ScreenName}
  routes:                 # non-tab screens
    RouteName:
      screen: ScreenName
      params: {id: string}  # adds /{id} to route
      deepLinks: ["tasks/{id}"]  # → magec://<appId>/tasks/{id} (intent-filter + navDeepLink)
```

- Cada `route` (acciones `navigate` y tabs) debe existir como screen o ruta:
  un destino inexistente es error bloqueante (antes `onNavigate("")` en runtime).
- `navigate` requiere `route`; `set` requiere `field` existente y no computed.

### Icon Names (mapped to Material Icons Extended)

`home`, `dashboard`, `folder`, `settings`, `list`, `checklist`, `chart`, `pie`, `receipt`, `add`, `edit`, `delete`, `check`, `close`, `search`, `menu`, `person`, `group`, `email`, `phone`, `calendar`, `clock`, `star`, `favorite`, `share`, `comment`, `task`, `work`, `timeline`, `trending`, `event`, `assignment`, `business`, `category`, `library`, `description`, `label`, `notifications`, `info`, `warning`, `refresh`, `send`, `place`, `lock`, `account`, `more`, `play`, `shopping`, `done`, `arrow_back`, `arrow_forward`, `schedule`, `inbox`

Unknown names are capitalized: `myIcon` → `Icons.Default.MyIcon` (cualquier icono
PascalCase de material-icons-extended vale). Un `snake_case` desconocido
(`arrow_up`) es error bloqueante: usa un nombre del catálogo.

### SEL (Magec Expression Language)

Used in: `computed`, `rules`, `visibleIf`, `enabledIf`, `summary.expression`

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

# Collections
entities where condition
count(entities where condition)
sum(entities, field)
avg(entities, field)

# References
settings.fieldName
today
item.fieldName
```

## Codegen Behavior (what gets generated)

For each **entity**: data class + Room @Entity + DAO (getAll, getById, save, delete) + Repository
For each **screen**: Composable + ViewModel + UiState data class
For the **app**: MainActivity + NavGraph + DI modules (Koin) + AppDatabase + strings.xml + theme

### Key Behaviors

- `optional: true` → nullable Kotlin type (String?, Int?, etc.)
- `computed` fields → read-only getter property (not stored in DB)
- `relation` fields → stored as String (ID), rendered as an accessible dropdown in forms listing the related entities (label = title/name/label field, fallback id); `relationList` → `List<String>` rendered as a **multi-select** dropdown (checkbox per option; tap toggles membership). Detail shows the **labels** of both (comma-joined; ids only as fallback if the related record no longer exists). Converters persist `relationList` as JSON via `Json.encodeToString<List<String>>`
- Every entity gets auto `id` (UUID), `createdAt`, `updatedAt` fields (unless explicitly defined)
- All UI text in generated screens (actions, dialogs, permission prompts, tabs) references `string_resource` keys — never literals; action button text uses `Action.buttonLabel()` (label del autor o fallback determinista por tipo), compartida por ScreenGenerator y ResourceGenerator para que la clave `screen_<pantalla>_action_<snake>` exista siempre
- Forms auto-initialize with `initNew()` via LaunchedEffect
- Save/delete auto-navigate back via `saveSuccess` state observation
- Detail screens load via `LaunchedEffect(id) { viewModel.loadItem(id) }`
- Navigation "back" → `navController.popBackStack()`
- List item click → navigates to the detail route for that entity
- FAB on list → navigates to the form route (first `navigate` action)
- Sort is null-safe (`compareBy(nullsLast())`)
- Currency stored as Long (centavos), displayed via CurrencyFormatter

## Accessibility (automatic, no config needed)

- All touch targets ≥ 48dp
- contentDescription on all interactive elements
- Contrast AAA 7:1 enforced by MagecTheme (adjusts colors automatically)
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

`onSave`/`onDelete` aceptan además acciones `call` (T11): tras el guardado/
borrado con éxito se ejecutan en orden (con sus cadenas `onSuccess`/`onError`
y `${result.x}`) ANTES de volver; el back es automático. `set` dentro de esas
cadenas está prohibido (la pantalla se destruye); `requestPermission` tampoco
aplica (requiere interacción previa).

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

### Foto → análisis con IA (cadena anidada)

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
          - type: call                 # segundo nivel: usa ${result.base64} del nivel anterior
            plugin: openai
            action: converse
            params: {message: "Describe esta foto en una frase.", imageBase64: "${result.base64}"}
            onSuccess:
              - {type: set, field: respuesta, value: "${result.reply}"}   # ${result} = el más interno
```

Dictado → campo, y voz sintetizada:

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
./gradlew :cli:magec-cli:shadowJar  # rebuild CLI fat jar
cp cli/magec-cli/build/libs/magec-cli-0.3.0-all.jar ~/.magec/
```
