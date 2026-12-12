# Blind Auditor (Magec) — Evaluación experiencial de accesibilidad con TalkBack + LLM

Instrumento que simula un **usuario ciego navegando una app Android nativa con TalkBack**,
conducido por un agente LLM. Es la **Capa 4 (interacción/experiencial)** de la evaluación
de Magec, complementaria a las capas estructurales:

| Capa | Qué evalúa | Tipo |
|------|-----------|------|
| 1. Árbol de accesibilidad (`analyze_tree.py`) | Estructura (content-desc, targets, foco) | Determinista |
| 2. VLM | Diseño visual (contraste, layout) | Probabilista |
| 3. Código estático | Conformidad a nivel de código | Determinista |
| **4. Blind Auditor (este)** | **Task completion + WCAG por interacción real con TalkBack** | **Agente LLM** |

Proviene de una investigación previa (triple-fase convergente sobre chatbots LLM, congreso
Interacción). Aquí se **adapta a apps nativas CRUD** y se usa como instrumento de evaluación
de las apps generadas por Magec frente a un baseline.

## Arquitectura

```
audit_app.py            # entry point: lanza la app + objetivo CRUD
  └─ audit_session.py   # bucle de auditoría (feedback TalkBack -> decisión -> gesto)
       ├─ opencode_brain.py     # cerebro LLM (llama a `opencode run`)  ← por defecto
       ├─ blind_agent_brain.py  # cerebro alternativo (API OpenAI-compatible)
       └─ blind_auditor_client.py  # cliente socket del servicio Android
            └─ service/  # APK: AccessibilityService (gestos + eventos TalkBack)
```

El **servicio Android** (`service/`) corre en el móvil, captura los eventos que TalkBack
anuncia y ejecuta gestos reales (swipe, tap, scroll, reading controls...). Se comunica con
el orquestador Python por un socket (puerto 5005) tunelizado con `adb forward`.

**Mejoras del servicio frente a la versión original:**
- Gestos de **swipe/scroll conscientes del tamaño de pantalla**: se diseñan sobre un lienzo
  1080×2400 y se escalan al dispositivo real (`sx`/`sy`) → funciona en cualquier móvil/emulador.
- **Inyección de texto real** vía `AccessibilityNodeInfo.ACTION_SET_TEXT` (la versión original
  usaba `adb shell input text` on-device, que no existe).

**Manejo específico de Jetpack Compose** (las apps generadas por Magec son Compose):
- En Compose el `AccessibilityEvent` de foco llega **sin texto** (`getText()`/`getContentDescription()`
  vacíos): la semántica vive en el nodo fuente. `formatEvent` la extrae de `event.getSource()`.
- Los contenedores enfocables sin etiqueta propia (p. ej. las pestañas de navegación) se resuelven
  **agregando el texto de sus descendientes no interactivos** (`aggregateText`), igual que hace TalkBack.
- Como `findFocus(FOCUS_ACCESSIBILITY)` devuelve `null` en Compose, el elemento enfocado se **cachea**
  a partir de los eventos de foco (`lastFocusedBounds`); de ahí se sacan las coordenadas para
  `DOUBLE_TAP`/`LONG_PRESS` y el campo objetivo de `TYPE_TEXT_FAST`.

**Convención de coordenadas (importante):**
- `SWIPE_*` / `SCROLL_*` / gestos compuestos → coordenadas en **espacio de diseño** (1080×2400); el
  servicio las escala a pantalla.
- `TAP` / `DOUBLE_TAP` / `LONG_PRESS` → coordenadas en **espacio de pantalla real** (las de
  `getBoundsInScreen` que devuelve `GET_FOCUSED`); el servicio **NO** las escala. El orquestador
  (`audit_session._get_focused_coords`) pasa directamente el centro del elemento enfocado.

**Inyección de texto (`TYPE_TEXT_FAST`):** localiza el campo editable en este orden: foco de input
(`findFocus(FOCUS_INPUT)`) → foco de accesibilidad → editable en las coordenadas del nodo enfocado
cacheado → recorrido del árbol. Usa la clave `ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE`.

**Métodos de navegación (validado en TalkBack 17 / Nubia Z2462N).** La capa de navegación replica el
modelo de TalkBack usando **acciones públicas de accesibilidad**, de forma genérica (cualquier app)
e independiente de la versión de TalkBack:

| Método | Comando | Estado | Cómo lo implementa (acción pública / mecanismo) |
|--------|---------|--------|-------|
| Siguiente/anterior elemento | `SWIPE_RIGHT`/`SWIPE_LEFT` | ✅ | Gesto lineal básico. |
| Activar elemento enfocado | `DOUBLE_TAP` | ✅ | `ACTION_CLICK` sobre el nodo enfocado (lo que TalkBack ejecuta al doble-tap; fiel y fiable). Hay que enfocar el elemento antes. |
| Escribir en campo | `TYPE_TEXT_FAST` | ✅ | `ACTION_SET_TEXT` sobre el editable enfocado. |
| **Granularidad macro** (Reading Control de TalkBack): saltar entre nodos por tipo | `NEXT/PREV_HEADING` | ✅ | Recorre el árbol (`isHeading()`) + `ACTION_ACCESSIBILITY_FOCUS`. |
| | `NEXT/PREV_CONTROL` | ✅ | Filtra interactivos (`isClickable/isCheckable/isEditable`) + foco. |
| | `NEXT/PREV_LIST_ITEM` | ✅ | Filtra elementos de colección (`getCollectionItemInfo()`) + foco. |
| | `NEXT/PREV_LINK` | ✅ | Filtra enlaces + foco. |
| | `NEXT/PREV_FOCUSABLE` | ✅ | Filtra enfocables visibles + foco. |
| **Granularidad micro** (texto dentro del nodo enfocado) | `TEXT_NEXT`/`TEXT_PREV` (`CHARACTER\|WORD\|LINE\|PARAGRAPH`) | ⚠️ | La acción pública `ACTION_NEXT/PREVIOUS_AT_MOVEMENT_GRANULARITY` se ejecuta (`result=true`) y dispara `TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY`; un usuario ciego real oye el texto recorrido (TalkBack lo lee de su cursor interno). **Limitación de captura:** Compose no puebla `event.getText()` con el texto recorrido (solo el `contentDescription` del campo) y emite un único evento, no uno por paso, así que el instrumento no puede transcribir lo anunciado. |
| Scroll | `SCROLL_DOWN`/`SCROLL_UP` | ✅ | Acción de nodo `ACTION_SCROLL_FORWARD/BACKWARD` sobre el contenedor desplazable (ancestro del foco o primero del árbol). Los gestos de 2 dedos inyectados no los reconoce TalkBack 17, así que el scroll es siempre programático; imprescindible para revelar elementos fuera del viewport (p.ej. el `Save` al final de un formulario). |
| Atrás / Home | `BACK`/`HOME` | ✅ | `performGlobalAction`. |
| Exploración táctil | `EXPLORE_TOUCH` | ⚠️ | Solo anuncia el elemento final; el descubrimiento se suple con la granularidad macro. |
| Control de lectura *por gesto* | `NEXT_READING_CONTROL`, `RC_NEXT` (L) | ❌ | TalkBack 17 no reconoce los gestos inyectados. **Sustituido** por la granularidad macro de arriba. |
| Leer desde arriba | `READ_FROM_TOP` | ❌ | El gesto no produce anuncios. |

**Decisión de diseño (y por qué no es un atajo).** Los gestos *complejos* de TalkBack (control de
lectura, leer-desde-arriba) no se pueden pilotar con `dispatchGesture`: su clasificador está ajustado
a dedos reales y no reconoce los gestos sintéticos. La navegación por granularidad se implementa por
una vía **programática** que **replica el algoritmo interno de TalkBack** (confirmado en su código
fuente, `google/talkback`: `CursorGranularityManager` para el Reading Control y una `TraversalStrategy`
que filtra nodos por propiedad y mueve el foco). Usamos las mismas primitivas públicas que TalkBack
emplea por dentro (`isHeading()`/`getCollectionItemInfo()` + `ACTION_ACCESSIBILITY_FOCUS`, y
`ACTION_NEXT_AT_MOVEMENT_GRANULARITY` para texto). El **agente solo recibe los anuncios** resultantes
(nunca el árbol ni las coordenadas), igual que un usuario ciego real; el árbol lo usa el instrumento
*haciendo de TalkBack*, nunca el agente como entrada.

## Preparación (móvil real)

### 1. Construir e instalar el servicio

```bash
cd validation/blind-auditor/service
ANDROID_HOME=~/.magec/android-sdk ./gradlew assembleDebug
adb -s <SERIAL> install -r build/outputs/apk/debug/blind-auditor-service-debug.apk
```

### 2. Activar TalkBack y el servicio de accesibilidad (en el móvil)

- Ajustes → Accesibilidad → **TalkBack** → activar.
- Ajustes → Accesibilidad → Aplicaciones descargadas / **Magec Blind Auditor** → activar
  (conceder el permiso de servicio de accesibilidad).

> El servicio debe estar activo para que capture eventos y ejecute gestos.

#### 2b. Si el servicio queda "enabled" pero no enlaza (Android 13+, configuración restringida)

