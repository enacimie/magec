# Fixture wizard + ajustes (especificación del ensayo p2-DS-2)

Fecha: 2026-12-13 · Origen: `app.yaml` authored by the DeepSeek arm in round 2
of the autonomous-authoring trials (`../../agent-authoring/p2-trial-2-reading-log/app.yaml`),
copied here unchanged and rebuilt with the current pipeline. It is kept as a
device fixture, not as trial evidence: the trial record keeps its own APK hash
and logs.

## Por qué existe

La ronda de revisión señaló que los ocho APKs de los ensayos se verificaron con
Capa 1 **solo en la pantalla inicial**, mientras el abstracto hablaba de
especificaciones "estructuralmente conformes". Al barrier esta especificación
hasta sus pantallas profundas (wizard de dos pasos y ajustes con valores
acotados) la app murió al pulsar el botón flotante de creación:

```
java.lang.IllegalArgumentException: Navigation destination that matches route
BookForm cannot be found in the navigation graph
```

Causa: el grafo registraba `BookForm/{id}` (la ruta declara `params: {id:
string}`) y la lista navega a `BookForm` sin id; el destino sin registro se
emitía para `type: form` pero no para `type: wizard`, y la variante
parametrizada tampoco llamaba a `loadForEdit`, que el ViewModel del wizard sí
exponía. Corregido en el generador (`779d8e3`), con test de grafo de navegación
y con la ruta de creación verificada en dispositivo.

Ninguna comprobación de los ensayos podía haberlo visto: el build pasaba, el
JSON Schema pasaba y la pantalla inicial pasaba. Es el octavo defecto de la
familia de fallo silencioso y el primero que exige navegación para manifestarse.

## Barrida y verificación con el pipeline corregido

`run-dark-sweep.sh` (misma familia de instrumentación) recorre: lista inicial,
pantalla de ajustes, lista de autores, wizard (paso 1) y wizard relleno, en tema
claro y oscuro.

| Tema | Pantallas capturadas | Pares de texto | Mínimo | Bajo umbral | Primer plano ajeno |
|---|---|---|---|---|---|
| claro | 5 | 46 | 7,0156:1 | 0 | 0 |
| oscuro | 5 | 41 | 7,0102:1 | 0 | 0 |

Capa 1 sobre esos árboles (`analyze_tree.py --package com.magec.readinglog`):
9 árboles por tema, 0 errores, 0 avisos, cobertura de etiquetas 100 %.

Ficheros: `wizardsettings-*-night{no,yes}.{xml,png}`,
`wizardsettings-rendered-contrast.json`, `app.yaml` (especificación del ensayo,
sin editar). El APK reconstruido lleva el runtime corregido; el APK registrado
en la tabla p2 del ensayo no, y eso queda dicho en
`../../agent-authoring/RESULTS.md`.
