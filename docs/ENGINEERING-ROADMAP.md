# Engineering Roadmap - Magec (system quality)

> **Guiding principle:** zero stubs, mocks, placeholders or botched work. Everything
> exposed to the user or documented must really work; what does not
> is implemented or explicitly removed/rejected in validation.
>
> Origin: deep audit 2026-08 (three reports: CLI/pipeline, codegen/
> runtime, Studio full-stack). This file is the living inventory; each item
> references the original `path:line` when applicable.
>
> Legend: severity 🔴 critical - 🟠 important - 🟡 improvement - effort **S/M/L**
> - status ✅ done (commit) - ⬜ pending

---

## 0. Inventory of live "fakes" (goal: empty table)

| # | Fake | Location | Severity | Plan | Status |
|---|------|-----------|-----------|------|--------|
| F1 ✅ CLOSED | `rules:` emitted `// SEL: …` as a comment; the expression was **never evaluated** | `codegen/magec-codegen-app/.../RulesGenerator.kt` | 🔴 | Real transpilation with `SelHelper.transpileStrict` + fail-loud (`2ac9392`); golden tests in `RulesGeneratorTest` (12 cases: 4 goldens + 8 actionable errors) | ✅ |
| F2 ✅ CLOSED | `isBlocking()` always returned `true` (concept without semantics) | `cli/.../CodegenPipeline.kt` | 🟠 | Concept removed: every SemanticValidator error is truly blocking (documented in the code) | ✅ |
| F3 ✅ CLOSED | Real wizard: `steps:` (title->fields) over FormViewModel+save; ungrouped -> final step; accessible progress; validation requires entity+steps | codegen+validation | 🟢 | — | resolved (`4fe6e5f`) |
| F4 ✅ CLOSED | Custom: type removed from schema/model/codegen (honest removal; the extensions/ hook remains a possible future) | schema | 🟢 | — | resolved |
| F5 ✅ CLOSED | Plugins `source: git|maven...` accepted by the schema but **inert** (never downloaded) | `SemanticValidator` | 🟠 | Rejected in validation (`SemanticValidator.kt:1361`): only `local`/`auto`; actionable message until a registry client exists | ✅ |
| F9 ✅ CLOSED | `Widget.sort` declared but **ignored** by the codegen (silent no-op; `examples/puntal` used `sort: dia asc` with no effect) | `ScreenGenerator`/`SemanticValidator` | 🟠 | Implemented in `list` widgets (ordering before the `take(limit)`, asc/desc) + validated (real field, `list` only); codegen and validator tests | ✅ |
| F10 ✅ CLOSED | `theme.rounding` declared but **ignored** (Puntal used `rounding: large` with no effect) | `AppGenerator`/`MagecTheme` | 🟠 | `MagecTheme(cornerRadius)` -> M3 `Shapes`; the codegen maps none/small/medium/large -> 0/4/8/16 dp; codegen test; Puntal generates `cornerRadius = 16f` | ✅ |
| F11 ✅ CLOSED | `Action.validate` and `Action.cancelable` had no effect | `ScreenGenerator` | 🟡 | `onSave` with `save.validate: false` skips validation; `showChoose.cancelable: false` ignores dismissal by outside tap/Back; codegen tests | ✅ |
| F6 ✅ CLOSED | `translate` suggested the nonexistent flag `--mt` | `MagecCli.kt` (output text) | 🟡 | Text fixed (points to `--validate`, which exists); additionally `translate` now uses `fail()`: non-zero exit if app.yaml/manifest is missing or if `--validate` detects issues | ✅ |
| F7 | `dashboard` simulated a nonexistent server (infinite sleep) | `MagecCli.kt` | 🟠 | ~~False success~~ -> now fails with code 2 until implemented | ✅ `7ba003f` |
| F8 | `plugin publish/audit` faked success ("✓ All plugins verified" without verifying) | `MagecCli.kt` | 🟠 | Now honest (exit 2) until real implementation | ✅ `7ba003f` |

---

## 1. CLI and pipeline

### Done (✅ `7ba003f`)
- Real exit codes in all commands via `fail()`/`CliktError`.
- Guaranteed runtime: `MAGEC_RUNTIME_DIR` -> monorepo paths (dev) -> `~/.magec`
  -> **runtime embedded in the jar** (version-matched, independent of the cwd);
  explicit error when no source exists. Verified with a full build in a deep directory.
- `logs`: PID resolved explicitly (ProcessBuilder does not expand `$(...)`).
- `test`/`preview`: inject the SDK environment like build/run and respect the Gradle exit code.
- a failed `adb install` makes `run` fail; `doctor` checks JDK 17+ and adb.

### Pending
- [x] 🟠 **M** Single runner ✅ - sdk/GradleRunner.kt consolidates the 3 ProcessBuilders (build/run/test); always captures for ErrorMapper + filtered live streaming (PROGRESS_FILTER: > Task / e: / FAILURE). Closes the original row:
      live streaming, **timeouts** (watchdog that kills a hung `./gradlew`;
      `MAGEC_BUILD_TIMEOUT`, default 900 s, `0` disables it), capture for
      ErrorMapper and exit propagation. build/run duplication removed.
