# Roadmap — Paper Q1 (HCI; revista por decidir): Magec

Objetivo: llevar el paper a nivel Q1 cerrando las carencias detectadas. Se intenta todo; lo que no
cuaje se documenta como limitación.

> **Nota (track de ingeniería):** la calidad del sistema tiene roadmap propio y
> vivo en [`docs/ENGINEERING-ROADMAP.md`](../docs/ENGINEERING-ROADMAP.md),
> bajo política **cero stubs/mocks/placeholders**. Los hallazgos de la auditoría
> que afectan a afirmaciones de este paper están replicados como ítems en la
> Fase 0 de abajo (reglas SEL, tabla por tipo de pantalla, cifra de APK,
> contrato agent-ready).

> **Nota (revista objetivo, decidida 2026-12-14):** este roadmap es para el paper de **Magec**.
> Venue elegido: **ACM TACCESS** (JCR Q2, JIF 3.6, ESCI). Coste APC 0 porque la ULL figura en la
> lista oficial de participantes de ACM Open (ACM es OA total desde 2026 y la exención depende del
> instituto de la autora de contacto; firman Eduardo y Carina, ambas ULL). Descartes por ocupacion
> de canal: UAIS (paper LangDOM en revision) e IJHCS (otro paper en revision). Plan B si rechazan:
> EMSE (Springer, Q1-Q2, convenio CRUE) o Behaviour & IT (T&F, ~Q2, via suscripcion). Caveat a
> confirmar con la comision de evaluacion local: TACCESS esta en ESCI, no SCIE.
> Formato ACM HECHO (2026-12-14): manuscrito EN+ES migrado de `sn-jnl` a
> `acmart` (opcion manuscript+nonacm; dos autores de correspondencia; CCS
> verificados contra el taxonomia oficial ACM). Zenodo re-publicado con DOI
> nuevo (10.5281/zenodo.25203223, 2026-12-14) y volcado al paper EN+ES. Repo
> limpio publicado: https://github.com/enacimie/magec (2026-12-14).

Leyenda: `[ ]` pendiente · `[~]` en progreso · `[x]` hecho · `(yo)` ejecutable por el agente · `(personas)` requiere humanos

---

## Estado (2026-12-11) — HANDOFF

**Track de ingeniería: CERRADO.** `reports/COMPLETE-TOOL-2026-12.md` quedó 44/44 (T1–T28 + P1–P15):
herramienta completa, 0 stubs, todo commiteado con tests + E2E a APK. Hoy además: paper
actualizado a la herramienta real (T14) y la verificación de claims produjo fixes reales
(`validation/static_conformance.py` = Capa 3 archivada y cableada a `validate.sh`; 17 textos
hardcodeados y varios botones <48dp eliminados de raíz con `Action.buttonLabel()` canónico).
Materiales vivos: `examples/toolcheck` (lista de comprobación en dispositivo),
`examples/miniapps/dibujo-ia` + `examples/miniapps/host-wizard` (mini-apps),
`reports/ai2/AI2-inventory.md` (paridad AI2), `reports/PUNTAL-COVERAGE.md`.

**Qué sigue para la sumisión, en orden de dependencia:**
1. (yo, requiere hardware/emulador) Pase en dispositivo: `examples/toolcheck` con TalkBack
   (último ⬜ de la auditoría 2026-10), capa 4 sobre `examples/puntal` (réplica AI2), y
   capturas para el panel VLM (Fase 1, `paper/evaluation/vlm_panel.py`).
2. (personas, cuellos de botella) Ética ULL + reclutamiento (semana 1; sigue ⬜), 2º experto
   en `paper/evaluation/expert-evaluation/data-collection.csv` (hoy solo E1), κ de doble
   codificación del baseline (B2 de REVIEW-Q1).
3. (personas) Cita ref27 resuelta: Campbell y Fiske, verificada.
4. (personas, seguridad) Rotar las claves del `.aia` de Puntal (OpenAI + service-account
   Google embebidas en el paquete original; fuera de este repo pero expuestas si se publica).
5. (yo, sin depender de lo anterior) Fase 1: ampliar baseline 40–60 pantallas, pulido de
   figuras, compliance de la revista elegida; Fase 5 (comparativa con App Inventor/Thunkable
   sobre la misma app) como reforzamiento opcional fuerte.
6. (hecho 2026-12-14) Snapshot de Zenodo publicado: DOI 10.5281/zenodo.25203223, citado
   en el paper (EN+ES). Repo publico publicado: https://github.com/enacimie/magec.

