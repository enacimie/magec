# Roadmap — Paper Q1 (HCI; revista por decidir): Magec

Objetivo: llevar el paper a nivel Q1 cerrando las carencias detectadas. Se intenta todo; lo que no
cuaje se documenta como limitación.

> **Nota (revista objetivo):** este roadmap es para el paper de **Magec**. La revista objetivo es de
> ámbito **HCI** (candidatas: TACCESS / IJHCS / TOCHI), a decidir al final. **UAIS es para el paper de
> LangDOM** (accesibilidad lingüística), NO para este.

Leyenda: `[ ]` pendiente · `[~]` en progreso · `[x]` hecho · `(yo)` ejecutable por el agente · `(personas)` requiere humanos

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
- [ ] Paquete de replicabilidad: DOI Zenodo (code + datos baseline + scripts) + enlazar en Data Availability
- [~] Compliance revista objetivo (HCI): verificar guías de autor (límite palabras, abstract estructurado —ya hecho—, declaraciones)
- [ ] Pulido de figuras (estética de publicación)

## Fase 1 — Reforzar evaluación automatizada (yo)

- [ ] Ampliar baseline a 40–60 pantallas, muestreo estratificado por categoría y framework
- [ ] Estadística: effect size + intervalos de confianza (además de Fisher); reporte por categoría
- [ ] Protocolo VLM riguroso: rúbrica estructurada + fiabilidad inter-ejecución / segundo modelo
- [ ] Triangulación: Accessibility Scanner / Espresso Checks como capa extra

## Fase 1.5 — Validación experiencial simulada: Blind Auditor (yo; Capa 4)

- [x] Instrumento Blind Auditor (validation/blind-auditor): agente LLM que conduce TalkBack en dispositivo real, solo con lo que oye (anti-atajo)
- [x] Navegación por granularidad (encabezados/controles/listas) sobre acciones públicas de accesibilidad, réplica del Reading Control de TalkBack
- [x] Activación fiable (ACTION_CLICK sobre el nodo enfocado) + entrada de texto (ACTION_SET_TEXT)
- [x] Anuncio de cambio de pantalla por construcción (codegen: announceForAccessibility por destino) — resuelve WCAG 4.1.3
- [x] Integrado en el paper como Capa 4 (EN+ES) + figura de validación actualizada
- [x] Validación preliminar en dispositivo: tarea `navigate` completada (task_completed=true)
- [ ] Confirmar granularidad de texto (TEXT_NEXT/PREV) con texto real y completar tarea `create` (requiere crear un Project antes)
- [ ] Estudio comparativo CRUD completo (generadas vs baseline): task completion, pasos y violaciones detectadas por interacción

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
- [ ] Enviar a UAIS

---

## Viabilidad

- **Sin depender de nadie (ya):** Fases 0 y 1.
- **Suelo mínimo para sumisión fuerte:** Fases 0 + 1 + 2 (expertos).
- **Versión completa/competitiva:** + Fases 3 y 4 (usuarios + nativos).
- **Riesgo único real:** reclutamiento de usuarios de lector de pantalla y nativos en verano
  → ética y reclutamiento en semana 1; Fase 2 (expertos) como ancla si 3/4 se complican.
