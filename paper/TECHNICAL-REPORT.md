# Magec — Informe Técnico (material de instrumento y validación)

Companion del paper Q1 (`magec-accessibility-construction.tex`). Todo el detalle de ingeniería que no cabe en la revista vive aquí.

## 1. Entorno experimental congelado
| Componente | Versión/Detalle |
|---|---|
| CLI magec | 0.3.0 (shadowJar, digest en huella incremental) |
| AGP / Kotlin / Compose | según build.gradle del generador |
| Dispositivo campaña 1 | Nubia Z2462N, Android 15, TalkBack 17 |
| Dispositivo campaña 2 | Motorola ZY22JBTS9B, Android 15, TalkBack 17 |
| BlindAuditorService | APK debug `validation/blind-auditor/service/`, socket 5005 + port-forward adb |
| Apps de evaluación | 4 generadas (2–9 pantallas); APKs release R8 ~2.3 MB firmadas debug-key |

## 2. Blind Auditor — mecánica del instrumento
- **Anti-shortcut:** el agente LLM solo recibe lo que TalkBack anuncia; sin árbol ni coordenadas.
- **Gestos:** SWIPE_RIGHT/LEFT (foco), ACTIVATE, RC_NEXT (lectura desde arriba), scroll programático `ACTION_SCROLL_FORWARD` (el scroll inyectado de dos dedos no es reconocido por TalkBack 17).
- **Entrada de texto:** `ACTION_SET_TEXT` sobre nodo enfocado.
- **Navegación por granularidad de texto** funciona pero Compose no puebla el texto recorrido en el evento → no transcribible.
- **Endurecimiento post-hallazgos:** (i) lanzamiento explícito del paquete objetivo + aserciones `assert_foreground`/`assert_tree_identity` contra strings.xml (una corrida anterior auditó la pantalla en foreground ajena); (ii) echo-suppression en `_format_temporal_sequence` para ecos TYPE_WINDOW_CONTENT_CHANGED que fabricaban falsas violaciones 4.1.2/1.3.1.

## 3. Campañas en dispositivo
### Campaña 1 (Nubia)
- Navegación por headings/controles confirmada; cambio de pantalla anunciado (sin él, navegación Compose in-Activity silenciosa → 4.1.3).
- Tarea create completa (Project+Task relacionados, persistencia Room): 64 pasos, 923 s.
- Refinamientos surgidos: bottom-nav oculto en rutas de formulario (orden de foco, 2.4.3); scroll programático.
- 8 violaciones interacción detectadas, dominadas por 4.1.3 (teclado silencioso, snackbar no anunciado…).

### Campaña 2 (Motorola) — ciclo detección→fix→re-verificación
- Release R8 2.3 MB instalada sin crashes; wizard 2 pasos E2E con Room.
- El agente proxy detecta 2 defectos reales en stats del dashboard: valor "0" desnudo (4.1.2), etiqueta/valor focos separados (1.3.1).
- Fix codegen: `clearAndSetSemantics` + descripción combinada (+ import faltante detectado porque el build fallaba silencioso y `install -r` re-instalaba APK vieja → comprobar `lastUpdateTime`).
- Re-verificación TalkBack real: `"Total tasks: 0" → "Overdue: 0" → "Completed: 0"`, un foco/una locución/cero ecos.

## 4. Verificación estructural
- `uiautomator dump --compressed` honra mergeDescendants de Compose (el dump normal NO refleja fusión).
- Contraste AAA 7:1 verificado por par foreground/background y sobre píxel renderizado: 976 pares en 84 capturas, mínimo 7.0102:1 (paper/evaluation/device-validation/full-sweep/).
- Cobertura de etiquetas 100% (0 errores) en las 18 pantallas generadas.

## 5. Artefactos y reproducibilidad
- Evidencia cruda: `paper/evaluation/device-validation/` y `paper/evaluation/agent-authoring/` (árboles, capturas, informes y registros por corrida).
- Pipeline completo reproducible: `validation/validate.sh <device> <package> <results>` (etapas 0/8 a 8/8: lanzamiento, TalkBack, dump, screenshot, segunda captura, análisis estructural, análisis estático, contraste y VLM).
- Publicado: el snapshot de Zenodo está archivado bajo DOI 10.5281/zenodo.25203223 (2026-12-14, commit 8355b9d); el DOI 10.5281/zenodo.22094200 fue borrado y no se reutiliza. Repo público publicado: https://github.com/enacimie/magec (historial completo).

## 6. Lecciones de ingeniería (para §Discussion o blog técnico)
1. Los builds pueden fallar en silencio tras cambios de codegen: siempre verificar artefacto+mtime antes de atribuir comportamiento al dispositivo.
2. `install -r Success` puede engañar: usar `lastUpdateTime`.
3. La semántica correcta Compose para compuestos anunciados es `clearAndSetSemantics`, no `mergeDescendants=true` (este último concatena textos hijos a la locución).
4. El auditor automático también necesita auditoría: los eventos crudos del servicio introducían violaciones fabricadas.
