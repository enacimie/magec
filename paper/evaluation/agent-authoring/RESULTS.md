# Agent Authoring Trials: Results

All cells below are filled from host-verified artifacts only: APK files on
disk (size + sha256), transcripts (agent-log.txt), attempt logs with verbatim
errors, post-hoc schema validation, and Layer-1 analysis JSONs. Nothing is
copied from an agent's self-report without checking the file.

## Summary

- 8 of 8 valid trials produced a debug APK with no human edits to the
  produced app.yaml: Qwen 4/4, DeepSeek 4/4 (plus one voided run per arm from
  the workspace-sharing incident; both voided runs also reached an APK, kept
  for the record).
- Build attempts per trial (error-driven plus verification passes): Qwen 2,
  1, 6, 2; DeepSeek 4, 1, 7, 6. Median across arms: 3; range 1 to 7. One
  sample per brief per arm: suggestive, not statistically meaningful.
- 8 of 8 specs pass the published JSON Schema (draft 2020-12), checked
  post-hoc by the host without touching the specs.
- Layer 1 (validation/analyze_tree.py on a uiautomator dump of the start
  screen, Android 15 emulator): 8 of 8 APKs pass with zero errors, zero
  warnings, and 100 pct label coverage. Deeper screens were not swept for
  this arm; the main 18-screen study covers the example apps.
- Cross-arm replicated defects (same failure hit by both models on
  independent briefs): (1) the reference promises createdAt but the validator
  rejects it in widget sort; (2) a chart without value: passes validation and
  emits broken Kotlin (it.amount); (3) computed fields restricted to numeric
  types, undocumented; (4) SEL date expressions (=today) compile to
  unresolved LocalDate references; (5) theme.darkMode/rounding enum domains
  are not enumerated in the reference.
- Single-arm findings: versionCode requiredness undocumented (Qwen);
  requestPermission branches with nested call emit code outside the item
  binding scope (Qwen); targetSdk/compileSdk androidx coupling (both arms,
  different briefs).

## Definitions

- APK yes/no: a debug APK exists at
  .android-generated/app/build/outputs/apk/debug/app-debug.apk, verified by
  the host on disk.
- Attempts: magec build invocations that performed codegen; queue waits on
  .build-lock are not attempts.
- Schema: python jsonschema (draft 2020-12) against
  dsl/magec-dsl-schema/src/main/resources/schemas/appspec-v1.json, run by the
  host after the trial without editing the produced app.yaml.
- Layer 1: validation/analyze_tree.py with the objective-package filter on
  the start-screen dump, run by the host after the trial.

## Trial table

| Arm  | Trial                | APK (host-verified)                                        | Attempts | Error classes (verbatim in attempt-log.md)                                                                                       | Schema | Layer 1                          |
|------|----------------------|------------------------------------------------------------|----------|----------------------------------------------------------------------------------------------------------------------------------|--------|----------------------------------|
| Qwen | 1 recipes            | VOID (incident 1; reached 22.4 MB APK, mixed provenance)   | 6        | auto-field sort rejection; androidx compileSdk env; chart value silent bug; stat value undocumented                              | n/a    | n/a (void)                       |
| Qwen | 1b recipes (rerun)   | yes, 22,408,191 B, sha256 577b393d                          | 2 (+1 quality pass) | widget sort rejects auto-field createdAt despite the reference promising it                                                     | PASS   | 0 errors, 0 warnings, 100 pct    |
| Qwen | 2 reading-log        | yes, 22,446,624 B, sha256 f957da3c                          | 1        | none                                                                                                                             | PASS   | 0 errors, 0 warnings, 100 pct    |
| Qwen | 3 plant-care         | yes, 22,436,919 B, sha256 78cc9c3e                          | 6        | versionCode undocumented-required; requestPermission nested-call codegen bug; computed-must-be-numeric; =today emits non-compiling Kotlin | PASS   | 0 errors, 0 warnings, 100 pct    |
| Qwen | 4 gym-log            | yes, 22,464,876 B, sha256 62b9c3a3                          | 2        | sum/avg stat requires value (undocumented)                                                                                       | PASS   | 0 errors, 0 warnings, 100 pct    |
| DS   | 1 recipes            | yes, 22,408,071 B, sha256 87874c9d                          | 4        | auto-field sort rejection; chart value silent Kotlin bug (same two as the Qwen arm)                                             | PASS   | 0 errors, 0 warnings, 100 pct    |
| DS   | 2 reading-log        | yes, 22,446,742 B, sha256 84e7701b                          | 1        | none                                                                                                                             | PASS   | 0 errors, 0 warnings, 100 pct    |
| DS   | 3 plant-care         | yes, 22,420,479 B, sha256 51c53431                          | 7        | androidx/compileSdk env (3 attempts incl. diagnostic); SEL today compile error; computed-must-be-numeric; duplicate-route fix   | PASS   | 0 errors, 0 warnings, 100 pct    |
| DS   | 4 gym-log            | yes, 22,464,792 B, sha256 87a612cc                          | 6        | theme.darkMode enum undocumented; theme.rounding enum undocumented; targetSdk/compileSdk (fixed to 35)                          | PASS   | 0 errors, 0 warnings, 100 pct (after host data wipe, incident 4) |

