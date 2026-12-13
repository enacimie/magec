# Agent Authoring Trials: Results (in progress)

To be filled only from the recorded artifacts (PROMPT.md, agent-log.txt,
attempt-log.md, decisions.md, build output, APK). No cell is entered without
its evidence.

Summary (all valid trials, host-verified APKs and schema):
- 8 of 8 valid trials produced a debug APK with no human edits to the
  produced app.yaml: Qwen 4/4, DeepSeek 4/4 (plus 1 voided run per arm from
  the workspace-sharing incident, both of which also reached an APK).
- Build attempts per trial (error-driven + verification): Qwen 2, 1, 6, 2;
  DeepSeek 4, 1, 7, 6. Median across arms: 3; range 1-7. One sample per
  brief per arm: suggestive, not statistically meaningful.
- 8 of 8 specs pass the published JSON Schema (draft 2020-12) checked
  post-hoc by the host without touching the specs.
- Cross-arm replicated defects (same failure hit by both models on
  independent briefs): (1) reference promises createdAt but the validator
  rejects it in widget sort; (2) chart without value: passes validation and
  emits broken Kotlin (it.amount); (3) computed fields restricted to numeric
  types, undocumented; (4) SEL date expressions (=today) compile to
  unresolved LocalDate references; (5) theme.darkMode/rounding enum domains
  not enumerated in the reference.
- Single-arm findings: versionCode requiredness undocumented (Qwen);
  requestPermission branches with nested call emit code outside the item
  binding scope (Qwen); targetSdk/compileSdk androidx coupling (both arms,
  different briefs).

Definitions:
- APK yes/no: a debug APK exists at
  .android-generated/app/build/outputs/apk/debug/app-debug.apk.
- Attempts: number of magec build invocations that performed codegen (queue
  waits on .build-lock are not attempts).
- Error classes: verbatim categories recorded per attempt in attempt-log.md.
- Schema: python jsonschema (draft 2020-12) against
  dsl/magec-dsl-schema/src/main/resources/schemas/appspec-v1.json, run by the
  host after the trial, without editing the produced app.yaml.
- Layer 1: validation/analyze_tree.py on a uiautomator dump from the emulator,
  run by the host after the trial (pending emulator availability).

| Arm  | Trial               | APK | Attempts | Error classes | Schema | Layer 1 |
|------|---------------------|-----|----------|---------------|--------|---------|
| Qwen | 1 recipes           | VOID (shared-workspace incident; run completed with APK at 22.4 MB but final app.yaml base was written by the other arm, so provenance is mixed; kept for the record) | 6 | auto-field sort rejection, env (androidx compileSdk), chart value silent bug, stat value undocumented | n/a | n/a |
| Qwen | 1b recipes (rerun)  | yes (22,408,191 B, sha256 577b393d, verified on disk) | 2 real (3rd was a quality pass) | widget sort rejects auto-field createdAt despite reference promising it | PASS | pending |
| Qwen | 2 reading-log       | yes (22,446,624 B, sha256 f957da3c405b12c4, verified on disk) | 1 | none | PASS | pending | pending |
| Qwen | 3 plant-care        | yes (22,436,919 B, sha256 78cc9c3e) | 6 (1 final hardening rebuild) | versionCode undocumented-required; requestPermission nested call codegen bug; computed-must-be-numeric; SEL today emits non-compiling Kotlin | PASS | pending |
| Qwen | 4 gym-log           | yes (22,464,876 B, sha256 62b9c3a3, verified on disk) | 2 | dashboard widget schema (sum/avg stat requires value; verbatim in attempt-log) | PASS | pending |
| DS   | 1 recipes (ds-*)    | yes (22,408,071 B, sha256 87874c9d) | 4 (2 failing) | widget sort rejects auto-field; chart value silent Kotlin bug (same two as Qwen arm) | PASS | pending |
| DS   | 2 reading-log (ds-*)| yes (22,446,742 B, sha256 84e7701b) | 1 | none | PASS | pending |
| DS   | 3 plant-care (ds-*) | yes (22,420,479 B, sha256 51c53431) | 7 | androidx/compileSdk env (3, incl. diagnostic), SEL today compile error, computed-must-be-numeric validation, duplicate-route fix | PASS | pending |
| DS   | 4 gym-log (ds-*)    | yes (22,464,792 B, sha256 87a612cc) | 6 | theme.darkMode enum undocumented, theme.rounding enum undocumented, targetSdk/compileSdk (fixed to 35) | PASS | pending |

Protocol incidents (recorded, not hidden):
3. Follow-ups surfaced by trials (to fix after all runs finish, so the frozen
   reference stays stable during the experiment):
   - Codegen bug (honesty policy violation): a chart widget without
     value: passes validation and emits broken Kotlin (it.amount). The
     validator must block with a reason instead. Evidence: voided Qwen
     trial-1 attempt 4 (verbatim error in its attempt-log.md).
   - Reference gaps reported by agents: sum/avg stat widgets require value:
     (undocumented); entity auto-fields (createdAt) rejected by widget sort
     although the reference promises them; targetSdk drives compileSdk and
     the bundled androidx minimum is unstated; boolean literals in visibleIf
     have no example.
1. The first dispatch shared one workspace per trial between both arms. The
   Qwen trial-1 subagent and the first DeepSeek run wrote concurrently into
   trial-1-recipes between 10:19 and 10:21 UTC; per-file provenance is not
   attributable, so Qwen trial-1 and DeepSeek run-1 are voided. Artifacts are
   preserved in place (DeepSeek transcript quarantined as
   ds-trial-1-recipes/agent-log.aborted-run1.txt). Reruns: Qwen arm uses
   trial-1b-recipes; DeepSeek arm uses isolated ds-trial-N directories with
   identical prompts (paths updated only in the workspace references).
2. The first DeepSeek dispatcher run was killed by a harness timeout (120 s)
   before finishing trial 1; the queue was relaunched with a 24 h ceiling.

Dispatch record:
- Qwen arm: OpenCode subagents, model alibaba/qwen3.8-flash, trial dirs
  trial-N-*, launched 2026-12-13T10:19Z (1b relaunched 10:30Z).
- DeepSeek arm: sequential queue ds-runner2.sh (harness shell sh_26eed59ea001,
  pid 142117), opencode run -m alibaba/deepseek-v4.1-flash --auto, one agent
  at a time, dirs ds-trial-N-*, relaunched 2026-12-13T10:30Z.
- Builds serialized machine-wide via flock on .build-lock (shared by both
  arms); DeepSeek trials also serialized against each other via ds.lock.
