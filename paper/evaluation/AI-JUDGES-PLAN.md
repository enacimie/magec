# Plan B2+M2 fusionado — Validación con panel de jueces IA (zero-human-first)

**Estado:** ⏸️ PAUSADO — F1 completado, F2-F5 pendientes (bloqueado por capturas).
**Última actualización:** 2026-10-04

**Principio:** todo el anclaje se hace entre IAs y el analizador determinista; humano solo como escalón final de excepción.

## 1. Rediseño del anclaje (por qué funciona sin humanos)
La Capa 1 es **determinista** (script sobre árbol de accesibilidad): para las propiedades estructurales (cobertura content-desc, targets ≥48dp, focabilidad) ella ES el ground-truth — un VLM que discrepe con la Capa 1 sobre "falta alt-text" está objetivamente equivocado. Los VLM aportan valor en lo *visual/contextual* (contraste percibido, jerarquía visual, claridad de iconos). Por tanto:
- **Ancla estructural:** Capa 1 (determinista, sin varianza)
- **Panel visual:** ≥3 VLM independientes, rúbrica idéntica, salida JSON estructurada
- **Acuerdo:** matriz κ par-a-par entre jueces + % consenso mayoritario vs Capa 1
- **Humano solo si:** algún ítem con desacuerdo total entre jueces Y fuera del alcance de Capa 1 → lote único de revisión (se estima <10% de ítems)

## 2. Panel de jueces ($0 verificado con --verbose)
| Juez | Ruta | Coste | Imagen |
|---|---|---|---|
| gemini-3.7-flash | CLI `agy` (cuota universidad) | 0 | sí |
| mimo-v2.5-free | opencode/ zen | 0 | ✅ attachment:true |
| muse-spark-1.2-contributor-free | opencode/ zen | 0 | ✅ attachment:true |

Reservas gratis: gemma-4-31b-it:free, nemotron-3-nano-omni:free, inkling:free (OpenRouter :free, requiere cuenta sin crédito).
Verificado con `opencode models --verbose`: coste input/output=0 y capabilities.attachment=true.
Excluido por parentesco: x-preview-f-free/ox-alpha (misma familia que el asistente que escribió parte del código).
Nota: deepseek-v4-flash-vision-exp y qwen3-vl NO son gratis en zen (coste por token).

## 3. Muestra estratificada (15 pantallas)
- 6 generadas (Booking×1, Inventory×1, Expenses×2, TaskFlow×2 — incluye dashboard con stats)
- 5 baseline FAIL (AliExpress, Wallet, Money Manager Free, Shopify, SmartQuickSettings)
- 4 baseline PASS (Todoist, Discord, Money Manager Ex, AppLock)

## 4. Protocolo por juez
1. Prompt idéntico (rúbrica WCAG visual: contraste, tamaño texto, iconografía ambigua, agrupación visual, estados vacíos) → JSON `{screen_id, findings:[{sc, severity, evidence}]}`; temperature=0
2. Capturas ya existentes en artefactos de validación (reutilizar, no re-capturar)
3. Runner nuevo: `evaluation/vlm_panel.py` — itera jueces×pantallas con retry/backoff, guarda un JSON por juez

## 5. Análisis → paper
- Matriz κ 5×5 (o 3×3) + consenso mayoritario
- §Qualitative VLM Assessment reescrita: de "el VLM dice" a "el panel converge/diverge", citando acuerdos con Capa 1
- Frase metodológica: *"human review reserved for unresolved disagreements (<X%)"* con el número real

## 6. Ejecución por fases
- ✅ F1: runner `vlm_panel.py` creado + rúbrica WCAG versionada (v1.0.0)
- ⏸️ F2: correr los 3 jueces núcleo sobre las 15 capturas (~45 llamadas) — **BLOQUEADO**: no hay capturas en el repositorio
- ⏸️ F3: análisis κ + tabla LaTeX autogenerada
- ⏸️ F4: decidir escalada humana según % desacuerdo; si <10% → lote único opcional
- ⏸️ F5: reescribir §VLM EN+ES + commit

## 7. Estado del paper (2026-10-04)

**Completado:**
- Estructura, metodología, resultados deterministas (Capa 1)
- DOI real `10.5281/zenodo.22094200` en Data Availability (EN+ES)
- Figuras, PDFs recompilados (EN 22p / ES 23p)
- Runner `vlm_panel.py` (F1 del panel VLM)

**Pendiente:**
- F2-F5 del panel VLM (bloqueado por falta de capturas de pantalla)
- Cita ref27: paper de Interacción 2026 (requiere datos del usuario)

**Para retomar:**
1. Generar capturas (requiere emulador/dispositivo) o obtenerlas de otra ubicación
2. Proporcionar datos de ref27
3. Ejecutar `python3 paper/evaluation/vlm_panel.py --screenshots <dir>`

## Riesgo conocido
Rate-limits en rutas free → mitigación ya existente (backoff) + rotar rutas equivalentes (deepseek tiene 3 rutas).

## Nota (2026-12-14)
La línea "DOI real `10.5281/zenodo.22094200` en Data Availability (EN+ES)" de la sección anterior
queda desactualizada: ese registro se publicó y se borró el 2026-12-14 (queda como tombstone 410)
pendiente de merge a main y repositorio limpio. El paper no cita ya ningún DOI; citará el que se
asigne al re-publicar, en camera-ready.