## Protocol incidents (recorded, not hidden)

1. Workspace-sharing incident. The first dispatch shared one directory per
   trial between both arms. The Qwen trial-1 subagent and the first DeepSeek
   run wrote concurrently into trial-1-recipes between 10:19 and 10:21 UTC;
   per-file provenance is not attributable, so both runs are voided. All
   artifacts are preserved in place; the DeepSeek transcript was quarantined
   as ds-trial-1-recipes/agent-log.aborted-run1.txt. Reruns: Qwen arm in
   trial-1b-recipes, DeepSeek arm in isolated ds-trial-N directories, with
   prompts identical except for the workspace path.
2. The first DeepSeek dispatcher run was killed by a harness timeout (120 s)
   before finishing; the queue was relaunched with a 24 h ceiling.
3. Follow-ups surfaced by the trials (to fix after the experiment so the
   frozen reference stays stable during it):
   - Codegen bug (honesty-policy violation): a chart widget without value:
     passes validation and emits broken Kotlin (it.amount). The validator
     must block with a reason instead. Evidence: Qwen void trial-1 attempt 4
     and ds-trial-1 attempt 2.
   - Reference gaps reported by agents: sum/avg stat widgets require value:
     (undocumented); entity auto-fields (createdAt) rejected by widget sort
     although the reference promises them; targetSdk drives compileSdk and
     the bundled androidx minimum is unstated; theme.darkMode and
     theme.rounding legal values not enumerated; versionCode requiredness;
     plugin action parameter and result contracts absent from the reference
     (recovered by reading plugin sources, which the agents were allowed to
     do).
5. Resolution status (same day, after the runs; the frozen reference stayed
   untouched during the experiment):
   - Chart value: silent codegen bug: FIXED. Omitting value: now means
     record count per group; a non-numeric value blocks with a reason.
   - Auto fields in sort: FIXED. The validator accepts id/createdAt/
     updatedAt and lists them in the error suggestion.
   - requestPermission chain scope (detail): FIXED. Chains resolve through
     `permissionItem = state.item.dataOrNull()`; generator test covers it.
   - SEL temporal emission: FIXED. SelHelper qualifies LocalDate/Instant/
     LocalTime references centrally; RulesGenerator lost its manual import
     scan; `=today` compiles on entities without temporal fields.
   - targetSdk/compileSdk coupling: FIXED. compileSdk = max(target, 35);
     proven E2E (fixture rebuilt with targetSdk 34, BUILD SUCCESSFUL).
   - Reference documentation synced in AGENTS.md: chart count vs sum
     semantics, numeric stat value, auto-field sort, theme enum domains,
     permission chain scoping, qualified temporal SEL.
   - Still open at the time: full parameter and result tables per plugin
     action (plugin sources ship in the bundle and the agents recovered the
     contracts from them, as the protocol allowed), and an explicit
     required marker for versionCode in prose (the JSON Schema already marks
     it required). The plugin-contract gap was closed on 2026-12-14; see
     "Contract validation closed" below. The versionCode prose marker stays
     as it was: the Schema is authoritative.
4. Post-hoc device-check incident (authoring untouched): for two briefs
   (plant-care, gym-log) both arms chose the same applicationId, so the
   second install kept the first app's Room data and crashed on launch; the
   first sweep recorded the launcher tree for ds-trial-4. Resolved by
   clearing app data before each launch (run-layer1.sh now includes pm
   clear) and re-running that dump and analysis. All Layer-1 cells refer to
   the agent-authored APKs themselves.

## Dispatch record

- Qwen arm: OpenCode subagents, model alibaba/qwen3.8-flash, dirs
  trial-N-* plus the trial-1b rerun, launched 2026-12-13T10:19Z and 10:30Z.