**Actualización (2026-12-12).** Capa 1 sobre `examples/toolcheck` completada en emulador
(API 35): 47 estados capturados, 44 pantallas del paquete analizadas, 0 errores/0 avisos,
100% de etiquetas (evidencia en `paper/evaluation/device-validation/toolcheck/`). La
barrida destapó y dejó corregidos: required de file/enum/relationList, location nullable,
dropdowns de relación, edición real de un form (ruta /{id} + registro de creación), el
campo de fichero y dos defectos del analizador (paquete ajeno, nodos recortados). Commits:
`e165f2d`, `570c11d`, `a89449f`, `9cf9ad4`, `9ef4f1c`. Sigue: Capa 4 sobre toolcheck y
puntal y los bloqueos de personas (ética/expertos/κ/claves).

**Actualización (2026-12-12, Capa 4).** El Blind Auditor se enlazó en el emulador
(TalkBack 15, API 35) y replicó la auditoría experiencial de TaskFlow: navegación
(17 pasos, 67 s, 0 violaciones) y create de proyecto + tarea (66 pasos, 164 s,
2 × WCAG 4.1.3 por falta de confirmación al guardar), consistente con el dispositivo
físico. El triaje destapó y corrigió un fallo del instrumento con popups de Compose
(`059cafa`). Evidencia en `paper/evaluation/device-validation/blind-auditor-emulator/`.
Capa 4 ya cubre una pantalla de plugin (toolcheck/Voz, con fix de anuncio) además de TaskFlow; siguen el CRUD completo sobre capacidades, las mini-apps y el baseline 40–60.

---

## Camino crítico — lanzar en SEMANA 1 (paralelo a todo)

- [ ] (personas) Solicitar aprobación al Comité de Ética de la ULL (cuello de botella: semanas/meses)
- [ ] (yo) Redactar protocolos, hojas de consentimiento y criterios de reclutamiento
- [ ] (personas) Iniciar reclutamiento: expertos, usuarios de lector de pantalla, hablantes nativos

---

## Fase 0 — Cimientos y quick wins (yo)

