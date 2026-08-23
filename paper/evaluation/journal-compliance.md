# Checklist de Compliance — Revistas Candidatas (HCI)

Paper: Magec (accessibility-by-construction). Revista a decidir entre
**TACCESS**, **IJHCS** y **TOCHI**. Este checklist recoge los requisitos
estructurales y una lista de preparación. Las cifras volátiles (límites exactos
de palabras, APCs, política de anonimato vigente) se marcan **[verificar]**:
confírmalas en la *guide for authors* vigente antes de enviar, porque cambian.

---

## 1. Comparativa de las candidatas

| Dimensión | TACCESS (ACM) | IJHCS (Elsevier) | TOCHI (ACM) |
|-----------|---------------|------------------|-------------|
| Editorial | ACM | Elsevier | ACM |
| Encaje temático | **Alto** (accesibilidad) | Alto (HCI amplio) | Alto (HCI amplio) |
| Plantilla | `acmart` (ACM) | `elsarticle` (Elsevier) | `acmart` (ACM) |
| Revisión | Doble anónima **[verificar]** | Habitualmente simple anónima **[verificar]** | Doble anónima **[verificar]** |
| Abstract estructurado | No exigido (sí recomendado) | Opcional; sí *highlights* | No exigido |
| Conceptos CCS / keywords | Sí (ACM CCS) | Keywords libres | Sí (ACM CCS) |
| Límite de extensión | Por páginas ACM **[verificar]** | ~palabras **[verificar]** | Por páginas ACM **[verificar]** |
| Declaración de intereses | Sí (ACM) | Sí (*declaration of competing interests*) | Sí (ACM) |
| CRediT / contribuciones | Recomendado | Sí (CRediT) | Recomendado |
| Data availability | Sí (recomendado + badging) | Sí (obligatorio) | Sí (recomendado) |
| APC / publicación | Modelo ACM (open opcional) **[verificar]** | Suscripción / open opcional **[verificar]** | Modelo ACM **[verificar]** |

**Recomendación:** TACCESS es el mejor encaje temático (revista específica de
accesibilidad) y ya usamos plantilla ACM (`sn-jnl.cls` es de Springer; habría
que migrar a `acmart` si se elige TACCESS/TOCHI). IJHCS evita el doble anonimato
en la práctica y usa Elsevier. La decisión final condiciona la plantilla y el
anonimato.

---

## 2. Checklist de preparación (común a cualquier revista)

### Manuscrito
- [ ] Elegir revista y migrar a su plantilla oficial (`acmart` o `elsarticle`).
- [ ] Ajustar extensión al límite vigente **[verificar]**.
- [ ] Abstract estructurado (Objetivo/Métodos/Resultados/Conclusión) — ya hecho.
- [ ] Keywords / ACM CCS concepts.
- [ ] Figures en calidad de publicación (300 dpi, fuente legible) — ver §3.
- [ ] Referencias en el estilo de la revista (ACM = numerado; Elsevier = autor-año o numerado).
- [ ] Sin marcas de identidad si la revista es doble anónima (quitar nombres de
      repo con autor, auto-citas en 3ª persona).

### Declaraciones
- [ ] Conflicto de intereses — ya hecho.
- [ ] Data availability (GitHub + Zenodo DOI) — ya hecho (DOI pendiente).
- [ ] Ethics approval / exención — redactado; **pendiente de aprobación del
      Comité de Ética ULL** si hay estudios con personas.
- [ ] CRediT author statement.
- [ ] Financiación (si aplica).

### Ética y replicabilidad
- [ ] Aprobación del Comité de Ética (crítico si Fases 2–4).
- [ ] Paquete de replicabilidad en Zenodo (`replication-package.md`).
- [ ] Datos del baseline archivados por pantalla (brecha actual, ver
      `replication-package.md` §3).

### Referencias pendientes
- [ ] `ref27` (paper propio Interacción 2026): completar
      autores/título/páginas cuando haya datos de publicación.

---

## 3. Figuras a pulir

- `figures/pipeline.png`, `figures/a11y-layers.png`, `figures/validation.png`
  (generadas desde `.mmd` con mermaid). Para publicación: exportar en
  alta resolución, revisar tipografía/contraste y considerar redraw en
  herramienta vectorial si el estilo mermaid no alcanza calidad de revista.

---

## 4. Anonimato (si aplica doble anónima)

- [ ] Quitar `\author`/afiliaciones de la versión enviada (o usar anonymized).
- [ ] Sustituir URLs con nombre de autor por un repositorio anónimo/placeholder.
- [ ] Citar el trabajo propio previo en 3ª persona.
- [ ] El paquete de replicabilidad se envía anonimizado (Zenodo "reserved" o
      enlace anónimo) hasta la aceptación.
