# Roadmap de Ingeniería — Magec (calidad de sistema)

> **Principio rector:** cero stubs, mocks, placeholders o chapuzas. Todo lo que
> esté expuesto al usuario/documentado debe funcionar de verdad; lo que no,
> se implementa o se elimina/rechaza explícitamente en validación.
>
> Origen: auditoría profunda 2026-08 (tres informes: CLI/pipeline, codegen/
> runtime, Studio full-stack). Este fichero es el inventario vivo; cada ítem
> referencia `ruta:línea` original cuando aplica.
>
> Leyenda: severidad 🔴 crítico · 🟠 importante · 🟡 mejora — esfuerzo **S/M/L**
> — estado ✅ hecho (commit) · ⬜ pendiente

---

## 0. Inventario de "fakes" vivos (objetivo: tabla vacía)

| # | Fake | Ubicación | Severidad | Plan | Estado |
|---|------|-----------|-----------|------|--------|
| F1 ✅ CERRADO | `rules:` genera `// SEL: …` como comentario; la expresión **nunca se evalúa** | `codegen/magec-codegen-app/.../RulesGenerator.kt` | 🔴 | Transpilado real con `SelHelper.transpileStrict` + fail-loud (`2ac9392`); golden tests en `RulesGeneratorTest` (12 casos: 4 goldens + 8 errores accionables) | ✅ |
| F2 ✅ CERRADO | `isBlocking()` devuelve `true` siempre (concepto sin semántica) | `cli/.../CodegenPipeline.kt` | 🟠 | Concepto eliminado: todo error de SemanticValidator es bloqueante de verdad (documentado en el código) | ✅ |
| F3 ✅ CERRADO | Wizard REAL: `steps:` (título→campos) sobre FormViewModel+save; sueltos → paso final; progreso accesible; validación exige entity+steps | codegen+validation | 🟢 | — | resuelto (`4fe6e5f`) |
| F4 ✅ CERRADO | Custom: tipo eliminado del schema/modelo/codegen (baja honesta; el hook extensions/ queda como posible futuro) | schema | 🟢 | — | resuelto |
| F5 ✅ CERRADO | Plugins `source: git|maven…` aceptados por schema pero **inertes** (no se descargan) | `SemanticValidator` | 🟠 | Rechazados en validación (`SemanticValidator.kt:1361`): solo `local`/`auto`; mensaje accionable hasta que exista cliente de registro | ✅ |
| F9 ✅ CERRADO | `Widget.sort` declarado pero **ignorado** por el codegen (no-op silencioso; `examples/puntal` usaba `sort: dia asc` sin efecto) | `ScreenGenerator`/`SemanticValidator` | 🟠 | Implementado en widgets `list` (orden antes del `take(limit)`, asc/desc) + validado (campo real, solo en `list`); tests de codegen y validador | ✅ |
| F10 ✅ CERRADO | `theme.rounding` declarado pero **ignorado** (Puntal usaba `rounding: large` sin efecto) | `AppGenerator`/`MagecTheme` | 🟠 | `MagecTheme(cornerRadius)` → `Shapes` M3; el codegen mapea none/small/medium/large → 0/4/8/16 dp; test de codegen; Puntal genera `cornerRadius = 16f` | ✅ |
| F11 ✅ CERRADO | `Action.validate` y `Action.cancelable` sin efecto | `ScreenGenerator` | 🟡 | `onSave` con `save.validate: false` omite la validación; `showChoose.cancelable: false` ignora el descarte por toque fuera/Back; tests de codegen | ✅ |
| F6 ✅ CERRADO | `translate` sugiere flag inexistente `--mt` | `MagecCli.kt` (texto de salida) | 🟡 | Texto corregido (apunta a `--validate`, que sí existe); además `translate` ahora usa `fail()`: exit≠0 si falta app.yaml/manifest o si `--validate` detecta issues | ✅ |
| F7 | `dashboard` simulaba servidor inexistente (sleep infinito) | `MagecCli.kt` | 🟠 | ~~Falso éxito~~ → ahora falla con código 2 hasta implementarse | ✅ `7ba003f` |
| F8 | `plugin publish/audit` fingían éxito ("✓ All plugins verified" sin verificar) | `MagecCli.kt` | 🟠 | Ahora son honestos (exit 2) hasta implementación real | ✅ `7ba003f` |

---

## 1. CLI y pipeline

### Hecho (✅ `7ba003f`)
- Exit codes reales en todos los comandos vía `fail()`/`CliktError`.
- Runtime garantizado: `MAGEC_RUNTIME_DIR` → rutas monorepo (dev) → `~/.magec`
  → **runtime embebido en el jar** (version-matched, independiente del cwd);
  error explícito si no hay fuente. Verificado con build completo en dir profundo.
- `logs`: PID resuelto explícitamente (ProcessBuilder no expande `$(...)`).
- `test`/`preview`: inyectan entorno SDK como build/run y respetan exit de Gradle.
- `adb install` fallido hace fallar `run`; `doctor` comprueba JDK 17+ y adb.

### Pendiente
- [x] 🟠 **M** Runner único ✅ — sdk/GradleRunner.kt consolida los 3 ProcessBuilder (build/run/test); captura siempre para ErrorMapper + streaming filtrado en vivo (PROGRESS_FILTER: > Task / e: / FAILURE). Cierra la fila original:
      streaming en vivo, **timeouts** (watchdog que mata un `./gradlew` colgado;
      `MAGEC_BUILD_TIMEOUT`, por defecto 900 s, `0` desactiva), captura para
      ErrorMapper y propagación de exit. Duplicación build/run eliminada.
- [x] 🟠 **M** Codegen incremental ✅ — huella SHA-256 (yaml+versiones) en .android-generated/.magec-fingerprint; skip limpio con sanity-check, --no-codegen-cache para forzar; 2 tests de integración. Restante config-cache:
      SHA-256(app.yaml)+versión CLI+hash runtime en
      `.android-generated/.magec-fingerprint`; skip total si coincide;
      escritura skip-if-unchanged si no; retirar `--no-configuration-cache`
      (`MagecCli.kt:445,571`). Impacto: rebuilds ~45 s → ~10-20 s.
      Nota: `cleanOutputDir()` borra `.android-generated` entero cada vez
      (`CodegenPipeline.kt:60,92-97`) matando la incrementalidad de Kotlin/KSP.
