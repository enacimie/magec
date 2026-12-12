# Renderizado de grafías arábiga, devanagari y tailandesa

Tres fixtures monolingües generados con Magec, con cadenas fuente en la
grafía objetivo y el plugin i18n configurado para el locale correspondiente:

- `examples/script-ar`: árabe, locale `ar`.
- `examples/script-hi`: devanagari, locale `hi`.
- `examples/script-th`: tailandés, locale `th`.

Cada uno se instaló en el emulador Android 15 (API 35) y se capturó la
lista y el formulario.

## Resultado

- Árabe: RTL, título y etiquetas alineados a la derecha.
- Hindi y tailandés: LTR.
- Glifos renderizados sin recortes en lista y formulario.
- `ScriptTypography.kt` generado aplica 1.8x de altura de línea para
  árabe y tailandés, y 1.7x para devanagari.

## Límite

Las cadenas son fuente, no traducciones. La procedencia TMF es `source`.
La prueba ejercita el renderizado de glifos y la selección de métricas,
no la calidad de la traducción ni la retención de foco al cambiar locale.
