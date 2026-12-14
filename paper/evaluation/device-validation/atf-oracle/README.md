# Oráculo de terceros: Google ATF sobre el árbol de accesibilidad

Fecha: 2026-12-14 · Dispositivo: emulador `magec` (API 35, x86_64, `-gpu off`,
Xvfb :97) · Herramienta: **Accessibility Test Framework 3.1.2** (Google), invoked
from an instrumented test that is NOT part of the generator.

## Por qué existe esta carpeta

La Capa 1 y el verificador de contraste comprueban invariantes que el propio
generador inyecta; la ronda de revisión lo señaló como circularidad ("el generador
se autovalida"). Este oráculo es independiente: ATF analiza el árbol de nodos de
accesibilidad que el sistema expone al lector de pantalla y no lee plantillas,
paletas ni nuestros scripts.

## Qué se probó y se descartó antes de llegar aquí

1. **Android Lint (AGP 8.9)** sobre el proyecto generado: 0 hallazgos de
   accesibilidad (`lint-summary.json`). Para medir si eso significaba algo se
   Mutó el proyecto (dos guardas `heightIn(min = 48.dp)` sustituidas por
   `height(18.dp)` y la etiqueta de la FAB vaciada) y Lint siguió dando 0:
   **su cero es un falso negativo**, no una conformidad. Ver
   `../third-party/lint-summary.json` y `run-lint-oracle.sh`.
2. **espresso-accessibility** (ATF por jerarquía de Views): marcaba el contenedor
   `AndroidComposeView` en todas las pantallas, porque Compose no tiene hijos de
   View. Inútil aquí.
3. **ATF sobre `AccessibilityNodeInfo`** (lo que TalkBack recorre): correcto. El
   oráculo toma las raíces de ventana por reflexión (`getWindowRoots` está
   anotado `@RestrictTo`) y construye la jerarquía con
   `AccessibilityHierarchyAndroid.newBuilder(nodeInfo, context)`.

## Guarda contra el oráculo silencioso

Un árbol vacío es indistinguible de un pase limpio, así que el test **registra
cuántos nodos lee por pantalla y falla si son menos de 8** (`node_counts` en cada
`atf-report.json`). Sin esta guarda, las primeras corridas devolvieron "0
hallazgos" sobre jerarquías de 1 nodo: exactamente el tipo de cero que no debe
publicarse.

## Comprobaciones ejecutadas

`SpeakableTextPresentCheck`, `TouchTargetSizeCheck`, `DuplicateSpeakableTextCheck`,
`RedundantDescriptionCheck`, `EditableContentDescCheck`. Se excluyen las de
contraste: requieren una fuente de captura que este punto de entrada no
proporciona, y el contraste queda cubierto por el verificador de paleta
(`validation/check_contrast.py`) y por el muestreo de píxel renderizado
(`validation/rendered_contrast.py`).

## Resultados

| Corrida | Pantallas | Nodos por pantalla | Errores | Avisos | Hallazgos INFO |
|---|---|---|---|---|---|
| booking | 2 | 19, 28 | 0 | 0 | 1 |
| inventory | 2 | 18, 25 | 0 | 0 | 1 |
| expenses | 4 | 39, 38, 38, 36 | 0 | 0 | 3 |
| taskflow | 5 | 36, 46, 40, 40, 46 | 0 | 0 | 5 |
| agent-fix-e2e (fixture) | 4 | 29, 29, 29, 25 | 0 | 0 | 0 |
| **mutation-control** (etiqueta de FAB vaciada) | 1 | 25 | **1** | 0 | 0 |

Los 11 hallazgos INFO son todos `DuplicateSpeakableTextCheck` sobre texto **no
clicable** (el título repetido entre barra superior y barra de pestañas, o dos
estadísticos con valor `0`): Android los trata como informativos, no como
violaciones, y las etiquetas de los controles interactivos no se repiten.

El control de mutación produce `SpeakableTextPresentCheck: This item may not have
a label readable by screen readers`, lo que demuestra que el oráculo tiene
sensibilidad sobre nuestro árbol de semántica.

## Reproducir

```bash
# desde la raíz del repositorio
validation/atf-oracle/run-atf.sh examples/taskflow /tmp/atf-taskflow \
  "s:dashboard;t:Projects;s:projects;c:Add new item;s:pform;b;t:Tasks;s:tasks;t:Settings;s:settings"
MUTATE=1 validation/atf-oracle/run-atf.sh paper/evaluation/device-validation/agent-fix-e2e \
  /tmp/atf-mut "s:list"          # control de sensibilidad
```

Pasos del walk: `s:<nombre>` escanea, `t:<texto>` pulsa por texto, `c:<desc>` pulsa
por `content-desc`, `b` retrocede. El script copia el proyecto generado a un
scratch (`/tmp/opencode/atf-scratch/<app>`), inyecta el test y sus dependencias y
no modifica el proyecto commiteado.
