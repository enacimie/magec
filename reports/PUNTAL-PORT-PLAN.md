# Plan de port de «Puntal» a Magec (vía plugins)

> **Fecha:** 2026-10-05
> **Base analizada:** `Puntal_2026.aia` (App Inventor 2, versión 233, paquete `appinventor.ai_enacimie.Puntal_2026`)
> **Destino:** repositorio Simploid / Magec `0.3.0` (monorepo)
> **Alcance:** todo lo necesario para replicar Puntal en Magec: cambios de núcleo, catálogo de plugins, fases, criterios de aceptación y riesgos.

---

## Estado de ejecución

Ver `reports/PUNTAL-COVERAGE.md` para la matriz viva de cobertura y los huecos
restantes. Cerrado hasta ahora: plugins de sensores/juegos/avisos/arcade/timer/
text, eventos asíncronos, `call` con cadenas, `settings.*` reactivo, SEL con
`item` raíz y ternario, sprites con foto, nivel de micro, JSONPath con filtros,
y la app de equivalencia `examples/puntal/` (compila APK).

## TL;DR

- **Hoy no es posible un port completo**: Magec 0.3.0 es un framework declarativo CRUD/UI; Puntal es una app event-driven basada en hardware y extensiones.
- **Sí es posible por fases** con **6 cambios de núcleo** y **~14 plugins** (acciones + eventos + componentes).
- El hueco más profundo no son los plugins, sino el **modelo de eventos asíncronos** (`GotText`, `AfterSpeaking`, `Timer`…). Sin él, ni el asistente ni los juegos se pueden expresar.
- Incluso con todo implementado, los flujos complejos (juegos, encadenar voz→chat→TTS) se implementarán **como pantallas/acciones Kotlin dentro de plugins**; `app.yaml` será el pegamento, no la lógica.
- Estimación orientativa: **~3–5 meses a tiempo parcial** (fundaciones 2–3 semanas; plugins S 1–3 días, M 1–2 semanas, L 2–4 semanas).
- **Antes de empezar**: rotar las API keys de OpenAI y la credencial de servicio de Google que están hardcodeadas en el `.aia`.

---

## 1. Estado de partida de Magec (verificado en código, no solo docs)

### 1.1 Implementado y funcional

| Capacidad | Evidencia |
|---|---|
| Entidades Room + DAO + Repository | `codegen/magec-codegen-entity/` |
| Screens `list`, `detail`, `form`, `wizard`, `dashboard`, `settings`, `login`, `register`, `web` | `dsl/magec-dsl-model/.../Screen.kt`; `codegen/magec-codegen-screen/.../ScreenGenerator.kt` |
| Navegación stack / bottomTabs / drawer / rail | `codegen/magec-codegen-app/` |
| Reglas SEL transpiladas a Kotlin | `sel/`; `docs/ENGINEERING-ROADMAP.md` (F1 cerrado) |
| Settings con DataStore | `runtime/magec-runtime-android/.../data/SettingsDataStore.kt` |
| REST sync con Ktor + WorkManager | `runtime/.../sync/SyncWorker.kt`, `NetworkBoundResource` |
| Pantalla `web` con WebView real (incluye navegación por encabezados) | `ScreenGenerator.generateWebScreen` (línea ~1668) |
| Accesibilidad por construcción | `docs/guide.md` §Accesibilidad |
| Runtime de plugins: `PluginRegistry`, `ActionDispatcher`, `MagecPlugin` | `runtime/.../plugin/` |

### 1.2 Declarado pero inerte o ausente

| Hueco | Evidencia |
|---|---|
| Acciones emitidas por codegen: solo `navigate`, `back`, `save`, `delete`, `set` | `ScreenGenerator.kt` (búsqueda `ActionType.`); `SemanticValidator.kt:311-315` (en `detail` las no soportadas se rechazan; en otras pantallas pueden ignorarse en silencio) |
| `openUrl`, `share`, `call`, `startWorker`, `requestPermission`, `showDialog`, `showSnackbar`, `submitForm`, `refresh` | Están en el schema (`dsl/.../Action.kt`) pero el codegen no las emite |
| Resolución de plugins (`source: git|maven`) | Inerte — `docs/ENGINEERING-ROADMAP.md` F5; `plugins/official/` y `plugins/examples/` vacíos |
| Plugins de fábrica del runtime (chat, maps, push, payments…) | Stubs (p. ej. `ChatPlugin` devuelve `Success` sin ejecutar nada) |
| Componentes de plugin en pantallas | `Screen.fields` es `List<String>`; `PluginComponent` es una interfaz vacía; no hay render de componentes plugin |
| `extensions/` (escape hatch Kotlin) | `magec init` crea la carpeta (`MagecCli.kt:58`) pero **no se añade al source set**; el roadmap lo llama «posible futuro» |
| Cámara, STT/TTS, audio/vídeo, sensores, canvas, notificaciones/alarmas, HTTP genérico | No existen en runtime/codegen |
| Campos `image` editables | Se pintan con `AsyncImage` sin `onClick`; no hay `registerForActivityResult` en codegen |
| Tema e idioma por usuario en runtime | El tema es fijo en YAML; `I18nPlugin` es stub |

### 1.3 Base reutilizable que ya sirve

- Ktor Client + kotlinx.serialization (para `http`, `openai-chat`, `sheet`/backend).
- Room + DataStore (para `keyvalue`, Recordatorios, Ajustes).
- `ThemeManager` y `SettingsRepository` (base para theming/i18n en runtime).
- `ActionDispatcher` + `PluginRegistry` (base para F2/F3).
- WebView accesible (base para `webview-plus`).
- Modelo `secrets:` + `.env.local` (base para F6).

