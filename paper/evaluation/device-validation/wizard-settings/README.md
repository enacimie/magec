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

La evidencia de barrido de esta especificación vive ahora en
`../full-sweep/wizardsettings/` (11 capturas por tema, 7 pantallas declaradas,
cobertura verificada con `verify_coverage.py`, Capa 1 con 0 errores y 100 % de
cobertura de etiquetas en ambos temas). El fixture se recorre completo: lista de
libros, ajustes, lista de autores, alta de autor, wizard en dos pasos (paso 1,
selección de relación, paso 2) y detalle.

Hallazgo adicional de esa barrida, corregido en `9c3c924`: con la tabla de
relaciones vacía, el desplegable de relación decía `Content is loading` para
siempre. No era un fallo del volcado de uiautomator, como se creyó al principio:
el árbol de 7 nodos que daban los estados de popup en la barrida histórica de
`toolcheck` contenía literalmente esa etiqueta nuestra. Un desplegable de relación
vacío ahora dice `No options available`, y el UiState distingue "sin emitir
todavía" de "emitido y vacío".

Ficheros: `app.yaml` (especificación del ensayo, sin editar) y el fixture
reconstruido bajo `.android-generated/` (gitignoreado). El APK registrado en la
tabla p2 del ensayo no lleva estas correcciones; eso queda dicho en
`../../agent-authoring/RESULTS.md`.
