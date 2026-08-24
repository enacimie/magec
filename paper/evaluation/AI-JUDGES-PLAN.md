# Plan B2+M2 fusionado — Validación con panel de jueces IA (zero-human-first)

**Principio:** todo el anclaje se hace entre IAs y el analizador determinista; humano solo como escalón final de excepción.

## 1. Rediseño del anclaje (por qué funciona sin humanos)
La Capa 1 es **determinista** (script sobre árbol de accesibilidad): para las propiedades estructurales (cobertura content-desc, targets ≥48dp, focabilidad) ella ES el ground-truth — un VLM que discrepe con la Capa 1 sobre "falta alt-text" está objetivamente equivocado. Los VLM aportan valor en lo *visual/contextual* (contraste percibido, jerarquía visual, claridad de iconos). Por tanto:
- **Ancla estructural:** Capa 1 (determinista, sin varianza)
- **Panel visual:** ≥3 VLM independientes, rúbrica idéntica, salida JSON estructurada
- **Acuerdo:** matriz κ par-a-par entre jueces + % consenso mayoritario vs Capa 1
- **Humano solo si:** algún ítem con desacuerdo total entre jueces Y fuera del alcance de Capa 1 → lote único de revisión (se estima <10% de ítems)

## 2. Panel de jueces (verificado disponible hoy)
| Juez | Ruta | Notas |
|---|---|---|
| deepseek-v4-flash-vision-exp | opencode-go/, openrouter/, API directa | salido esta semana |
| gemini-3-flash-preview | openrouter/google/ | |
| gemini-3.7-flash | CLI `agy` (instalado) | ruta antigravity |
| qwen3-vl-235b-a22b | alibaba/ via zen | peso grande, buen juez |
| ~~ernie-4.5-vl~~ | openrouter | RESERVA: requiere crédito OpenRouter (sin :free) |

Verificación de coste (2026-08-24): solo son gratis las rutas propias de opencode (`opencode-go/`, `alibaba/`) y agy; nada con prefijo `openrouter/` tiene sufijo `:free` entre los modelos vision.

Mínimo viable (coste $0): DeepSeek (zen) + Qwen3-VL (zen) + Gemini 3.7 (agy) — tres linajes distintos (DeepSeek + Gemini + Qwen) → diversidad real de sesgos de entrenamiento.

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
- F1 (hoy): runner `vlm_panel.py` + prompt/rúbrica versionada en apéndice
- F2: correr los 3 jueces núcleo sobre las 15 capturas (~45 llamadas)
- F3: análisis κ + tabla LaTeX autogenerada
- F4: decidir escalada humana según % desacuerdo; si <10% → lote único opcional
- F5: reescribir §VLM EN+ES + commit

## Riesgo conocido
Rate-limits en rutas free → mitigación ya existente (backoff) + rotar rutas equivalentes (deepseek tiene 3 rutas).