- [x] 🟠 **S** ErrorMapper multiplataforma ✅ — acepta separadores / y \
      (`ErrorMapper.kt:20`); no cubre errores Gradle/AAPT/manifest/"Execution
      failed"; filtro de fallback demasiado estrecho; `yamlLines` sin control IO.
- [x] 🟡 **S** `doctor` completo ✅ (2026-10-16) — además de JDK17+/adb/device,
      ahora comprueba cmdline-tools, licencias del SDK aceptadas, espacio en
      disco (≥ 2 GB, `Locale.US`) y **valida app.yaml** con el mismo parser que
      `build` (sintaxis + semántica, no solo existencia). Coherencia
      CLI↔runtime ya cubierta por el bundle versionado.
- [x] 🟠 **S** `acceptLicenses` verifica exit code y consume stdout (evita deadlock de buffer) — antes:
      a ciegas, `SdkManager.kt:87-95`); Zip Slip en `unzip` (sanear
      `entry.name`, líneas 137-152); revisión cmdline-tools hardcodeada (línea 53).
- [x] 🟡 **S** Sanitización de appId inconsistente `init` vs `create` ✅ —
      helper común `appIdSegment()` (minúsculas alfanuméricas, nunca vacío,
      nunca empieza por dígito) usado por los dos comandos; `"My App"` ya
      genera `com.magec.apps.myapp`.
- [x] 🟡 **S** `magecHome` unificado ✅ (2026-10-16) — `sdk/MagecHome.kt` es la
      única fuente; `BundleInstaller` y `SdkManager` la leen (antes `SdkManager`
      **ignoraba** `magec.home`: instalar el runtime en un home temporal seguía
      buscando el SDK en `~/.magec`), y `adbPath()` también. Test `MagecHomeTest`.
- [x] 🟡 **S** `.android-generated` centralizado ✅ (2026-10-16) —
      `CodegenPipeline.OUTPUT_DIR_NAME` es la única fuente; `MagecCli` usa un
      alias `GENERATED_DIR` en build/run/test/clean/translate, mensajes y la
      plantilla de `.gitignore`. Puntal sigue construyendo en la misma ruta.
      Restante: ninguno — `reportCodegenErrors`/`reportBuildFailure` unifican el
      error-mapping duplicado de run/build (2026-10-16).
- [x] 🟡 **M** Logging `--verbose`/`--quiet` ✅ (2026-10-16) — `CliOutput` global +
      `emit`/`debug`; `MagecSubcommand` declara los flags en cada subcomando
      (funcionan antes **y** después del nombre: `magec --quiet build` ≡
      `magec build --quiet`), mutuamente excluyentes. `--quiet` silencia stdout
      (los errores siguen en stderr); `--verbose` vuelca todo el output de
      Gradle, el fallo de build completo, el stack trace y diagnósticos
      (ruta de salida, runtime AAR vs fuentes). Nota: `slf4j` ya no figura en el
      classpath del CLI; no se usa.
- [x] 🟡 **S** Watch mode robusto ✅ — take() con try/catch (servicio cerrado/interrupt → salida limpia)
      + resultado de `runCycle()` ya no se ignora: eco explícito
      "rebuild OK / rebuild FAILED" tras cada ciclo.
- [x] 🟡 **S** Test de integración: fixture resuelto desde la raíz del repo (busca settings.gradle.kts hacia arriba) — independiente del CWD
      (`CodegenPipelineIntegrationTest.kt:24-33`) — mismo antipatrón eliminado
      en el pipeline; además es la ÚNICA suite del CLI.
- [x] 🟡 **S** `-Xskip-metadata-version-check` global ✅ (2026-10-16) — eliminado
      (`cli/magec-cli/build.gradle.kts`); el CLI compila, pasa tests y genera el
      shadowJar sin él, así que una incompatibilidad de metadatos volverá a ser
      un error en vez de enmascararse.
- [x] 🟡 **S** Prompts: se mantiene `prompt()` propio — ya gestiona EOF/Ctrl+D (null→default); el `option().prompt()` de Clikt exigiría reestructurar el flujo interactivo de init/create sin beneficio real. Decisión documentada.
- [x] 🟡 **S** Handler global de excepciones en `main()` ✅ — excepciones no-Clikt
      reportadas como "magec: unexpected error: …" con exit 1; stack trace
      completo tras `MAGEC_DEBUG=1`.

---

## 2. Codegen, runtime y plantillas

### Hecho (✅ `7ba003f`)
- Escapado de literales Kotlin: `data.baseUrl`, `apiKeyName`, nombre de env
  (con fix funcional del prefijo `secret:`), defaults de campo
  (`EntityGenerator.kt:89`).
- `rootProject.name` saneado para scripts Gradle; `android:label` con escape XML.
- Guardas de colisión: `id` auto omitido si el usuario lo define; choque con
  columnas de sync (`syncState/serverId/deletedAt/version`) → error claro.
- Colores Compose en ARGB correcto (`0xFFrrggbb`); antes `0xRRGGBBFF` ponía el
  alpha en canal equivocado (temas casi transparentes); normaliza `#RGB`.

### Pendiente
- [x] 🔴 **M** **Sanitizador central de identificadores** (`SemanticValidator`):
      ✅ este commit — validación fail-early de entity/field/screen/setting
      names (regex + ~40 keywords Kotlin) con sugerencias; colisiones
      snake_case entre campos del mismo entity (recursos/tablas AAPT);
      summary keys vs props reservadas del UiState en FORM. Verificado:
      4 errores accionables en spec malicioso, ejemplos intactos.
      Restante fino: widgetPropertyName vs isLoading (codegen).