---

## 2. Inventario funcional de Puntal

### 2.1 Resumen

- 10 pantallas (`Screen1`, `Ajustes`, `Dibujar`, `JuegosWeb`, `Movimientos`, `Musica`, `Recordatorios`, `Relatos`, `SideBar`, `VideoCall`).
- 143 componentes solo en `Screen1`; 13 extensiones externas; 2 ficheros de audio; credencial de Google en `assets/`.
- Backend propio en `eduardonacimiento.com` + APIs de terceros (Piped, Jitsi) + OpenAI + Google Sheets.

### 2.2 Pantalla a pantalla

| Pantalla | Componentes clave | Flujo principal |
|---|---|---|
| **Screen1** | 25 Buttons, 3× `UrsAI2SideBar2`, `ScSpeechRecognizer`, `SpeechRecognizer`×2, `Translator`×2, `TextToSpeech`, `Pedometer`, `ChatBot`, `Camera`, `WebViewer`, `ImageSprite`, `Clock`, `TinyDB` | Menú principal con 3 sidebars (menú, juegos, ajustes). Asistente de voz: `TalkBtn` → STT (idioma `lang_in`) → si el texto empieza por «reproduce…», «pon un vídeo de…», «pon música de…» abre **Música**; si no, traduce (opcional) y consulta `ChatBot2` (GPT-4o-mini) → TTS. Juegos con ChatGPT (Aventuras, Adivíname, Preguntas). Podómetro con sprite. Fecha/hora. Foto. `FaceWebViewer`. |
| **Ajustes** | `Camera`, `TinyDB`, `ListPicker`×2, `ButtonIcons`, `Notifier` | Nombre, idioma de entrada, idioma de traducción, foto de perfil, colores. Persistencia con `TinyDB`. |
| **Dibujar** | `Canvas`×2, `Ball`, `Slider`, `CameraBase64`, `CanvasBase64`, `ImageBase64`, `ScSpeechRecognizer`, `TableViewer`, `JsonUtils`, `Web`×3, `Clock` | Dibujo táctil; prompt por voz; envío del canvas/foto en Base64 a `image2image.php`; sondeo con `Clock` a `getImage.php` hasta recibir URL; muestra el resultado. Selector de color con `TableViewer`. |
| **JuegosWeb** | `CustomWebView`, `ButtonIcons` | WebView con lista de ~15 juegos HTML5 (`ai2.eduardonacimiento.com/...`, 2048, pacman, hextris…). Gestión de permisos y multi-ventana. |
| **Movimientos** | `AccelerometerSensor`, `OrientationSensor`, `Ball`×2, `Canvas`×2, 20× `Image`, `Sound`×2, `TextToSpeech`, `Clock`×2, `Web`×2 | Tres minijuegos seleccionados por valor de inicio (`juegoActual`): memoria de parejas (20 cartas), «movimientos» (detecta inclinaciones contra `min/max` y habla) y laberinto (carga `laberinto.php`, dibuja en canvas, mueve la bola con el sensor y valida). |
| **Musica** | `FastVideoPlayer`, `JsonUtils`, `Web`×4, `LabelPlus` | Búsqueda en APIs Piped (`pipedapi.kavin.rocks`, `piped-api.lunar.icu`, `pipedapi.syncpundit.io`), extracción con `JsonUtils`, reproducción con `FastVideoPlayer`, lista de escuchadas, «ver siguiente». |
| **Recordatorios** | `TinyDB`, `DatePicker`, `TimePicker`, `ListView`, `Notifier`, `Clock`×2, `ButtonIcons`×2 | Alta/edición/borrado de alarmas, listado, aviso. |
| **Relatos** | `ChatBot`×2, `Spreadsheet`, `SpeechRecognizer`, `TextToSpeech`, `WebViewer` | Entrevista de historias de vida: `ChatBot1` (GPT-4o, system prompt de entrevistador), respuestas habladas, registro en hoja de cálculo (`AddSheet` + `AddRow`), `ChatBot2` con prompt de análisis. |
| **VideoCall** | `CustomWebView`, `ButtonIcons` | Salas Jitsi (`jitsi.kavin.rocks`, `meet.calyx.net`, `meet.systemli.org`). |
| **SideBar** | `UrsAI2SideBar2`×2 | Pantalla demo de sidebars (placeholders). Candidata a descartar en el port. |

### 2.3 Dependencias externas y secretos

| Tipo | Recurso | Uso |
|---|---|---|
| Backend propio | `https://eduardonacimiento.com/puntal/laberinto/IA/image2image.php` | Generación de imagen desde dibujo/foto (Dibujar) |
| Backend propio | `https://eduardonacimiento.com/puntal/laberinto/IA/getImage.php` | Sondeo de resultado IA (Dibujar) |
| Backend propio | `https://eduardonacimiento.com/puntal/laberinto/memoria.php` | Datos juego memoria/movimientos |
| Backend propio | `https://eduardonacimiento.com/puntal/laberinto/laberinto.php` | Datos laberinto |
| Backend propio | `https://ai2.eduardonacimiento.com/...` | Web games, imágenes (`tarjeta`, icono alarma) |
| Terceros | `pipedapi.kavin.rocks`, `piped-api.lunar.icu`, `pipedapi.syncpundit.io` | Búsqueda/streams de música |
| Terceros | `jitsi.kavin.rocks`, `meet.calyx.net`, `meet.systemli.org` | Videollamada |
| Terceros | APIs HTML5 de juegos (2048, duckhunt, hextris, pacman, etc.) | JuegosWeb |
| **Secreto** | API key OpenAI hardcodeada (bloques y `.scm`) | `ChatBot1` / `ChatBot2` |
| **Secreto** | `assets/puntalrelatosenacimie-65c4812f09c8.json` (cuenta de servicio Google) | Spreadsheet (Relatos) |