Tras un `install -r`, Android marca las apps sideloaded (instalador `null`) como *configuración
restringida* y el `AccessibilityManagerService` **omite el bind** aunque el interruptor esté ON
(`dumpsys accessibility` muestra el servicio en *Enabled services* pero `Binding services:{}` vacío,
y `Bound services` solo trae TalkBack). La UI de Nubia/Android 15 no siempre ofrece el botón
"Permitir ajustes restringidos", así que la vía fiable es programática:

```bash
S=<SERIAL>
TB=com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService
BA=com.magec.blindauditor/.BlindAuditorService
# 1) Levantar el flag de configuración restringida
adb -s $S shell appops set com.magec.blindauditor ACCESS_RESTRICTED_SETTINGS allow
# 2) Dejar SOLO Magec y ciclar accessibility_enabled (con TalkBack en la lista el sistema no re-evalúa Magec)
adb -s $S shell settings put secure enabled_accessibility_services "$BA"
adb -s $S shell settings put secure accessibility_enabled 0
sleep 2
adb -s $S shell settings put secure accessibility_enabled 1
sleep 6
# 3) Reincorporar TalkBack (ya no rompe el enlace de Magec)
adb -s $S shell settings put secure enabled_accessibility_services "$BA:$TB"
# Comprobar: debe aparecer "Magec Blind Auditor" en Bound services
adb -s $S shell dumpsys accessibility | grep "Bound services"
```

> **Botón flotante de accesibilidad.** Si en la ficha del servicio se activó la "Combinación",
> Android pone un botón flotante (`accessibility_button_targets`) que **atrapa el foco de TalkBack**
> y deja la auditoría en silencio. Desactivarlo:
> `adb -s $S shell settings delete secure accessibility_button_targets`.

### 3. Instalar la app a auditar

```bash
# App generada por Magec (ej. TaskFlow)
adb -s <SERIAL> install -r examples/taskflow/.android-generated/app/build/outputs/apk/debug/app-debug.apk
```

### 4. Conectar y verificar

```bash
adb -s <SERIAL> forward tcp:5005 tcp:5005
# Verificar que el servicio responde (debe devolver "OK PONG"):
python3 -c "from blind_auditor_client import BlindAuditorClient; c=BlindAuditorClient(); print(c.connect() and c.ping())"
```

## Ejecución

```bash
cd validation/blind-auditor

# Auditar TaskFlow (todas las tareas CRUD encadenadas)
python3 audit_app.py --app taskflow --device-serial <SERIAL>

# Solo una tarea concreta
python3 audit_app.py --app taskflow --task create --device-serial <SERIAL>

# Apps disponibles: taskflow, expenses, booking, inventory, baseline-tasks
python3 audit_app.py --app baseline-tasks --device-serial <SERIAL>

# Opciones útiles
#   --max-steps 60      máximo de gestos del agente
#   --timeout 420       timeout de sesión (s)
#   --model provider/model   modelo para el backend elegido
#   --no-launch         no lanzar la app (si ya está abierta)
#   -v                  logging detallado
```

## El LLM: llamada directa a opencode

Por defecto el cerebro (`opencode_brain.py`) invoca **`opencode run`** en modo no interactivo
en vez de una API remota. En cada paso reconstruye el contexto (system prompt + historial de
anuncios de TalkBack) y pide al modelo que responda **solo con el JSON de decisión** (sin
herramientas).

- Modelo: variable `OPENCODE_MODEL` o `--model provider/model` (vacío = modelo por defecto de opencode).
- Agente: `OPENCODE_AGENT` (opcional; se recomienda un agente sin herramientas para respuestas JSON más limpias).
- Timeout por llamada: `OPENCODE_TIMEOUT` (default 180s).

Para usar el backend de API OpenAI-compatible en su lugar:

```bash
BLIND_AUDITOR_LLM_BACKEND=api OPENAI_API_KEY=... python3 audit_app.py --app taskflow
```

## Salida

Cada auditoría genera en `audit_results/<App>/<App>_<timestamp>/`:
- `steps.jsonl` — cada paso: feedback TalkBack, decisión del LLM, gesto ejecutado, bugs WCAG.
- `conversation.jsonl` — historial de conversación con el LLM.
- `summary.json` — resumen: pasos, tiempo, `task_completed`, violaciones WCAG, motivo de aborto.

## Uso en el paper Magec

