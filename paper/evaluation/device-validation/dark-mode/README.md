# Barrida de contraste renderizado (ambos temas)

Fecha: 2026-12-13 · Dispositivo: emulador `magec` (API 35, x86_64,
render `-gpu off`, display virtual :97) · Instrumento:
`validation/rendered_contrast.py`.

## Por qué existe esta carpeta

La ronda de revisión señaló dos huecos que el pipeline permitía mantener:

1. **El tema oscuro no se había medido.** La sección 4.3 lo declaraba como
   límite, pero el algoritmo existía: medirlo era trivial y, al medirlo,
   aparecieron defectos reales.
2. **El verificador de contraste leía la paleta, no la pantalla.** Comprobaba
   los pares que el runtime calcula; no había nada que midiera los colores que
   el compositor pinta realmente.

## Método

`rendered_contrast.py` recorre la app instalada (pasos `shot`, `tap-desc`,
`tap-text`, `type`, `key:ime`, `key:back`), y por cada nodo del árbol de
accesibilidad con texto o `content-desc` muestrea los píxeles dentro de sus
coordenadas: fondo = color dominante, primer plano = segundo color dominante
significativo. Los nodos etiquetados se evalúan contra 7:1 (texto); los
clicables sin etiqueta, contra 3:1 (WCAG 1.4.11, visibilidad del componente).

Dos salvaguardas añadidas tras las primeras corridas, porque sin ellas la
evidencia era falsa:

- **Primer plano ajeno.** La primera corrida del fixture midió un diálogo
  «System UI isn't responding», no la app. Ahora cada captura verifica que el
  árbol contenga el paquete objetivo; si no, se descarta el estado y se
  contabiliza en `foreign_foreground` (las cifras finales: 0).
- **Teclado abierto.** Con el IME visible el árbol incluye las teclas del
  teclado (otro paquete) y recorta el último control del formulario a 12-44 px.
  El paso `key:ime` cierra el teclado solo si está abierto; la regla de
  recorte del analizador de árboles (`analyze_tree.py`) marca como *aviso* los
  clicables truncados por el `ScrollView` en lugar de aprobarlos o fallarlos en
  silencio.

## Resultados (fixture `agent-fix-e2e`)

| Tema | Pantallas | Pares de texto | Mínimo | Clicables sin etiqueta | Mínimo | Bajo umbral |
|---|---|---|---|---|---|---|
| claro | 6 | 41 | 7,0156:1 | 1 | 4,5529:1 | 0 |
| oscuro | 6 | 41 | 7,0204:1 | 1 | 5,4078:1 | 0 |

Los cuatro estudios de aplicación (booking, inventory, expenses, taskflow) y el
fixture de wizard+ajustes se barrieron después con cobertura verificada; ver
`../full-sweep/` (18 pantallas, ambos temas) y `../wizard-settings/`.

## Defectos que esta barrida destapó (corregidos)

1. **Rol texto de la marca.** `focusedLabelColor`, los títulos de sección de
   ajustes y los `TextButton`/botones de diálogo pintaban con
   `colorScheme.primary`, que solo está garantizado frente a su propio
   contenedor: 5,33:1 en claro y 2,20:1 en oscuro. Ahora el slot del esquema
   lleva la variante resuelta frente a la superficie
   (`brandTextOnSurface`) y el rol contenedor se liga explícitamente desde
   `MagecDefaults`.
2. **Contenedores sin ligar.** Los `Button` generados usaban los tonos por
   defecto de Material 3: el muestreo dio `#EBDFFE`/`#4F378B`, colores que la
   paleta verificada no produce. Botones rellenos, FAB y chips de filtro se
   ligan ahora al par verificado.
3. **Color de error como texto.** `#A7221C` sobre superficie oscura: 2,36:1.
   Añadido el slot `errorText` resuelto frente a la superficie.
4. **Dirección del ajuste en oscuro.** El algoritmo antiguo oscurecía el fondo
   cuando el texto era claro; sobre una superficie oscura eso colapsa el ratio
   hacia 1:1. La regla actual mantiene la marca si cumple 7:1 de texto **y** 3:1
   de frontera con la página; si no, la empuja lejos del color de página.
   Cubierto por `AccessiblePaletteTest` (barrido de 144 combinaciones de tono).
5. **Ruta de creación del wizard** (crash, no contraste): ver
   `../wizard-settings/README.md` y `../../agent-authoring/RESULTS.md`.

## Verificación

- `check_contrast.py` reescrito como espejo del runtime: 9 pares por tema,
  precisión de 4 decimales y salida explícita por tema (ya no imprime
  «WCAG AAA conformant: YES», que era una afirmación de conformidad falsa;
  ahora «Text-pair contrast target met»).
- `contrast_report.json` regenerado para las cuatro apps en
  `../<app>/contrast_report.json`.
- Tests: `AccessiblePaletteTest` (5) y `GeneratorInvariantPropertyTest` (1) en
  verde; suite completa 810 tareas sin fallos.
