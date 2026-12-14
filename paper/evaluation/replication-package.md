# Paquete de Replicabilidad — Magec

Objetivo: que cualquier revisor pueda reproducir los resultados del paper.
Este documento inventaría los artefactos, cómo obtenerlos/ejecutarlos, y lo que
falta por archivar. El paquete está publicado en **Zenodo** con DOI
`10.5281/zenodo.25203223` (ver `zenodo-metadata.json`) y citado en *Data
Availability* del paper (EN y ES).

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
- Metadatos Zenodo: `zenodo-metadata.json` (la URL del repo público y el DOI del paper se añadirán como identificadores relacionados en una versión futura, cuando existan).

## Estado del paquete (2026-12-14)

El snapshot se prepara fuera del repositorio, en
`~/Escritorio/Code/magec-replication-2026-12-14/`, con `git archive HEAD`
(sin artefactos de build). El nombre del archivo, su tamaño y su sha256
vigentes están en `MANIFEST.json` y `CHECKSUMS.sha256`; este documento no fija
un commit para no quedar obsoleto.

- `MANIFEST.json`: commit, sha256, entorno y recuentos.
- `REPRODUCE.md`: tabla de cada cifra del paper -> artefacto -> comando.
- `CHECKSUMS.sha256`, `zenodo-metadata.json` y `publish-zenodo.sh`.

**Publicado (2026-12-14)**: DOI `10.5281/zenodo.25203223`
(<https://zenodo.org/records/25203223>), snapshot del commit `8355b9d`, seis
ficheros subidos con MD5 verificado contra `CHECKSUMS.sha256`. Licencia
registrada como `apgl-v3` (la etiqueta "GNU Affero General Public License v3.0"
del vocabulario de depósitos de Zenodo; el SPDX `agpl-3.0-only` no está en ese
vocabulario y el shim lo degrada; el texto del registro y `LICENSE` aclaran
AGPL-3.0-only). El paper cita el DOI en inglés y español (`ref38`, sección de
setup y *Data Availability*). El registro anterior `10.5281/zenodo.22094200`
fue borrado el 2026-12-14 (tombstone 410) y no se cita: Zenodo no reutiliza
números.

Hecho y pendiente:

1. Repositorio público publicado: <https://github.com/enacimie/magec> (historial
   completo, incluido el commit del snapshot; el antiguo squash de agosto queda
   accesible como tag `legacy-initial-release`). Licencia detectada por GitHub:
   AGPL-3.0 (el texto verbatim de v3; el README y este paquete declaran
   AGPL-3.0-only, variante que ni GitHub ni el vocabulario de depósitos de
   Zenodo exponen como id propio).
2. Versionar el registro de Zenodo (v2) con la URL del repo como identificador
   relacionado (ya preparado en `zenodo-metadata.json`); si el paper recibe DOI
   propio, añadirlo también.

Mecánica usada (reproducible): `PUBLISH=0 ./publish-zenodo.sh` crea el
borrador y verifica tamaños y MD5; `PUBLISH=1 ./publish-zenodo.sh` publica
(paso irreversible). El token va por `ZENODO_TOKEN` o `~/.config/zenodo/token`.