- [x] 🟠 **M** Incremental codegen ✅ - SHA-256 fingerprint (yaml+versions) in .android-generated/.magec-fingerprint; clean skip with sanity-check, --no-codegen-cache to force; 2 integration tests. Remaining config-cache:
      SHA-256(app.yaml)+CLI version+runtime hash in
      `.android-generated/.magec-fingerprint`; skip total si coincide;
      skip-if-unchanged writes otherwise; retire `--no-configuration-cache`
      >(`MagecCli.kt:445,571`). Impact: rebuilds ~45 s -> ~10-20 s.
      Note: `cleanOutputDir()` deletes all of `.android-generated` every time
      (`CodegenPipeline.kt:60,92-97`) killing Kotlin/KSP incrementality.
- [x] 🟠 **S** Cross-platform ErrorMapper ✅ - accepts / and \ separators
      (`ErrorMapper.kt:20`); does not cover Gradle/AAPT/manifest/"Execution
      failed" errors; fallback filter too narrow; `yamlLines` without IO control.
- [x] 🟡 **S** Full `doctor` ✅ (2026-10-16) - besides JDK17+/adb/device,
      it now checks cmdline-tools, accepted SDK licenses, free disk
      (>= 2 GB, `Locale.US`) and **validates app.yaml** with the same parser as
      `build` (syntax + semantics, not just existence). Consistency
      CLI<->runtime already covered by the versioned bundle.
- [x] 🟠 **S** `acceptLicenses` verifies the exit code and consumes stdout (avoids a buffer deadlock) - before:
      blindly, `SdkManager.kt:87-95`); Zip Slip in `unzip` (sanitize
      `entry.name`, lines 137-152); hardcoded cmdline-tools review (line 53).
- [x] 🟡 **S** Inconsistent appId sanitization `init` vs `create` ✅ -
      shared helper `appIdSegment()` (alphanumeric lowercase, never empty,
      never starting with a digit) used by both commands; `"My App"` already
      genera `com.magec.apps.myapp`.
- [x] 🟡 **S** Unified `magecHome` ✅ (2026-10-16) - `sdk/MagecHome.kt` is the
      single source; `BundleInstaller` and `SdkManager` read it (previously `SdkManager`
      **ignored** `magec.home`: installing the runtime into a temporary home still
      looked for the SDK in `~/.magec`), and `adbPath()` too. Test `MagecHomeTest`.
- [x] 🟡 **S** `.android-generated` centralizado ✅ (2026-10-16) —
      `CodegenPipeline.OUTPUT_DIR_NAME` is the single source; `MagecCli` uses a
      `GENERATED_DIR` alias in build/run/test/clean/translate, messages and the
      `.gitignore` template. Puntal still builds at the same path.
      Remaining: none - `reportCodegenErrors`/`reportBuildFailure` unify the
      duplicated run/build error-mapping (2026-10-16).
- [x] 🟡 **M** Logging `--verbose`/`--quiet` ✅ (2026-10-16) — `CliOutput` global +
      `emit`/`debug`; `MagecSubcommand` declares the flags on every subcommand
      (they work both before **and** after the name: `magec --quiet build` ==
      `magec build --quiet`), mutuamente excluyentes. `--quiet` silencia stdout
      (errors still go to stderr); `--verbose` dumps all the output of
      Gradle, the full build failure, the stack trace and diagnostics
      ( output path, runtime AAR vs sources). Note: `slf4j` no longer appears in the
      CLI classpath; it is not used.
- [x] 🟡 **S** Robust watch mode ✅ - take() with try/catch (closed service/interrupt -> clean exit)
      + the result of `runCycle()` is no longer ignored: explicit echo
      "rebuild OK / rebuild FAILED" after each cycle.
- [x] 🟡 **S** Integration test: fixture resolved from the repo root (searches for settings.gradle.kts upward) - independent of the CWD
      (`CodegenPipelineIntegrationTest.kt:24-33`) - same anti-pattern removed
      in the pipeline; it is also the CLI's ONLY suite.
- [x] 🟡 **S** `-Xskip-metadata-version-check` global ✅ (2026-10-16) — eliminado
      (`cli/magec-cli/build.gradle.kts`); the CLI compiles, passes tests and builds the
      shadowJar without it, so a metadata incompatibility will surface again
      as an error instead of being masked.
- [x] 🟡 **S** Prompts: the custom `prompt()` is kept - it already handles EOF/Ctrl+D (null->default); Clikt's `option().prompt()` would require restructuring the interactive init/create flow with no real benefit. Documented decision.
- [x] 🟡 **S** Global exception handler in `main()` ✅ - non-Clikt exceptions
      reported as "magec: unexpected error: ..." with exit 1; stack trace
      completo tras `MAGEC_DEBUG=1`.

---

## 2. Codegen, runtime and templates

### Done (✅ `7ba003f`)
- Escaping of Kotlin literals: `data.baseUrl`, `apiKeyName`, env variable name
  (with a functional fix of the `secret:` prefix), field defaults
  (`EntityGenerator.kt:89`).
- `rootProject.name` sanitized for Gradle scripts; `android:label` XML-escaped.
- Collision guards: auto `id` omitted when the user defines it; clash with
  sync columns (`syncState/serverId/deletedAt/version`) -> clear error.
- Compose colors in correct ARGB (`0xFFrrggbb`); previously `0xRRGGBBFF` put the
  alpha in the wrong channel (nearly transparent themes); normalizes `#RGB`.

### Pending
- [x] 🔴 **M** **Central identifier sanitizer** (`SemanticValidator`):
      ✅ this commit - fail-early validation of entity/field/screen/setting
      names (regex + ~40 Kotlin keywords) with suggestions; collisions
      snake_case between fields of the same entity (AAPT resources/tables);
      summary keys vs reserved UiState props in FORM. Verified:
      4 actionable errors on a malicious spec, examples untouched.
      Remaining fine item: widgetPropertyName vs isLoading (codegen).
