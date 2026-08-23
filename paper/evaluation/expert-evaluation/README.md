# Validación con Expertos — Piloto (N = 2)

Evaluación experta comparativa (apps **generadas por Magec** vs **baseline** de
tienda) como evidencia humana. Este paquete está **listo para entregar a 2
expertos** y ejecutar.

> **Encuadre honesto (N = 2):** dos evaluadores es un **piloto formativo**, por
> debajo de los 3–5 recomendados para heuristic evaluation (Nielsen). Con N = 2:
> - Sí podemos medir **fiabilidad inter-evaluador** (κ de Cohen para pass/fail,
>   acuerdo porcentual, α/ICC para Likert).
> - La comparación generadas-vs-baseline se reporta **descriptivamente**
>   (medias por condición), **no** como test de hipótesis (n insuficiente).
> - Se presenta en el paper como estudio piloto que ancla la evidencia humana y
>   justifica una evaluación experta completa (3–5) como trabajo futuro.

## Índice de archivos

| Archivo | Uso |
|---------|-----|
| `instructions.md` | Briefing y procedimiento para el experto (se le entrega) |
| `evaluation-instrument.md` | Instrumento rellenable: checklist WCAG + heurísticas + SUS + problemas + entrevista |
| `consent-form.md` | Consentimiento informado (RGPD) |
| `stimuli.md` | Estímulos: emparejamiento generada↔baseline y orden contrabalanceado |
| `data-collection.csv` | Plantilla para volcar las valoraciones (una fila por experto×app×ítem) |
| `analyze_expert_evaluation.py` | Análisis: κ de Cohen, acuerdo, descriptivas por condición |

Protocolo completo (diseño, RQs, ética, cronograma):
[`../expert-evaluation-protocol.md`](../expert-evaluation-protocol.md).

## Cómo ejecutar (resumen)

1. **Ética:** aprobación del Comité de Ética ULL antes de reclutar (ver protocolo §8).
2. **Reclutar** 2 expertos (criterios en protocolo §3; IAAP WAS/CPACC, ≥2 años,
   accesibilidad móvil/TalkBack).
3. **Preparar estímulos** (`stimuli.md`): capturas/APKs de las apps generadas y
   baseline emparejadas, etiquetadas solo como "App A / App B" (ciego al origen).
4. **Sesión** (60–90 min) siguiendo `instructions.md`; el experto rellena
   `evaluation-instrument.md` (o se transcribe a `data-collection.csv`).
   Orden contrabalanceado entre expertos.
5. **Análisis:** `python3 analyze_expert_evaluation.py data-collection.csv`.
6. **Reportar** en el paper: fiabilidad (κ/acuerdo) + descriptivas + temas
   cualitativos (brecha estructural-vs-experiencial).

## Emparejamiento recomendado (ver stimuli.md)

| Dominio | Generada (Magec) | Baseline |
|---------|------------------|----------|
| Gestión de proyectos/tareas | TaskFlow | Todoist |
| Finanzas personales | Expenses | Money Manager Free / Wallet |
| Inventario | Inventory | (app de inventario de la muestra) |
| Reservas | Booking | (app de reservas de la muestra) |
