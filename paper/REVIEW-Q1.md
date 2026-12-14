# Revisión profunda del paper — lente revista JCR (objetivo Q1)

**Venue objetivo recomendado:** ACM TACCESS ( Transactions on Accessible Computing) — encaje perfecto temático; alternativa IJHCS / Universal Access in the Information Society (Springer, Q1/Q2) / Behaviour & IT. TOCHI solo si reforzamos mucho la contribución HCI metodológica.

**Veredicto global:** el núcleo es publicable en Q1 (contribución clara: accesibilidad-by-construction + validación de 4 capas + comparación empírica). Pero tal como está tiene **tres bloqueadores de revisión** y varios debilidades mayores que un reviewer experto señalaría en la primera ronda.

---

## BLOQUEADORES (probable desk-reject o reject en R1 si no se corrigen)

### B1. Unidad de análisis y independencia estadística
Fisher exact sobre 18 pantallas generadas vs 20 de baseline trata pantallas como independientes, pero están anidadas en apps (clustering). Un reviewer cuantitativo lo cazará seguro.
- **Fix:** (a) reportar también análisis a nivel app (8 unidades) con test exacto sobre nº de apps con ≥1 violación; (b) idealmente regresión logística mixta con intercepto aleatorio por app (glmer) reportando OR + IC95%; (c) mantener Fisher como descriptivo, no como prueba principal; (d) nota de potencia honesta con n tan pequeño.

### B2. Selección del baseline sin criterios explícitos ni fiabilidad del código
"10 apps de Play/F-Droid" sin criterios de inclusión = sesgo de selección (cherry-picking implícito). ¿Quién codificó las violaciones? ¿Un solo codificador?
- **Fix:** tabla de selección (categoría, popularidad/rango descargas, framework nativo/Flutter/RN, nº pantallas auditadas), criterios formales, procedimiento de muestreo; doble codificación en ≥30% con kappa de Cohen; protocolo de codificación WCAG en apéndice.

### B3. Validez del "usuario ciego simulado" (LLM agent)
La comunidad de accesibilidad es muy sensible a simulaciones de discapacidad. Tal como está redactado en partes suena a reemplazo de usuarios ciegos.
- **Fix:** renombrar narrativa a **"experiential proxy audit"**; citar crítica (p.ej., literatura sobre "disability simulation" y sus límites); declarar explícitamente que NO sustituye estudios con usuarios lectores de pantalla (ya está en abstract, bien); añadir análisis de fiabilidad del agente: variabilidad entre corridas (≥3 repeticiones por tarea), tasa de falsos positivos tras el hardening (echo-suppression), y versión/proveedor del modelo congelado.

---

## MAYORES

### M1. Olor a informe técnico en §Experiential Validation
RC_NEXT, ACTION_SCROLL_FORWARD, quirks de TalkBack 17, dos campañas con dispositivos concretos… eso es material de instrumento, no de paper de revista. **Todo ese detalle va al informe técnico/apéndice** (ver TECHNICAL-REPORT.md); en el paper quedan: hallazgos (violaciones detectadas), ciclo detección→fix→re-verificación resumido en 4–5 líneas, y tasas agregadas.

### M2. Capa VLM sin anclaje humano
¿Qué modelo? ¿Versión? ¿Prompt? ¿Concordancia con juicio humano?
- **Fix:** modelo+fecha congelados, prompts en apéndice, validación humana de una submuestra (≥30%) con % acuerdo, y presentación cualitativa por temas (con ejemplos) en lugar de listas de capturas.

### M3. Related work: falta la genealogía MBUI/low-code
§Declarative UI debe enganchar con model-based UI development histórico (UsiXML, MARIA/Mauve, teresa), generadores low-code comerciales y su accesibilidad, y posicionarse: qué añade Magec frente a esos linajes (garantías AAA verificadas + TMF/WCAG3). Ahora mismo un reviewer de MBUI dirá que no cita 20 años de tradición.

### M4. Reproducibilidad / artifact availability
Sin DOI de artefacto, un Q1 lo pedirá. Zenodo DOI + statement de artifact evaluation + versiones congeladas (CLI, AGP, modelos, TalkBack, dispositivos) en una tabla "Experimental environment". Los scripts ya existen (`paper/evaluation/device-validation/`).

---

## MENORES