- [x] 🔴 **M/L** **F1 - real SEL rules** ✅ (`2ac9392` + goldens 2026-09):
      RulesGenerator transpiles each rule into a typed Kotlin function (item/collections/settings
      as parameters); golden tests in `codegen-app/src/test/.../RulesGeneratorTest.kt`.
      **Real bug caught by the goldens and fixed in SelTranspiler**: the guard
      was applied to equality comparisons on nullables, generating
      `x != null && (x == null)` for `x == empty` (count-where rules vacuously
      true) and absurd guards over `count()` (Int is not null). Now the guards
      only cover ordering operators and dereferences of nullable fields;
      `== empty`/`!= empty` are never guarded. Covered by 6 new tests in
      SelTranspilerTest.
- [x] 🟠 **M** Icon subsetting ✅ - CodegenUtils.collectUsedIcons/canUseCoreIcons; GradleGenerator emits material-icons-core when the used set (actions+empty+runtime+builtins) is a subset of core; runtime and EmptyScreen defaults migrated Inbox/Error->Info/Warning (core). Verified: core-only app 22.8->15.0 MB debug; taskflow keeps extended.
- [x] 🟠 **M** Conditional dependencies ✅ - paging eliminated (no references in generated/runtime), coil only with image fields (import + dep), ktor/auth/datastore already conditional. Core-only debug: 15.0->14.5 MB
      (`GradleGenerator.kt:437-448`): do not emit Ktor/WorkManager/
      security-crypto/coil/datastore cuando `backend != REST` u offline
      ( the app module does condition, the runtime drags everything). `SyncWorker` is never
      referenced from generated apps.
- [x] 🟠 **S** Fine Proguard ✅ - ktor/koin rely on consumer-rules (dontwarn only), runtime to keepnames; release 3.2->2.15/2.33 MB. Device smoke-test pending:
      `-keep io.ktor.** {*;}` (`GradleGenerator.kt:278,285`) to minimal keeps
      so R8 shrinks in release.
- [x] 🟠 **M** Real wizard ✅ commit after the hardened-Web-partial one ✅ this commit - h1-h6 heading navigation (2.4.1 bypass-blocks inside embedded content: JS collector + prev/next with focus and scrollIntoView + liveRegion), security settings (file/content access OFF, mixed-content NEVER), per-type Koin fixed (latent bug: VMs without args received get()). Remaining: real Wizard/Custom, heading-nav in native
      missing, `javaScriptEnabled=true` without safe-browsing/domain allowlist
      (`ScreenGenerator.kt:1542-1574`).
- [x] 🟠 **S** Detail unsupported actions -> validation error (fail-early, suggestion included)
      (`ScreenGenerator.kt:1222 else -> {}`) -> validation error.
