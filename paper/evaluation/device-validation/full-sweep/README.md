# Barrida estructural completa de las 18 pantallas (claro y oscuro)

Fecha: 2026-12-13 · Dispositivo: emulador `magec` (API 35, x86_64, `-gpu off`,
display virtual :97) · Instrumentos: `validation/rendered_contrast.py`
(recorrido + contraste renderizado), `validation/analyze_tree.py` (Capa 1),
`validation/verify_coverage.py` (cobertura de pantallas).

## Por qué existe esta carpeta

La afirmación central de la evaluación —«las 18 pantallas superan la Capa 1 con
cero errores»— estaba respaldada por artefactos parciales: árboles de TaskFlow y
wiztest (2 pantallas cada uno), la barrida guionizada del fixture de capacidades
(44 árboles) y la pantalla inicial de los ocho APKs de los ensayos. No había
ningún árbol commiteado por pantalla de las cuatro aplicaciones evaluadas. Esta
barrida produce esa evidencia y, además, demuestra que cada pantalla se abrió de
verdad: sin comprobación de cobertura, una barrida que repite la pantalla inicial
tres veces también da «cero errores».

## Método

Por aplicación y por tema: `pm clear`, lanzamiento, y un recorrido guionizado que
crea un registro, lo abre, visita sus pestañas y sus pantallas de ajustes. Cada
paso de toque resuelve el **ancestro clicable** del nodo encontrado (el icono
dentro de una FAB recibe la caja de la FAB) y se reintenta hasta que el texto
esperado aparece en el árbol; si no aparece, se registra como no logrado en lugar
de anotar la pantalla como visitada. Los controles bajo el pliegue se alcanzan
con `scroll:down`. Antes de cada captura se cierra el IME solo si estaba
abierto (`key:ime`), porque con el teclado visible el árbol incluye las teclas de
otro paquete y recorta el último control del formulario.

`verify_coverage.py` coteja, por cada pantalla declarada en `app.yaml`, el texto
de su barra superior: el recurso `screen_<snake>_title`, los literales de la
expresión `label:` (un formulario nuevo muestra «New Reservation», nunca el valor
del recurso) y, para los detalles, el valor del registro creado (`--values`). La
barra de navegación inferior se excluye, porque sus etiquetas aparecerían en
todas las capturas y darían cobertura falsa.

## Resultados

| App | Pantallas | Capturas por tema | Pares de texto | Mínimo claro | Mínimo oscuro | Errores L1 | Avisos L1 | Cobertura |
|---|---|---|---|---|---|---|---|---|
| booking | 2 | 3 | 26 | 7,0156:1 | 7,0204:1 | 0 | 0 | completa |
| inventory | 2 | 3 | 24 | 7,0156:1 | 7,0204:1 | 0 | 0 | completa |
| expenses | 5 | 6 | 82 | 7,0156:1 | 7,0102:1 | 0 | 1 | completa |
| taskflow | 9 | 12 | 188 | 7,2698:1 | 7,0309:1 | 0 | 1 | completa |
| wizardsettings (fixture del ensayo) | 7 | 12 | 127 | 7,0156:1 | 7,0102:1 | 0 | 0 | completa |

Totales de la barrida (incluidas las 6 capturas del fixture `agent-fix-e2e` en
`../dark-mode/`): **12 corridas, 84 capturas, 976 pares de texto medidos en
píxel, mínimo 7,0102:1, 0 pares bajo umbral**, 2 pares de componente sin etiqueta
con mínimo 4,5529:1 (cota 3:1), 0 capturas con primer plano de otra app, 0
árboles ilegibles. Capa 1 sobre los mismos árboles: **0 errores, 4 avisos** (un
fragmento recortado por el `ScrollView` en expenses y otro en taskflow, uno por
tema), cobertura de etiquetas 100 % en todas las corridas.

Los 18 pantallas de las cuatro aplicaciones quedan cubiertas con árbol y captura
por tema; el fixture del ensayo añade las 7 (wizard de dos pasos, relaciones,
ajustes acotados) y el `agent-fix-e2e` las 6 del regression fixture.

Reproducir: `./run-full-sweep.sh` (dispositivo) y `python3 rerun_checks.py`
(posproceso sin dispositivo). `python3 aggregate.py` imprime los totales.


## Hallazgos de esta sesión

- La primera versión del recorrido **no llegaba** a 5 pantallas de expenses y 4
  de taskflow (el botón Save quedaba bajo el pliegue, así que nunca se creaba el
  registro y el detalle era inalcanzable). Sin el verificador de cobertura esos
  estados se habrían publicado como «barrido completo, cero errores».
- Con la regla de recorte corregida en `analyze_tree.py`, los fragmentos de
  geometría truncada por el `ScrollView` se reportan como avisos. Las 44 capturas
  históricas de `toolcheck` dan con el instrumento actual **0 errores** (se
  reproduce la cifra publicada) y 6 avisos de geometría recortada, que antes se
  omitían sin decir nada.
- No hay fallos de tamaño de objetivo ni de etiquetado en las 18 pantallas en
  ninguno de los dos temas (ver tabla).