- m1. Abstract: "navigable end-to-end by the simulated blind user" → suavizar a "completes CRUD tasks through the experiential audit"; quitar detalle de p-valores del abstract si la venue es HCI (dejar efecto grande h=1.27).
- m2. §Results: añadir tabla maestra pantalla-a-pantalla (apéndice) + forest plot simple; IC95% para proporciones (35% baseline [IC] vs 0% generado [IC]) — con n pequeño los IC anchos son más honestos que p.
- m3. §Threats to Validity: ampliar con (i) clustering, (ii) sesgo selección baseline, (iii) no-determinismo LLM, (iv) validez ecológica de tareas CRUD sintéticas.
- m4. §Educational Applicability se siente fuera de sitio para TACCESS → mover a Discussion como párrafo o recortar.
- m5. Apéndices YAML/tree/contrast: mantener solo TaskFlow YAML; tree excerpt y contrast output → informe técnico.
- m6. Terminología consistente: "guaranteed"/"by construction" solo donde haya verificación mecánica; evitar prometer "AAA conformance" global (decir "structural AAA properties verified by Layers 1–3").
- m7. Figuras: asegurar vectoriales, legibles en B/N, y caption autocontenidas.
- m8. Idioma ES: mantener espejo sincronizado tras cada cambio EN (script de diff de estructura).

## NOTA DE EJECUCIÓN (2026-08-24)
- ✅ **Diversidad de dispositivos ya reivindicada en el paper**: ambas campañas EN/ES ahora declaran Motorola Moto G73 5G + frase explícita de que defectos y fixes no son específicos del stack a11y de un OEM (ZTE/Nubia vs Motorola, misma TalkBack 17). Ojo: misma versión Android 15/API 35 — no afirmar "versiones distintas".
- ✅ B1 parcialmente resuelto: `evaluation/effect_size_analysis.py` ya computa ambos niveles; hallazgo clave para §Results: app-level Fisher p=0.22 NO significativo (n pequeño) pero h=1.57 grande → reformular honestamente como "screen-level inferencial, app-level direccional con efecto grande". El paper ya dice p one-tailed 0.13 vs script less=0.1259 ✓ consistente.

## EJECUCIÓN (2026-08-24, cont.)
- ✅ **B1 cerrado (redacción)**: §Results EN+ES ahora reporta p bilateral 0.009 (+0.006 una cola), justifica el análisis app-level por anidamiento, y reframa el nivel aplicación como "muestra pequeña, no evidencia de ausencia" con h=1.57 y IC Newcombe.
- ✅ **B2 parcial**: criterios de cobertura de flujos + frameworks deliberados + puntero al paquete de replicación añadido en §Baseline EN+ES (pendiente: κ de doble codificación real).
- ✅ **M3 cerrado**: 7 refs MBUI verificadas vía APIs académicas (app `references/` + S2 con reintentos 429) — XIML, UsiXML, MARIA, One Model Many Interfaces, Myers/Hudson/Pausch, Harper&Yesilada, Petrie&Kheir (DOIs exactos) → §Declarative UI EN+ES ahora sitúa Magec en el linaje model-based/IDL. - ✅ **B3 cerrado**: fiabilidad medida — 3/3 tareas `navigate` completadas con DeepSeek-v4-pro por API directa (texto puro), 0 violaciones unánimes, varianza de pasos 5–14 (elección de ruta). Runs 1–9 documentan la saturación previa del endpoint gratuito.

- ✅ **M2 cerrado por escoping (decisión 2026-08-24)**: §VLM EN+ES ahora declara la capa como exploratoria/hypothesis-generating, sin anclaje humano, fuera de los resultados cuantitativos; modelo+prompt en paquete de replicación; panel multi-juez IA ($0: agy-Gemini + MiMo-free + Muse-Spark-free) documentado como trabajo futuro y respuesta preparada para reviewers. Sin remuestreo ni móvil.

