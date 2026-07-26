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
- Gestos **conscientes del tamaño de pantalla** (coordenadas diseñadas sobre 1080×2400 y
  escaladas al dispositivo real) → funciona en cualquier móvil/emulador.
- **Inyección de texto real** vía `AccessibilityNodeInfo.ACTION_SET_TEXT` sobre el campo
  enfocado (funciona en dispositivo real; antes usaba `adb shell input text` on-device, que no existe).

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

- Comparar **task completion**, **nº de pasos** y **violaciones WCAG** entre apps generadas
  (Magec) y baseline, como evidencia experiencial (usuario ciego simulado).
- **Triangulación**: un problema confirmado por el Blind Auditor Y por la Capa 1 (árbol) es un
  hallazgo de alta confianza (misma lógica de convergencia que el trabajo triple-fase).
- Citar el instrumento y su metodología original (paper del congreso Interacción) sin replicar
  allí su contribución completa (ver `paper/ROADMAP.md`, nota anti-"quema").

## Limitaciones conocidas

- El agente **simula** un usuario ciego (TTS a velocidad normal, sin memoria muscular gestual);
  no sustituye un estudio con usuarios reales, lo complementa.
- La detección de bugs WCAG depende del LLM → triangular con la Capa 1.
- `local.properties` del servicio apunta a `~/.magec/android-sdk` (ajustar en otra máquina).