- [x] 🔴 **M/L** **F1 — reglas SEL reales** ✅ (`2ac9392` + goldens 2026-09):
      RulesGenerator transpila cada regla a función Kotlin tipada (item/collections/settings
      como parámetros); golden tests en `codegen-app/src/test/.../RulesGeneratorTest.kt`.
      **Bug real cazado por los goldens y corregido en SelTranspiler**: la guarda
      de nullables se aplicaba a comparaciones de igualdad, generando
      `x != null && (x == null)` para `x == empty` (reglas count-where vacuamente
      ciertas) y guardas absurdas sobre `count()` (Int no nulo). Ahora las guardas
      solo cubren operadores de ordenación y desreferencias de campos nullables;
      `== empty`/`!= empty` nunca se guardan. Cubierto por 6 tests nuevos en
      SelTranspilerTest.
- [x] 🟠 **M** Icon subsetting ✅ — CodegenUtils.collectUsedIcons/canUseCoreIcons; GradleGenerator emite material-icons-core cuando el set usado (acciones+empty+runtime+builtins) ⊆ core; runtime y defaults de EmptyScreen migrados Inbox/Error→Info/Warning (core). Verificado: app core-only 22.8→15.0 MB debug; taskflow mantiene extended.
- [x] 🟠 **M** Dependencias condicionales ✅ — paging eliminado (sin referencias en generado/runtime), coil solo con campos image (import + dep), ktor/auth/datastore ya condicionales. Debug core-only: 15.0→14.5 MB
      (`GradleGenerator.kt:437-448`): no emitir Ktor/WorkManager/
      security-crypto/coil/datastore cuando `backend != REST` u offline
      (el módulo app sí condiciona, el runtime arrastra todo). `SyncWorker` jamás
      se referencia desde apps generadas.
- [x] 🟠 **S** Proguard fino ✅ — ktor/koin confían en consumer-rules (solo dontwarn), runtime a keepnames; release 3.2→2.15/2.33 MB. Smoke-test device pendiente:
      `-keep io.ktor.** {*;}` (`GradleGenerator.kt:278,285`) a keeps mínimos
      para que R8 recorte en release.
- [x] 🟠 **M** Wizard real ✅ commit posterior al de Web endurecido parcial ✅ este commit — navegación por encabezados h1-h6 (2.4.1 bypass-blocks dentro del contenido embebido: colector JS + prev/next con foco y scrollIntoView + liveRegion), settings de seguridad (file/content access OFF, mixed-content NEVER), Koin por-tipo corregido (bug latente: VMs sin args recibían get()). Restante: Wizard/Custom reales, heading-nav en nativo
      ausente, `javaScriptEnabled=true` sin safe-browsing/allowlist de dominios
      (`ScreenGenerator.kt:1542-1574`).
- [x] 🟠 **S** Detail acciones no soportadas → error de validación (fail-early, sugerencia incluida)
      (`ScreenGenerator.kt:1222 else -> {}`) → error de validación.
- [x] 🟠 **S** Colores crudos en colors.xml → normalizeHex (#RGB→#RRGGBB, alpha descartado, inválido→default; coincide byte-a-byte con Compose)
      → normalizar con la misma lógica `composeArgb` (hex inválido = fallo AAPT).
- [x] 🟡 **S** Solucionador de contraste muerto eliminado (ensureContrastAAA sin referencias)
      (`AppGenerator.kt:437-491`, cero llamadas; el real vive en
      `runtime/ui/MagecTheme.kt:33-54`) — o cablearlo a `colors.xml` si se quiere
      contraste también ahí. Decidir: borrar (limpieza) vs integrar.
- [x] 🟡 **S** SQL/rutas con nombres inválidos: cubierto por el sanitizador central (nombres no-identificador se rechazan antes de codegen).
- [x] 🟡 **M** Migrar cuerpos string-crudos dentro de KotlinPoet a `CodeBlock` ✅
      (2026-10-16) — todo el codegen (entity/screen/app) usa `%T`/`%M`/`%S` en
      vez de nombres cualificados escritos a mano dentro de los strings
      generados: los imports los gestiona KotlinPoet (antes el código generado
      arrastraba `androidx.compose.material3.ModalNavigationDrawer(`, etc.). Los
      módulos DI (`screenModule`/`runtimeModule`/`networkModule`/`settingsModule`)
      pasan de `buildString { append(...) }` a `CodeBlock.builder()`; el
      `viewModel { }` de cada pantalla usa `%T`. Verificado: tests de codegen
      actualizados + APK de Puntal compila con imports limpios.
- [x] 🟡 **S** Medir APK release con R8: ✅ este commit — **3.2 MB release**
      (vs 22.8 MB debug); requería añadir `-dontwarn` de anotaciones
      opcionales (errorprone/checkerframework/javax.annotation) al
      proguard generado. Paper EN+ES actualizado con ambas cifras.
      Pendiente: smoke-test en dispositivo de la build release.
- [x] 🟡 **S** `indexOf(widget)` O(w²) → `withIndex()`; widgetPropertyName ahora esquiva props reservadas del UiState (colisión → sufijo `_w<índice>`).
- [x] 🟠 **L** Runtime como AAR ✅ — `com.magec:magec-runtime-android:0.3.0` vía publishToMavenLocal (opt-in dev); detección en CodegenPipeline (groupId con puntos→ruta Maven, bug cazado por micro-test); apps consumen artefacto (mavenLocal + dep) sin copiar fuentes; fallback a fuentes si no publicado; `doctor` muestra estado y comando de publicación. Runtime alineado: minSdk 24 e icons-core (evitaba arrastrar extended transitivo: 21.5→15.0 MB debug AAR). Coste AAR vs fuentes: +0.5 MB.
- [x] 🟠 **S** `format: uri` del schema **no se verifica** por defecto
      ✅ `37a142b` — FORMAT_CHECKER en server (+`rfc3987` en requirements, fail-loud
      bajo token) y formats condicionales para defaults tipados (date/time/email/uri)
      en appspec-v1.json; copias sincronizadas. Queda la validación explícita
      URI en codegen como defensa en profundidad.
- [x] 🟡 **S** `os.environ.copy()` → whitelist mínima ✅ `5f09e18` (+MAGEC_RUNTIME_DIR auto).
- [x] 🟡 **S** XSS latente en `ms-guide` vía `unsafeHTML(marked(md))` ✅ (2026-10-16) —
      documentado en el código: contenido estático propio (`docs/studio.md?raw`),
      nunca input de usuario; sanear con DOMPurify si algún día se vuelve dinámico.
- [x] 🟡 **S** Preview: `style="background:${theme.primary}"` sin validar + inputs hex
      aceptan basura hasta ajv ✅ (2026-10-16) — `model/color.ts`
      (`normalizeHex`/`isValidHex`): el preview y los swatches sanean antes de
      inyectar en `style`, el input hex marca `aria-invalid` y corrige al perder
      el foco; 4 tests vitest (`color.test.ts`).

---

## 4. Studio frontend

- [x] 🔴 **M** **Capa de modelo para renames**: ✅ `e85c35c` — módulo puro
      `studio/src/model/rename.ts` + editores delegando; cubre SEL
      (`rules`, `computed`, `visibleIf/enabledIf`, `summary`, expresiones de
      widgets), `items.*`, `fields[]`, `filter[].field`, `search[]`,
      `sort`, navegación y `navigate` anidados en `onSuccess/onError`.
      Reglas solo se reescriben si el campo es único global (ambigüedad →
      lo detecta el validador). 8 tests dorados con vitest (`npm test`).
      Restante fino: `detail.label`, claves de Settings, parser completo de SEL.
- [x] 🟠 **S** Round-trip YAML corrompe fechas (verificado): ✅ este commit
      Frontend: `yaml.load(text, { schema: JSON_SCHEMA })` (fechas quedan strings).
      Server: loader `SafeLoader` sin resolver de timestamps (mismo criterio;
      necesario tras añadir `format: date` — si no, falsos 422). Política de
      normalización de dump documentada en el código.
- [x] 🟠 **S** `npm audit` ✅ `7421d30` — vite 6→8; 0 vulnerabilidades.
- [x] 🟠 **S** Accesibilidad modal guía ✅ `df26d34` (trap+inert+aria-modal):
      está abierta (hoy el Tab escapa); IDs de TOC únicos (`slug()` puede
      duplicar); patrón ARIA tabs completo (`tabpanel` + flechas);
      atributo basura `}` en `ms-app.ts:163`.
- [x] 🟠 **S** Rendimiento validación ✅ — memoización por contenido en validateSpec (3 tests); restante:
      `toYaml` (hoy clone+validate+dump **por tecla**), memoización por versión
      de spec; mapear `instancePath` de ajv → error inline en la tarjeta/campo
      con click-para-saltar (hoy lista plana).
- [x] 🟠 **S/M** Persistencia+undo ✅ — autosave debounced 300ms (storage inyectable), restauración al abrir con anuncio, Ctrl/Cmd+Z global fuera de campos de texto (setSpec/import también deshacible, stack 50), beforeunload con dirty. Restante:
      si dirty), undo/redo (snapshots baratos: ya hay `structuredClone`),
      multi-proyecto.