- ✅ **M4 cerrado (2026-08-24)**: depósito Zenodo creado con paquete de replicación limpio (1.8 MB: framework + 4 specs + instrumentos + artefactos; escaneo de secretos negativo) → **DOI reservado 10.5281/zenodo.22094200**, citado en §Experimental Setup EN+ES. Publicación pendiente de botón final del autor cuando el paper esté camera-ready.
- 🏁 **Venue cerrado (2026-12-14)**: **ACM TACCESS** (Q2 ESCI, JIF 3.6). Criterios: encaje tematico, APC 0 via ACM Open (ULL es participante; ULL y el resto de convenios CRUE 2025-2028 verificados en libraries.acm.org/acmopen y biblioguias de universidades espanolas), y que UAIS e IJHCS estan ocupadas por los otros dos papers en revision. El titulo de este documento decia "objetivo Q1": se relaja a "JCR Q1-Q3 con coste 0" por decision de la autoría. Plantilla: acmart hecha el 2026-12-14 (EN+ES en espejo).
- ⚠️ **M4 reabierto (2026-12-14)**: el registro se publicó esa mañana (snapshot 31131bc, 4 ficheros verificados) y fue BORRADO por el autor el mismo día: antes de re-publicar hay que hacer merge a `main` y migrar al repositorio limpio (nombre `magec`). El DOI citado era ya el de versión del draft y coincidía con el del paper, pero Zenodo no reutiliza números, así que la re-publicación tendrá DOI nuevo. El paper retira la cita del DOI muerto (EN+ES) y declara "archivo en camera-ready, instantánea a petición".
- ✅ **M4 cerrado de nuevo (2026-12-14)**: snapshot del commit `8355b9d` publicado en Zenodo → **DOI `10.5281/zenodo.25203223`** (seis ficheros con MD5 verificado, licencia registrada como AGPL v3.0 por limitación del vocabulario de depósitos; la operativa es AGPL-3.0-only según `LICENSE`). Citado en §Experimental Setup y Data Availability EN+ES (`ref38`). Publicado además el repo limpio `magec` (2026-12-14): https://github.com/enacimie/magec, historial completo con el commit citado; el squash antiguo de agosto queda como tag `legacy-initial-release`. Versionar Zenodo con la URL del repo como identificador relacionado queda como siguiente paso opcional.

## PLAN DE EJECUCIÓN SUGERIDO
1. B2+B1: protocolo de selección + re-análisis (app-level + GLMM) → reescribir §Results.
2. B3+M1: reescritura §Experiential (proxy audit, fiabilidad, 5 líneas) + volcado técnico a TECHNICAL-REPORT.md.
3. M3: ampliar related work (+15 refs MBUI/low-code/a11y-by-design).
4. M2+M4: apéndices de prompts/entorno + DOI Zenodo.
5. Menores + pulido abstract/intro; re-compilar EN/ES.

## EJECUCIÓN (2026-12-12)

- ✅ **Bibliografía saneada.** Ocho referencias (ref1, ref2, ref9, ref10, ref16, ref17, ref24,
  ref35) citaban autores/títulos que no existen en OpenAlex/Crossref. Se sustituyeron por
  fuentes reales con DOI comprobado (resolución 302): Di Gregorio et al., EMSE 2022; Fok et
  al., CHI 2022; Aljedaani et al., W4A 2025; Swearngin et al., TOCHI 2024; Bouraoui & Gharbi,
  SCP 2019; Gu et al., AAAI 2026; Chen et al., TSE 2021; Patton et al., Springer 2019.
- Se retiraron las cifras «87 % de apps con violaciones críticas» y «73 % requiere cambios
  arquitectónicos»: no eran atribuibles a las fuentes citadas. Las frases ahora usan datos
  verificados (casi todas las >1.000 apps de Alshayban et al.; 55,6 % de elementos basados en
  imagen sin etiqueta en Fok et al.; Mankoff et al. se cita por comparar métodos de evaluación,
  no por el 73 %).
- 34/34 citas ↔ `bibitem`, 34 DOI resueltos; PDFs EN 24 / ES 26 págs, 0 errores, 0 overfull.

## REVISIÓN COMPLETA DEL MANUSCRITO (2026-12-14)

- Contraste: retirada la frase obsoleta de 7,0017/7,87; el párrafo y la tabla usan los mínimos de la barrida completa (7,0156 claro / 7,0102 oscuro; TaskFlow 7,2698/7,0309). Corregidos 7,0090 a 7,0102 y "12 y 14 px" a "12 y 44 px".
- Referencias: ref2 (Wobbrock), ref9 (Do), ref14 (título completo), ref24 (2022, 48(10)), ref32 (autores y WMI 2004, no W4A), ref11/12/22/23 (W3C: Arabic & Persian 2025, Devanagari 2024, Thai y Lao 2024; Myanmar deja de citarse como W3C) y volúmenes/páginas/DOI en ref1, 7, 13, 15, 16, 17, 25, 30, 31, 33, 35.
- Cifras actualizadas al HEAD: 4.144 líneas Kotlin (TaskFlow), 10.302 (Puntal), 168 claves TMF, 87 llamadas Text("...").
- Abstract EN 190 palabras (límite TACCESS 150-200); ES 243.
- Correcciones factuales: 91 % (no "casi todas") en Alshayban; retirada ref14 de la frase de retrofit; Mankoff reubicado; "five round-1 cross-arm defects" y el slider como sexto; mediana DeepSeek 5 a 1 (no 5,5); tarjetas del dashboard separadas de los ocho hallazgos.
- Prosa: frases largas divididas; "moreover"/"crucially" fuera; bibliografía ES=EN con títulos originales; anglicismos ES corregidos (barrida, autorada, reportes, fixture, wizard, layout, scroll, build, runtime, etc.).
- Controles: 0 errores, 0 overfull, 26/27 págs, paridad 25/35/23, 35 bibitems, apéndices A/B/C, 0 restos del DOI muerto.