> ⚠️ **Acción previa obligatoria:** rotar ambos secretos y eliminarlos del proyecto antes de portar. En Magec deben vivir en `secrets:` + `.env.local` (F6).

### 2.4 Extensiones AI2 → capacidad requerida en Magec

| Extensión AI2 | Para qué | Capacidad Magec | Plugin |
|---|---|---|---|
| `com.gordonlu.openai` (ChatBot) | Chat GPT | Acción + evento asíncrono | `openai-chat` |
| `com.gordonlu.buttonicons` | Iconos en botones | Tema/iconos nativos (no hace falta) | — |
| `de.ullisroboterseite.ursai2sidebar2` | 3 sidebars | `navigation.type: drawer` (parcial) | — |
| `com.sunny.CustomWebView` | WebView avanzado | Pantalla `web` + extras | `webview-plus` |
| `com.r2store.fastvideoplayer` | Reproductor vídeo | Media3 | `media` |
| `uk.co.metricat.canvasbase64`, `uk.co.metricrat.camerabase64`, `uk.co.metricrat.imagebase64` | Base64 de canvas/cámara/imagen | Captura + codificación | `camera` + `canvas` |
| `in.jsonutils` | Parseo JSON | kotlinx.serialization | `http` |
| `cn.kevinkun.TableViewer` | Selector de color | Componente custom | `canvas` (o `palette`) |
| `com.normal.scorpio.sctts` / `com.Scorpio` | STT/TTS | APIs nativas | `speech`, `tts` |
| `com.extension.LabelPlus` | Etiqueta clicable | Botón/texto nativo | — |

---

## 3. Viabilidad por pantalla (estado actual de Magec)

| Pantalla | Hoy | Con el plan completo |
|---|---|---|
| JuegosWeb | ✅ `type: web` | ✅ (+`webview-plus` para permisos/multi-ventana) |
| VideoCall | ✅/⚠️ `type: web` (probar WebRTC) | ✅ con permisos de cámara/mic |
| Recordatorios | ⚠️ CRUD de `Alarma` sin disparo | ✅ con `alarms` |
| Ajustes | ⚠️ `settings` + DataStore; foto/idioma/colores no | ✅ con `camera` + i18n/theme runtime |
| Screen1 | ⚠️ drawer + WebView | ✅ con F3 + `speech`/`tts`/`translate`/`openai`/`sensors` |
| Relatos | ❌ | ✅ con `openai-chat`, `speech`, `tts`, backend/sheet |
| Dibujar | ❌ | ✅ con `camera`, `canvas`, `http` |
| Movimientos | ❌ | ✅ con `sensors`, `canvas`, `sound`, `tts`, `http` |
| Musica | ❌ | ✅ con `http`, `media` |
| SideBar | — | Descartar (demo) |

---

## 4. Cambios de núcleo (F1–F7)

### F1 — Resolución real de plugins locales

- **Objetivo:** `plugins: [{id, version, source: local}]` compila el runtime del plugin dentro del APK y mergea permisos/deps vía Gradle plugin.
- **Diseño:**
  - `magec init`/`create` ya crean `plugins/`; formalizar layout `plugins/<id>/{plugin.yaml, <id>-runtime/, <id>-gradle/}` (ver `ARCHITECTURE_FINAL2.md` §4).
  - El Gradle plugin de Magec resuelve en orden: `plugins/` local → registry (cuando exista). `source: git|maven` debe **fallar en validación** mientras no esté implementado (consistente con la política zero-stubs).
  - `plugins.lock.yaml` con hash de integridad (aunque sea local).
- **Archivos:** `gradle-plugin/magec-gradle-plugin/`, `dsl/magec-dsl-parser/.../SemanticValidator.kt`, `cli/magec-cli/`.
- **Aceptación:** un plugin local registra una acción y una app generada la ejecuta de verdad end-to-end.

### F2 — `type: call` en codegen + binding de resultados

- **Objetivo:** las pantallas generadas despachan acciones de plugin y usan el resultado.
- **Diseño:**
  - `ScreenGenerator` emite `ActionDispatcher.CallPlugin(...)` para `ActionType.CALL` en list/detail/form/settings/dashboard.
  - `Action.value` y `onSuccess`/`onError` en SEL pueden referenciar `result.<clave>`.
  - Validación semántica: `call` exige `plugin` + `action` existentes en el catálogo resuelto.
- **Archivos:** `codegen/magec-codegen-screen/.../ScreenGenerator.kt`, `runtime/.../plugin/ActionDispatcher.kt`, `dsl/magec-dsl-parser`.
- **Aceptación:** `- {type: call, plugin: keyvalue, action: set, params: {...}}` persiste y se puede leer con `result`.

### F3 — Modelo de eventos asíncronos ✅ (P1.12, implementado distinto de la propuesta)

