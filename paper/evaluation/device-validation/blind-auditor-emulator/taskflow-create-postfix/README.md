# TaskFlow create, post-fix (2026-12-14)

Two LLM-driven create runs with the same protocol as the pre-fix emulator run
(`../taskflow-create/`): Android 15 emulator, TalkBack 15, model
`deepseek/deepseek-v4.1-flash-1017` at temperature 0.1, 120-step ceiling.

## `summary-defect/`: 85 steps, 247 s, completed

The save confirmation is no longer reported. The run surfaced a different
defect: the list summary counts were announced as bare numbers ("0", "1")
without their labels, three times (WCAG 2.4.6). The summary card used a
content description on the parent without clearing the child text nodes.

Fix: the generated list summary now uses `clearAndSetSemantics` with the
combined label-value description, so the children are not separate focus
targets. Test: `ScreenGeneratorListSummaryTest.summary value is one semantic
node with label and value`.

## `after-summary-fix/`: 78 steps, 217 s, completed

The bare-count reports are gone and the save finding is still absent. The only
report is one silent focus transition between two navigation items (WCAG
4.1.2). The event log does not tie it to a stable unnamed control: the
surrounding focus events are "Settings", then silence, then "Tasks". It is
recorded as an instrument observation, not a confirmed defect.

## Reproduce

```bash
cd validation/blind-auditor
BLIND_AUDITOR_LLM_BACKEND=api \
  OPENAI_API_KEY=$OPENROUTER_API_KEY \
  OPENAI_BASE_URL=https://openrouter.ai/api/v1 \
  OPENAI_MODEL=deepseek/deepseek-v4.1-flash-1017 \
  python3 audit_app.py --app taskflow --task create \
  --device-serial emulator-5554 --max-steps 120 --timeout 1200
```

`summary.json` and `steps.jsonl` are the verbatim run records.
