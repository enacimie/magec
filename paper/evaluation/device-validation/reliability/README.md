# B3 Reliability protocol — status: BLOCKED by LLM provider

Protocol: navigate task on TaskFlow, Moto G73 5G (ZY22JBTS9B), TalkBack 17,
max 40 steps/480 s, agent = opencode CLI.

| Run | Outcome |
|---|---|
| 1–3 | Aborted step 1 — provider "Endpoint is unavailable" |
| 4 | Executed: 8 steps, 0 violations, task not completed; agent heard merged stat announcements ("Completed: 0") confirming clearAndSetSemantics fix live |
| 5–6 | Provider failure again (steps 0 / 3) |

Conclusion: instrument works end-to-end when the provider responds, but
≥3 clean completed runs are not attainable while upstream opencode
flaps. Retry when stable. Raw logs in run{1..6}.log.