- **DSL real** (por pantalla, no top-level): `screens.<S>.events: [{plugin, event, throttleMs, onEvent: [...]}]` en detail/form.
- **Runtime real:** `PluginRegistry.registerEvent("plugin.evento", Flow<Map>)` / `getEvent()` / `registeredEvents()`; mapas planos (mismas claves que las acciones).
- **Codegen real:** un `LaunchedEffect` por suscripción; `throttleMs > 0` aplica `sample()`; evento ausente → snackbar; cadenas con variables propias (`event0`, `event0Result0`).
- **Eventos reales:** `tts.done` (`{text}`, solo `onDone` nativo), `sensors.motion` (claves de `read`, sin snapshot vacío), `media.completed` (`{source}`, sin `loop`).
- **Aceptación cumplida:** STT→chat→TTS encadenable (`speech.listen` → `openai.converse` → `tts.speak` → `tts.done` → …) sin código de usuario; mini-apps con el mismo vocabulario.

- **Objetivo:** soportar `GotText`, `AfterSpeaking`, `Timer`, `onStep`, etc. como disparadores de acciones.
- **Diseño DSL propuesto** (top-level `events:`, referenciable desde cualquier pantalla):

```yaml
events:
  chatResponded:
    source: {plugin: openai-chat, event: onResponse}
    actions:
      - {type: call, plugin: tts, action: speak, params: {text: "event.text", language: "settings.lang_out"}}
      - {type: set, field: lastReply, value: "event.text"}
```

- **Diseño runtime:**
  - `PluginRegistry` expone `events: Map<String, Flow<PluginEvent>>` por plugin/instancia.
  - `ActionDispatcher` despacha cadenas con contexto (`event.*`, `result.*`, `state.*`).
  - El codegen genera un `EventHost` por pantalla que recolecta los flujos suscritos y ejecuta las acciones.
  - Backpressure/limpieza ligados al ciclo de vida de la pantalla.
- **Archivos:** `dsl/magec-dsl-model` (nuevo `EventSpec`), `dsl/magec-dsl-parser`, `codegen/magec-codegen-screen`, `runtime/.../plugin/`.
- **Aceptación:** un flujo STT→chat→TTS encadenado sin código de usuario.

### F4 — Componentes de plugin embebibles ✅ (P1.13)

- **Implementado:** `Screen.fields: List<FieldRef>` admite strings o `{component: {plugin, component, props}}` (compatible hacia atrás).
- **Implementado:** `PluginComponent` con `@Composable render(props, onEvent)` + props declaradas; registro `registerComponent/getComponent/registeredComponents`.
- **Validación:** componente existente en catálogo, plugin declarado, prop `field` obligatoria con campo real no computed, props conocidas, solo form/detail.
- **Aceptación cumplida:** el plugin `palette` renderiza un selector funcional dentro de un form (escribe en el campo, `selected` vivo).

### F5 — Permisos runtime reales ✅ (P1.14)

- **Implementado:** `requestPermission` funcional con estado y resultado en
  detail/form: `checkSelfPermission` + diálogo del sistema + ramas
  `onSuccess` (concedido) / `onError` (denegado, snackbar por defecto).
- **Validación:** permiso solicitable (los de instalación se rechazan con el
  motivo), declarado en `use:` o por plugin declarado, `onSuccess`/`onError`
  también válidos en `requestPermission`, allowlist de detail ampliada.
- **Aceptación cumplida:** el E2E pide cámara/micrófono con ramas reales;
  la denegación sin `onError` informa por snackbar (explicar + reintentar
  lo controla el autor en `onError`; la denegación permanente requiere
  ajustes del sistema: documentado, sin atajos falsos).

### F6 — Secretos

- **Objetivo:** `secrets:` + `.env.local` accesibles como `secret.NOMBRE` en acciones de plugin (nunca en `app.yaml` versionado).
- **Archivos:** `cli/` (carga), `runtime/`/codegen (inyección), `.gitignore` ya contempla `.env.local`.
- **Aceptación:** `openai-chat` funciona con la key fuera del YAML y falla con mensaje claro si falta.

### F7 — Pantalla «plugin screen» con parámetros (reintroducir `custom` con soporte real)

- **Objetivo:** pantallas aportadas por plugins (asistente, juegos) integradas en la navegación, con parámetros tipados (`juegoActual`, `búsqueda`).
- **Contexto:** el tipo `custom` se eliminó honestamente (roadmap F4); reintroducirlo **solo** con render real vía `PluginScreen` + props.
- **Diseño:**

```yaml
screens:
  Movimientos:
    type: plugin
    plugin: puntal-games
    screen: movimientos
    params: {juego: movimientos}
```

- **Archivos:** `dsl`, `codegen/magec-codegen-screen`, `codegen/nav`, `runtime/.../plugin/MagecPlugin.kt`.
- **Aceptación:** navegación con parámetros a una pantalla de plugin y «atrás» funcional.

---

## 5. Catálogo de plugins

> Convención de esfuerzo: **S** 1–3 días · **M** 1–2 semanas · **L** 2–4 semanas.
> Cada plugin se entrega con: `plugin.yaml`, runtime Kotlin, Gradle plugin (deps/permisos/manifest), tests y validación de accesibilidad.

### 5.1 `http` — red genérica

| Campo | Valor |
|---|---|
| Acciones | `get`, `post`, `postBase64`, `poll` |
| Eventos | `onResponse`, `onError` |
| Config | `baseUrl`, `timeoutMs`, `retries` |
| Permisos | `INTERNET` (ya en `use: internet`) |
| Deps | Ktor (ya presente) |
| Puntal | Dibujar (`image2image.php`, `getImage.php`), Movimientos (`memoria.php`, `laberinto.php`), Música (Piped) |
| Notas | JSONPath simple (`jsonpath: "$.url"`); polling con intervalo y condición de parada |
| Esf. | M |

