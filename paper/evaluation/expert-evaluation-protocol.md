# Protocolo de Evaluación Experta (Fase 2)

> Evaluación con expertos en accesibilidad como evidencia humana "suelo"
> (más factible que un user study y suficiente como ancla si la Fase 3 se complica).
> Listo para anexar a la solicitud del Comité de Ética de la ULL.
>
> **Variante piloto (N = 2):** existe un paquete listo para ejecutar con 2
> expertos en [`expert-evaluation/`](./expert-evaluation/README.md). Con N = 2
> el estudio es **formativo/descriptivo**: se mide fiabilidad inter-evaluador
> (κ de Cohen para pass/fail de WCAG, ICC(3,1) para Likert) y se reportan
> descriptivas por condición, **sin** tests de hipótesis (n insuficiente). La
> fiabilidad con 2 evaluadores se interpreta con κ de Cohen (no Krippendorff's α,
> más indicado para ≥3). El objetivo del piloto es anclar la evidencia humana y
> justificar/refinar una evaluación experta completa (N = 3–5).

## 1. Objetivo y preguntas de investigación

Determinar si expertos en accesibilidad perciben las apps generadas por Magec como más
conformes y usables que apps convencionales, y triangular con los resultados automáticos (Capa 1).

- **RQ-E1:** ¿Puntúan los expertos las apps generadas como más conformes con WCAG 2.2 que las apps baseline?
- **RQ-E2:** ¿Qué problemas de accesibilidad identifican los expertos que el análisis automático NO detecta?
  (brecha entre conformidad estructural y calidad experiencial).
- **RQ-E3:** ¿Cuál es la fiabilidad inter-evaluador entre expertos?

## 2. Diseño

- Comparativo, **within-subjects contrabalanceado**: cada experto evalúa apps generadas Y baseline,
  en orden contrabalanceado (mitad empieza por generadas, mitad por baseline) para controlar efecto de orden.
- Método: **heuristic evaluation** (Nielsen) + **revisión de conformidad WCAG 2.2** (A/AA/AAA) + think-aloud.
- Ciego respecto al origen: las apps se presentan como "App A / App B" sin revelar si es generada o de la tienda
  (single-blind para el experto).

## 3. Participantes

- **N = 3–5 expertos** (Nielsen: 3–5 detectan la mayoría de problemas en heuristic evaluation).
- Criterios de inclusión:
  - Experiencia demostrable con WCAG 2.2 (auditorías, formación o certificación p. ej. IAAP WAS/CPACC).
  - Experiencia en accesibilidad móvil (Android/TalkBack).
  - ≥2 años de experiencia profesional o académica en accesibilidad.
- Reclutamiento: redes profesionales, asociaciones de accesibilidad, IAAP, contactos universitarios.
- Incentivo: reconocimiento en agradecimientos / compensación según normativa ULL.

## 4. Materiales

- **Estímulos:** pantallas representativas de las 4 apps generadas (Booking, Inventory, Expenses, TaskFlow)
  + pantallas equivalentes de apps baseline emparejadas por dominio (p. ej. TaskFlow vs Todoist/Tasks).
  Presentadas en dispositivo físico con TalkBack disponible.
- **Instrumentos:**
  - Checklist WCAG 2.2 (criterios de éxito A/AA/AAA) con juicio conforme/no-conforme/N-A + evidencia.
  - Cuestionario de heurísticas de accesibilidad (escala Likert 1–5 por dimensión: navegabilidad,
    legibilidad, contraste, semántica/etiquetado, retroalimentación, tolerancia a errores).
  - Formulario de problemas libres (descripción + severidad 0–4 tipo Nielsen).
  - Escala de usabilidad percibida (SUS adaptado o System Usability Scale).
- **Guion think-aloud** estandarizado.

## 5. Procedimiento

1. Bienvenida, consentimiento informado, briefing del protocolo (sin revelar hipótesis ni origen de apps).
2. Sesión de familiarización con el dispositivo/TalkBack (5 min).
3. Evaluación de cada app (orden contrabalanceado):
   a. Revisión WCAG 2.2 con checklist.
   b. Evaluación heurística con think-aloud.
   c. Registro de problemas + severidad.
   d. Cuestionario Likert + SUS.
4. Entrevista breve final (10 min): impresiones globales, diferencias percibidas entre apps.
5. Debriefing: se revela el origen de las apps y se recoge feedback sobre el estudio.
- Duración estimada: 60–90 min por experto.

## 6. Medidas

- **Cuantitativas:**
  - Nº de violaciones WCAG por app (generada vs baseline) y por nivel (A/AA/AAA).
  - Nº y severidad de problemas heurísticos.
  - Puntuaciones Likert por dimensión; puntuación SUS.
- **Cualitativas:** temas recurrentes de los comentarios think-aloud y entrevista.
- **Fiabilidad:** fiabilidad inter-evaluador (Krippendorff's α para las valoraciones; Cohen's κ para
  conforme/no-conforme de WCAG). Objetivo: α ≥ 0.667 (aceptable), ideal ≥ 0.80.

## 7. Plan de análisis

- **RQ-E1:** comparación generadas vs baseline. Si normalidad y N lo permiten, test paramétrico
  (t pareado / ANOVA); si no, Wilcoxon / Friedman. Reportar effect size (d de Cohen / r) e IC 95%.
- **RQ-E2:** análisis temático de los problemas cualitativos; clasificar en "detectables automáticamente"
  vs "solo detectables por humanos" → cuantifica la brecha estructural-vs-experiencial.
- **RQ-E3:** Krippendorff's α / Cohen's κ sobre las valoraciones de los expertos.
- Triangulación: contrastar hallazgos expertos con los resultados de la Capa 1 (árbol de accesibilidad).

## 8. Ética

- Aprobación del Comité de Ética de la ULL **antes** de reclutar.
- Consentimiento informado escrito; datos anonimizados; almacenamiento seguro (RGPD).
- Participación voluntaria, derecho a retirada sin consecuencia.
- No se recogen datos sensibles más allá de la competencia profesional.

## 9. Entregables para el paper

- Sección "Expert Evaluation": diseño, participantes, fiabilidad inter-evaluador, resultados
  cuantitativos (generadas vs baseline) y cualitativos (brecha estructural-vs-experiencial).
- Tabla de fiabilidad (α/κ) y tabla comparativa de violaciones.

## 10. Cronograma orientativo

| Semana | Hito |
|--------|------|
| 1 | Solicitud de ética + finalización de instrumentos |
| 2–4 | Aprobación ética + reclutamiento |
| 5–7 | Sesiones con expertos |
| 8–9 | Análisis (cuantitativo + temático + fiabilidad) |
| 10 | Redacción de la sección |
