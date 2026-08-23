# Protocolo de Evaluación VLM (Capa 2) — Riguroso y Reproducible

Estado: **diseño** (la ejecución requiere capturas y llamadas al VLM).
Ámbito: paper Magec (HCI). Complementa a `validation/vlm_analyze.sh`.

La Capa 2 (evaluación con modelos visión-lenguaje, VLM) es **probabilística**.
Para que sea publicable debe reportarse con una rúbrica fija, salida
estructurada y **fiabilidad** (consistencia entre ejecuciones y entre modelos).
No es una capa autoritativa: triangula con la Capa 1 (determinista) y la Capa 4
(experiencial).

---

## 1. Objetivo

Medir la calidad de accesibilidad *visual* de las pantallas (generadas y
baseline) con un VLM, de forma **estructurada, repetible y con fiabilidad
cuantificada**, y triangular el resultado con el análisis estructural (Capa 1).

## 2. Diseño experimental

| Variable | Valor fijo |
|----------|-----------|
| Modelo primario | `alibaba/qwen3.7-plus` (u otro, declarar versión exacta) |
| Modelo secundario (fiabilidad) | un VLM de otra familia (p. ej. `google/gemini-*` o `openai/gpt-*`) |
| Temperatura | `0` (máxima determinación) |
| Formato de salida | JSON estricto (esquema §5) |
| Entrada | captura PNG (misma resolución/escala) + árbol de accesibilidad opcional |
| Repeticiones por captura (mismo modelo) | `k = 3` |
| Idioma del prompt | inglés (fijo, §4) |

Todas las capturas se toman con el mismo dispositivo/emulador, misma densidad,
modo claro y modo oscuro, y en los mismos estados (vacío, con datos, error).

## 3. Rúbrica estructurada

Cada criterio se puntúa **0–3**: `0` fallo grave · `1` fallo · `2` cumple con
peros · `3` cumple plenamente. Cada criterio se ancla a un SC de WCAG 2.2.

| ID | Criterio | SC WCAG | Definición operacional |
|----|----------|---------|------------------------|
| C1 | Contraste de texto | 1.4.3 / 1.4.6 | Texto legible frente a su fondo (≥4.5:1 normal, ≥3:1 grande; AAA 7:1) |
| C2 | Tamaño de objetivo táctil | 2.5.8 | Controles con área aparente ≥48×48 dp y separación suficiente |
| C3 | Jerarquía y foco | 2.4.7 / 2.4.10 | Foco visible y jerarquía visual clara (títulos, secciones) |
| C4 | Legibilidad del texto | 1.4.4 | Tamaños de fuente adecuados, sin truncamiento ni reescalado forzado |
| C5 | Claridad y etiquetado de iconos | 1.1.1 / 4.1.2 | Iconos reconocibles; los que carecen de texto tienen etiqueta deducible |
| C6 | Estructura para lector de pantalla | 4.1.1 / 1.3.1 | Distribución que no rompe el orden de lectura ni agrupa mal elementos |
| C7 | Visibilidad de estados/error | 4.1.3 / 3.3.1 | Estados (carga, vacío, error) claramente perceptibles |
| C8 | Espaciado y alineación | 1.4.10 | Rejilla consistente, sin solapes ni elementos apiñados |

**Puntuación por pantalla:** media de C1–C8 (0–3) y veredicto
`pass` si media ≥ 2.5 **y** ningún criterio crítico (C1, C2, C5, C7) es 0.

## 4. Plantilla de prompt (fija)

```
You are an accessibility expert auditor. Evaluate this Android screenshot for
WCAG 2.2 conformance using ONLY the rubric below. Do not invent criteria.

Rubric (score each 0-3; 0 severe fail, 1 fail, 2 pass with minor issues, 3 full pass):
- C1 Text contrast (1.4.3/1.4.6)
- C2 Touch target size (2.5.8)
- C3 Hierarchy and focus visibility (2.4.7/2.4.10)
- C4 Text readability (1.4.4)
- C5 Icon clarity and labeling (1.1.1/4.1.2)
- C6 Screen-reader structure (4.1.1/1.3.1)
- C7 State/error visibility (4.1.3/3.3.1)
- C8 Spacing and alignment (1.4.10)
{TREE_CONTEXT}
Respond ONLY with valid JSON matching this schema:
{ "screen": str, "scores": {"C1": int, ..., "C8": int},
  "mean_score": float, "pass": bool,
  "findings": [{"criterion": "C#", "wcag": str, "severity": "error|warning|info",
                "description": str, "location": str, "suggestion": str}],
  "positive_observations": [str], "confidence": "low|medium|high" }
```

## 5. Esquema de salida

JSON estricto (§4). Se valida con un esquema JSON-Schema; las respuestas que no
parsean se reintentan una vez y, si persisten, se registran como `parse_error`
(excluidas del acuerdo, reportadas aparte).

## 6. Muestreo

- **Generadas:** las 18 pantallas de las 4 apps × {claro, oscuro} × {vacío,
  con datos} donde aplique.
- **Baseline:** las 20 pantallas de las 10 apps (mismas condiciones).
- Cada captura se evalúa `k = 3` veces con el modelo primario y 1 vez con el
  secundario.

## 7. Fiabilidad

- **Inter-ejecución (intra-modelo):** acuerdo de las `k` repeticiones del
  modelo primario. Métricas: porcentaje de acuerdo en `pass`/`fail`, y
  α de Krippendorff (o ICC) sobre las puntuaciones C1–C8.
- **Inter-modelo:** acuerdo primario vs secundario en `pass`/`fail` con
  κ de Cohen (o acuerdo % con IC). Se reporta la discrepancia y se inspeccionan
  los casos discordantes.
- **Umbral de reporte:** se declara la fiabilidad obtenida; si κ < 0.40 se
  interpreta la Capa 2 como orientativa y se pondera en consecuencia.

## 8. Agregación y triangulación

- Por pantalla: veredicto VLM (pass/fail) + puntuación media.
- Por app y por conjunto (generadas vs baseline): tasa de pass VLM.
- **Triangulación:** matriz Capa 1 (estructural) × Capa 2 (VLM). Se reportan
  concordancias y, sobre todo, las divergencias (p. ej. Capa 1 pass pero VLM
  detecta un problema visual), que motivan la Capa 4.

## 9. Sesgo y alucinación (mitigaciones)

- Temperatura 0 y prompt fijo reducen varianza.
- La rúbrica anclada a SC reduce criterios inventados.
- El campo `confidence` permite filtrar/ponderar respuestas dudosas.
- El VLM **no** decide conformidad por sí solo: la afirmación de conformidad es
  de la Capa 1 (determinista); la Capa 2 es evidencia visual complementaria.

## 10. Limitaciones a declarar

- Los VLM no miden contraste real (píxeles) con precisión de luminancia; pueden
  sobre/subestimar. Por eso la Capa 1 mide contraste de forma determinista.
- Resultados dependientes del modelo y su versión; se declara la versión exacta.
- Muestra pequeña de pantallas; los resultados VLM se presentan como
  cualitativos/cuantitativos-descriptivos, no como test de hipótesis principal.

## 11. Entregables

- `vlm_results/<app>/<screen>_<mode>_<run>.json` (salidas crudas).
- `vlm_results/reliability.json` (acuerdos inter-ejecución e inter-modelo).
- Tabla en el paper: puntuaciones medias por conjunto + fiabilidad (κ/α) +
  matriz de triangulación Capa 1 × Capa 2.
