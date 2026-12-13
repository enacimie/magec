[Artefacto interno de simulacro. La ronda de revision a la que responde este documento fue generada por IA como ejercicio de endurecimiento del paper; no existe un revisor real detras. Su valor es el auditoria de reivindicaciones que provoco, no su envio. Nota de estado: escrito antes de la tercera ronda de ajustes, la dimension RQ4 y los ensayos de autoria autonoma (2026-12-13), por lo que partes de su contenido quedaron desactualizadas; ver RESULTS.md y los ultimos commits del paper.]

# Respuesta al Revisor 2 (segunda ronda)

**Manuscrito:** Accessibility-by-Construction: A Declarative Framework for Generating Mobile Applications with WCAG-Aligned Structural Guarantees and Linguistic Infrastructure

**Fecha:** 12/12/2026

**Decisión editorial:** revisión menor condicionada.

## C1. Evidencia del baseline

La comparación con el baseline se ha retirado. Los volcados por pantalla no están en el PC local, ni en el PC remoto, ni en `/run/media/enacimie/datos`; las 10 aplicaciones no están instaladas, no hay APKs y no hay una cuenta de Play Store con la que reinstalarlas. No se han inventado datos ni se ha presentado la tabla agregada como si fuera auditable.

El resumen, la introducción, los resultados, la tabla del baseline y la conclusión ya no contienen el 35 %, el 7/20 ni Fisher. RQ2 pasa a preguntar qué aporta la auditoría experiencial frente a las comprobaciones estructurales. El artículo queda como estudio de caso de ingeniería con cuatro aplicaciones y 18 pantallas, y toda la evidencia que se conserva está en el repositorio.

## C2. Restos de sobreafirmación

- El título ya no dice "WCAG-Conformant" ni "Linguistically Universal".
- La contribución (1) aplica el subconjunto estructural definido en la Sección 4.3, no "WCAG 2.2 AAA" en bloque.
- La contribución (2) atribuye el marco de necesidades funcionales a los autores en [3], no al W3C.
- Los objetivos de la Sección 3 se alinean con esa formulación.
- El resumen dice "7:1 contrast ratios verified on the light theme" y "guarantees for the generated core surfaces".
- La antigua tabla del baseline desaparece. Las tablas 7 y 8 son el ledger de la Capa 4 y las ejecuciones del instrumento.
- El Apéndice C aclara que la salida es del tema claro y cubre cinco pares texto/fondo, no la aplicación completa.

## C3. Taxonomía de validación

La sección se llama "Validation Architecture". El texto distingue:

- tres comprobaciones estructurales deterministas: árbol de accesibilidad, código estático y contraste;
- una evaluación exploratoria con VLM, que no entra en el veredicto;
- una auditoría experiencial con el Blind Auditor.

La Figura 3 se regeneró: el VLM y la auditoría tienen salidas separadas y no alimentan el veredicto de conformidad.

## C4. Capa 4

- La Tabla 7 lista los ocho reportes con SC, campaña y estado. Los ocho reportes se reducen a cuatro defectos distintos: notificación sin nombre, cierre de teclado sin anuncio, scroll sin anuncio y guardado sin confirmación.
- Solo el guardado sigue abierto. Se reprodujo en la corrida de emulador del 12/12. El teclado y el scroll no se reprodujeron tras la corrección del formateador y se tratan como probables artefactos. La notificación sin nombre no se re-probó.
- La Tabla 8 consolida tarea, dispositivo, pasos, tiempo y reportes.
- La sesión de fiabilidad era solo de navegación; no valida los hallazgos de creación.
- Se retira la afirmación de que el orden del arnés es el mismo que el de TalkBack. No se comparó.
- Se declara que el arnés hace scroll programático porque TalkBack 17 no reconoce gestos sintéticos de dos dedos.

## C5. Tipografía por grafía

Se añadieron tres fixtures monolingües con cadenas fuente en árabe, devanagari y tailandés. Cada uno se instaló en el emulador Android 15 y se capturó la lista y el formulario:

- árabe: RTL, sin recortes;
- hindi y tailandés: LTR, sin recortes;
- `ScriptTypography` aplica 1.8x de altura de línea para árabe y tailandés, y 1.7x para devanagari.

La evidencia está en `paper/evaluation/device-validation/script-rendering/` y los fixtures en `examples/script-ar`, `examples/script-hi` y `examples/script-th`.

LF3 no se pudo verificar: el cambio de locale recrea la actividad y la retención de foco no se midió. La Tabla 4 se corrigió para no afirmar lo contrario.

## C6. Superficies no generadas

- Los plugins usan 87 literales Kotlin (`Text("...")`), no `strings.xml`.
- Las mini-apps usan etiquetas del paquete, renderizadas por el anfitrión.
- Ninguna de las dos superficies entra en el TMF.
- La invariante de cero cadenas se aplica a la UI generada, no a plugins ni mini-apps.
- La nota de la Tabla 2 y la Sección 4.5 lo dicen explícitamente.

## Trabajo pendiente

La auditoría independiente con ATF o Accessibility Scanner, la publicación del DOI y del repositorio, una aplicación externa y un estudio con usuarios de lector de pantalla no se han ejecutado. Se enuncian una vez en Threats to Validity y no se presentan como resultados.

## Valoración

El artículo ya no promete conformidad WCAG plena ni universalidad lingüística. Describe un subconjunto estructural, un pipeline de validación con perímetro explícito, un ledger de defectos abiertos y una prueba de renderizado de grafías. Las afirmaciones que quedan están respaldadas por artefactos del repositorio o por ejecuciones reproducibles en el emulador.