### 5.2 `openai-chat` — ChatBot

| Campo | Valor |
|---|---|
| Acciones | `converse`, `reset` |
| Eventos | `onResponse`, `onError` |
| Config | `provider` (openai), `model`, `system`, `temperature` |
| Secretos | `OPENAI_API_KEY` (F6) |
| Puntal | Screen1 (ChatBot2, gpt-4o-mini), Relatos (ChatBot1/2, gpt-4o) |
| Notas | Historial por instancia; system prompt largo desde config; sustituir Spreadsheet por backend REST |
| Esf. | S–M |

### 5.3 `tts` — TextToSpeech

| Campo | Valor |
|---|---|
| Acciones | `speak`, `stop` |
| Eventos | `onStart`, `onDone`, `onError` |
| Config | `language`, `rate`, `pitch` |
| Puntal | Screen1, Movimientos (`ClockTTS`), Relatos |
| Esf. | S |

### 5.4 `speech` — reconocimiento de voz

| Campo | Valor |
|---|---|
| Acciones | `listen`, `stop` |
| Eventos | `onResult`, `onPartial`, `onError` |
| Permisos | `RECORD_AUDIO`; `BLUETOOTH_CONNECT` para manos libres |
| Config | `language`, `extraLanguage`, `continuous` |
| Puntal | Screen1 (`ScSpeechRecognizer` + `SpeechRecognizerPrincipal` + `SpeechRecognizer1`), Relatos |
| Notas | Ruta de audio y selección de dispositivo para el caso «manos libres» |
| Esf. | M |

### 5.5 `translate`

| Campo | Valor |
|---|---|
| Acciones | `translate` (`from`, `to`, `text`) |
| Eventos | `onResult`, `onError` |
| Deps | ML Kit on-device (offline) o API online |
| Puntal | Screen1 (`Translator1`, `Translator2`) |
| Esf. | S–M |

### 5.6 `camera`

| Campo | Valor |
|---|---|
| Acciones | `takePicture`, `takeThumbnailBase64`, `pickImage` |
| Eventos | `onPicture`, `onPictureBase64`, `onError` |
| Permisos | `CAMERA`; `READ_MEDIA_IMAGES` (picker) |
| Puntal | Ajustes (foto), Screen1 (foto), Dibujar (base64) |
| Notas | `takeThumbnailBase64` es el habilitador de Dibujar; aprovechar para arreglar el gap de campos `image` (F4/plugin) |
| Esf. | M |

### 5.7 `media` — reproductor

| Campo | Valor |
|---|---|
| Acciones | `play(url)`, `pause`, `stop`, `setSource` |
| Eventos | `onCompleted`, `onError`, `onPrepared` |
| Deps | Media3/ExoPlayer |
| Puntal | Música (`FastVideoPlayer`) |
| Notas | Audio en segundo plano → `FOREGROUND_SERVICE_MEDIA_PLAYBACK` si se desea |
| Esf. | M |

### 5.8 `sound` — efectos cortos

| Campo | Valor |
|---|---|
| Acciones | `play(asset)` |
| Eventos | `onCompleted` |
| Puntal | Movimientos (`ok.mp3`, `fail.mp3`) |
| Esf. | S |

### 5.9 `canvas` — superficie gráfica y sprites

| Campo | Valor |
|---|---|
| Componentes | `Canvas` (dibujo), `Sprite` (bola/imagen), `Palette` (selector de color) |
| Acciones | `clear`, `drawLine`, `drawPoint`, `drawCircle`, `setColor`, `setWidth`, `spriteMoveTo` |
| Eventos | `onTouch`, `onDrag`, `onSpriteArrive` |
| Puntal | Dibujar (lienzo + IA), Movimientos (laberinto, memoria), selector de color |
| Notas | Requiere F4; es el plugin de mayor esfuerzo; validar rendimiento de dibujo en Compose (Path cache) |
| Esf. | **L** |

### 5.10 `sensors`

| Campo | Valor |
|---|---|
| Acciones | `start`, `stop` |
| Eventos | `onMotion` (acelerómetro), `onOrientation`, `onStep` (podómetro) |
| Permisos | `ACTIVITY_RECOGNITION` (podómetro) |
| Puntal | Movimientos (`position`, `positionBolaLaberinto`), Screen1 (pasos) |
| Notas | Frecuencia de muestreo configurable; filtrado básico (media móvil) para estabilidad |
| Esf. | M |

### 5.11 `alarms` — alarmas y notificaciones

| Campo | Valor |
|---|---|
| Acciones | `schedule`, `cancel`, `list` |
| Eventos | `onFire`, `onDismiss` |
| Permisos | `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM` (restringido) |
| Puntal | Recordatorios |
| Notas | Alternativa inexacta con WorkManager si Play rechaza el permiso exacto; canal de notificación dedicado |
| Esf. | M |

### 5.12 `keyvalue` — TinyDB

| Campo | Valor |
|---|---|
| Acciones | `get`, `set`, `remove`, `clearTag`, `clearAll` |
| Config | `namespace` |
| Puntal | Ajustes, Recordatorios, Screen1 |
| Notas | Sobre DataStore; tipos JSON; ideal como **plugin piloto** de F1/F2 por su simplicidad |
| Esf. | S |

### 5.13 `webview-plus`