**Conexión con el paper.** El artículo (`paper/magec-accessibility-construction[-es].tex`) describe
una metodología de **tres capas estructurales** (árbol, VLM, código) y declara la validación
experiencial como *trabajo futuro* (abstract y §Limitaciones: "la calidad experiencial… requiere
estudios con usuarios"). El Blind Auditor es el instrumento que empieza a cerrar esa brecha con un
**usuario ciego simulado** (TalkBack real + agente LLM), aportando una **Capa 4 experiencial**.

**Métricas a comparar** entre apps generadas (Magec) y baseline:
- **task completion** (binario), **nº de pasos** y **tiempo** por tarea CRUD.
- **violaciones WCAG** detectadas por interacción (4.1.2, 2.1.1, 4.1.3, 3.3.2…).

**Triangulación**: un problema confirmado por el Blind Auditor Y por la Capa 1 (árbol) es un hallazgo
de alta confianza (misma lógica de convergencia que el trabajo triple-fase).

**Vía de integración en el paper** (cuando haya resultados completos):
1. Presentarlo como una **cuarta capa, experiencial**, complementaria a las tres estructurales.
2. **Citar** el instrumento y su metodología original (paper del congreso Interacción) sin replicar
   allí su contribución completa (ver `paper/ROADMAP.md`, nota anti-"quema"). La cita está pendiente
   (aún no publicado → marcar `CITA_REQUERIDA`).
3. Matizar el §Limitaciones: la simulación **complementa** pero **no sustituye** los estudios con
   usuarios reales (que siguen siendo trabajo futuro).

## Estado de validación en dispositivo real

Verificado en Nubia Z2462N (Android 15, API 35) con TalkBack 17.0:
- Servicio vinculado y capturando eventos de TalkBack (foco, cambio de ventana, anuncios).
- Extracción de etiquetas Compose (nodo fuente + agregación de descendientes): pestañas, tarjetas
  y campos se anuncian con su texto real.
- **Navegación por granularidad** (réplica de TalkBack con acciones públicas): `NEXT_HEADING`,
  `NEXT_CONTROL`, `NEXT_LIST_ITEM`, `NEXT_FOCUSABLE` saltan entre elementos y los anuncian.
- **Activación fiable** con `ACTIVATE` (`ACTION_CLICK` sobre el nodo enfocado): abre formularios y
  cambia de pestaña de forma determinista (el gesto de doble-tap era inestable).
- `TYPE_TEXT_FAST` (inyección `ACTION_SET_TEXT`) rellena campos de Compose.
- Formulario de TaskFlow accesible: todos los campos con etiqueta asociada (`Form field: …`),
  desplegables con rol y valor (`Status, dropdown` → "Todo"), botón atrás y encabezado.
- Bucle completo LLM (opencode, ~11 s/decisión) → gesto → feedback, con registro en `audit_results/`.
- **Primera tarea completada**: `navigate` (moverse entre pestañas y volver) termina con
  `task_completed=true` usando `NEXT_CONTROL`/`PREV_CONTROL` + `ACTIVATE`.

Réplica en emulador (2026-12-12, API 35, TalkBack 15, Android 15):
- `navigate`: 17 pasos, 67 s, `task_completed=true`, 0 violaciones.
- `create` (crear Project + Task con relación por dropdown): 66 pasos, 164 s,
  `task_completed=true`, 2 × WCAG 4.1.3 (guardar no anuncia confirmación).
- El popup de un dropdown de Compose requiere buscar el nodo clicable en todas las
  ventanas: `activateFocused()` solo miraba la ventana activa y encontraba el nodo
  del formulario que queda debajo (sin etiqueta, no clicable). Corregido en el
  servicio (`059cafa`); con el fix, la opción se activa y el foco vuelve al ancla.
- Evidencia y protocolo: `paper/evaluation/device-validation/blind-auditor-emulator/`.

Pendiente / a refinar:
- La corrida `create` del dispositivo físico está reportada en el paper (64 pasos,
  923 s); el emulador la replica en 66 pasos y 164 s. Mantener ambas cifras.
- Auditoría experiencial de las superficies de capacidades (plugin screens y mini-apps)
  y de la réplica de puntal.
- Granularidad de **texto** (`TEXT_NEXT/PREV`): mecanismo con la acción pública correcta; confirmar
  el anuncio `TYPE_VIEW_TEXT_TRAVERSED` en un caso con texto.
- El cambio de pantalla al activar una pestaña (navegación Compose dentro de la misma ventana) no
  siempre se anuncia → el agente lo verifica explorando; puede ser un hallazgo WCAG 4.1.3 de la app.

## Limitaciones conocidas

- El agente **simula** un usuario ciego (TTS a velocidad normal, sin memoria muscular gestual);
  no sustituye un estudio con usuarios reales, lo complementa.
- La detección de bugs WCAG depende del LLM → triangular con la Capa 1.
- `local.properties` del servicio apunta a `~/.magec/android-sdk` (ajustar en otra máquina).
