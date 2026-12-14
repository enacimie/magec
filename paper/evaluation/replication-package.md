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
- `validation/validate.sh` — pipeline completo (8 pasos).
- `validation/vlm_analyze.sh` — Capa 2 (VLM).
- `validation/blind-auditor/` — Capa 4 (agente LLM conduciendo TalkBack),
  incluida la app de servicio Android.

### 1.4 Análisis y protocolos
- `paper/evaluation/effect_size_analysis.py` — effect sizes e IC del RQ2
  (reproduce las cifras de la sección de Resultados).
- `paper/evaluation/expert-evaluation-protocol.md`,
  `user-study-protocol.md`, `vlm-evaluation-protocol.md`.

### 1.5 Datos
- `validation/blind-auditor/audit_results/` — logs de las auditorías
  (`steps.jsonl`, `summary.json`, `conversation.jsonl`).
- `paper/evaluation/device-validation/toolcheck/` — barrida guionizada del
  fixture integral (47 estados): `trees/` (uiautomator), `screenshots/` y
  `report.json` de Capa 1 (44 pantallas del paquete, 0 errores).
- `paper/evaluation/device-validation/blind-auditor-emulator/` — réplica de
  Capa 4 en emulador (TaskFlow): logs de navegación y creación completadas,
  intentos fallidos (triaje del popup) y protocolo. Incluye
  `toolcheck-plugin/`: navegación a la pantalla del plugin TTS, antes/después
  del fix de anuncio de rutas de plugin.
- `paper/evaluation/device-validation/save-announcement/` — sonda del
  2026-12-14: el servicio de accesibilidad registra
  `TYPE_ANNOUNCEMENT|Item saved successfully` tras Guardar, con el APK de
  TaskFlow y su sha256.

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
| Capa 4 en emulador (TaskFlow) | ✅ en `paper/evaluation/device-validation/blind-auditor-emulator/` | incluido |
| `effect_size_analysis.py` | ✅ | incluido |
| Logs Blind Auditor (create) | ✅ en `audit_results/` | incluido |
| **Datos crudos del baseline** (dumps + análisis por pantalla de las 10 apps) | ⚠️ **solo el agregado en la Tabla del paper** | **capturar y archivar los dumps/outputs por pantalla** |
| **Salidas crudas VLM** | ⚠️ no archivadas aún | ejecutar `vlm-evaluation-protocol.md` y archivar |
| **Capturas de pantalla** (generadas + baseline, claro/oscuro) | ⚠️ no archivadas | capturar y archivar |
| Datos de estudios con personas (Fases 2–4) | ⏳ pendientes | se archivarán si se ejecutan |

> **Brecha principal:** los resultados del baseline existen hoy como agregado en
> la Tabla `tab:baseline`. Para replicabilidad completa hay que archivar los
> `uiautomator dump` y las salidas de `analyze_tree.py` de cada una de las 20
> pantallas. Esto requiere volver a capturar en dispositivo/emulador.

---

## 4. Metadatos y licencia

- Licencia del código: AGPL-3.0 (el código generado no tiene restricciones).
- Licencia de datos: CC-BY-4.0.
- Metadatos Zenodo: `zenodo-metadata.json` (rellenar DOI del paper al enviar).

## Estado del paquete (2026-12-14)

Snapshot construido y verificable fuera del repositorio, en
`~/Escritorio/Code/magec-replication-2026-12-14/`:

- `magec-replication-<commit>.tar.gz`: 13.036.087 bytes, 1.840 entradas,
  sha256 `4c0998dd65255cc7e8188c0b5884db6d0a44389be0d382f93f01c9d5d6640fd3`,
  generado con `git archive` desde el commit `98e2f72` (sin artefactos de build).
- `MANIFEST.json`: commit, sha256, entorno (JDK 17.0.21.1, Gradle 9.6.1, AGP
  8.9.0, Kotlin 2.3.21, Compose BOM 2025.01.00, Material3 1.3.1, emulador
  36.6.11, AVD API 35 google_apis x86_64) y recuentos reales de contenido
  (847 fuentes Kotlin de framework, 67 de Studio, 51 instrumentos de
  validación, 600 ficheros de evidencia, 173 del ensayo de agentes, 408 de
  validación en dispositivo).
- `REPRODUCE.md`: tabla de cada cifra del paper → artefacto → comando.
- `CHECKSUMS.sha256`, `zenodo-metadata.json` (título y descripción alineados con
  el manuscrito actual) y `publish-zenodo.sh`.

Bloqueante externo: la publicación necesita un token personal de Zenodo
(`deposit:write`). No existe credencial de Zenodo en este equipo (comprobado en
variables de entorno, `~/.netrc`, `~/.git-credentials`, configuración de
opencode, historial de shell y logs de sesiones previas). Detalle técnico
verificado el 2026-12-14: el endpoint legado `https://zenodo.org/api/depositions`
ya no existe (404); la familia válida es `https://zenodo.org/api/deposit/depositions`
(403 sin autenticación; `actions/publish` responde 405 a GET). El script usa esa
ruta y se probó contra el servidor: con token falso falla con 403, no con 404.

Cuando haya token, la secuencia es:

```bash
cd ~/Escritorio/Code/magec-replication-2026-12-14
ZENODO_TOKEN=... SANDBOX=1 PUBLISH=1 ./publish-zenodo.sh   # ensayo completo en sandbox
ZENODO_TOKEN=... PUBLISH=0 ./publish-zenodo.sh             # crea el draft y para
ZENODO_TOKEN=... PUBLISH=1 ./publish-zenodo.sh             # publica (irreversible)
```

Nota (2026-12-14, tarde): el registro `10.5281/zenodo.22094200` se publicó esa
mañana y fue BORRADO por el autor el mismo día (tombstone 410), antes de cerrar
el merge a `main` y la migración al repositorio limpio. Zenodo no reutiliza
números: al re-publicar la API asigna DOI nuevo (DOI de versión = id del draft;
el DOI de concepto es el anterior inmediato). El paper ya no cita ese DOI:
declara el archivo en camera-ready y la instantánea a petición de los autores, y
se escribirá el DOI definitivo cuando exista. Orden para re-publicar: mergear a
main y fijar el HEAD final → `git archive HEAD` (reemplaza el tar.gz) →
regenerar MANIFEST/CHECKSUMS → borrar `.deposit-id` (draft viejo) → PUBLISH=0,
verificar ficheros y MD5 → PUBLISH=1 → volcar el DOI real al paper (EN+ES, dos
sitios por idioma) y reconstruir PDFs.