- [x] Reformular claims: "100% conformity" → "guaranteed STRUCTURAL conformance" (abstract/intro/conclusion, EN+ES)
- [x] Matizar explícitamente que la conformidad WCAG completa requiere verificación manual de algunos SC
- [x] Fortalecer related work: correctness-by-construction (type systems, design-by-contract), más estudios empíricos de a11y móvil, WCAG 3.0, MDE/codegen
- [x] Paquete de replicabilidad: snapshot publicado en Zenodo (DOI 10.5281/zenodo.25203223) con código, datos, scripts y `REPRODUCE.md`; el repo público queda pendiente.
- [~] Compliance revista objetivo (HCI): verificar guías de autor (límite palabras, abstract estructurado —ya hecho—, declaraciones)
- [ ] Pulido de figuras (estética de publicación)
- [x] (ingeniería) Alinear docs/código que sostienen afirmaciones: ~~reglas SEL son stubs (F1)~~ (F1 implementado: `rules:` evalúa de verdad), ~~relation≠dropdown~~ (dropdown accesible real desde la tanda T), ~~enum darkMode~~ (espejado en guía/schema) -> cerrado en `reports/COMPLETE-TOOL-2026-12.md`
- [x] (ingeniería) Medir APK **release+R8** y actualizar cifra: 2,3 MB tras R8 (2,1 MB iconos core) — medido en la campaña Motorola y ya reflejado en §Setup (EN+ES)
- [x] (ingeniería) Normalizar hex en colors.xml: `normalizeHex` (#RGB→#RRGGBB, alpha, inválido→default; coincide byte a byte con Compose) -> `reports/AUDIT-2026-10-06.md` S

## Fase 1 — Reforzar evaluación automatizada (yo)

- [ ] Ampliar baseline a 40–60 pantallas, muestreo estratificado por categoría y framework
- [x] Estadística: effect size + intervalos de confianza (además de Fisher); reporte por categoría -> paper/evaluation/effect_size_analysis.py (RQ2: diff riesgo 0.35 [0.11,0.57], V Cramér 0.38, h Cohen 1.27, OR 20.6 [1.1,392]; integrado EN+ES)
- [ ] Protocolo VLM riguroso: rúbrica estructurada + fiabilidad inter-ejecución / segundo modelo
- [ ] Triangulación: Accessibility Scanner / Espresso Checks como capa extra

## Fase 1.5 — Validación experiencial simulada: Blind Auditor (yo; Capa 4)

- [x] Instrumento Blind Auditor (validation/blind-auditor): agente LLM que conduce TalkBack en dispositivo real, solo con lo que oye (anti-atajo)
- [x] Navegación por granularidad (encabezados/controles/listas) sobre acciones públicas de accesibilidad, réplica del Reading Control de TalkBack
- [x] Activación fiable (ACTION_CLICK sobre el nodo enfocado) + entrada de texto (ACTION_SET_TEXT)
- [x] Anuncio de cambio de pantalla por construcción (codegen: announceForAccessibility por destino) — resuelve WCAG 4.1.3
- [x] Integrado en el paper como Capa 4 (EN+ES) + figura de validación actualizada
- [x] Validación preliminar en dispositivo: tarea `navigate` completada (task_completed=true)
- [x] Tarea `create` COMPLETA en dispositivo: Project + Task con relación, task_completed=true (64 pasos, 923 s), verificado en Room
- [x] Fixes que afloró la Capa 4 y se resolvieron por construcción/instrumento: barra inferior oculta en rutas no-pestaña (WCAG 2.4.3, codegen), scroll programático ACTION_SCROLL_FORWARD (TalkBack 17 no reconoce el gesto de 2 dedos), fallback de proximidad en navegación, extracción del texto recorrido, receta de enlace (restricted settings, Android 13+), botón flotante de accesibilidad fuera
- [x] Granularidad de texto (TEXT_NEXT/PREV) validada: la acción pública se ejecuta; documentada limitación de captura (Compose no puebla event.getText())
- [x] Segunda campaña de instrumento (dispositivo Motorola) ✅ documentada en el paper: release R8 sin crashes, wizard E2E con Room, ciclo detección→fix→re-verificación de 2 violaciones WCAG (stats del dashboard), aserciones de identidad + echo-suppression en el pipeline
- [x] Revisión profunda lente JCR/Q1 completada → `paper/REVIEW-Q1.md` (3 bloqueadores: clustering estadístico, selección baseline, validez simulación) + material de instrumento separado en `paper/TECHNICAL-REPORT.md` ✅
- [ ] Estudio comparativo CRUD completo (generadas vs baseline): task completion, pasos y violaciones detectadas por interacción
- [ ] Completar tareas `read`/`update`/`delete` con el Blind Auditor

## Fase 2 — Evaluación con expertos (personas; yo diseño+analizo)

- [x] (yo) Protocolo de heuristic evaluation comparativa (generadas vs baseline) sobre WCAG 2.2 -> paper/evaluation/expert-evaluation-protocol.md
- [ ] Reclutar 3–5 expertos en accesibilidad
- [ ] Fiabilidad inter-evaluador (Krippendorff's α / Cohen's κ) + análisis cualitativo
- [ ] Sección "Expert evaluation" en el paper

## Fase 3 — User study con lectores de pantalla (personas; yo diseño+analizo)

- [x] (yo) Diseño: tareas comparativas con TalkBack (éxito, tiempo, errores, SUS, cualitativo) -> paper/evaluation/user-study-protocol.md
- [ ] Reclutamiento usuarios de lector de pantalla (estrategias: ONCE/asociaciones, listas, redes)
- [ ] Ejecución + análisis
- [ ] Plan B si no hay N suficiente: estudio formativo pequeño o fusionar con Fase 2; documentar como limitación
- [ ] Sección "User study" (o limitación justificada)

## Fase 4 — Validación lingüística RQ3 (personas nativas; yo diseño+analizo)

- [ ] Generar traducciones a lenguas de plural complejo (ar/pl/ru) y grafías no latinas (ar/hi/th/zh)
- [ ] Validación con hablantes nativos de traducciones + tipografía adaptativa
- [ ] Evaluación empírica de LF1–LF10 (no solo completitud de metadatos)

## Fase 5 — Comparación con otras herramientas (opcional, yo)

- [ ] App equivalente en App Inventor / Thunkable / Flutter + mismo pipeline
- [ ] Tabla comparativa de resultados de accesibilidad

## Fase 6 — Síntesis y envío (yo + coautores)

- [ ] Integrar resultados (Fases 1–5) en tablas/figuras
- [ ] Reescribir Discussion (implicaciones + limitaciones actualizadas)
- [ ] Ciclo de revisión interna con coautores
- [ ] Enviar a **ACM TACCESS** (decidido 2026-12-14, ver nota de venue arriba). Repo limpio y Zenodo ya publicados (https://github.com/enacimie/magec; DOI 10.5281/zenodo.25203223 volcado al paper; plantilla acmart hecha 2026-12-14)

---

## Viabilidad

- **Sin depender de nadie (ya):** Fases 0 y 1.
- **Suelo mínimo para sumisión fuerte:** Fases 0 + 1 + 2 (expertos).
- **Versión completa/competitiva:** + Fases 3 y 4 (usuarios + nativos).
- **Riesgo único real:** reclutamiento de usuarios de lector de pantalla y nativos en verano
  → ética y reclutamiento en semana 1; Fase 2 (expertos) como ancla si 3/4 se complican.
