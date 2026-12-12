# Magec Studio

A visual, **no-code** editor for Magec `app.yaml`. Modern, accessible, and
agent-friendly. It lives entirely in this directory and does not touch the
CLI-first core: the editor reads and writes the same `app.yaml` that
`magec build` consumes.

Think of it as a deliberately simpler App Inventor: there is no programming
logic to wire up, because Magec apps are fully declarative. The only
free-text expressions are SEL (`computed`, `rules`, `visibleIf`), edited as
plain text with hints.

> **Building an app with the interface?** Read the end-user guide first:
> [docs/studio.md](../docs/studio.md). This README covers setup, architecture
> and the build API (for developers/operators).

## Architecture

```
studio/
├── index.html, vite.config.ts, tsconfig.json
├── src/                     # Frontend: Lit + Vite + TypeScript (Web Components)
│   ├── schema/appspec-v1.json   # Copy of the DSL JSON Schema (source of truth)
│   ├── model/               # spec types, reactive store, YAML (js-yaml), validation (ajv 2020)
│   ├── components/          # shell, outline, inspector, right panel, preview
│   │   └── editors/         # App, Theme, Entity, Screen, Navigation, Settings, Rules
│   └── styles.ts            # accessible dark theme (AAA contrast, visible focus, 44px targets)
├── public/schema/           # Schema served statically (for agents/tooling)
└── server/                  # Backend: Python + FastAPI
    ├── main.py              # serves the built SPA + /api build endpoints
    ├── build_jobs.py        # async `magec build` job manager (streaming log)
    └── requirements.txt
```

- **Single source of truth.** The editor's data model *is* the JSON Schema
  (`dsl/magec-dsl-schema`). The form is just a view over it; validation runs
  in-browser with `ajv` (draft 2020-12) on every change.
- **Decoupled.** The frontend produces YAML; the backend shells out to the
  existing `magec` CLI. Nothing in the Gradle/Kotlin core is modified.
- **Agent-friendly.** Agents can drive the structured form, or operate on the
  YAML/JSON directly (the schema is served at `/schema/appspec-v1.json`). The
  contract is the same one documented in the root `AGENTS.md`.

## Run it

### Frontend only (edit + export YAML)

```bash
cd studio
npm install
npm run dev          # http://localhost:5173  (Vite proxies /api -> :8000)
```

### Backend (serve the SPA + build APKs in the browser)

```bash
cd studio
npm run build                       # produce dist/
cd server
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/uvicorn main:app --port 8000   # http://localhost:8000
```

FastAPI serves the built SPA at `/` and the API under `/api`. Open
http://localhost:8000, design your app, press **Build APK**, and download the
result.

## Build API

| Method | Path | Description |
|--------|------|-------------|
| `GET`  | `/api/health` | liveness |
| `POST` | `/api/build` | `{ "yaml": "..." }` → `{ "job_id", "status" }` |
| `GET`  | `/api/build/{id}` | status + streaming log |
| `GET`  | `/api/build/{id}/apk` | download the built APK |
| `GET`  | `/api/builds` | list jobs |

Builds run asynchronously in a bounded thread pool (default 1 concurrent).
The log streams while Gradle runs.

### Security & retention knobs

| Env | Default | Purpose |
|-----|---------|---------|
| `STUDIO_TOKEN` | *(unset)* | When set, all mutating/read API routes require header `X-Studio-Token`. **Set this if the server is reachable beyond localhost** — builds are expensive and logs are readable. |
| `MAGEC_MAX_BODY` | 262144 | Max accepted `/api/build` body size in bytes (413 beyond). |
| `MAGEC_MAX_JOBS` | 20 | In-memory job records kept (oldest finished ones are dropped). |
| `MAGEC_RETENTION_HOURS` | 24 | Build workdirs older than this are deleted at startup and every 30 min. |
| `MAGEC_LOG_MAX_BYTES` | 200000 | Per-job log kept in memory (tail-truncated). |

The submitted YAML is validated server-side against the canonical
`appspec-v1.json` schema before a job is queued (422 on violations), so the
generator never sees out-of-schema input from the network.

### Build workdir constraint (important)

