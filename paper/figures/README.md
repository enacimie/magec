# Paper figures — capture provenance

## `studio.png` (Figure 5, §Tooling)

- Environment: **Xvfb `:97`** (1600×1200×24), Chrome 158 running on that
  display with remote debugging, `Magec Studio` served by
  `studio/server` (`uvicorn main:app --port 8000`).
- Input: `examples/toolcheck/app.yaml` imported through the Studio's
  **Import YAML** control (badge: *Valid*, no schema errors).
- State: selected the `TareaForm` screen and scrolled the inspector to the
  `call → On success → showSnackbar` branch.
- Capture: Chrome DevTools Protocol `Page.captureScreenshot` with a
  1280×1050 viewport (`Emulation.setDeviceMetricsOverride`); no browser
  chrome.
- Reproduce:
  ```bash
  Xvfb :97 -screen 0 1600x1200x24 &
  (cd studio && npm run build)
  (cd studio/server && python3 -m uvicorn main:app --port 8000) &
  DISPLAY=:97 google-chrome --remote-debugging-port=9349 \
    --user-data-dir=/tmp/studio-profile --window-size=1600,1200
  # import toolcheck, select TareaForm, scroll to On success, capture
  ```

## `app-screens.png` (Figure 4, §Experimental Setup)

- App: `examples/taskflow` generated with the current CLI (`magec build`),
  APK installed on the Android 15 emulator (`emulator-5554`, API 35,
  1080×2400, light mode).
- State: one task (`Accessibility audit`) linked to the project
  `Accessibility Audit`, captured on 2026-12-14 with English sample data.
- Panels: task list and task detail (relation label resolved, app-bar title
  from the `label` field). Raw 1080×2400 screenshots in `app/`; the composite
  was assembled with PIL (60 px gutter, 2 px border).
- The other raw captures (`01-dashboard`, `04-task-form`) are kept for
  reproducibility but not included in the paper.

Note: the figures show the *current* generator. The `time`/`datetime` schema
defaults and the SEL `empty` semantics were fixed while preparing them; see
the commit that adds these figures.

## Diagrams

- `pipeline.png` / `validation.png`: generated from the Mermaid sources
  (`pipeline.mmd`, `validation.mmd`) with `mmdc`
  (`PUPPETEER_EXECUTABLE_PATH=/usr/bin/google-chrome`).
- `a11y-layers.pdf` / `.png`: **Graphviz** source `a11y-layers.dot` (two-column
  layout). The previous top-down Mermaid version (`a11y-layers.mmd`, now
  retired) was 604×1188 and, included at `\textwidth`, became ~32 cm tall and
  overflowed the page. The paper includes the vector PDF at
  `0.85\textwidth`.
