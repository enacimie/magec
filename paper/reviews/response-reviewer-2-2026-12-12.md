# Respuesta al Revisor 2

**Manuscrito:** Accessibility-by-Construction: A Declarative Framework for Generating Mobile Applications with WCAG-Aligned Structural Guarantees and Linguistic Infrastructure

**Fecha:** 12/12/2026

**Decisión editorial:** revisión mayor.

## Resumen de la revisión

La revisión señala un problema de perímetro: el título, el resumen y la conclusión prometían más de lo que la evaluación demuestra. También señala errores factuales sobre WCAG, un problema de unidad de análisis, un instrumento experiencial con una referencia incompleta y un paquete de replicabilidad no disponible.

Se aceptan la mayor parte de las objeciones de perímetro y las correcciones factuales. Las validaciones que requieren un auditor independiente, una publicación efectiva del paquete o un estudio con personas no se han simulado ni se han declarado como hechas. Se describen abajo como limitaciones y trabajo futuro.

## Cambios principales

1. El título pasa de "WCAG-Conformant and Linguistically Universal" a "with WCAG-Aligned Structural Guarantees and Linguistic Infrastructure". El resumen y la conclusión se ajustan al mismo perímetro.
2. El resumen reporta el test bilateral de pantalla (p = 0.009) y el test por aplicación (p = 0.13), y califica la asociación como direccional, no concluyente.
3. La comparación con la línea base se describe como "same Layer 1 analysis", no como "same pipeline". Las capas 2 a 4 son validación interna del corpus generado.
4. Se corrige el tamaño táctil: 2.5.8 es AA y exige 24x24 CSS px; 2.5.5 es AAA y exige 44x44 CSS px; 48dp es guía de Android. El generador impone altura mínima, no anchura.
5. Se añade una matriz de garantías por superficie: núcleo generado, plugins, web y mini-apps.
6. Se retira la afirmación de "cero falsos positivos" y se explicita que la Capa 1 verifica los mismos invariantes que el generador inyecta.
7. La referencia ref27 deja de ser un placeholder. La lógica de validación convergente se cita con Campbell y Fiske (1959); el instrumento se describe en el texto.
8. El estado del DOI de Zenodo y del repositorio se declara tal como es: DOI reservado, repositorio privado durante la revisión y paquete disponible a petición.
9. Se añade texto alternativo a las cinco figuras del PDF con `accsupp`.
10. Se añade una prueba de infraestructura multilocale con en, ar, hi y th: RTL en árabe, LTR en hindi y tailandés, y 167 claves TMF con las seis categorías CLDR.

## Objeciones mayores

| Punto | Valoración | Cambio aplicado | Pendiente |
|---|---|---|---|
| M1. Circularidad y asimetría | Aceptada en parte | Matriz de garantías, párrafo de validez interna, comparación limitada a la Capa 1, asimetría de complejidad y sesgo de investigador declarados | Auditoría independiente con ATF o Accessibility Scanner y revisión manual experta |
| M2. Unidad de análisis | Aceptada | p bilateral 0.009 y p por aplicación 0.13 en el resumen; asociación direccional; odds ratio no interpretada como magnitud estable; cobertura definida por elementos | Modelo mixto no estimado: cuatro clusters generados son insuficientes; se usa Fisher por aplicación como alternativa conservadora |
| M3. "WCAG 2.2 AAA" | Aceptada | Niveles 2.5.8 y 2.5.5 corregidos; altura frente a anchura; título, resumen y conclusión acotados; matriz por superficie; etiquetas presentes pero pobres declaradas | Demostración formal del DSL y auditoría de calidad de etiquetas |
| M4. Capa 4 | Aceptada en parte | ref27 sustituida; granularidad de texto aclarada; orden de nodos; 3/3 tareas, ruta de 5 pasos y temperatura 0.1; guardado silencioso declarado abierto | Trazas completas y publicación del instrumento |
| M5. Reproducibilidad | Aceptada en parte | Estado real del DOI y del repositorio; paquete a petición; falta de dumps crudos del baseline declarada | DOI publicado, repositorio público y dumps por pantalla |
| M6. RQ3 y WCAG 3.0 | Aceptada en parte | LF1-LF10 atribuidas a los autores; LF9 y LF10 matizadas; "11 script groups"; prueba en emulador con en, ar, hi, th (RTL en árabe, LTR en hindi y tailandés, 167 claves TMF) | Juicio de hablantes nativos |
| M7. Generalización y sesgo | Aceptada en parte | Denominador del 97 % (395 componentes); pickers del sistema separados; sesgo de investigador y falta de segundo codificador declarados | Aplicación externa y estudio con usuarios |
| M8. "Cero falsos positivos" | Aceptada | Afirmación retirada; tasa de falsos positivos no estimada | Estudio de concordancia con verdad-terreno |

## Objeciones menores

1. **Modo oscuro.** Se añade que el contraste se midió en el tema claro y que la paleta oscura usa el mismo algoritmo, pero no se midió por separado.
2. **Catálogo y acciones.** Se separan reconocimiento de voz y síntesis de voz para que la lista sume 23 módulos. Se enumeran los 13 tipos de acción.
3. **Scratch y App Inventor.** La frase cita Scratch para plataformas por bloques y App Inventor para el framework concreto. No se atribuye App Inventor a Scratch.
4. **YAML del apéndice.** El fuente parsea con PyYAML. Los tokens partidos (`appn:ame:`, `remain ingHours`, `param s`) eran artefactos de extracción del PDF por el corte de línea. Se añadió `breakatwhitespace=true` y el texto extraído ya conserva los tokens.
5. **Studio 44 px frente a 48 dp.** Se explicita que 44 CSS px es el umbral AAA de WCAG 2.5.5 para contenido web y 48dp es la guía de Android.
6. **"11 scripts".** Se sustituye por "11 script groups", coherente con la tabla, que agrupa Thai/Lao y CJK.
7. **Capa 2.** Se presenta como evaluación exploratoria que no entra en los resultados cuantitativos. La figura y el resumen ya no la cuentan como una cuarta capa de conformidad.
8. **Ética de datos del agente.** Se añade que el Blind Auditor envía anuncios de accesibilidad, no datos personales, a una API externa de LLM, y que las apps evaluadas usan datos sintéticos.
9. **Texto alternativo.** Las cinco figuras llevan `ActualText` con `accsupp`.

## Trabajo pendiente

Quedan pendientes la auditoría independiente, el estudio con usuarios, una aplicación externa, los dumps del baseline y la publicación del DOI. La prueba multilocale ya está ejecutada; solo falta el juicio de hablantes nativos. El modelo mixto no se estimó porque cuatro aplicaciones generadas no sostienen un componente de varianza estable; la prueba por aplicación es la alternativa conservadora.

## Valoración final

La revisión tenía razón en el problema de fondo: las afirmaciones prometían más que la evidencia. El manuscrito ahora separa con precisión lo que el generador aplica, lo que se validó en el corpus y lo que queda fuera de esta versión. La prueba multilocale se añadió como resultado; la auditoría independiente y el estudio con usuarios siguen pendientes y se enuncian una sola vez en Threats to Validity.
