# Paquete de Replicabilidad — Magec

Objetivo: que cualquier revisor pueda reproducir los resultados del paper.
Este documento inventaría los artefactos, cómo obtenerlos/ejecutarlos, y lo que
falta por archivar. El paquete se publicará en **Zenodo** con DOI (ver
`zenodo-metadata.json`) y se enlaza en *Data Availability* del paper.

---

## 1. Contenido del paquete

### 1.1 Código del framework
- `cli/`, `codegen/`, `dsl/`, `runtime/`, `sel/`, `templates/`, `gradle-plugin/`,
  `plugins/` — Magec completo (parser, validación de esquema, transpilador SEL,
  generadores Kotlin/Compose/Room/Koin, runtime Android).
- `dist/magec` — wrapper del CLI.

### 1.2 Aplicaciones generadas (evaluación)
- `examples/booking/`, `examples/inventory/`, `examples/expenses/`,
  `examples/taskflow/` — cada una con su `app.yaml` (la única fuente editada).
- El proyecto generado (`.android-generated/`) se regenera con `magec build`;
  no se archiva (es derivado).

### 1.3 Instrumentos de validación
- `validation/analyze_tree.py` — Capa 1: análisis estructural del árbol de
  accesibilidad (uiautomator dump); `--package` limita el análisis al paquete
  objetivo y los nodos recortados por el viewport no se miden.
- `validation/sweep_screens.py` — barrida guionizada en dispositivo
  (`validation/sweeps/*.json`): recorre la app y archiva árbol + captura por
  estado.
- `validation/check_contrast.py` — verificación determinista de contraste AAA.
- `validation/static_conformance.py` — Capa 3: conformidad estática de fuentes
  (cadenas hardcodeadas, contentDescription, objetivos 48dp, semantics; ámbitos
  generado y capacidades).
- `validation/validate.sh` — pipeline completo (etapas 0/8 a 8/8).
- `validation/vlm_analyze.sh` — Capa 2 (VLM).
- `validation/blind-auditor/` — Capa 4 (agente proxy conduciendo TalkBack),
  incluida la app de servicio Android.

### 1.4 Análisis y protocolos
- `paper/evaluation/effect_size_analysis.py` — effect sizes e IC del RQ2
  (reproduce las cifras de la sección de Resultados).
- `paper/evaluation/expert-evaluation-protocol.md`,
  `user-study-protocol.md`, `vlm-evaluation-protocol.md`.

### 1.5 Datos
- `paper/evaluation/device-validation/toolcheck/` — barrida guionizada del
  fixture integral (47 estados): `trees/` (uiautomator), `screenshots/` y
  `report.json` de Capa 1 (44 pantallas del paquete, 0 errores, 6 avisos de
  geometría recortada).
- `paper/evaluation/device-validation/full-sweep/` — barrida de las 18
  pantallas de las cuatro aplicaciones en claro y oscuro: árboles, capturas,
  cobertura, análisis de Capa 1, contraste renderizado y agregado (`976` pares
  de texto en `84` capturas, mínimo `7.0102:1`).
- `paper/evaluation/device-validation/blind-auditor-emulator/` — Capa 4 en
  emulador (TaskFlow): navegación y creación pre-corrección, primera corrida
  post-corrección (`summary-defect/`, 85 pasos) y repetición (`after-summary-fix/`,
  78 pasos), más intentos fallidos (triaje del popup), protocolo y
  `toolcheck-plugin/` (pantalla del plugin TTS, antes/después del fix de
  anuncio de rutas de plugin).
- `paper/evaluation/device-validation/blind-auditor-physical/taskflow-create/`
  — corrida física original del 2026-07-26 en Nubia Z2462N (64 pasos, 923 s,
  8 informes) con `summary.json` y `steps.jsonl` literales.
- `paper/evaluation/device-validation/reliability/` — protocolo y logs de las
  tres corridas de navegación en Moto G73 5G.
- `paper/evaluation/device-validation/save-announcement/` — sonda del
  2026-12-14: el servicio de accesibilidad registra el anuncio de guardado tras
  Guardar, con el APK de TaskFlow y su sha256.

---

## 2. Cómo reproducir

