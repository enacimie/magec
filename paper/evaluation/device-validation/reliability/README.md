# B3 Reliability protocol — RESOLVED (2026-08-24)

Protocol: navigate task on TaskFlow, Moto G73 5G (ZY22JBTS9B), TalkBack 17,
max 40 steps/600 s. Brain: DeepSeek-v4-pro via direct API (text-only by
design — anti-shortcut constraint forbids screen access).

| Run | Completed | Steps | Violations |
|---|---|---|---|
| 10 | true | 13 | 0 |
| 11 | true | 14 | 0 |
| 12 | true | 5 | 0 |

Task-completion agreement 3/3 (100%); violation reports unanimous (none);
step variance (5–14) reflects path choice, not instability.

Earlier attempts (runs 1–9) documented upstream saturation of the free
opencode endpoint; mitigation shipped as retry-with-backoff in
opencode_brain.py. Raw logs in run{1..12}.log.