- DeepSeek arm: sequential queue ds-runner2.sh (harness shell sh_26eed59ea001,
  pid 142117), opencode run -m alibaba/deepseek-v4.1-flash --auto, one agent
  at a time, dirs ds-trial-N-*, relaunched 2026-12-13T10:30Z.
- Reference: reference/AGENTS-frozen.md, sha256
  d9aa47801fc8e8a2171de543023cc37dba208ceaedc590a50c589c847a985c59, 697 lines.
- Builds serialized machine-wide via flock on .build-lock (shared by both
  arms); DeepSeek trials serialized against each other via ds.lock.
- Layer 1: emulator magec (Android 15, x86_64 google_apis), SDK emulator
  36.6.11 (the distribution emulator 30.0.12 cannot boot this image);
  per-trial evidence in layer1/<trial>/tree-00-start.xml and l1.json.

## Round 2 (post-fix re-run)

After the five tool fixes and the reference update, the same four briefs
were re-dispatched through the identical protocol to measure the loop's
effect: fresh agents, isolated workspaces from the start (p2-trial-N-*
for the Qwen arm, p2-ds-trial-N-* for the DeepSeek arm), frozen reference
2 (AGENTS-frozen-2.md, sha256 1d4eac0f, 716 lines), rebuilt CLI jar
(compileSdk floor, chart count mode, auto-field sort, hoisted permission
chains, qualified temporal SEL). Same models, same harness, same build
serialization. Launched 2026-12-13T15:0xZ (Qwen: four parallel subagents;
DeepSeek: sequential queue ds-runner3.sh). Prompts verbatim in each
workspace's PROMPT.md; round-1 workspaces explicitly forbidden as input.

Results are appended below as host-verified (APK + schema + Layer 1);
comparison note: the same applicationId per brief across arms requires
pm clear between installs (round-1 incident 4, already fixed in
run-layer1.sh).

### Round 2 trial table (host-verified only)

| Arm  | Trial                | APK (host-verified)              | Attempts | Error classes | Schema | Layer 1 |
|------|----------------------|----------------------------------|----------|---------------|--------|---------|
| Qwen | p2 4 gym-log         | yes, 22,464,060 B, sha256 b93156b3 | 1 | none (round 1: 2) | PASS | 0 errors, 0 warnings, 100 pct |
| Qwen | p2 1 recipes         | yes, 22,407,679 B, sha256 3dd9b88a | 1 | none (round 1: 2 with auto-field trap; void run: 6) | PASS | 0 errors, 0 warnings, 100 pct |
| Qwen | p2 2 reading-log     | yes, 22,445,500 B, sha256 f12f2d0c | 2 | slider on optional decimal emitted Float into Double? setter (fixed same day, jar rebuilt mid-round) | PASS | 0 errors, 0 warnings, 100 pct |
| Qwen | p2 3 plant-care      | yes, 22,418,743 B, sha256 60806386 | 2 | none blocking; attempt 2 fixed a guessed alarms.schedule param (runtime-silent, the plugin-contract gap) | PASS | 0 errors, 0 warnings, 100 pct |
| DS   | p2 1 recipes         | yes, 22,407,279 B, sha256 0174a134 | 1 | none (round 1: 4, both auto-field traps); used sort createdAt directly | PASS | 0 errors, 0 warnings, 100 pct |
| DS   | p2 2 reading-log     | yes, 22,446,663 B, sha256 49f02bc8 | 1 | none | PASS | 0 errors, 0 warnings, 100 pct |
| DS   | p2 3 plant-care      | yes, 22,419,983 B, sha256 c300664a | 3, 0 blocking (1 build + 2 self-improvement passes); used =today natively | PASS | 0 errors, 0 warnings, 100 pct |
| DS   | p2 4 gym-log         | yes, 22,466,628 B, sha256 79c6e70c | 1 | none (round 1: 6 with theme-enum errors) | PASS | 0 errors, 0 warnings, 100 pct |

Jar revision during round 2: the p2 round started with the jar built after
the five round-1 fixes. The p2 Qwen reading-log trial surfaced a sixth
defect of the same silent-failure family (`widget: slider` on a decimal
field emitted the slider Float straight into the Double setter, so the
generated form did not compile). It was fixed the same day and the jar
reinstalled to ~/.magec; builds that started before the swap used the
previous jar. The affected trial recovered by dropping the slider (a
valid spec choice recorded in its decisions.md). This round therefore
measures "post round-1 fixes", not "post all six fixes"; the slider fix
is covered by a generator test and the agent-fix-e2e fixture is rebuilt.