- [x] 🟠 **S** Raw colors in colors.xml -> normalizeHex (#RGB->#RRGGBB, alpha dropped, invalid->default; matches Compose byte-for-byte)
      -> normalize with the same `composeArgb` logic (invalid hex = AAPT failure).
- [x] 🟡 **S** Dead contrast solver removed (ensureContrastAAA with no references)
      (`AppGenerator.kt:437-491`, zero calls; the real one lives in
      `runtime/ui/MagecTheme.kt:33-54`) - or wire it into `colors.xml` if contrast is
      wanted there too. Decide: delete (cleanup) vs integrate.
- [x] 🟡 **S** SQL/routes with invalid names: covered by the central sanitizer (non-identifier names are rejected before codegen).
- [x] 🟡 **M** Migrate raw-string bodies inside KotlinPoet to `CodeBlock` ✅
      (2026-10-16) - all codegen (entity/screen/app) uses `%T`/`%M`/`%S` in
      instead of hand-written qualified names inside the generated strings;
      KotlinPoet manages the imports (previously the generated code
      dragged `androidx.compose.material3.ModalNavigationDrawer(`, etc.). The
      DI modules (`screenModule`/`runtimeModule`/`networkModule`/`settingsModule`)
      move from `buildString { append(...) }` to `CodeBlock.builder()`; the
      each screen's `viewModel { }` uses `%T`. Verified: codegen tests
      updated + Puntal's APK compiles with clean imports.
- [x] 🟡 **S** Measure the R8 release APK: ✅ this commit - **3.2 MB release**
      (vs 22.8 MB debug); required adding `-dontwarn` for generated
      opcionales (errorprone/checkerframework/javax.annotation) al
      proguard annotations. EN+ES paper updated with both figures.
      Pending: device smoke-test of the release build.
- [x] 🟡 **S** `indexOf(widget)` O(w^2) -> `withIndex()`; widgetPropertyName now avoids reserved UiState props (collision -> `_w<index>` suffix).
- [x] 🟠 **L** Runtime as an AAR ✅ - `com.magec:magec-runtime-android:0.3.0` via publishToMavenLocal (opt-in dev); detection in CodegenPipeline (groupId with dots -> Maven path, bug caught by a micro-test); apps consume the artifact (mavenLocal + dep) without copying sources; fallback to sources when not published; `doctor` shows state and the publish command. Runtime aligned: minSdk 24 and icons-core (avoided dragging the transitively extended set: 21.5->15.0 MB debug AAR). AAR cost vs sources: +0.5 MB.
- [x] 🟠 **S** The schema's `format: uri` **is not checked** by default
      ✅ `37a142b` - FORMAT_CHECKER in the server (+`rfc3987` in requirements, fail-loud
      under a token) and conditional formats for typed defaults (date/time/email/uri)
      in appspec-v1.json; copies synchronized. The explicit URI validation in
      codegen remains as defense in depth.
- [x] 🟡 **S** `os.environ.copy()` -> minimal whitelist ✅ `5f09e18` (+MAGEC_RUNTIME_DIR auto).
- [x] 🟡 **S** Latent XSS in `ms-guide` via `unsafeHTML(marked(md))` ✅ (2026-10-16) -
      documented in the code: static own content (`docs/studio.md?raw`),
      never user input; sanitize with DOMPurify if it ever becomes dynamic.
- [x] 🟡 **S** Preview: `style="background:${theme.primary}"` unvalidated + hex inputs
      aceptan basura hasta ajv ✅ (2026-10-16) — `model/color.ts`
      (`normalizeHex`/`isValidHex`): the preview and the swatches sanitize before
      injecting into `style`, the hex input marks `aria-invalid` and fixes itself on blur;
      4 vitest tests (`color.test.ts`).

---

## 4. Studio frontend

- [x] 🔴 **M** **Model layer for renames**: ✅ `e85c35c` - pure module
      `studio/src/model/rename.ts` + editores delegando; cubre SEL
      (`rules`, `computed`, `visibleIf/enabledIf`, `summary`, expressions of
      widgets), `items.*`, `fields[]`, `filter[].field`, `search[]`,
      `sort`, navigation and nested `navigate` in `onSuccess/onError`.
      Rules are only rewritten if the field is globally unique (ambiguity ->
      detected by the validator). 8 golden tests with vitest (`npm test`).
      Remaining fine items: `detail.label`, Settings keys, full SEL parser.
- [x] 🟠 **S** YAML round-trip corrupts dates (verified): ✅ this commit
      Frontend: `yaml.load(text, { schema: JSON_SCHEMA })` (fechas quedan strings).
      Server: `SafeLoader` without a timestamp resolver (same criterion;
      necessary after adding `format: date` - otherwise false 422s). Dump
      normalization policy documented in the code.
- [x] 🟠 **S** `npm audit` ✅ `7421d30` — vite 6→8; 0 vulnerabilidades.
- [x] 🟠 **S** Guide modal accessibility ✅ `df26d34` (trap+inert+aria-modal):
      it is open (today Tab escapes); unique TOC IDs (`slug()` may
      duplicate them); full ARIA tabs pattern (`tabpanel` + arrows);
      garbage attribute `}` in `ms-app.ts:163`.
- [x] 🟠 **S** Validation performance ✅ - content-based memoization in validateSpec (3 tests); remaining:
      `toYaml` (today clone+validate+dump **per keystroke**), version-based memoization
      of the spec; map ajv's `instancePath` -> inline error on the card/field
      with click-to-jump (today a flat list).
- [x] 🟠 **S/M** Persistence+undo ✅ - debounced 300ms autosave (injectable storage), restore on open with an announcement, global Ctrl/Cmd+Z outside text fields (setSpec/import also undoable, stack 50), beforeunload when dirty. Remaining:
      when dirty), undo/redo (cheap snapshots: `structuredClone` is already there),
      multi-proyecto.
- [x] 🟡 **M** Refactor `ms-editor-screen.ts` ✅ (2026-10-16) - from 719 -> 311
      lines: `action-editor.ts` (actions reused in actions/onSave/
      onDelete), `widget-editor.ts` (dashboard), `section-editor.ts` (settings)
      and `field-helpers.ts` (shared `renderStringList`). The three editors
      receive the new list via callback, so the commit stays a single
      undo-friendly mutation. `tsc`, 22 vitest and `vite build` green.
- [x] 🟡 **S** Volatile backend ✅ - 404/401 on the poll are now terminal with an
      actionable message ("server restarted? Submit the build again"); the button
      stops staying on "Building..." forever. (Persistent sqlite queue:
      sigue siendo opcional.)
- [x] 🟡 **S** BUILD_ROOT decoupled from depth ✅ (2026-10-16) - the
      comment already documented that the CLI resolves its runtime on its own; added an
      **early precheck** in `build_jobs._run`: if `MAGEC_CLI` does not exist, the
      job fails instantly with the path and the instruction, instead of a
      "command not found" opaco tras encolarse. 4 tests pytest nuevos.
- [x] 🟡 **S** Dead props: ✅ (2026-10-16) `appName` of `ms-inspector`
      removed (it was passed and never read) along with its use in `ms-app`.
- [x] 🟠 **S** Studio schema drift ✅ (2026-09) - `custom` type removed from
      `types.ts` and `SCREEN_TYPES` (the schema removed it in `77ee2ad`; choosing it
      produced an unrepairable validation error).
- [x] 🟠 **S** Action-vocabulary drift ✅ (2026-10-16) - `logout`,
      `startWorker`, `submitForm`, `refresh` were still in the schema enum and in
      `action-editor.ts`/`types.ts` even though the model does not accept them (choosing them
      in Studio produced a spec the compiler rejects). Removed;
      `showChoose`/`if` added with their editors (title, message, two
      options, plugin/action, permission, condition). New test
      `SchemaModelParityTest`: schema enums and properties == model, and the Studio
      copies byte-identical to the canonical one.
