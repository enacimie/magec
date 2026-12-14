# Validación TalkBack en dispositivo físico (blind-auditor)

Fecha: 2026-08-24 · Dispositivo: Motorola ZY22JBTS9B (Android 15)
Método: `validation/validate.sh <serial> <package>` (etapas 0/8 a 8/8):
TalkBack activado por adb → dump UI → screenshot → segunda captura →
análisis estático (analyze_tree.py) → contraste AAA (check_contrast.py,
sobre colores del tema) → VLM (opcional, requiere API key).

Corrección metodológica aplicada antes de estas corridas: el script
ahora **lanza el paquete objetivo en primer plano** (resolve-activity +
am start -W) porque la versión anterior auditaba lo que hubiera en
pantalla (se detectó al auditar accidentalmente la app Alarmas del
teléfono — árboles idénticos de 43 nodos en dos apps distintas).

## Resultados (apps release R8 firmadas con debug-key)

| App | Pantallas | Etiquetas | Errores/Warnings | Contraste AAA |
|---|---|---|---|---|
| wiztest (wizard+AAR+icons-core) | 2 | 100% | 0 / 0 | 5/5 pares ≥7:1 |
| taskflow (insignia) | 2 | 100% | 0 / 0 | 5/5 pares ≥7:1 |

Verificación de identidad: los árboles contienen contenido propio de
cada app ("Compra galletas"/"Home" y "Total tasks"/"Tasks by status").

## Barrida guionizada multiestado (emulador, 2026-12-12)

Fecha: 2026-12-12 · Dispositivo: emulador `magec` (API 35, x86_64,
`emulator-5554`, render swiftshader) · Fixture: `examples/toolcheck`.

Método: `validation/sweep_screens.py` recorre el fixture con cuatro piernas
guionizadas (`validation/sweeps/toolcheck*.json`) y archiva, por estado, el
árbol de uiautomator y una captura. Cubre 47 estados: alta de proyecto,
rail/tabs, ajustes, pantalla del plugin de voz, password enmascarado con
show/hide, pickers nativos de fecha y hora, dropdown y multiselección de
relaciones, DocumentsUI real, bloqueo por requeridos, guardado con cadena
`onSave` (tts + snackbar), detail con confirmaciones y `visibleIf`, wizard
por pasos, validación de rango en ajustes, pickers de settings y photo
picker del sistema.

Análisis (Capa 1): `analyze_tree.py --package com.magec.toolcheck` —
excluye DocumentsUI (x2) y el photo picker, y no mide nodos recortados por
el viewport. Resultado: **44 pantallas de la app, 0 errores, 6 avisos de geometría
recortada, 100% de cobertura de etiquetas** (`toolcheck/report.json`).

Reproducir:

```bash
for leg in toolcheck toolcheck-b1 toolcheck-b2 toolcheck-b3; do
  python3 validation/sweep_screens.py emulator-5554 com.magec.toolcheck \
    validation/sweeps/$leg.json paper/evaluation/device-validation/toolcheck
done
python3 validation/analyze_tree.py \
  paper/evaluation/device-validation/toolcheck/trees \
  paper/evaluation/device-validation/toolcheck/report.json \
  --package com.magec.toolcheck
```

Nota metodológica: esta barrida es Capa 1 (estructura). La Capa 4 (agente
proxy conduciendo TalkBack) sobre el fixture completo y sobre
`examples/puntal` sigue pendiente; la pantalla de voz del plugin se auditó
más abajo.

## Regresión del detail (2026-12-12)

Pierna `toolcheck-b4` (`validation/sweeps/toolcheck-b4.json`): crea una tarea
con relación y fichero, abre su detail, edita el título y vuelve. Verifica dos
correcciones del generador:

- el detail observa Room (`getAll().collect`) y se refresca solo tras guardar,
  sin mostrar el título anterior;
- `relation`/`relationList` muestran las etiquetas de las entidades
  relacionadas («Casa»), no sus ids.

5 pantallas capturadas, 0 errores, 100% de etiquetas (`toolcheck-b4/`).

## Capa 4 (Blind Auditor) en emulador (2026-12-12)

Réplica de la auditoría experiencial del paper sobre TaskFlow con TalkBack 15
(emulador API 35) y el servicio del instrumento. El agente en el papel de usuario de lector de pantalla
completó la navegación entre pestañas (17 pasos, 67 s) y la creación de
proyecto + tarea (66 pasos, 164 s), con 2 hallazgos WCAG 4.1.3 (guardar no
anuncia confirmación). Incluye el triaje del fallo de activación de popups de
Compose y su corrección en el servicio. Protocolo, comandos y logs:
`blind-auditor-emulator/`.

Una **superficie de capacidad** se auditó después: la pestaña `Voz` de
toolcheck (pantalla `tts/speak`). La primera corrida destapó que la entrada en
una ruta de plugin no se anunciaba (WCAG 4.1.3); el generador ahora anuncia
esas rutas y la re-verificación muestra el evento al entrar (29 pasos,
completada). Evidencia y análisis de falsos positivos del agente en
`blind-auditor-emulator/toolcheck-plugin/`.

## Anuncio de guardado (2026-12-14)

El defecto abierto de la auditoría de creación (guardar no anuncia
confirmación) se corrigió en el generador: el anuncio se envía desde la vista
de la actividad antes de volver atrás, y el mismo camino cubre el borrado.
Una sonda con el servicio de accesibilidad enlazado registró
`TYPE_ANNOUNCEMENT` con `Item saved successfully` inmediatamente después de
Guardar. Log, árbol y captura en `save-announcement/`.
