# Capa 4 en emulador — Blind Auditor sobre TaskFlow (2026-12-12)

Instrumento: `validation/blind-auditor/` (servicio Android + orquestador Python).
Este directorio archiva la réplica en emulador de la auditoría experiencial que el
paper reporta en dispositivo físico (Nubia Z2462N, TalkBack 17).

## Entorno

- Emulador `magec`: Android 15 (API 35), x86_64, 1080×2400 @ 420 dpi,
  `emulator-5554`, render swiftshader.
- TalkBack `15.0.0.639625893` (la versión que trae la imagen; el dispositivo
  físico del paper usa TalkBack 17).
- Servicio `com.magec.blindauditor` compilado desde
  `validation/blind-auditor/service` y enlazado junto a TalkBack
  (`dumpsys accessibility` → *Bound services*).
- App: `examples/taskflow` (APK debug), datos limpiados (`pm clear`) antes de
  cada corrida.
- Cerebro: backend API OpenAI-compatible vía OpenRouter,
  modelo `deepseek/deepseek-v4.1-flash-1017`, `temperature=0.1`.

## Comandos

```bash
cd validation/blind-auditor/service && ANDROID_HOME=~/.magec/android-sdk ./gradlew assembleDebug
adb -s emulator-5554 install -r service/build/outputs/apk/debug/blind-auditor-service-debug.apk

# Enlazar servicio + TalkBack (ver README del instrumento, §2b)
adb -s emulator-5554 shell settings put secure enabled_accessibility_services \
  "com.magec.blindauditor/.BlindAuditorService:com.google.android.marvin.talkback/com.google.android.marvin.talkback.TalkBackService"

adb -s emulator-5554 forward tcp:5005 tcp:5005
cd validation/blind-auditor
BLIND_AUDITOR_LLM_BACKEND=api \
  OPENAI_API_KEY=$OPENROUTER_API_KEY OPENAI_BASE_URL=https://openrouter.ai/api/v1 \
  OPENAI_MODEL=deepseek/deepseek-v4.1-flash-1017 \
  python3 audit_app.py --app taskflow --task create \
  --device-serial emulator-5554 --max-steps 90 --timeout 900
```

## Resultados

| Corrida | Tarea | Pasos | Tiempo | Completada | Violaciones |
|---|---|---|---|---|---|
| `taskflow-navigate/` | Navegar Dashboard ↔ Tasks y volver | 17 | 67 s | Sí | 0 |
| `taskflow-create/` | Crear Project + Task (título y relación) | 66 | 164 s | Sí | 2 × WCAG 4.1.3 |
| `taskflow-create-postfix/summary-defect/` | Crear tras corregir el anuncio de guardado | 85 | 247 s | Sí | 3 × WCAG 2.4.6 (recuentos desnudos) |
| `taskflow-create-postfix/after-summary-fix/` | Repetición tras corregir los resúmenes | 78 | 217 s | Sí | 1 × WCAG 4.1.2 (transición silenciosa) |

Hallazgos de interacción de la corrida `create` (los mismos que el paper reporta
en dispositivo físico): guardar el proyecto y guardar la tarea **no anuncian una
confirmación de estado** (WCAG 4.1.3); el snackbar existe pero no se anuncia. La
tarea se completa igualmente y el nuevo elemento se confirma en la lista al
navegar.

## Pasada final tras las correcciones (2026-12-14)

Dos corridas de creación con el protocolo anterior. La primera completó la
tarea y ya no reportó el guardado, pero destapó que los recuentos de resumen
se anunciaban como números desnudos. Se corrigió el generador
(`clearAndSetSemantics` en la tarjeta de resumen) y la repetición eliminó esos
informes. El único informe restante es una transición de foco silenciosa entre
dos elementos de navegación, sin nodo estable asociado; se registra como
observación del instrumento. Detalle en `taskflow-create-postfix/`.

## Intento fallido y corrección del instrumento

Las cuatro corridas de `attempts/` no completaron la tarea. El triaje congeló la
causa en el **servicio**, no en la app:

1. El popup del dropdown de relación se abría y TalkBack anunciaba la opción
   («Proyecto Auditoría»), pero `ACTIVATE` devolvía `result=false` y el popup
   seguía abierto.
2. `activateFocused()` buscaba los bounds cacheados solo en la ventana activa;
   con el popup encima, encontraba el nodo del formulario que queda **debajo**
   (mismos bounds, sin etiqueta, no clicable).
3. Fix (`059cafa`): recorrer todas las ventanas
   (`flagRetrieveInteractiveWindows`) y exigir un nodo clicable antes de
   `ACTION_CLICK`. Verificado en vivo: `ACTIVATE "Proyecto Auditoría" result=true`,
   el popup se cierra y el foco vuelve al campo.
4. Con el fix, la corrida `create_20261212_173150` completa el flujo.

Nota: al habilitar TalkBack por primera vez aparece el diálogo de permiso de
notificaciones de *Android Accessibility Suite*; si queda abierto roba el foco y
el agente no oye la app. Concederlo antes de la sesión.

## Alcance

Esta evidencia cubre TaskFlow (app generada del paper) y una superficie de
capacidad: la pantalla del plugin TTS de toolcheck (`toolcheck-plugin/`), donde
se detectó y corrigió el silencio al entrar en rutas de plugin. Queda pendiente
la auditoría experiencial de CRUD completo sobre capacidades y de las mini-apps;
así se registra en las limitaciones del manuscrito.