| Campo | Valor |
|---|---|
| Acciones | `load(url)`, `evalJs(script)`, `goBack`, `blockHosts(list)` |
| Eventos | `onPermissionRequest`, `onPageFinished`, `onUrlChange` |
| Permisos | `CAMERA`, `RECORD_AUDIO` (WebRTC: Jitsi) |
| Puntal | JuegosWeb, VideoCall, FaceWebViewer |
| Notas | Extiende la pantalla `web` actual (ya accesible); URL por parámetro de ruta |
| Esf. | M |

### 5.14 `sheet` (opcional) — Google Sheets

| Campo | Valor |
|---|---|
| Acciones | `addSheet`, `addRow` |
| Eventos | `onSuccess`, `onError` |
| Config | `spreadsheetId`, secreto de cuenta de servicio |
| Puntal | Relatos |
| Notas | **Recomendado sustituir** por backend REST + sync de Magec (entidad `Relato`); evita credenciales en el dispositivo |
| Esf. | M |

### 5.15 Cambios de runtime que no son plugins

| Elemento | Descripción | Esf. |
|---|---|---|
| `notifier` | Implementar `showDialog`/`showSnackbar` ya declarados (hoy no los emite el codegen) | S |
| i18n por usuario | Idioma seleccionable en Ajustes; `AppCompatDelegate.setApplicationLocales` + DataStore | S–M |
| Theming runtime | Colores de Ajustes aplicados en vivo sobre `ThemeManager` | M |

### 5.16 Esqueleto de `plugin.yaml` (ejemplo `tts`)

```yaml
plugin:
  id: tts
  name: Text To Speech
  version: 0.1.0
  description: Síntesis de voz nativa con eventos
  license: AGPL-3.0

trust:
  level: official

capabilities:
  network: false
  fileSystem: false

platform:
  android:
    minSdk: 26
    permissions: []
    dependencies: []

actions:
  speak:
    input:
      text: {type: text}
      language: {type: text, optional: true}
    output: {}
    events: [onStart, onDone, onError]
  stop:
    input: {}
    output: {}
```

---

## 6. Fases, estimación y checklists

### Fase A — Fundaciones + pantallas «tontas» (2–3 semanas)

- [x] F1 resolución plugins locales (gating por compilación, P1.5)
- [x] F2 `call` en codegen + binding (cadenas anidadas hasta 4 niveles)
- [x] F3 modelo de eventos (P1.12): bus `registerEvent/getEvent` en `PluginRegistry`, DSL `events:` con `throttleMs`/`onEvent`/`${event.x}` en detail/form (+ mini-apps), eventos reales `tts.done`/`sensors.motion`/`media.completed`, validación bloqueante
- [x] F4 componentes embebidos (P1.13): `fields:` admite `{component: {plugin, component, props}}`, contrato `render(props, onEvent)`, plugin `palette` real, validación bloqueante
- [x] F5 permisos runtime (catálogo → manifiesto + petición en pantallas de plugin)
- [x] F6 secretos (.env.local → Secrets.kt, bloqueante)
- [x] F7 pantalla plugin con parámetros (`composableWithParams` + `params:`)
- [x] Plugin piloto `keyvalue`
- [x] `webview-plus` + `alarms` + notificaciones
- **Entrega:** JuegosWeb, VideoCall, Recordatorios, Ajustes y shell de Screen1.

### Fase B — Voz e IA (3–5 semanas)

- [x] `http`, `openai`, `tts`, `speech`, `translate`
- **Entrega:** asistente de Screen1 y Relatos.

### Fase C — Hardware y gráficos (6–10 semanas)

- [x] `camera`, `sensors`, `canvas`, `media`, `sound`
- [x] Plugins de fábrica reales u honestos: `analytics`, `file-storage`, `maps`, `payments`, `theme`, `i18n` (P1.11); `push`/`social-auth`/`chat`/`sync` retirados del catálogo hasta tener FCM/OAuth/backend real (declararlos = error de build)
- [x] Generic 2D engine `arcade` (2026-10-15): 1000×1000 arena, sprites with velocity, edge-triggered collisions, goal sprites, memory dealing/matching in-engine; photo sprites (`image`/`faceImages`/`backImage`: remote, content, file, assets with honest failures in the status line); actions `spawn/move/setVelocity/remove/reset/loadLayout/deal/flip`, screen `arena`, events `tick/touch/collide/goal/match/mismatch/win`; 27 tests. Sensors as game inputs: `motion` → `setVelocity` (with `scale`), new `shake` event, extra readings (proximity, pressure, humidity, temperature). Played end-to-end in `examples/puntal/` (Memoria with photos, Laberinto).
- [x] Microphone level input (2026-10-15): `sound.monitor`/`stopMonitor` + `sound.level` event (`{rms, peak, db}` at `intervalMs`; RECORD_AUDIO with honest error without it; OS mic indicator while capturing; teardown stops capture). Pure level math tested; `level` requires `throttleMs >= 100`. Demo in `examples/puntal/` (Soplo: live dB).
- **Entrega:** Dibujar, Movimientos, Música.

### Fase D — Integración y pulido (2–4 semanas)