Round 2 verification, host-side: 8/8 Layer-1 pass (start screen,
analyze_tree.py with pm clear before each launch, layer1-p2/*). Blocking
build failures across the eight round-2 runs: one (the slider
Float/Double codegen defect, found and fixed during the round). Every
other extra attempt was a self-initiated improvement pass, not an error
recovery. The five round-1 replicated defects (auto-field sort, chart
value, theme enums, targetSdk coupling, SEL date expressions) produced
zero blocking errors in round 2.

## Post-trial audit of a trial specification (2026-12-13)

The trial evidence is start-screen evidence: Layer 1 was run on the launch
screen of each APK. When the p2 DeepSeek reading-log specification was rebuilt
as a device fixture (`../device-validation/wizard-settings/`) and walked to its
wizard, the app died on the floating action button:

```
java.lang.IllegalArgumentException: Navigation destination that matches route
BookForm cannot be found in the navigation graph
```

Cause: the generator registered `BookForm/{id}` (the route declares
`params: {id: string}`) and emitted the creation navigation as bare `BookForm`.
The record-less target was registered for `type: form` but not for
`type: wizard`, so every agent-authored wizard with an id parameter was broken
at runtime while passing every trial check we had run.

Disposition: fixed in `AppGenerator` (creation target registered for WIZARD as
well, and the parameterized wizard now calls `loadForEdit`, which its ViewModel
already exposed). Covered by `AppGeneratorDashboardAndRoutesTest` and
re-verified on the emulator: the wizard opens and its 5 screens pass Layer 1 in
both themes with zero errors (`../device-validation/wizard-settings/`).

This is the eighth pipeline defect of the silent-failure family and the first
one that no trial check could have caught: the trials measured build attempts
and the start screen, not navigation. It also bounds what the trial evidence
supports, and the paper says so in Section 8.3.

## Contract validation closed (2026-12-14)

The one trial finding we had left open is now fixed in the pipeline instead of
being documented around. `tools/derive-plugin-contracts.py` extracts, from the
runtime sources, the parameters each action reads and the result keys it can
return; the table ships as
`dsl/magec-dsl-model/src/main/resources/plugin-contracts.json` (21 modules, all 93
catalog actions) and a test fails if the catalog and the table diverge, while
`--check` fails if the table and the runtime do.

The validator now blocks:

- a `call` parameter the implementation never reads, listing the accepted names;
- a `${result.x}` whose key the enclosing call cannot produce, with the innermost
  `call` owning the scope in nested chains.

Evidence: `../device-validation/contract-e2e/` — the same specification twice,
one with `alarms.schedule` given invented `hour`/`minute` keys (rejected, log in
`rejected.log`, exit=1) and one with real keys (codegen complete, `accepted.log`,
exit=0). That is exactly the situation the p2 Qwen plant-care trial resolved blind
in its second attempt.

Regression guard against over-blocking: every `app.yaml` in the repository (the
four examples, the puntal fixture, the device fixtures and all eight trial specs)
validates with zero errors under the new rules. Three of them initially did not,
and each was a false positive of the extractor, not of the spec: `media.play`
(reads through a helper `sourceOf`), `sound.tone`/`sound.monitor` (read through
`SoundParams.string(params, "note")`), and `alarms.schedule` (`date`/`time` read
in `AlarmsSupport`). The extractor now follows helper indirection inside the
module; the committed table is the one the specs pass against.

Tests: 7 new (`PluginContractValidationTest`), full suite 811 tasks with no
failures.

## Two further silent failures found by the rendered sweeps (2026-12-14)

Neither could surface in a start-screen check, which is what the trials ran:

1. **Wizard creation route missing** (crash): see the section above; fixed in the
   navigation generator with a graph test.
2. **Empty relation dropdown claimed "Content is loading" forever**: an empty
   related table and an in-flight query shared one label, so a screen reader user
   was told to wait for data that would never arrive. The generated state now
   distinguishes them (`No options available`), with a generator test and a device
   check on a fresh install.
3. **Capability screens painted dark text on a white window**: the generated theme
   had no night variant for `windowBackground`; fixed by emitting `values-night`
   resources matching the runtime palette and by mounting plugin routes on a
   themed `Surface`. Measured before: 1.70:1; after: 61 text pairs per theme with a
   minimum of 7.0102:1 (`../device-validation/plugin-screens/`).