```bash
# 0. Entorno
magec doctor

# 1. Regenerar + compilar las 4 apps
for app in booking inventory expenses taskflow; do
  (cd examples/$app && magec build)
done

# 2. Capa 1 (estructural) + contraste sobre una app
PROJECT_DIR=./examples/taskflow bash validation/validate.sh <serial> com.example.taskflow ./results

# 3. Estadística del RQ2 (no requiere dispositivo)
python3 paper/evaluation/effect_size_analysis.py
```

La Capa 4 requiere un dispositivo con TalkBack (ver
`validation/blind-auditor/README.md`).

---

## 3. Estado de los datos (qué hay / qué falta)

| Artefacto | Estado | Acción |
|-----------|--------|--------|
| Código framework | ✅ en el repo | archivar snapshot |
| `app.yaml` de las 4 apps | ✅ en `examples/` | incluido |
| Scripts de validación | ✅ en `validation/` | incluido |
| Evidencia toolcheck (47 estados, Capa 1) | ✅ en `paper/evaluation/device-validation/toolcheck/` | incluido |
| Barrida completa 18 pantallas, claro/oscuro | ✅ en `paper/evaluation/device-validation/full-sweep/` | incluido |
| Capa 4 en emulador (TaskFlow, pre y post-corrección) | ✅ en `paper/evaluation/device-validation/blind-auditor-emulator/` | incluido |
| Capa 4 física (TaskFlow create) | ✅ en `paper/evaluation/device-validation/blind-auditor-physical/` | incluido |
| `effect_size_analysis.py` | ✅ | incluido |
| Sonda de anuncio de guardado | ✅ en `paper/evaluation/device-validation/save-announcement/` | incluido |
| Capturas de las pantallas generadas | ✅ en `full-sweep/`, `plugin-screens/`, `script-rendering/`, `i18n/` | incluido |
| **Salidas crudas VLM** | ⚠️ no archivadas | la evaluación VLM es exploratoria y no entra en el veredicto; si se usa como evidencia futura, archivar salidas |
| Datos de estudios con personas (Fases 2–4) | ⏳ pendientes | se archivarán si se ejecutan |

---

## 4. Metadatos y licencia

- Licencia del código: AGPL-3.0-only (el código generado no tiene restricciones).
- Licencia de datos: CC-BY-4.0.
- Metadatos Zenodo: `zenodo-metadata.json` (añadir la URL del repo público y el DOI del paper antes de publicar).

## Estado del paquete (2026-12-14)

El snapshot se prepara fuera del repositorio, en
`~/Escritorio/Code/magec-replication-2026-12-14/`, con `git archive HEAD`
(sin artefactos de build). El nombre del archivo, su tamaño y su sha256
vigentes están en `MANIFEST.json` y `CHECKSUMS.sha256`; este documento no fija
un commit para no quedar obsoleto.

- `MANIFEST.json`: commit, sha256, entorno y recuentos.
- `REPRODUCE.md`: tabla de cada cifra del paper -> artefacto -> comando.
- `CHECKSUMS.sha256`, `zenodo-metadata.json` y `publish-zenodo.sh`.

El registro `10.5281/zenodo.22094200` se publicó el 2026-12-14 y fue borrado
por el autor el mismo día (tombstone 410). Zenodo no reutiliza números: la
re-publicación asignará un DOI nuevo. El paper no cita ese DOI; el DOI
definitivo se escribirá en el paper (EN+ES, dos sitios por idioma) cuando se
publique.

La publicación queda pospuesta hasta que el autor lo indique. Cuando llegue el
momento:

1. Fijar el HEAD final y la URL del repositorio público.
2. Reconstruir el snapshot con `git archive HEAD`, regenerar
   `MANIFEST.json`/`CHECKSUMS.sha256`, actualizar `zenodo-metadata.json` con la
   URL pública, y borrar `.deposit-id`.
3. `ZENODO_TOKEN=... SANDBOX=1 PUBLISH=1 ./publish-zenodo.sh` para el ensayo
   completo en sandbox.
4. `ZENODO_TOKEN=... PUBLISH=0 ./publish-zenodo.sh`; verificar ficheros y MD5.
5. `ZENODO_TOKEN=... PUBLISH=1 ./publish-zenodo.sh`; volcar el DOI real al
   paper EN+ES y reconstruir PDFs.