- [x] Puente mini-apps ↔ capacidades: actions/`call`, `type: plugin`, `uses:` verificado, WebView real, instalación empaquetada (ejemplo `dibujo-ia`)
- [x] Relatos sin Sheets: entidad Room local + exportación vía `http.post` con contrato documentado (`examples/puntal/README.md`); el endpoint lo pone el backend del usuario, igual que sus PHP
- [~] WebRTC en `webview-plus` (permisos + autoplay + pantalla completa; probar Jitsi en dispositivo)
- [x] i18n/theme runtime: reales desde P1.11 (verificado E2E en el roadmap); la nota anterior que los llamaba fachadas estaba obsoleta
- [ ] Pipeline `validation/validate.sh` por plugin (TalkBack, contraste, VLM — requiere dispositivo)
- [x] `alarms.schedule` acepta `date`+`time` (YYYY-MM-DD de campos `date`, HH:MM de campos `time`, 09:00 por defecto, zona del dispositivo) con tests (2026-10-15)
- [x] `=settings.<clave>` en acciones de detail/form/wizard (params, `value`, `message`, condiciones y cadenas): snapshot reactivo del DataStore; hojas inexistentes y usos fuera de pantallas (computed, summaries, widgets, params de plugin) son error bloqueante, con tests (2026-10-15)
- [x] App de equivalencia `examples/puntal/` (2026-10-15): 6 entidades, 16 plugins, 30 pantallas; `magec build` genera APK debug (verificado). Ejerce asistente voz→IA→voz, Música, Juegos, Jitsi, Avisos con fecha/hora, Dibujo con IA, sensores+sonido, Relatos y Ajustes. El build cazó 2 bugs reales del codegen (ya corregidos con tests)

### Criterios de aceptación globales

1. `magec build` sin warnings de validación; cero stubs (política del repo).
2. Cada plugin: tests unitarios + validación de accesibilidad (48dp, `contentDescription`, contraste AAA).
3. Flujos equivalentes a Puntal verificados en dispositivo: asistente completo, un juego de cada tipo, generación de imagen, reproducción de música, alarma disparada.
4. Secretos fuera del repo; ningún endpoint propio roto por el port.

### Estimación total

| Bloque | Estimación |
|---|---|
| Fundaciones (F1–F7) | 2–3 semanas |
| 12 plugins (S/M) | 6–10 semanas |
| `canvas`+`sensors` (juegos) | 4–8 semanas |
| Integración/pulido | 2–4 semanas |
| **Total a tiempo parcial** | **~3–5 meses** |

---

## 7. Riesgos y decisiones abiertas

| Riesgo | Impacto | Mitigación |
|---|---|---|
| Sin scripting de usuario: los juegos y cadenas de voz no se expresan en YAML | Alto | Aceptar que la lógica vive en plugins Kotlin; definir pantallas de plugin (F7) |
| `SCHEDULE_EXACT_ALARM` restringido en Play | Medio | WorkManager inexacto + canal de notificación; justificar en ficha |
| WebRTC dentro de WebView (Jitsi) | Medio | `webview-plus` con permisos y user-agent adecuado; probar en dispositivo |
| ML Kit translate offline (tamaño de APK) | Bajo | ✅ Implementado: modelos por idioma on-demand (descarga la primera vez, luego offline); `wifiOnly` configurable |
| Accesibilidad de componentes nuevos (canvas, reproductor) | Medio | Checklist WCAG del repo + validación automática |
| Deuda: plugins source git/maven inertes | Medio | Rechazar en validación hasta implementar (ya previsto F5 del roadmap) |
| Credenciales expuestas del `.aia` | Alto | Rotación inmediata + `secrets` en Magec + backend para Sheets |
| `push`/`social-auth`/`chat`/`sync` como fachadas | Alto | Resuelto: retirados del catálogo (error de build al declararlos); se implementarán con SDK/servicio real |

### Decisiones abiertas

1. ~~¿Gráficos de juegos como `canvas` genérico o como pantallas Kotlin del plugin `puntal-games`? (Recomendado: encapsular cada juego en el plugin.)~~ ✅ Decided 2026-10-15: generic `arcade` engine (reusable primitives + in-engine match logic so YAML stays branch-free); game-specific Kotlin only if a future game outgrows it.
2. ¿Relatos con `sheet` o backend REST? (Recomendado: backend REST + sync.)
3. ¿Mantener la pantalla `SideBar` demo? (Recomendado: descartar.)
4. ¿Reintroducir `custom` como `type: plugin` (F7) o usar solo `PluginScreen` sin integración declarativa?

### Residuales detectados el 2026-10-15 (no bloquean el APK; pendientes de tanda propia)

1. ~~`label:` SEL en formularios (`item.id != null ? "Editar" : "Nuevo"`) se sustituye en silencio por el nombre humanizado de la pantalla (`ResourceGenerator.kt:123-127`). Opciones: evaluarlo en el composable o rechazarlo en validación.~~ ✅ Closed 2026-10-15: SEL labels evaluate against the live record (`state.form?.entity?.let { item -> … }` with resource fallback while loading; forms and wizards). Required two transpiler fixes: root `item` now resolves to the bound scope (two old tests enshrined `it.item.id`; bare `item` keeps field access), and ternary now emits `if/else` — the old `? :` output was never valid Kotlin anywhere. Prose labels ending in "?" stay resources.
2. `params:` de pantallas `type: plugin` viajan literales al plugin (`AppGenerator.kt:395-400`): un `=SEL` llega como texto. `settings.*` ahí es error bloqueante desde hoy; el resto de `=SEL` sigue literal (pre-existente).
3. ~~Minijuegos jugables (memoria, laberinto con física): requieren pantallas Kotlin a medida; fuera del YAML por diseño (ver decisión 1).~~ ✅ Closed 2026-10-15 with the generic `arcade` plugin (see Phase C).
4. Contributor workflow: in artifact mode the generated app compiles against mavenLocal AARs, so a changed/new plugin module must be republished (`:runtime:plugins:magec-plugin-X:publishToMavenLocal`) before `magec build`, or the APK silently embeds the old bytecode. Copy mode always uses fresh dev-checkout sources.

### Alternativa al port

