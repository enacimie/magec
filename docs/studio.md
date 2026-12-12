# Magec Studio — Guía de Usuario

**Magec Studio** es un editor visual para crear apps Android con Magec **sin
escribir código**. Diseñas tu app con formularios y vistas previas, y Studio
genera el `app.yaml` que Magec compila en un APK nativo.

Si prefieres editar YAML a mano, mira la [Guía de Uso del CLI](./guide.md).
Studio y el CLI usan exactamente el mismo formato: puedes abrir en Studio
cualquier `app.yaml` existente y seguir editándolo con el CLI después.

---

## 1. Abrir Studio

Pídele a quien administre el proyecto que arranque el servidor y abre la URL
en tu navegador (por defecto <http://localhost:8000>):

```bash
cd studio
npm run build                 # genera la interfaz (solo la primera vez / tras cambios)
cd server
.venv/bin/uvicorn main:app --port 8000
```

> **Modo desarrollo** (con recarga automática): `cd studio && npm run dev`
> y abre <http://localhost:5173>.

Al entrar verás una app en blanco lista para diseñar.

---

## 2. La interfaz

Studio tiene tres zonas:

```
┌──────────────────────────────────────────────────────────────┐
│  Barra superior: validación · New · Import · Copy · Download  │
├─────────────┬───────────────────────────┬────────────────────┤
│             │                           │  Validación         │
│  OUTLINE    │      INSPECTOR            │  Build APK          │
│  (izq.)     │      (centro)             │  Preview │ YAML     │
│             │                           │  (der.)             │
└─────────────┴───────────────────────────┴────────────────────┘
```

- **Outline (izquierda):** el esqueleto de tu app — *App*, *Theme*, tus
  *Entities*, tus *Screens*, y *Navigation / Settings / Rules*. Los botones
  **+** añaden entidades y pantallas nuevas.
- **Inspector (centro):** el formulario de lo que tengas seleccionado.
- **Panel derecho:**
  - **Validación:** errores en tiempo real contra el esquema de Magec. El
    esquema no cubre todas las reglas semánticas (referencias a entidades,
    rutas de navegación, ids de plugins, campos computados): esas se validan
    al compilar y el log de **Build APK** muestra el mensaje exacto del CLI.
  - **Build APK:** compila tu app y descarga el APK (ver §6).
  - **Preview / YAML:** una vista previa del teléfono y el `app.yaml`
    generado, siempre sincronizados con lo que editas.

Los elementos ordenables (pestañas de navegación, campos de form/detail,
acciones, widgets y secciones de ajustes) se pueden **arrastrar** por el asa
`⠿` o mover con los botones `↑`/`↓`; el orden se escribe en el `app.yaml` y se
anuncia al lector de pantalla. Los componentes embebidos en `fields:` se
conservan al reordenar. No hay posicionamiento absoluto: el editor es
estructural, no un lienzo libre.

Las acciones con lógica (`call`, `if`, `showChoose`, `requestPermission`)
muestran sus ramas (`onSuccess`/`onError`, `then`/`else`) como listas
anidadas, también ordenables, con un límite de 6 niveles como el DSL. Las
ramas escritas como acción suelta se normalizan a lista al editarlas.

### ¿Por qué no un lienzo libre?

Un constructor de arrastrar-y-soltar controles en posiciones arbitrarias
(estilo App Inventor o Voiceflow) sería **menos accesible** y encajaría peor
con Magec:

- **Depende de precisión de puntero y visión espacial.** Colocar, redimensionar
  y conectar nodos exige arrastrar con exactitud y entender una distribución
  bidimensional. No es operable solo con teclado (WCAG 2.1.1), ni con switch
  control, ni con un lector de pantalla que recibe una lista lineal de nodos.
- **La información viaja solo por posición y líneas.** En un grafo, la
  relación entre dos nodos se expresa con una flecha y una coordenada; un
  lector de pantalla no la percibe. Para hacerlo accesible habría que duplicar
  cada relación en un árbol o lista paralela, que es exactamente el editor
  estructurado que ya tenemos.
- **WCAG 2.5.7 (Dragging Movements)** exige una alternativa de puntero único
  para cualquier acción de arrastre; en un canvas, casi toda la edición *es*
  arrastre, así que la alternativa sería otro editor completo.
- **El DSL no tiene posicionamiento absoluto.** Magec genera layouts
  adaptativos (vertical/grid, RTL, tamaños de pantalla, tipografía
  adaptativa). Un canvas introduciría un modelo de posiciones que el
  generador no puede honrar sin romper esas garantías; el resultado sería una
  vista que miente sobre lo que se va a generar.
- **La posición no es semántica; el orden sí.** Qué campos van antes, qué
  pestaña aparece primero o en qué orden se ejecutan los pasos de una cadena
  sí cambia la app. Eso es lo que se edita con arrastre (asa) y con botones
  ↑/↓, sin necesidad de coordenadas.

Por eso el editor usa formularios, listas ordenables y un árbol de acciones:
todo es alcanzable por teclado, anunciado por el lector de pantalla y
validable contra el mismo `app.yaml` que compila el CLI.

Todo cambio se refleja al instante en el YAML y en la validación. No hay
botón "guardar": el estado vive en el navegador hasta que exportas o compilas.

### Barra superior

| Botón | Qué hace |
|-------|----------|
| **Valid** / **N error(s)** | Estado del spec; pulsa para ver el detalle abajo |
| **New** | Empieza una app en blanco |
| **Import YAML** | Abre un `app.yaml` existente para editarlo |
| **Copy YAML** | Copia el YAML al portapapeles |
| **Download** | Descarga `app.yaml` a tu equipo |
| **? Guide** | Abre esta misma guía dentro de Studio (con índice navegable) |
| **Hide/Show panel** | Oculta o muestra el panel derecho |

> **Ayuda integrada:** pulsa **? Guide** en cualquier momento para abrir esta
> guía dentro de la interfaz, con índice lateral y navegación por secciones.
> Se cierra con `Esc`.

---

## 3. Tutorial: tu primera app (Notas)

Vamos a crear una app de notas con lista, formulario y detalle.

### Paso 1 — Identidad de la app

En el Outline pulsa **App**. En el Inspector:

- **App name:** `Notas`
- **Application ID:** `com.tuempresa.notas` (dominio invertido; evita
  `com.example.*` si vas a publicar)
- Deja `Version 1.0.0`, `Min SDK 26`, `Target SDK latest`.
- En **Permissions**, marca `internet` solo si la app lo necesita.

### Paso 2 — Tema

Pulsa **Theme** y elige tus colores **Primary** y **Secondary** (y opcional
**Surface**). Magec ajusta automáticamente el contraste para cumplir
accesibilidad AAA, así que no tienes que preocuparte por la legibilidad.

### Paso 3 — Crea la entidad (tus datos)

En el Outline, en **Entities**, pulsa **+**. Se crea `Entity`. En el Inspector:

- **Entity name:** `Nota`
- **Singular label:** `Nota`, **Plural label:** `Notas`

Verás un campo `name` por defecto. Adáptalo y añade más con **+ Add field**:

| Field name | Type | Label | Required |
|------------|------|-------|----------|
| `titulo` | `text` | Título | ☑ |
| `contenido` | `longText` | Contenido | ☐ |
| `fecha` | `date` | Fecha | ☐ (pon `Default = now`) |
| `favorita` | `boolean` | Favorita | ☐ |

> Cada campo muestra solo las opciones relevantes según su tipo: los `enum`
> piden **Values**; las `relation` piden **Relation to entity**; los numéricos
> muestran **Min/Max**; y **Computed expression** convierte el campo en un
> cálculo de solo lectura (p. ej. `cantidad * 1.21`).

### Paso 4 — Crea las pantallas

En **Screens**, pulsa **+** tres veces y configura cada una:

**Lista** (se crea como `list`):
- **Screen name:** `NotaList` · **Label:** `Notas` · **Entity:** `Nota`
- **Title field:** `titulo`, **Subtitle field:** `fecha`
- En **Actions**, **+ Add action** → tipo `navigate`, label `Nueva nota`,
  icono `add`, route `NotaForm`.

**Formulario** (cambia **Type** a `form`):
- **Screen name:** `NotaForm` · **Entity:** `Nota`
- **Fields:** `titulo, contenido, fecha, favorita` (nombres separados por comas)
- **On save** ya trae `save` + `back` por defecto.

**Detalle** (cambia **Type** a `detail`):
- **Screen name:** `NotaDetail` · **Label:** `titulo` · **Entity:** `Nota`
- **Fields:** `titulo, contenido, fecha, favorita`
- **Actions:** una `navigate` a `NotaForm` (label `Editar`, icono `edit`) y una
  `delete` (label `Borrar`, con **Confirm message**).

### Paso 5 — Navegación

Pulsa **Navigation**:

- **Start screen:** `NotaList`
- **Type:** `bottomTabs` (o `stack` si no quieres pestañas)
- En **Tabs**, añade una con label `Notas`, icono `list`, route `NotaList`.
- En **Routes**, **+ Add route** para `NotaForm` (screen `NotaForm`) y otro para
  `NotaDetail` (screen `NotaDetail`, marcando **Has id param** para que reciba
  la nota a mostrar).

### Paso 6 — Revisa y compila

- Mira la pestaña **Preview**: verás un móvil con tu pantalla de inicio y tus
  pestañas.
- Comprueba que arriba pone **Valid**. Si hay errores, la sección
  **Validation** te dice cuál y dónde.
- Pulsa **Build APK**. El log muestra el progreso; al terminar aparece
  **Build succeeded** y un botón **Download APK**. Si el esquema es válido
  pero el CLI rechaza una regla semántica, el log del build muestra el
  mensaje y la ruta exactos.

¡Listo! Instala el APK en tu móvil (por USB con `adb install notas-debug.apk`
o pasándolo al dispositivo).

---

## 4. Editar un app.yaml existente

1. Pulsa **Import YAML** y selecciona tu archivo.
2. El Outline se pobla con tus entidades y pantallas; edítalas con normalidad.
3. Exporta con **Download** (o **Copy YAML**) y sigue trabajando con el CLI:

```bash
magec build      # o `magec run` para instalar
```

> Al importar, Studio normaliza el formato y puede reordenar claves o quitar
> comentarios: mientras editas en Studio, él es la fuente de verdad.

---

## 5. Referencia rápida de secciones

| Sección | Para qué sirve |
|---------|----------------|
| **App** | Nombre, ID, versión, SDKs, categoría y permisos (`use`) |
| **Theme** | Colores, modo oscuro y redondeo |
| **Entities** | Modelos de datos y sus campos (tipos, enums, relaciones, computados) |
| **Screens** | Pantallas: `list`, `detail`, `form`, `dashboard`, `settings`, etc. |
| **Navigation** | Pantalla de inicio, tipo (pestañas/drawer/stack), pestañas y rutas |
| **Settings** | Preferencias de usuario (texto, número, booleano, enum…) |
| **Rules** | Expresiones SEL de validación y estado derivado |

### Pantallas según su tipo

- **list:** búsqueda, orden, título/subtítulo de cada fila, estado vacío y
  acciones (botones).
- **detail:** campos a mostrar y acciones (editar, borrar, `set`…).
- **form:** campos del formulario, disposición y acciones **On save / On delete**.
- **dashboard:** widgets `stat` (indicador), `chart` (gráfica) y `list`.
- **settings:** secciones con claves de Settings.

### Acciones disponibles

`navigate`, `back`, `save`, `delete`, `set`, `call`, `openUrl`, `share`,
`showSnackbar`, `showDialog`, `showChoose`, `requestPermission`, `if`. Cada una
muestra los campos que necesita (ruta, campo/valor, mensaje/título, opciones,
plugin/acción, permiso, condición `left`/`op`/`right`, confirmación,
`visibleIf`…).

> Las ramas `onSuccess` / `onError` / `then` / `else` de una acción se
> conservan al importar, pero aún no se editan desde la interfaz (edítalas en
> el YAML si las necesitas).

### Reglas (SEL)

En **Rules** escribes expresiones como `titulo != empty` o
`count(notas where favorita) > 0`. Es el único sitio donde hay "lógica"; el
resto de la app es 100% declarativo. Ver sintaxis en la
[Guía del CLI — Rules](./guide.md#rules-sel).

---

## 6. Compilar e instalar (Build APK)

El panel **Build APK** compila tu app en el servidor:

1. Pulsa **Build APK**. El estado pasa a *Building…* y el log muestra el
   progreso de Gradle en tiempo real.
2. Al terminar: **Build succeeded** + botón **Download APK**, o **Build
   failed** con el motivo.
3. Descarga el APK e instálalo:

```bash
adb install notas-debug.apk          # con el móvil conectado por USB
```

La primera compilación puede tardar varios minutos (Gradle descarga
dependencias); las siguientes son mucho más rápidas gracias a la caché.

---

## 6b. Autosave y deshacer

- **Autosave**: tu spec se guarda automáticamente en el navegador cada
  vez que editas. Al reabrir Studio se restaura el último borrador y un
  aviso te lo indica.
- **Deshacer**: `Ctrl+Z` / `Cmd+Z` deshace cambios estructurales
  (fuera de los campos de texto, que tienen su propio deshacer del
  navegador). También es deshacible importar o empezar de nuevo.
- Si cierras con cambios sin descargar, el navegador pedirá
  confirmación antes de salir.

---

## 7. Solución de problemas

| Síntoma | Qué hacer |
|---------|-----------|
| Arriba pone **N error(s)** | Lee la sección **Validation**: indica la ruta y el mensaje. Suele ser un campo obligatorio vacío o un nombre repetido. |
| **Build failed** | Despliega el log del build y busca la primera línea con `e:` o `error`. Corrige el spec y vuelve a compilar. |
| **Build finished but produced no APK** | El build terminó pero falló la compilación; el log tiene el detalle. |
| El **Preview** no muestra lo que espero | El preview refleja la pantalla de inicio (`Navigation → Start`); asegúrate de que existe y tiene contenido. |
| Cambié el nombre de una entidad/pantalla y algo se rompió | Studio actualiza las referencias conocidas (relaciones, rutas, `entity` de pantallas), pero revisa acciones y reglas que la mencionen. |
| El YAML no se descarga | Revisa que el navegador no bloquea descargas; usa **Copy YAML** como alternativa. |

---

## 8. Accesibilidad

La propia interfaz de Studio sigue las mismas reglas que las apps que genera:
contraste alto, foco visible, controles de al menos 44 px, etiquetas en todos
los campos, anuncios de estado (`aria-live`) y soporte de `prefers-reduced-motion`.
Puedes navegarla entera con teclado y lector de pantalla.

---

## 9. Para desarrolladores

Arquitectura, API de build y detalles técnicos: ver el
[README de Studio](../studio/README.md).
