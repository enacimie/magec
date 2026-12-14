# Pantallas de capacidad en ambos temas (evidencia)

Fecha: 2026-12-14 · Dispositivo: emulador `magec` (API 35, x86_64, `-gpu off`,
Xvfb :97) · App: `examples/toolcheck` (fixture integral de capacidades,
reconstruido con el pipeline actual) · Pantallas: lista, **pantalla de plugin
(TTS `speak`)**, ajustes, lista de proyectos, formulario.

## Por qué

La Tabla 2 del paper decida que las pantallas de capacidad "heredan el tema" del
anfitrión y por tanto su resolución de contraste. Eso no estaba medido: la
garantía se argumentaba por construcción (los módulos runtime siguen las mismas
convenciones) pero no se había muestreado ninguna pantalla de plugin en tema
oscuro.

## Resultados

| Tema | Estados | Pares de texto | Mínimo | Bajo umbral | Primer plano ajeno | Capa 1 |
|---|---|---|---|---|---|---|
| claro | 5 | 61 | 7,0156:1 | 0 | 0 | 0 errores, 0 avisos, 100 % etiquetas |
| oscuro | 5 | 61 | 7,0102:1 | 0 | 0 | 0 errores, 0 avisos, 100 % etiquetas |

Sin pasos no logrados del walk (`missed = None` en ambas corridas).

## Defecto que esta barrida destapó (corregido en `f375286`)

La primera corrida en oscuro dio 6 pares bajo umbral, mínimo **1,70:1**, y la
captura mostraba ~2 M de píxeles blancos con el texto de la paleta oscura
encima. Causa: `themes.xml` fijaba `windowBackground=@color/surface` con un solo
color y no existía `values-night`, así que la ventana pintaba blanco; las
pantallas del núcleo lo cubren con su `Scaffold`, pero la pantalla del plugin
composea su layout sin Scaffold y dejaba ver la ventana. Arreglado en dos
niveles: recursos `values-night` coherentes con la paleta del runtime y
`PluginScreenRoute` montando su propio `Surface` con el color del tema (esto
último protege también a APKs ya construidos).

## Nota sobre un falso positivo legítimo

Quedaban dos pares a 2,58:1 sobre `Pronunciar`: el botón está `enabled =
text.isNotBlank()`, así que con el campo vacío es un control inactivo, exento de
1.4.3. La medición final se hizo con el campo activo (se teclea texto antes de
capturar), que es como el control es utilizable.

## Reproducir

```bash
A=$HOME/.magec/android-sdk/platform-tools/adb
$A shell cmd uimode night yes
python3 validation/rendered_contrast.py --package com.magec.toolcheck \
  --activity com.magec.toolcheck/com.magec.toolcheck.generated.MainActivity \
  --label toolcheck --out /tmp/plugin-night --night yes \
  --walk "shot:00-tareas;tap-text:Voz;tap-text:Texto a pronunciar;type:Hola^mundo;key:ime;shot:10-plugin-voice;tap-text:Ajustes;shot:20-ajustes;tap-text:Proyectos;shot:30-proyectos;tap-desc:Add new item;shot:40-pform"
python3 validation/analyze_tree.py /tmp/plugin-night /tmp/plugin-night/l1.json --package com.magec.toolcheck
```