## ADJUDICACIÓN DE LA REVISIÓN FICTICIA DE QWEN (2026-12-14)

La revisión se trató como prueba de estrés, no como veredicto. Cada objeción se contrastó con el manuscrito y con la evidencia del paquete; lo que era cierto se corrigió, lo que no se documenta con el artefacto.

### Aceptado y corregido

- M5, confirmación de guardado silenciosa: era un defecto real y estaba abierto. El generador ahora anuncia `a11y_item_saved` desde la vista de la actividad antes de volver atrás, y el mismo camino anuncia el borrado en formularios, asistentes y detalles. Cuatro pruebas nuevas (`ScreenGeneratorAnnouncementsTest`); sonda en emulador del 2026-12-14 con el servicio de accesibilidad enlazado: `TYPE_ANNOUNCEMENT|Item saved successfully` inmediatamente después de Guardar, y el registro anterior solo tenía el título de destino. La primera corrida de creación post-corrección (85 pasos, 247 s) completó la tarea sin el hallazgo de guardado; destapó que los recuentos de resumen se anunciaban como números desnudos (3 x 2.4.6), se corrigió con `clearAndSetSemantics` y una repetición (78 pasos, 217 s) eliminó esos informes. El único informe restante es una transición de foco silenciosa entre dos elementos de navegación, sin nodo estable asociado; se registra como observación del instrumento. Evidencia en `evaluation/device-validation/save-announcement/` y `blind-auditor-emulator/taskflow-create-postfix/`.
- M2, atribución WCAG: teclado y desplazamiento no son mensajes de estado del 4.1.3. La tabla 4 los marca como observaciones del instrumento, no como violaciones; en la auditoría física solo la confirmación de guardado queda como defecto confirmado de 4.1.3 (la corrida posterior confirmó además los recuentos de resumen, 2.4.6). El resumen de esa campaña pasa de "cuatro defectos" a "cuatro observaciones distintas, una confirmada".
- M2, límites del agente: se añadió el párrafo de posición: consume eventos, no audio; el orden de recorrido no se comparó con TalkBack; fiabilidad solo de navegación, un modelo, temperatura 0,1; es validación de instrumento, no evidencia de personas con discapacidad. El término pasa a "agente en el papel de usuario de lector de pantalla" y el abstract ya no dice "usuario ciego simulado".
- M1, perímetro de la garantía: párrafo nuevo antes de la tabla 2: la garantía cubre las celdas aplicadas, es condicional a que el generador sea correcto, no alcanza contenido del autor, plugins, web ni mini-apps, y no es una prueba mecanizada de corrección; se declaran los doce defectos encontrados y corregidos. La analogía con tipos se atenúa ("en espíritu", sin prueba de soundness).
- M3, RQ4: se añade que los recuentos de líneas miden tamaño de salida, no experiencia, y que la comprobación de pantalla inicial no cubre navegación.
- M4, alcance de Puntal: se declara que la réplica de paridad no pasó la auditoría experiencial completa de CRUD y que las etiquetas de sus plugins quedan fuera del TMF; las dos garantías se evalúan en las cuatro aplicaciones generadas.
- M6, mutación ATF: el oráculo detectó la etiqueta ausente pero no los dos objetivos de 18dp, aunque `TouchTargetSizeCheck` estaba activo. Se declara que su sensibilidad está demostrada para etiquetas, no para tamaño.
- M7, "universalidad": la sección y PI3 pasan a "infraestructura lingüística". Se añade el alcance: 11 grupos de escritura, no todos (fuera etíope, georgiano, armenio, tibetano, silábicos canadienses y mongol vertical); el TMF no modela género, caso ni registro; no hubo estudio con hablantes nativos.
- M8, 97 %: se retira el porcentaje sin denominador. La cobertura se declara como 44 tipos de componente y 113 bloques de evento mapeados, ocho huecos cerrados, ningún bloqueador; las 395 instancias quedan cubiertas por esos mapeos.
- Menores 1, 2, 3, 4, 5, 6, 7, 8, 9 y 10: tabla 6 a cuatro decimales; 84 capturas explicadas como 42 estados por tema; 47 estados como 44 pantallas más tres superficies del sistema; identificadores exactos `alibaba/qwen3.8-flash` y `alibaba/deepseek-v4.1-flash`, temperatura de fiabilidad 0,1 y autoría sin fijar; etiqueta genérica "Add new item" reconocida como límite de calidad; `mergeDescendants` justificado porque la fila no tiene acciones anidadas; `Polite` justificado y la duda sobre `Assertive` declarada; ajuste de marca declarado como compromiso con control del autor; 168 claves TMF explicadas (incluye `a11y_no_options`, añadida al corregir el desplegable vacío); distribución y revocación de claves de mini-apps declaradas fuera de alcance.
- Menor 11: se añade la literatura born accessible con la recomendación W3C EPUB Accessibility 1.1 (ref37), verificada.
- Menor 14: el abstract ya no contabiliza el ledger; el detalle sigue en la sección de resultados, con cabeceras por pregunta.