- [x] 🟠 **S** Schema property drift ✅ (2026-10-16) - the schema did not
      know the real capabilities and declared phantom ones. Added to
      `screen`: the `plugin` type and the `plugin`/`screen`/`params`/`events` props
      (+$defs/eventSubscription`); **removed** the phantom `auth`
      (top-level), `entity.permissions`, `action.worker`/`constraints` and
      `$defs/permissionLevel`. Studio can now author `plugin` screens
      (plugin/screen/params editor). `SchemaModelParityTest` now compares
      **all** properties of AppSpec/Entity/Screen/Action/Setting against the
      model serial names, so any future drift fails in CI.
      Extended (2026-10-16): it also compares nested objects
      (`theme`/`data`/`plugins.items`/`navigation.tabs/routes`) and **13 enums**
      (FieldType, SettingType, FormLayout, FilterType, WidgetType/Kind, Backend,
      AuthType, ApiKeyLocation, PluginSource, DarkMode, Rounding, NavigationType).
      Caught more phantoms: `theme.font`, `data.env`, `plugins.url`/`ref` (and missing
      `plugins.config`); `rail` leaves the navigation enum (rejected by the
      validator, like login/register). Synchronized in Studio (`types.ts`,
      `ms-editor-navigation.ts`).
- [x] 🟠 **S** Unified `use:` vocabulary ✅ (2026-10-16) - the schema enum
      did not include `microphone` (the validator/codegen did), so Studio
      rejected valid specs (e.g. `examples/puntal`). New `UseCatalog` in the
      model (token -> permissions) is the single source: used by the schema (enum), the
      `CodegenPipeline` (manifest, previously 10 hardcoded `if`s) and the validator
      (unknown token = actionable error, previously silently ignored).
      Enum parity test + 2 validator tests. Also `app.minSdk`/
      `targetSdk` stop being `required` (the model gives them defaults).
- [x] 🟠 **S** Backend/Plugins editor in Studio ✅ (2026-10-16) - Studio
      could not author `data:` (REST backend) or `plugins:` (plugin system,
      flagship capability) or `secrets:`; they survived the round-trip but were not
      editables. New "Backend" (`data`+`secrets`) and "Plugins" sections
      (`id`/`version`/`source`/`config`) + `plugin` screen defaults.
      Added consistency: `data.auth: bearer` leaves the schema/Studio (rejected
      by the validator without a real login) and the `data.apiKey` pattern accepts
      `secret:` and `secret.` (the Puntal example uses the dot). 2 vitest tests
      nuevos.
- [x] 🟠 **S** Empty defaults + examples vs schema ✅ (2026-10-16) - the
      typed defaults (`email`/`time`/`url`/`date`/`datetime`) already accept `""`
      ("no default") that `examples/expenses` needed. New
      `ExamplesSchemaTest` validates **all** `examples/*/app.yaml` against the
      published schema with `json-schema-validator` (a dependency that was
      declared and unused), so a spec that compiles but Studio rejects
      fails in CI.
- [x] 🟠 **S** `STUDIO_TOKEN` unusable from the SPA ✅ - the front now sends
      `X-Studio-Token` (localStorage `magec.studioToken`); on a 401 during Build it asks
      for the token once and retries; the APK download goes through fetch+blob (an `<a>`
      cannot send headers).
- [x] 🟡 **S** `setSpec()` did not persist ✅ - import/draft-restore now schedule
      the autosave (closing the tab right after importing no longer loses the spec);
      test added in `store.test.ts` (15/15 vitest).
- [x] 🟡 **S** Schema deduplication ✅ (2026-10-16) - instead of generating `public/`
      at build time, `SchemaModelParityTest` (schema module) requires that the Studio
      copies (`src/schema`, `public/schema`) be **byte-identical** to the
      canonical one and that the enum matches `ActionType`; drift can no longer
      slip by. (`dist/` is git-ignored, regenerated.)
- [x] 🟠 **M** **Tests**: vitest ✅ `e85c35c` + color/actions/yaml (22/22) - added
      `tests/yaml.test.ts` (dates as strings with JSON_SCHEMA, top-level non-map,
      round-trip of `showChoose` `then`/`else`); store already covered (undo/autosave/
      import/corrupt). server pytest ✅ (2026-10-16) -
      `studio/server/test_build_jobs.py` (4 cases: CLI precheck, success with APK,
      exit 0 without APK, exit!=0) with `requirements-dev.txt`. E2E smoke still missing (CDP harness).

---

## 5. Docs <-> code consistency

- [x] 🟡 **S** `docs/guide.md:48`: `darkMode: system|light|dark` - ✅ this commit,
      aligned with the schema (`system|always|never`).
- [x] 🟠 **S** `AGENTS.md`: claimed relation renders as a **dropdown**;
      on device a plain `MagecOutlinedTextField` was observed. ✅ this commit:
      doc fixed (plain text, dropdown pending -> section 3 W3). The real
      picker stays as a product item in section 3/W3.
- [x] 🟡 **S** Root README ✅ - `dashboard`/`plugin publish`/`plugin create` are
      already listed as *(planned)* in the commands table.
- [x] 🟡 **S** `ARCHITECTURE_FINAL2.md:954` describe dashboard loopback+token ✅
      (2026-10-16) - added an "Actual status" note: dashboard and `plugin
      publish/audit` fallan honestamente hasta implementarse; `magec lint`,
      `magec plugin build/test` do not exist.

---

## 6. Proposed execution waves

| Wave | Content | Acceptance criterion |
|------|-----------|------------------------|
| **W1 — Hygiene (quick wins S)** | F2/F6, YAML dates, npm audit, focus trap/tabs/`}`, dead props, darkMode doc, README commands, delete dead contrast, relax BUILD_ROOT + prechecks, schema dedup, requirements pins, env whitelist for subprocesses | Build+tests green; guide accessible with keyboard only; no high CVEs |
| **W2 — Critical correctness** | Identifier sanitizer + snake unification + resource uniqueness; **real SEL rules** (or explicit rejection); frontend rename layer + tests; reject inert plugins; Detail unknown actions -> validation | Invalid specs fail IN VALIDATION with an actionable message; renames leave no broken references (tests); rules are evaluated (golden test) |
| **W3 — Product promises** | Real wizard, hardened Web, Custom hook or schema removal, icon-subsetting + conditional deps + fine proguard, incremental codegen + config cache, GradleRunner streaming, extended ErrorMapper, full doctor, Studio persistence/undo, component split | Debug APK <= ~5 MB with icons-core; rebuild <20 s; the wizard creates real records; zero references to phantom features |
| **W4 — Optional infra** | Runtime AAR (L), persistent build queue, Studio multi-project, full CI (cli tests + studio vitest/pytest + demo app build) | Green CI pipeline on PR |

---

### Deep experiential audit (blind-auditor + TalkBack, real device)

- Operational pipeline: BlindAuditorService installed/enabled alongside
  TalkBack; navegate sessions over TaskFlow executing real steps.
- **2 WCAG violations detected by the blind agent** in the generated
  dashboard: nameless stat "0" (4.1.2) and label/value as separate
  nodes (1.3.1). Fix applied in codegen: stats Card with
  `semantics(mergeDescendants=true){contentDescription}`.
- Derived improvement: the incremental fingerprint now includes the digest of
  the CLI jar itself - any generator change invalidates the cache
  automatically (the skip had hidden the previous fix).
- ✅ VERIFIED IN REAL TALKBACK: the correct semantics was
  **clearAndSetSemantics** (mergeDescendants let the concatenated child
  texts through). Sequence captured by the service:
  "Total tasks: 0" -> "Overdue: 0" -> "Completed: 0", one focus/one
  utterance, no echoes. Chain lessons: addComposeImports needed
  clearAndSetSemantics (the build failed and the install -r "Success" of the
  old APK was misleading - check lastUpdateTime); the LLM violation
  detector receives raw events -> echo-suppression added
  in _format_temporal_sequence.

## 6b. Device smoke-test (done)

- Fine R8 release **installed and alive** on real hardware: wiztest (AAR,
  icons-core) PID estable >5 min; taskflow (extended) igual — `Status:
  ok`, no crash-buffer entries. The fine proguard is safe at
   startup and the runtime-AAR works.
- Wizard end-to-end verified by uiautomator: Step 1/2 -> title ->
  Next -> Step 2/2 -> Save -> list "1 results" (Room persistence ✓).
- 🟢 Minor bug RESOLVED: title fallback = title/name/label -> first text field -> id. Verified on device ("Compra galletas" as headline).

## 7. Link to the paper's claims

| Claim at risk | Origin | Action |
|----------------------|--------|--------|
| "rules: {name: SEL}" documented in AGENTS.md/guide | F1 | W2 mandatory before spreading the contract |
| Guarantee table per screen type (Web/Wizard/Custom reduced) | section 2 | Already declared honestly in the paper; if W3 completes the types, update the table |
| "~20 MB APK" (measured in debug with icons-extended) | section 2 | ✅ RESOLVED - paper updated: **3.2 MB release+R8** (22.8 MB debug, honest); icon-subsetting remains as a debug improvement in W3 |
| AAA contrast "by construction" in colors.xml | section 2 (raw colors) | Normalize hex in ResourceGenerator (W2) |
| "relation renders as a dropdown" (AGENTS.md) | section 5 | ✅ RESOLVED - real dropdown implemented (RelationOption + ExposedDropdownMenu, labels by title field); AGENTS.md verified against code |

---

## 8. Platform: Factory Plugins + Mini-apps (W5+)

> Origin: 2026-10 - megaApp/tentodo analysis. Goal: Magec moves from
> "app generator" to "modular and infinite platform". Two levels:
> compiled plugins (factory) and installable mini-apps (internal store).
> Full documentation in `docs/MINIAPP-INDEX.md` (~90 design docs).

### Status

| Phase | Content | Status |
|------|-----------|--------|
| **P1 — Factory plugins** | `MagecPlugin` + `PluginRegistry` + 10 essential plugins (payments, analytics, push, maps, chat, social-auth, file-storage, sync, i18n, theme) + AppGenerator/NavGraph integration + tests | ✅ **verified E2E** (`c0af845`): a real app with 4 plugins compiles and produces an APK; 13 runtime tests + 5 codegen goldens; P1 acceptance criterion met |
| **P1.5 — Compile-time gating** | Every plugin is a publishable AAR module (`runtime/plugins/magec-plugin-*`); `miniapps` is a declared capability. The codegen only declares/copies the modules in use (`PluginCatalog`, blocking id validation). The APK contains no undeclared plugins | ✅ **verified E2E** (`fad4cfe`): app with `payments`+`miniapps` -> only `PaymentsPlugin` + the mini-app runtime in the APK; app without plugins -> zero plugin classes; sources mode (no mavenLocal) also filters |
| **P1.6 — Plugin screens + Puntal port (Phase A/C)** | `screens: {type: plugin, plugin, screen, params}` (F7-lite): the NavGraph renders `PluginScreenRoute`; pluginScreen with params; blocking validation (declared plugin + existing screen); plugin permissions to the manifest. Real plugins: `keyvalue` (TinyDB), `tts` (TextToSpeech), `sensors` (accelerometer/gyro/magnetic/light/pedometer + smoothing), `canvas` (free drawing + PNG/base64 export), `http` (GET/POST + JSONPath, already usable with F2) | ✅ **verified E2E**: app with 4 plugins + 4 screens in tabs compiles and produces an APK; 57 new tests; validations with actionable suggestions |
| **P1.7 — F2 `type: call`** | Buttons that invoke plugin actions from app.yaml: literal params / `=expr` SEL (detail fields, form state) / `${result.<key>}` in chains; `onSuccess`/`onError` with typed `set` (detail `setField`, form `setFromResult`), `navigate`, `back`, `openUrl`, `share`, `showSnackbar`, nested `call`; errors -> snackbar; blocking validation (existing action, declared plugin, valid fields, templates only in chains) | ✅ **verified E2E**: app with `tts.speak` + `keyvalue` from form/detail compiles and produces an APK; E2E validations with suggestions; examples cleaned of inert `onSuccess` |
| **P1.8 — F6 secrets + `openai` plugin** | `secrets:` resolved at build from `.env.local` (git-ignored) or the environment; injected as `Secrets.kt`; `secret.NAME` references in plugin config and params; blocking error with the full list of missing secrets; `data.apiKey` uses the same mechanism (the inert runtime `System.getenv` disappears). `openai` plugin compatible with any OpenAI endpoint (OpenRouter/Groq/Ollama/vLLM): `converse` (chat + multimodal vision), `transcribe` (Whisper), `speak` (TTS), `generateImage` (b64), `reset`; chat screen included | ✅ **verified E2E**: app with the key in `.env.local` and `openai` against OpenRouter compiles and produces an APK (Secrets.kt + `Secrets.OPENAI_API_KEY` in config); without `.env.local` it fails with *"Missing secret(s): OPENAI_API_KEY"*; 19 new tests |
| **P1.9 — Device capabilities (`speech`, `sound`, `camera`) + nested chains** | `speech.listen` suspends until the transcription arrives (on-device service, partials on screen, readable errors by code); `sound.tone` synthesizes PCM on the device (4 waveforms, notes -> frequency, anti-click envelope) + `play`/`stop`/`vibrate`; `camera` captures with the system camera (MediaStore on Android 10+, thumbnail reported on <= 9) and `toBase64`/`info` with sampling and orientation. The validator goes from "one level" to **nested chains up to 4 levels** (callbacks only on `call`), which is what the codegen already emitted (`pluginResult0/1/2…`) | ✅ **verified E2E**: app with 5 plugins and 4 plugin screens in tabs compiles and produces an APK; real chain `camera.toBase64 -> openai.converse(imageBase64) -> set respuesta`; RECORD_AUDIO/VIBRATE/INTERNET permissions only from declared plugins; 34 new tests |
| **P1.10 — Capabilities (`media`, `translate`, `webview-plus`, `alarms`)** | `media`: audio/video player with `MediaPlayer` + `SurfaceView` (play/pause/resume/stop/seek/state, screen with surface and position bar). `translate`: on-device ML Kit (per-language model on demand, `wifiOnly`), no cloud. `webview-plus`: real browser (JS, DOM storage, fullscreen video, file upload, WebRTC with permissions, host blocking by suffix, actions on the open session). `alarms`: reminders with `AlarmManager` (exact when the system allows; inexact when reported), notification, rescheduling after reboot; receivers declared via the catalog's `manifestXml` (copy mode does not copy manifests). Tokens `use: [camera, microphone]` for direct permissions | ✅ **verified E2E**: app with 9 plugins and 7 plugin screens (APK), manifest with receivers and per-plugin permissions, ML Kit transitive in artifact mode and conditional in copy mode, `translate.text -> tts.speak` and `speech.listen -> alarms.schedule` generated; 24 new tests |
| **P1.11 — Real or honest factory plugins** | The 10 plugins of P1 were facades (success without effect). Now: `analytics` (local store + real dashboard), `file-storage` (app-private files with FileProvider for sharing), `maps` (geo/navigation intents with OSM fallback), `payments` (external gateway with URL template), `theme` (persistent light/dark mode reactive across the app via the core `ThemeManager`), `i18n` (per-app language with `LocaleManager` on Android 13+, honest error below it; generated `localeConfig`). Those needing an external service (`push` FCM, `social-auth` OAuth, `chat`/`sync` backend) **are withdrawn from the catalog** until they have a real implementation: declaring them is a build error with the reason (`PluginCatalog.unavailable`). New `requiredConfig` to demand configuration (`payments.checkoutUrl`, `i18n.languages`) | ✅ **verified E2E**: app with the 6 real plugins (APK), manifest with FileProvider + `localeConfig`, generated `res/xml`, `Theme.kt` with `ThemeManager.isDark`, and blocking validation proven for `push` and for `payments` without config; 684 tests |
| **P1.12 — F3 streaming events** | Event bus in `PluginRegistry` (`registerEvent/getEvent/registeredEvents`, flat maps like the actions). DSL `events:` in detail/form with `throttleMs` and `onEvent` (chains up to 4 levels, `${event.x}` coexisting with nested `${result.x}`, own variables `event0/event0Result0`). Real events: `tts.done` (native `onDone` only, `stop()` emits nothing), `sensors.motion` (same keys as `read`, no initial empty snapshot), `media.completed` (no `loop`). Blocking validation (existing event, declared plugin, throttle 0..60000, `motion` >= 100, non-empty `onEvent`, templates in scope). Parity in mini-apps (model + executor + host + validation at install against `registeredEvents()`) | ✅ **verified E2E**: app with 3 subscriptions (motion->set with sampling, done->snackbar+nested call, completed->snackbar) compiles in artifact and copy modes; the E2E caught two real codegen bugs (outdated AAR, `event0.data` vs `event0`) |
| **P1.13 — F4 embedded components** | `Screen.fields: List<FieldRef>` accepts strings or `{component: {plugin, component, props}}` (portable serializer over `YamlNode`, backward compatible). `PluginComponent` contract (`id`, `propKeys`, `render(props, onEvent)`) + registry. Real `palette` plugin (`swatches`: pure hex parsing, accessible 48dp grid, honest error with no valid colors). Codegen mixes fields and components in YAML order (form/detail; live `selected`; `setFromResult`/`setField` generated even without `call` buttons). Blocking validation (existing component, declared plugin, `field` with a real field, known props, form/detail only; unknown plain names are no longer silenced). Parity in mini-apps (model + host + validation at install) | ✅ **verified E2E**: app with the palette in form and detail compiles in artifact and copy modes; the E2E caught the missing conditional `setFromResult`; 4 validation errors proven with index and suggestion |
| **P1.14 — F5 runtime permissions** | `requestPermission` stops being a silenced no-op: real button with `RequestPermission()` (initial state from `checkSelfPermission`, granted/denied branches with chain vocabulary without `${result.x}`, honest snackbar without `onError`, `POST_NOTIFICATIONS` pre-33 = granted). Single source `KnownPermissions` (+ mirror `MiniAppPermissions`). Blocking validation (requestable, declared in `use:`/plugins, detail/form only). Parity in mini-apps (button with launcher in the host + validation at install against the host's PackageManager) | ✅ **verified E2E**: app with permissions in detail and form compiles in artifact and copy modes (caught the outdated miniapp AAR); 6 validation errors proven against the real CLI |
| **P1.15 — Full audit (5 agents) and fixes** | Line-by-line review of DSL/validator, codegen, runtime, plugins and CLI. Fixed: variable collision with sibling `call`s (B1), wizard without action runtime (call/permission/events, conditional step 0), types without branch in form (`time`/`location`/`relationList`/`decimal`/`boolean` nullable), setters generated when only events write, multi-entity dashboard DI, route params != `id` (+ single-param validation), defaults for `decimal`/`location`/`relationList`, `loadRelationOptions` invoked (empty dropdowns), detail `set` with SEL, `navigate` without `/id` on routes without params, permission launcher in unconditional composition, unsupported form/wizard actions now blocking, immutable `PendingIntent` (API 31+ crash), `MediaPlayer` leaks on failed prepare, `file://` in media, sensors not releasing listeners on exit, TTS with double collector, `CancellationException` respected in OpenAI/translate, mini-app install validates against staging (a bad update no longer deletes the good version), interpreter cache invalidated, `screenId` path traversal, concurrent `PluginRegistry`, mini-app registry with corruption copy and atomic write, install IO off the Main dispatcher, Koin tolerant on plugin routes, non-primitive JSON without crash | ✅ **verified**: 877 tests; integrator E2E (siblings, wizard, events that write, relation init, 2-entity dashboard, `slug` route, nullable types) compiles in artifact and copy modes; 3 new negatives proven against the CLI |
| **P2 — Mini-apps** | **Mini-apps <-> capabilities bridge (M1–M4) ✅**: real actions (`call` to host plugins with `=campo`/`${result.x}`, chains up to 4 levels, `set`, relative `navigate`, `back`, `openUrl`, `share`, `showSnackbar`), `type: plugin` screens with `NavController`/`params`, `uses:` verified at install against `PluginRegistry.registeredIds()` with rollback, real WebView in `type: web`, list->detail navigation with `recordId`, form state preserved, installation of `assets/miniapps` packages on startup with failure reporting. Authoring kit: `examples/miniapps/dibujo-ia` (canvas -> AI vision -> voice). Pending: remote store (P3) and signature/hash from the network | ✅ **verified**: real example installed with the real manager (integration tests), artifact+copy E2E with `miniapps`+`canvas`+`openai`+`tts`; 728 tests |
| **P2.1 — Action parity in mini-apps** | `showDialog`/`if`/`requestPermission` were already there; `showChoose` was missing (introduced in the app on 2026-10-15 and not mirrored). Added to the model, the executor (defense in chains), the host (self-contained button with a two-option dialog) and the installation (`verifyChoose`: `message` + exactly two `options`, list/detail/form/wizard only, no nesting) | ✅ **verified**: 6 new tests (executor + capabilities); the module compiles |
| **P3 — Internal store** | REST API + catalog SPA + publishing | ⬜ |
| **P4 — Ecosystem** | Authoring SDK + validation + package signing | ⬜ |

### Acceptance criteria

- P1: `plugins: [payments]` in app.yaml -> app compiles, plugin registered and screens in the NavGraph.
- P2: download+verify+install a mini-app from a URL; the YAML screen renders with Compose; clean uninstall.
- P3: catalog with search/categories; installation from the UI.
- P4: terceros pueden publicar mini-apps firmadas.

### Riesgos

| Risk | Mitigation |
|--------|------------|
| Google Play and dynamic code | mini-apps are data (YAML), never code |
| Interpreted screen performance | Budget documented (`MINIAPP-PERFORMANCE-DESIGN.md`) |
| Security surface | Double verification (hash+signature), declarative permissions, sandbox |