Si el objetivo es «que Puntal funcione igual» con el mínimo esfuerzo: **app nativa Kotlin/Compose** reutilizando el runtime de Magec (Room/Ktor/Theme/Accesibilidad) y los plugins ya construidos, sin pasar por `app.yaml`. El resultado es un APK mantenible y con hardware completo; se pierde la declaratividad, no la funcionalidad.

---

## Apéndice A — Mapeo completo AI2 → Magec

| Componente/Extensión AI2 | Equivalente Magec | Estado |
|---|---|---|
| Button/Label/TextBox/ListPicker/Slider/Switch/Spinner | Widgets Material 3 nativos | ✅ |
| HorizontalArrangement/VerticalArrangement/ScrollArrangement | Layouts Compose | ✅ |
| TinyDB | Room/DataStore + `keyvalue` | Plugins |
| Clock (Timer/fecha) | `events` (F3) + `alarms`/timer | Núcleo+plugin |
| Notifier | `notifier` (showDialog/showSnackbar) | Núcleo |
| Camera / CameraBase64 | `camera` | Plugin |
| ImageBase64 / CanvasBase64 | `camera` + `canvas` | Plugins |
| Canvas / Ball / ImageSprite / Slider (color) | `canvas` (Canvas/Sprite/Palette) | Plugin |
| Accelerometer / OrientationSensor / Pedometer | `sensors` | Plugin |
| TextToSpeech / ScSpeechRecognizer / SpeechRecognizer | `tts` / `speech` | Plugins |
| Translator | `translate` | Plugin |
| Web / JsonUtils | `http` | Plugin |
| ChatBot (OpenAI) | `openai-chat` | Plugin |
| Spreadsheet | Backend REST/`sheet` | Plugin |
| WebViewer / CustomWebView | Pantalla `web` + `webview-plus` | ✅ / Plugin |
| FastVideoPlayer / Sound | `media` / `sound` | Plugins |
| UrsAI2SideBar2 | `navigation.type: drawer` | ✅ (parcial) |
| ButtonIcons / LabelPlus | Iconos Material nativos / botones | ✅ |
| TableViewer | `palette` (dentro de `canvas`) | Plugin |

## Apéndice B — Ejemplo `app.yaml` de «Puntal reducido» (piloto Fase A)

```yaml
schema: "1.0"

app:
  name: Puntal
  id: com.eduardonacimiento.puntal
  version: 2.0.0
  versionCode: 1
  minSdk: 26
  description: Asistente y juegos para personas mayores
  category: education

theme:
  primary: "#3F51B5"
  secondary: "#FF4081"
  darkMode: system
  rounding: large

use: [internet, camera, notifications]

entities:
  Alarma:
    label: Recordatorio
    pluralLabel: Recordatorios
    fields:
      nombre: {type: text, required: true, label: Nombre}
      dia: {type: date, label: Día}
      hora: {type: time, label: Hora}
      alarma: {type: boolean, default: "true", label: Alarma}

plugins:
  - {id: keyvalue, source: local}
  - {id: alarms, source: local}
  - {id: webview-plus, source: local}

screens:
  Recordatorios:
    type: list
    entity: Alarma
    label: Recordatorios
    sort: dia asc
    items: {title: nombre, subtitle: hora}
    actions: [{type: navigate, label: Nuevo, icon: add, route: AlarmaForm}]

  AlarmaForm:
    type: form
    entity: Alarma
    label: >
      item.id != null ? "Editar recordatorio" : "Nuevo recordatorio"
    fields: [nombre, dia, hora, alarma]
    onSave:
      - {type: save, validate: true}
      - {type: call, plugin: alarms, action: schedule, params: {id: "item.id"}}
      - {type: back}

  Juegos:
    type: web
    label: Juegos
    actions: [{url: "https://ai2.eduardonacimiento.com/"}]

  Videollamada:
    type: web
    label: Videollamada
    actions: [{url: "https://meet.calyx.net/PuntalVirtualAssistant/"}]

navigation:
  start: Recordatorios
  type: drawer
  tabs:
    - {label: Recordatorios, icon: notifications, route: Recordatorios}
    - {label: Juegos, icon: play, route: Juegos}
    - {label: Videollamada, icon: phone, route: Videollamada}
  routes:
    AlarmaForm: {screen: AlarmaForm}
```

## Apéndice C — Ejemplo `app.yaml` del asistente (Fase B)

```yaml
plugins:
  - {id: speech, source: local, config: {language: "es-ES"}}
  - {id: openai-chat, source: local, config: {model: gpt-4o-mini, system: "Eres Puntal..."}}
  - {id: tts, source: local}
  - {id: translate, source: local}

events:
  heard:
    source: {plugin: speech, event: onResult}
    actions:
      - {type: call, plugin: openai-chat, action: converse, params: {text: "event.text"}}
  chatResponded:
    source: {plugin: openai-chat, event: onResponse}
    actions:
      - {type: call, plugin: tts, action: speak, params: {text: "event.text"}}
```

## Apéndice D — Validación

```bash
# Por plugin/app
magec build debug
PROJECT_DIR=./mi-app bash validation/validate.sh <serial> <package> ./results
python3 validation/check_contrast.py ./mi-app
```

Checklist por plugin: acción funciona en dispositivo, evento llega, permiso denegado no rompe, TalkBack correcto, contraste AAA, sin stubs declarados.

---

*Documento generado a partir del análisis del `.aia` de Puntal y del código de Simploid (Magec 0.3.0). Las referencias a rutas son relativas al repositorio Simploid.*
