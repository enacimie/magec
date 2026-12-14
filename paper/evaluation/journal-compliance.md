# Checklist de compliance - ACM TACCESS

Paper: Magec (accessibility-by-construction). Revista decidida el 2026-12-14:
**ACM TACCESS** (JCR Q2, JIF 3.6, ESCI; revision simple ciega). Plan B si hay
rechazo: EMSE o Behaviour & IT. Las cifras volatiles de la guia de autores se
confirman antes de enviar.

## Manuscrito

- [x] Plantilla oficial `acmart` (`manuscript,nonacm`), migrada desde `sn-jnl`.
- [x] Formato EN+ES espejado: 27 paginas EN y 29 ES; 0 errores y 0 overfull.
- [x] Abstract estructurado, 190 palabras en EN (limite TACCESS 150-200).
- [x] Texto principal EN dentro del limite de 11.000 palabras (aprox. 9.200
      palabras sin tablas, figuras, bibliografia ni apendices).
- [x] Conceptos CCS verificados contra la taxonomia oficial ACM y keywords.
- [x] 36 referencias verificadas y citadas; sin placeholders.
- [x] Figuras con texto alternativo (`accsupp` y `Description`); el etiquetado
      PDF/UA completo queda como limitacion declarada de produccion.
- [x] Registro de paper revisado: sin comandos, constantes de API ni nombres de
      eventos en la prosa.

## Declaraciones

- [x] Conflicto de intereses.
- [x] Contribucion de autores.
- [x] Aprobacion etica: no aplicable; no hubo personas participantes.
- [x] Data availability: identifica evidencia y protocolos; el DOI de Zenodo
      esta publicado y citado (10.5281/zenodo.25203223); la URL del repo
      publico queda pendiente.
- [ ] Confirmar con ACM/ULL la designacion de autor de correspondencia y la
      elegibilidad de APC 0 via ACM Open (Carina tiene afiliacion laboral ULL).

## Replicabilidad

- [x] Evidencia estructural y de dispositivo versionada en `paper/evaluation/`.
- [x] Snapshot local preparado con codigo, datos, scripts y `REPRODUCE.md`.
- [x] Publicacion del snapshot en Zenodo: DOI 10.5281/zenodo.25203223
      (2026-12-14, seis ficheros verificados, citado en el paper EN+ES).
- [x] Repositorio publico `magec` publicado: https://github.com/enacimie/magec
      (historial completo; licencia AGPL-3.0-only, GitHub la etiqueta AGPL-3.0).
- [ ] Salidas crudas del VLM y estudios con personas: no archivadas o futuros;
      declarados como limitacion, no usados como evidencia de conformidad.

## Notas

- El limite de 48x48dp se declara: solo se impone altura minima de 48dp y la
  anchura no se restringe de forma independiente.
- La version ES mantiene el espejo del contenido; el limite de 150-200 palabras
  del abstract se controla en la version EN de envio.