- [x] 🟡 **M** Refactor `ms-editor-screen.ts` ✅ (2026-10-16) — de 719 → 311
      líneas: `action-editor.ts` (acciones reutilizadas en actions/onSave/
      onDelete), `widget-editor.ts` (dashboard), `section-editor.ts` (settings)
      y `field-helpers.ts` (`renderStringList` compartido). Los tres editores
      reciben la lista nueva por callback, así el commit sigue siendo una sola
      mutación undo-friendly. `tsc`, 22 vitest y `vite build` verdes.
- [x] 🟡 **S** Backend volátil ✅ — 404/401 en el poll son ahora terminales con
      mensaje accionable ("server restarted? Submit the build again"); el botón
      deja de quedarse en "Building..." para siempre. (Cola persistente sqlite:
      sigue siendo opcional.)
- [x] 🟡 **S** BUILD_ROOT desacoplado de la profundidad ✅ (2026-10-16) — el
      comentario ya documentaba que el CLI resuelve su runtime solo; añadido
      **precheck temprano** en `build_jobs._run`: si `MAGEC_CLI` no existe, el
      job falla al instante con la ruta y la instrucción, en vez de un
      "command not found" opaco tras encolarse. 4 tests pytest nuevos.
- [x] 🟡 **S** Props muertas: ✅ (2026-10-16) `appName` de `ms-inspector`
      eliminado (se pasaba y nunca se leía) junto con su uso en `ms-app`.
- [x] 🟠 **S** Drift de schema en Studio ✅ (2026-09) — tipo `custom` eliminado de
      `types.ts` y `SCREEN_TYPES` (el schema lo eliminó en `77ee2ad`; elegirlo
      producía un error de validación irreparable).
- [x] 🟠 **S** Drift del vocabulario de acciones ✅ (2026-10-16) — `logout`,
      `startWorker`, `submitForm`, `refresh` seguían en el enum del schema y en
      `action-editor.ts`/`types.ts` aunque el modelo no los acepta (elegirlos
      en el Studio producía un spec que el compilador rechaza). Eliminados;
      añadidos `showChoose`/`if` con sus editores (título, mensaje, dos
      opciones, plugin/acción, permiso, condición). Nuevo test
      `SchemaModelParityTest`: enums y propiedades del schema == modelo, y las copias
      del Studio byte-idénticas a la canónica.