The Magec CLI resolves the runtime sources with a relative lookup
(`../../../runtime/magec-runtime-android`). The job manager therefore creates
workdirs at `studio/builds/<job>` — exactly three levels below the repo root —
so that lookup resolves. Override the location with `MAGEC_STUDIO_BUILDS` only
if you preserve that depth. Other env knobs: `MAGEC_CLI`, `MAGEC_BUILD_TIMEOUT`,
`MAGEC_MAX_CONCURRENT_BUILDS`.

## Drag and drop

Reordering is **structural**, not a free canvas: tabs, form/detail fields,
actions, dashboard widgets and settings sections can be dragged by the `⠿`
handle, or moved with the `↑`/`↓` buttons (keyboard, touch and screen-reader
alternative required by WCAG 2.1.1/2.5.7). Every move is announced through the
app live region and written back to the same `app.yaml`; embedded components in
`fields:` are preserved. Action chains (`call`, `if`, `showChoose`,
`requestPermission`) expose their nested branches (`onSuccess`/`onError`,
`then`/`else`) as nested, reorderable lists (max depth 6, like the DSL).

### Why not a free canvas

A drag-controls-onto-a-canvas builder (App Inventor/Voiceflow style) would be
less accessible and a worse fit for Magec:

- **Pointer precision and spatial vision.** Placing, resizing and wiring nodes
  requires accurate dragging and a 2-D mental model; it is not operable with a
  keyboard (WCAG 2.1.1), switch control, or a screen reader, which receives a
  linear list of nodes.
- **Relations live in position and lines.** A graph encodes structure through
  coordinates and arrows; a screen reader cannot perceive them. Making it
  accessible means duplicating every relation in a parallel tree — which is the
  structured editor we already have.
- **WCAG 2.5.7 (Dragging Movements).** Any drag interaction needs a
  single-pointer alternative; in a canvas almost every edit is a drag, so the
  alternative would be a second full editor.
- **No absolute positioning in the DSL.** Magec generates adaptive layouts
  (vertical/grid, RTL, screen sizes, script-adaptive typography). A canvas
  would introduce a positioning model the generator cannot honour without
  breaking those guarantees; the preview would lie about the generated app.
- **Position is not semantics; order is.** Field order, tab order and action
  order do change the app, and those are editable with the handle and the
  `↑`/`↓` buttons without pixel coordinates.

## Accessibility

The editor practices what Magec preaches: WCAG-oriented contrast, visible
`:focus-visible` outlines, `>= 44px` touch targets, labelled controls
(label-wraps-input, no dangling ids), `aria-live` status announcements,
landmark regions, and `prefers-reduced-motion` support. The Preview/YAML
switch follows the WAI-ARIA tabs pattern (roving tabindex, arrow keys,
`aria-controls`, `role=tabpanel`), and scrollable regions (preview, build log,
validation list) are keyboard-focusable.

### Verification (2026-12-12)

- Lighthouse accessibility **1.0**; axe-core (4.12) **0 violations** across 12
  states: initial, guide dialog, every inspector, YAML tab, schema-error state
  and build-succeeded-with-log. Chrome 158, desktop viewport.
- Standalone interactive controls measured `>= 44x44 px`. The hidden skip link
  is 1x1 by design; checkboxes rely on their wrapping 44px `label` as the
  effective target.
- Build end-to-end through the UI: import `app.yaml` → **Build APK** → job →
  **Download APK** (verified with a real `StudioProbe-debug.apk`).
- Drag-and-drop reordering verified in Chrome: handle drag, ↑/↓ buttons,
  live-region announcements and final YAML order (tabs, fields, actions,
  widgets, sections), preserving an embedded `component:` field.
- Nested action chains verified: `call` onSuccess/onError, `if`
  then/else, single-action branches normalized to arrays, nested
  add/reorder/remove; axe 0 in all chain states.
- Server API: 11 pytest cases (token guard, invalid YAML, schema violations,
  unknown jobs, download-name sanitization).

## Notes / limitations (v1)

- YAML round-trip normalizes formatting and drops comments (the Studio is the
  source of truth while editing).
- Drag-and-drop covers navigation tabs, screen fields, actions, widgets and
  settings sections. Outline entity/screen order and entity-field order are not
  reorderable yet.
- Nested action branches (`onSuccess`/`onError`) round-trip but are not yet
  editable in the UI.
- The phone preview is a static mock derived from the spec, not a live render.
