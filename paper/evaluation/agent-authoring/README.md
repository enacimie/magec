# Autonomous Agent Authoring Trials (RQ4)

Two-arm comparison of autonomous DSL authoring. Each trial gives a fresh
OpenCode subagent only (a) the frozen Magec DSL reference and (b) a product
brief in plain English. The agent must write app.yaml and build a debug APK
with the real CLI, repairing only the spec, with no human edits and no
question-asking. The verbatim prompt sent to each agent is PROMPT.md in each
trial directory (identical text across arms, differing only in the workspace
path and brief).

- Arm A model: qwen3.8-flash (provider alibaba), via OpenCode subagent.
- Arm B model: deepseek-v4.1-flash (provider alibaba, token plan), via
  OpenCode subagent.
- Reference: reference/AGENTS-frozen.md, sha256
  d9aa47801fc8e8a2171de543023cc37dba208ceaedc590a50c589c847a985c59, 697 lines.
- Harness: OpenCode v2.5.1, date 2026-12-13, same workstation as generator
  development; emulator offline during authoring (no device checks inside the
  loop).
- Builds are serialized machine-wide through flock on .build-lock; queue
  waiting is part of the protocol and is not counted as a build attempt.
- Trials: 1 recipes (search, filter, summary, dashboard, tabs), 2 reading-log
  (relation, wizard, settings bounds, dropdown), 3 plant-care (date default,
  alarms plugin, notifications), 4 gym-log (relationList multi-select,
  currency, multi-entity, charts).
- Recorded per attempt: verbatim blocking errors, spec changes, decisions.
- Post-hoc deterministic checks (performed by the host after the trial ends,
  without touching the produced app.yaml): DSL JSON Schema validation
  (appspec-v1.json), APK presence, and Layer-1 structural analysis once the
  emulator is available.