- [x] 🟠 **S** Drift de propiedades del schema ✅ (2026-10-16) — el schema no
      conocía capacidades reales y declaraba otras fantasma. Añadidos a
      `screen`: tipo `plugin` y props `plugin`/`screen`/`params`/`events`
      (+`$defs/eventSubscription`); **eliminados** los fantasma `auth`
      (top-level), `entity.permissions`, `action.worker`/`constraints` y
      `$defs/permissionLevel`. El Studio ya puede autorar pantallas `plugin`
      (editor de plugin/screen/params). `SchemaModelParityTest` ahora compara
      **todas** las propiedades de AppSpec/Entity/Screen/Action/Setting con los
      serial names del modelo, así que cualquier drift futuro falla en CI.
      Ampliado (2026-10-16): también compara objetos anidados
      (`theme`/`data`/`plugins.items`/`navigation.tabs/routes`) y **13 enums**
      (FieldType, SettingType, FormLayout, FilterType, WidgetType/Kind, Backend,
      AuthType, ApiKeyLocation, PluginSource, DarkMode, Rounding, NavigationType).
      Cazó más fantasma: `theme.font`, `data.env`, `plugins.url`/`ref` (y faltaba
      `plugins.config`); `rail` sale del enum de navegación (rechazado por el
      validador, como login/register). Sincronizado en el Studio (`types.ts`,
      `ms-editor-navigation.ts`).
- [x] 🟠 **S** Vocabulario `use:` unificado ✅ (2026-10-16) — el enum del schema
      no incluía `microphone` (el validador/codegen sí), así que el Studio
      rechazaba specs válidos (p.ej. `examples/puntal`). Nuevo `UseCatalog` en el
      modelo (token → permisos) es la única fuente: la usa el schema (enum), el
      `CodegenPipeline` (manifiesto, antes 10 `if` hardcodeados) y el validador
      (token desconocido = error accionable, antes se ignoraba en silencio).
      Test de paridad del enum + 2 tests del validador. Además `app.minSdk`/
      `targetSdk` dejan de ser `required` (el modelo les da default).
- [x] 🟠 **S** Editor de Backend/Plugins en el Studio ✅ (2026-10-16) — el Studio
      no podía autorar `data:` (backend REST) ni `plugins:` (sistema de plugins,
      capacidad estrella) ni `secrets:`; se conservaban en el round-trip pero no
      eran editables. Nuevas secciones "Backend" (`data`+`secrets`) y "Plugins"
      (`id`/`version`/`source`/`config`) + defaults de pantalla `plugin`.
      Coherencia añadida: `data.auth: bearer` sale del schema/Studio (rechazado
      por el validador sin login real) y el patrón de `data.apiKey` acepta
      `secret:` y `secret.` (el ejemplo Puntal usa el punto). 2 tests vitest
      nuevos.
- [x] 🟠 **S** Defaults vacíos + ejemplos vs schema ✅ (2026-10-16) — los
      defaults tipados (`email`/`time`/`url`/`date`/`datetime`) ya aceptan `""`
      ("sin default"), que `examples/expenses` necesitaba. Nuevo
      `ExamplesSchemaTest` valida **todos** los `examples/*/app.yaml` contra el
      schema publicado con `json-schema-validator` (dependencia que estaba
      declarada y sin usar), así que un spec que compila pero el Studio rechaza
      falla en CI.
- [x] 🟠 **S** `STUDIO_TOKEN` inutilizable desde la SPA ✅ — el front ahora envía
      `X-Studio-Token` (localStorage `magec.studioToken`); ante 401 en Build pide
      el token una vez y reintenta; la descarga del APK va por fetch+blob (un `<a>`
      no puede enviar headers).
- [x] 🟡 **S** `setSpec()` no persistía ✅ — import/draft-restore ahora programan
      el autosave (cerrar la pestaña justo tras importar ya no pierde el spec);
      test añadido en `store.test.ts` (15/15 vitest).
- [x] 🟡 **S** Deduplicar schema ✅ (2026-10-16) — en lugar de generar `public/`
      en build, `SchemaModelParityTest` (módulo schema) exige que las copias
      del Studio (`src/schema`, `public/schema`) sean **byte-idénticas** a la
      canónica y que el enum coincida con `ActionType`; el drift ya no puede
      pasar desapercibido. (`dist/` es git-ignored, se regenera.)
- [x] 🟠 **M** **Tests**: vitest ✅ `e85c35c` + color/acciones/yaml (22/22) — añadido
      `tests/yaml.test.ts` (fechas como strings con JSON_SCHEMA, top-level no-mapa,
      round-trip de `showChoose` `then`/`else`); store ya cubierto (undo/autosave/
      import/corrupto). pytest del server ✅ (2026-10-16) —
      `studio/server/test_build_jobs.py` (4 casos: precheck de CLI, éxito con APK,
      exit 0 sin APK, exit≠0) con `requirements-dev.txt`. Resta el smoke E2E (harness CDP).

---

## 5. Consistencia docs ↔ código

- [x] 🟡 **S** `docs/guide.md:48`: `darkMode: system|light|dark` — ✅ este commit,
      alineado con schema (`system|always|never`).
- [x] 🟠 **S** `AGENTS.md`: afirma que relation se renderiza como **dropdown**;
      en dispositivo se observó `MagecOutlinedTextField` plano. ✅ este commit:
      doc corregida (texto plano, dropdown pendiente → §3 W3). El picker
      real queda como ítem de producto en §3/W3.
- [x] 🟡 **S** README raíz ✅ — `dashboard`/`plugin publish`/`plugin create` ya
      figuran como *(planned)* en la tabla de comandos.
- [x] 🟡 **S** `ARCHITECTURE_FINAL2.md:954` describe dashboard loopback+token ✅
      (2026-10-16) — añadida nota de "Estado real": dashboard y `plugin
      publish/audit` fallan honestamente hasta implementarse; `magec lint`,
      `magec plugin build/test` no existen.

---

## 6. Olas de ejecución propuestas