### Aceptado como límite, no como error

- M6, anchura de objetivos: el manuscrito ya declara que solo se impone altura mínima y que la anchura no se restringe de forma independiente. La guía de Android es 48x48dp; convertir la garantía en 48x48 exige cambiar el generador y repetir la barrida de 84 capturas. Se deja como límite declarado, no como afirmación de 48x48.
- M2 y M3, estudio con usuarios de lector de pantalla: no se puede fabricar. El manuscrito lo declara como trabajo futuro y presenta el agente como validación de instrumento. Un estudio con 5-8 usuarios de TalkBack y otro con autores noveles quedan fuera de esta ronda.
- Menor 12, disponibilidad: el manuscrito promete repositorio público y DOI en camera-ready y snapshot a petición. Publicar el repositorio y el snapshot durante la revisión depende de una decisión del autor sobre historia y visibilidad; no se inventa una URL.
- Menor 13, toolchain: Gradle 9.6.1, Kotlin 2.3.21 y AGP 8.9.0 se verificaron contra el wrapper y el catálogo de versiones. La combinación es la que compila los APKs del paquete.
- Presentación, PDF/UA: el PDF no está etiquetado (acmart no lo produce con `pdflatex`). Las seis figuras llevan texto alternativo vía `accsupp`; el etiquetado PDF/UA queda como tarea de producción. Los espaciados "generatedby" y "simulatedblind" no aparecen en el PDF actual (`pdftotext` conserva los espacios).

### Rechazado por evidencia

- Tabla 1, celda vacía de la fila Web en la columna 48dp: la fila tiene los seis valores (Web, container, no, no, no, no). La extracción del revisor perdió la última columna al partir la tabla entre páginas.
- "Diez defectos" como contradicción: en el momento de la adjudicación el manuscrito hablaba de siete defectos de ensayos y tres de pantallas renderizadas; después se añadieron dos defectos confirmados en las corridas de interacción (anuncio de guardado y recuentos de resumen). El total actual es doce.
- Orden de recorrido no comparado con TalkBack: ya estaba en la sección de amenazas; ahora se amplía en la descripción del instrumento, pero no era una omisión.
- "El snackbar existe pero no se anuncia": el código generado no mostraba snackbar al guardar; el texto del manuscrito decía "aunque se muestra un snackbar" y era falso. Se corrigió a "sin un estado anunciado" y se implementó el anuncio real.

Controles de esta ronda: 0 errores y 0 overfull; EN 27 páginas / ES 29; paridad 25 etiquetas / 36 citas únicas / 36 referencias; 36 bibitems; abstract EN 190 palabras, ES 243; suite completa 811 tareas de Gradle y 1.153 ejecuciones de prueba, 0 fallos; APK de TaskFlow sha256 a8e9acc0...; pasada final de creación con el agente: 78 pasos, 217 s, completada, sin el hallazgo de guardado y con una única observación de transición silenciosa. El registro físico original (TaskFlow-create_20260726_231142) queda archivado en paper/evaluation/device-validation/blind-auditor-physical/taskflow-create/.