| Wave | Contenido | Criterio de aceptación |
|------|-----------|------------------------|
| **W1 — Higiene (quick wins S)** | F2/F6, YAML fechas, npm audit, focus trap/tabs/`}`, props muertas, darkMode doc, README comandos, borrar contraste muerto, relajar BUILD_ROOT + prechecks, dedup schema, pins requirements, whitelisting env subprocess | Build+tests verdes; guía accesible con teclado puro; sin CVEs high |
| **W2 — Correctitud crítica** | Sanitizador identificadores + unificación snake + unicidad recursos; **reglas SEL reales** (o rechazo explícito); capa de renames frontend + tests; rechazar plugins inertes; Detail acciones desconocidas → validación | Specs inválidos fallan EN VALIDACIÓN con mensaje accionable; renames no dejan referencias rotas (tests); reglas se evalúan (test golden) |
| **W3 — Promesas de producto** | Wizard real, Web endurecido, Custom hook o baja de schema, icon-subsetting + deps condicionales + proguard fino, codegen incremental + config cache, GradleRunner streaming, ErrorMapper ampliado, doctor completo, persistencia/undo Studio, split componentes | APK debug ≤ ~5 MB con icons-core; rebuild <20 s; wizard crea registros reales; cero referencias a features fantasma |
| **W4 — Infra opcional** | Runtime AAR (L), cola persistente builds, multi-proyecto Studio, CI completo (cli tests + studio vitest/pytest + build demo app) | Pipeline CI verde en PR |

---

### Auditoría experiencial profunda (blind-auditor + TalkBack, dispositivo real)

- Pipeline operativo: BlindAuditorService instalado/habilitado junto a
  TalkBack; sesiones navegate sobre TaskFlow ejecutando pasos reales.
- **2 violaciones WCAG detectadas por el agente ciego** en el dashboard
  generado: stat "0" sin nombre (4.1.2) y label/valor como nodos
  separados (1.3.1). Fix aplicado en codegen: Card de stats con
  `semantics(mergeDescendants=true){contentDescription}`.
- Mejora derivada: la huella incremental ahora incluye el digest del
  propio jar CLI — cualquier cambio de generador invalida la caché
  automáticamente (el skip había ocultado el fix anterior).
- ✅ VERIFICADO EN TALKBACK REAL: la semántica correcta era
  **clearAndSetSemantics** (mergeDescendants dejaba pasar los textos
  hijos concatenados). Secuencia capturada por el servicio:
  "Total tasks: 0" → "Overdue: 0" → "Completed: 0", un foco/una
  locución, sin ecos. Lecciones de la cadena: addComposeImports necesitaba
  clearAndSetSemantics (el build fallaba y el install -r "Success" del
  APK viejo engañaba — comprobar lastUpdateTime); el detector de
  violaciones del LLM recibe eventos crudos → echo-suppression añadida
  en _format_temporal_sequence.

## 6b. Smoke-test en dispositivo (hecho)

- Release R8 fino **instalada y viva** en hardware real: wiztest (AAR,
  icons-core) PID estable >5 min; taskflow (extended) igual — `Status:
  ok`, sin entradas en crash-buffer. El proguard fino es seguro al
  arranque y el runtime-AAR funciona.
- Wizard end-to-end verificado por uiautomator: Step 1/2 → título →
  Next → Step 2/2 → Save → lista "1 results" (persistencia Room ✓).
- 🟢 Bug menor RESUELTO: fallback de título = title/name/label → primer campo texto → id. Verificado en dispositivo ("Compra galletas" como headline).

## 7. Vínculo con las afirmaciones del paper

| Afirmación en riesgo | Origen | Acción |
|----------------------|--------|--------|
| "rules: {nombre: SEL}" documentado en AGENTS.md/guía | F1 | W2 obligatorio antes de difundir el contrato |
| Tabla de garantías por tipo de pantalla (Web/Wizard/Custom reducidas) | §2 | Ya declarado honestamente en el paper; si W3 completa tipos, actualizar tabla |
| "~20 MB APK" (medido en debug con icons-extended) | §2 | ✅ RESUELTO — paper actualizado: **3.2 MB release+R8** (22.8 MB debug, honesto); icon-subsetting queda como mejora de debug en W3 |
| Contraste AAA "por construcción" en colores.xml | §2 (colors crudo) | Normalizar hex en ResourceGenerator (W2) |
| "relation se renderiza como dropdown" (AGENTS.md) | §5 | ✅ RESUELTO — dropdown real implementado (RelationOption + ExposedDropdownMenu, labels por campo título); AGENTS.md verificado contra código |

---

## 8. Plataforma: Plugins de fábrica + Mini-apps (W5+)

> Origen: 2026-10 — análisis de megaApp/tentodo. Objetivo: Magec pasa de
> "generador de apps" a "plataforma modular e infinita". Dos niveles:
> plugins compilados (de fábrica) y mini-apps instalables (store interno).
> Documentación completa en `docs/MINIAPP-INDEX.md` (~90 docs de diseño).

### Estado

| Fase | Contenido | Estado |
|------|-----------|--------|
| **P1 — Plugins de fábrica** | `MagecPlugin` + `PluginRegistry` + 10 plugins esenciales (payments, analytics, push, maps, chat, social-auth, file-storage, sync, i18n, theme) + integración AppGenerator/NavGraph + tests | ✅ **verificado E2E** (`c0af845`): app real con 4 plugins compila y produce APK; 13 tests de runtime + 5 goldens de codegen; criterio de aceptación P1 cumplido |
| **P1.5 — Gating de compilación** | Cada plugin es un módulo AAR publicable (`runtime/plugins/magec-plugin-*`); `miniapps` es una capacidad declarada. El codegen solo declara/copia los módulos usados (`PluginCatalog`, validación bloqueante de ids). El APK no contiene plugins no declarados | ✅ **verificado E2E** (`fad4cfe`): app con `payments`+`miniapps` → solo `PaymentsPlugin` + runtime de mini-apps en el APK; app sin plugins → cero clases de plugin; modo fuentes (sin mavenLocal) también filtra |
| **P1.6 — Pantallas de plugin + port Puntal (Fase A/C)** | `screens: {type: plugin, plugin, screen, params}` (F7-lite): el NavGraph renderiza `PluginScreenRoute`; pluginScreen con params; validación bloqueante (plugin declarado + pantalla existente); permisos de plugin al manifest. Plugins reales: `keyvalue` (TinyDB), `tts` (TextToSpeech), `sensors` (acelerómetro/giro/magnético/luz/podómetro + suavizado), `canvas` (dibujo libre + export PNG/base64), `http` (GET/POST + JSONPath, usable ya con F2) | ✅ **verificado E2E**: app con 4 plugins + 4 pantallas en tabs compila y produce APK; 57 tests nuevos; validaciones con sugerencias accionables |
| **P1.7 — F2 `type: call`** | Botones que invocan acciones de plugin desde app.yaml: params literales / `=expr` SEL (campos de detail, form state) / `${result.<clave>}` en cadenas; `onSuccess`/`onError` con `set` tipado (detail `setField`, form `setFromResult`), `navigate`, `back`, `openUrl`, `share`, `showSnackbar`, `call` anidado; errores → snackbar; validación bloqueante (acción existente, plugin declarado, campos válidos, plantillas solo en cadenas) | ✅ **verificado E2E**: app con `tts.speak` + `keyvalue` desde form/detail compila y produce APK; validaciones E2E con sugerencias; ejemplos limpiados de `onSuccess` inerte |
| **P1.8 — F6 secretos + plugin `openai`** | `secrets:` resueltos en build desde `.env.local` (git-ignored) o entorno; inyectados como `Secrets.kt`; referencias `secret.NAME` en config de plugins y params; error bloqueante con la lista completa de secretos que faltan; `data.apiKey` usa el mismo mecanismo (el `System.getenv` runtime inerte desaparece). Plugin `openai` compatible con cualquier endpoint OpenAI (OpenRouter/Groq/Ollama/vLLM): `converse` (chat + visión multimodal), `transcribe` (Whisper), `speak` (TTS), `generateImage` (b64), `reset`; pantalla de chat incluida | ✅ **verificado E2E**: app con key en `.env.local` y `openai` contra OpenRouter compila y produce APK (Secrets.kt + `Secrets.OPENAI_API_KEY` en config); sin `.env.local` falla con *"Missing secret(s): OPENAI_API_KEY"*; 19 tests nuevos |
| **P1.9 — Capacidades de dispositivo (`speech`, `sound`, `camera`) + cadenas anidadas** | `speech.listen` suspende hasta obtener la transcripción (servicio del dispositivo, parciales en pantalla, errores legibles por código); `sound.tone` sintetiza PCM en el dispositivo (4 formas de onda, notas → frecuencia, envolvente anti-clic) + `play`/`stop`/`vibrate`; `camera` captura con la cámara del sistema (MediaStore en Android 10+, miniatura informada en ≤ 9) y `toBase64`/`info` con muestreo y orientación. El validador pasa de "un nivel" a **cadenas anidadas hasta 4 niveles** (los callbacks solo en `call`), que es lo que ya emitía el codegen (`pluginResult0/1/2…`) | ✅ **verificado E2E**: app con 5 plugins y 4 pantallas de plugin en tabs compila y produce APK; cadena real `camera.toBase64 → openai.converse(imageBase64) → set respuesta`; permisos RECORD_AUDIO/VIBRATE/INTERNET solo por los plugins declarados; 34 tests nuevos |
| **P1.10 — Capacidades (`media`, `translate`, `webview-plus`, `alarms`)** | `media`: reproductor audio/vídeo con `MediaPlayer` + `SurfaceView` (play/pause/resume/stop/seek/state, pantalla con superficie y barra de posición). `translate`: ML Kit on-device (modelo por idioma bajo demanda, `wifiOnly`), sin nube. `webview-plus`: navegador real (JS, DOM storage, vídeo a pantalla completa, subida de ficheros, WebRTC con permisos, bloqueo de hosts por sufijo, acciones sobre la sesión abierta). `alarms`: recordatorios con `AlarmManager` (exactas si el sistema lo permite; inexactas informadas), notificación, reprogramación tras reinicio; receivers declarados por `manifestXml` del catálogo (modo copia no copia manifiestos). Tokens `use: [camera, microphone]` para permisos directos | ✅ **verificado E2E**: app con 9 plugins y 7 pantallas de plugin (APK), manifiesto con receivers y permisos por plugin, ML Kit transitivo en modo artefacto y condicional en modo copia, `translate.text → tts.speak` y `speech.listen → alarms.schedule` generados; 24 tests nuevos |
| **P1.11 — Plugins de fábrica reales u honestos** | Los 10 plugins de P1 eran fachadas (éxito sin efecto). Ahora: `analytics` (almacén local + dashboard real), `file-storage` (ficheros app-private con FileProvider para compartir), `maps` (intents geo/navegación con fallback OSM), `payments` (pasarela externa con plantilla de URL), `theme` (modo claro/oscuro persistente y reactivo en toda la app vía `ThemeManager` del core), `i18n` (idioma por app con `LocaleManager` en Android 13+, error honesto por debajo; `localeConfig` generado). Los que necesitan servicio externo (`push` FCM, `social-auth` OAuth, `chat`/`sync` backend) **se retiran del catálogo** hasta tener implementación real: declararlos es error de build con el motivo (`PluginCatalog.unavailable`). Nuevo `requiredConfig` para exigir config (`payments.checkoutUrl`, `i18n.languages`) | ✅ **verificado E2E**: app con los 6 plugins reales (APK), manifiesto con FileProvider + `localeConfig`, `res/xml` generados, `Theme.kt` con `ThemeManager.isDark`, y validación bloqueante probada para `push` y `payments` sin config; 684 tests |
| **P1.12 — F3 eventos en streaming** | Bus de eventos en `PluginRegistry` (`registerEvent/getEvent/registeredEvents`, mapas planos como las acciones). DSL `events:` en detail/form con `throttleMs` y `onEvent` (cadenas hasta 4 niveles, `${event.x}` conviviendo con `${result.x}` anidado, variables propias `event0/event0Result0`). Eventos reales: `tts.done` (solo `onDone` nativo, `stop()` no emite), `sensors.motion` (mismas claves que `read`, sin snapshot vacío inicial), `media.completed` (sin `loop`). Validación bloqueante (evento existente, plugin declarado, throttle 0..60000, `motion` ≥ 100, `onEvent` no vacío, plantillas en su ámbito). Paridad en mini-apps (modelo + ejecutor + host + validación en instalación contra `registeredEvents()`) | ✅ **verificado E2E**: app con 3 suscripciones (motion→set con sample, done→snackbar+call anidado, completed→snackbar) compila en modo artefacto y copia; el E2E cazó dos bugs reales del codegen (AAR obsoleto, `event0.data` vs `event0`) |
| **P1.13 — F4 componentes embebidos** | `Screen.fields: List<FieldRef>` admite strings o `{component: {plugin, component, props}}` (serializador portable sobre `YamlNode`, compatible hacia atrás). Contrato `PluginComponent` (`id`, `propKeys`, `render(props, onEvent)`) + registro. Plugin real `palette` (`swatches`: parse hex puro, cuadrícula accesible 48dp, error honesto sin colores válidos). Codegen mezcla campos y componentes en orden del YAML (form/detail; `selected` vivo; `setFromResult`/`setField` generados aunque no haya botones `call`). Validación bloqueante (componente existente, plugin declarado, `field` con campo real, props conocidas, solo form/detail; nombres planos desconocidos ya no se silencian). Paridad en mini-apps (modelo + host + validación en instalación) | ✅ **verificado E2E**: app con paleta en form y detail compila en modo artefacto y copia; el E2E cazó el `setFromResult` condicional ausente; 4 errores de validación probados con índice y sugerencia |
| **P1.14 — F5 permisos runtime** | `requestPermission` deja de ser no-op silenciado: botón real con `RequestPermission()` (estado inicial `checkSelfPermission`, ramas granted/denied con vocabulario de cadenas sin `${result.x}`, snackbar honesto sin `onError`, `POST_NOTIFICATIONS` pre-33 = concedido). Fuente única `KnownPermissions` (+ espejo `MiniAppPermissions`). Validación bloqueante (solicitable, declarado en `use:`/plugins, solo detail/form). Paridad en mini-apps (botón con launcher en el host + validación en instalación contra el PackageManager del anfitrión) | ✅ **verificado E2E**: app con permisos en detail y form compila en modo artefacto y copia (cazó el AAR obsoleto de miniapp); 6 errores de validación probados contra el CLI real |
| **P1.15 — Auditoría integral (5 agentes) y fixes** | Revisión línea a línea de DSL/validador, codegen, runtime, plugins y CLI. Corregidos: colisión de variables con `call` hermanos (B1), wizard sin runtime de acciones (call/permission/events, paso 0 condicional), tipos sin rama en form (`time`/`location`/`relationList`/`decimal`/`boolean` nullable), setters generados cuando solo escriben eventos, DI de dashboard multi-entidad, params de ruta ≠ `id` (+ validación de un solo param), defaults de `decimal`/`location`/`relationList`, `loadRelationOptions` invocado (dropdowns vacíos), `set` de detail con SEL, `navigate` sin `/id` en rutas sin params, launcher de permisos en composición incondicional, acciones form/wizard no soportadas ahora bloqueantes, `PendingIntent` inmutable (crash API 31+), leaks de `MediaPlayer` en prepare fallido, `file://` en media, sensors sin soltar listeners al salir, TTS con doble colector, `CancellationException` respetada en OpenAI/translate, install de mini-apps valida contra staging (una actualización mala ya no borra la versión buena), caché del intérprete invalidada, path traversal de `screenId`, `PluginRegistry` concurrente, registro de mini-apps con copia de corrupción y escritura atómica, IO de installs fuera de Main, Koin tolerante en rutas de plugin, JSON no primitivo sin crash | ✅ **verificado**: 877 tests; E2E integrador (siblings, wizard, events que escriben, relation init, dashboard 2 entidades, ruta `slug`, tipos nullable) compila en modo artefacto y copia; 3 negativos nuevos probados contra el CLI |
| **P2 — Mini-apps** | **Puente mini-apps ↔ capacidades (M1–M4) ✅**: acciones reales (`call` a plugins del anfitrión con `=campo`/`${result.x}`, cadenas hasta 4 niveles, `set`, `navigate` relativo, `back`, `openUrl`, `share`, `showSnackbar`), pantallas `type: plugin` con `NavController`/`params`, `uses:` verificado en instalación contra `PluginRegistry.registeredIds()` con rollback, WebView real en `type: web`, navegación lista→detalle con `recordId`, estado de formulario conservado, instalación de paquetes de `assets/miniapps` al arrancar e informe de fallos. Kit de autoría: `examples/miniapps/dibujo-ia` (lienzo → visión IA → voz). Pendiente: store remoto (P3) y firma/hash desde red | ✅ **verificado**: ejemplo real instalado con el manager real (tests de integración), E2E artefacto+copia con `miniapps`+`canvas`+`openai`+`tts`; 728 tests |
| **P2.1 — Paridad de acciones en mini-apps** | `showDialog`/`if`/`requestPermission` ya estaban; faltaba `showChoose` (introducido en la app el 2026-10-15 y no espejado). Añadido al modelo, al ejecutor (defensa en cadenas), al host (botón autocontenido con diálogo de dos opciones) y a la instalación (`verifyChoose`: `message` + exactamente dos `options`, solo list/detail/form/wizard, sin anidar) | ✅ **verificado**: 6 tests nuevos (ejecutor + capabilities); el módulo compila |
| **P3 — Store interno** | API REST + SPA de catálogo + publicación | ⬜ |
| **P4 — Ecosistema** | SDK de autoría + validación + firma de paquetes | ⬜ |

### Criterios de aceptación

- P1: `plugins: [payments]` en app.yaml → app compila, plugin registrado y pantallas en NavGraph.
- P2: descarga+verifica+instala una mini-app desde URL; pantalla YAML renderiza con Compose; desinstalación limpia.
- P3: catálogo con búsqueda/categorías; instalación desde UI.
- P4: terceros pueden publicar mini-apps firmadas.

### Riesgos

| Riesgo | Mitigación |
|--------|------------|
| Google Play y código dinámico | Mini-apps son datos (YAML), nunca código |
| Rendimiento de pantallas interpretadas | Budget documentado (`MINIAPP-PERFORMANCE-DESIGN.md`) |
| Superficie de seguridad | Verificación doble (hash+firma), permisos declarativos, sandbox |
