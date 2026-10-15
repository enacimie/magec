# Puntal requirements coverage (from source)

Method: re-extracted `Puntal_2026.aia` (2026-10-15) and inventoried everything
declaratively: **10 screens, 395 components (44 types), 113 event blocks
(93 distinct), 13 extensions, 18 game/media URLs**. Evidence below names the
exact AI2 component/event/method. Verdicts: ✅ Covered · ⚠️ Partial (works
with adaptation or verbose YAML) · ❌ Gap.

## 1. UI widgets and layout

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| Labels/Buttons/arrangements (132× Label, 55× Button, 74× arrangements) | ✅ | Native Material 3 widgets |
| TextBox, ListView+AfterPicking, Switch | ✅ | Form fields, list screens |
| Spinner ×6 (AfterSelecting) | ✅ | Enum dropdowns in forms |
| DatePicker/TimePicker + AfterDateSet/AfterTimeSet | ✅ | `date`/`time` fields → `alarms.schedule{date,time}` |
| ButtonIcons ×10 (58× SetMaterialButtonIcons) | ✅ | Native `icon:` catalog |
| LabelPlus.SetClickable, clickable Image | ✅ | Buttons / list items (adaptation) |
| TableViewer color grid (Init/SetData/SetStyle/ShowTable/Click) | ✅ | `palette/swatches` (better) |
| Slider (brush width) | ✅ | `widget: slider` on a numeric field (Material 3 `Slider`, `min`/`max`) |
| UrsAI2SideBar2 ×5 (Hide/AfterClosing, 3 sidebars) | ✅ | `type: drawer` (real `ModalNavigationDrawer`); Puntal keeps `bottomTabs` for accessibility |
| Notifier ShowAlert/ShowChooseDialog/AfterChoosing | ⚠️ | ShowAlert → `showDialog` (modal `AlertDialog`); ShowChooseDialog still a `confirm:`/detail-screen flow (choice results need screen results, see G4) |
| Form labels `item.id != null ? …` | ✅ | Evaluated live since 2026-10-15 |

## 2. Voice, AI, language (Screen1 assistant + Relatos)

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| SpeechRecognizer/ScSpeechRecognizer AfterGettingText + GetText | ✅ | `speech.listen` (+ `isAvailable`) |
| Translator1/2 RequestTranslation/GotTranslation, lang_in/lang_out swap | ✅ | `translate.text` (+`model`); `examples/puntal` Asistente |
| ChatBot1/2 Converse/GotResponse (GPT-4o-mini + GPT-4o interview) | ✅ | `openai.converse` (+`reset`, history, system prompt) |
| TextToSpeech Speak/Stop + AfterSpeaking (+`tts.done`) | ✅ | `tts.speak/stop`, `done` event |
| TextToSpeech BeforeSpeaking | ✅ | `tts.beforeSpeaking` event (`{text}`, native `onStart`) |
| Speech-to-chat-to-speech chain (TalkBtn) | ✅ | Nested `call` chains (E2E in `Asistente`) |
| `settings.idiomaEntrada` driving STT/translate | ✅ | `=settings.*` snapshots since 2026-10-15 |

## 3. Hardware sensors as inputs (Movimientos, Screen1, therapy)

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| AccelerometerSensor/OrientationSensor (position procs, min/max/center) | ✅ | `sensors.motion` (accel/gyro/mag/orientation), `throttleMs` |
| Continuous tilt drive (LaberintoBall.MoveTo) | ✅ | `motion` → `arcade.setVelocity{scale}` (`Laberinto`) |
| Threshold feedback (checkCurrentMovement vs min/max) | ✅ | `if` chain action (`left`/`op`/`right` + `then`/`else`); numeric compare via `ConditionEval` |
| Pedometer WalkStep + counter | ✅ | `steps` in `read`/`motion` (permission flow) |
| Shake gesture | ✅ | `sensors.shake` (configurable, debounced) |
| Proximity/pressure/humidity/temperature | ✅ | In `read`/`motion` + live screen |
| Microphone level (blow/breath play) | ✅ | `sound.monitor` + `level` event (`Soplo`) |
| Camera.AfterPicture / FotoBtn | ✅ | `camera/capture` screen |

## 4. Games (Movimientos, JuegosWeb)

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| Memory 20 cards with photos (tarjeta.png + remote) | ✅ | `arcade.deal` + `faceImages`/`backImage`, match logic in-engine |
| Maze: canvas DrawPoint rendering, Ball physics, goal | ✅ | `arcade.loadLayout/spawn`, velocity, `collide`+`goal` |
| Maze layout from laberinto.php / memory from memoria.php | ✅ | `loadLayout{json}` (+`http.get` composition; contract documented) |
| Tilt labyrinth (sensor ball) | ✅ | `Laberinto` screen |
| 18 web games (own ai2 games + 2048/hextris/pacman…) | ✅ | One parameterized `browser` screen; `navigate` passes `params: {url: "=url"}` dynamically |
| Jitsi rooms ×3 (kavin/calyx/systemli) | ✅ | `browser` + camera/mic `use:` |
| VideoCall/JuegosWeb permissions (AskForPermission/GrantPermission) | ✅ | `requestPermission` + WebRTC manifest |
| FaceWebViewer WebViewStringChange (JS→native bridge) | ✅ | `webview-plus.webViewString` event; pages call `window.Magec.setWebViewString(v)` (or `window.AppInventor`) |
| Game select via start value (juegoActual) | ✅ | Separate arena screens + deal/load buttons |

## 5. Media (Musica)

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| Piped search + streams + JsonUtils (GetValue/GetObjectByIndex/ArrayLength) | ✅ | `http.get` + JSONPath (`.field`, `[n]`, `[*]`, filters `[?(@.x=='y')]`) + `text.after`/`urlEncode` in a `call` chain → `media.play` (full search→play) |
| FastVideoPlayer (Init/SetVideoSource/Play/Stop/Completed) | ✅ | `media.*` + `completed` event; video via SurfaceView |
| Next/listen history (MotrarSiguiente, escuchadas, currenturl) | ✅ | Entity CRUD + detail actions |
| Sound Play/Vibrate (ok/fail feedback) | ✅ | `sound.tone/play/vibrate`, `pad` screen |

## 6. Drawing (Dibujar)

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| Canvas TouchDown/Dragged/DrawLine/DrawPoint/Clear | ✅ | `canvas/draw` screen |
| CanvasBase64/CameraBase64/ImageBase64 | ✅ | `canvas.toBase64`, `camera.toBase64` |
| image2image.php POST + getImage.php poll + Clock.Timer | ✅ | `http.post/get` + `timer.tick` event (subscription `throttleMs` = pace) |
| Voice prompt (ScSpeechRecognizer + prompt global) | ✅ | `speech.listen` → param |

## 7. Reminders, stories, settings, persistence

| Required (evidence) | Verdict | Magec equivalent |
|---|---|---|
| Date+Time alarm CRUD, ListView, mostrarListadoAlarmas | ✅ | `Alarma` entity + `alarms.schedule{date,time}/cancel/list/notify` + `reminders` screen |
| Interview flow (Converse/reset/dictate/CallateBtn=tss.stop) | ✅ | `Relatos` + `RelatoDetail` |
| Spreadsheet AddSheet/AddRow (service-account JSON in assets) | ✅ | Replaced by Room + REST export (documented decision; rotate the credential) |
| TinyDB Get/Store/ClearTag (settings, pasos, alarmasDict) | ✅ | `keyvalue` + DataStore + Room |
| Theme colors (colorPrincipal/Botones/Texto…), foto, langs | ✅ | `theme` + `i18n` + `camera` + `settings` screen |
| Clock.Timer periodic tasks (polling, alarm checks, date display) | ✅ | `timer.tick` event + `call` chains (`onError: []` for quiet polling) |
| Photo capture → memory face without manual steps | ✅ | Plugin screen result (`PluginResults` + `navigate` `resultField`): the camera returns the content URI into `imagen` |

## 8. Gaps (honest, ordered)

| # | Gap | Severity | Status |
|---|---|---|---|
| G1 | ~~No periodic timer (`Clock.Timer`)~~ | Medium | ✅ Closed — `timer` plugin (`timer.tick`) |
| G2 | ~~No conditionals in chains (tilt thresholds)~~ | Medium | ✅ Closed — `if` chain action (`left`/`op`/`right` + `then`/`else`) |
| G3 | ~~No string ops (split/concat URLs for Piped search→play)~~ | Small–Medium | ✅ Closed — `text` plugin + JSONPath filters/wildcards |
| G4 | ~~Plugin screens return no values (photo → card face)~~ | Small–Medium | ✅ Closed — `PluginResults` + `navigate` `resultField` (camera returns a URI) |
| G5 | ~~18-game hub needs N browser screens~~ | Small | ✅ Closed — parameterized plugin screen + dynamic `navigate` params |
| G6 | ~~No swipe drawer (sidebars → tabs)~~ | Small | ✅ Closed — `type: drawer` (real `ModalNavigationDrawer`) |
| G7 | No modal dialogs (alert/choose) | Small | Alert done (`showDialog`); choose dialog still via `confirm:` / detail screens |
| G8 | ~~No slider widget, no BeforeSpeaking, no spontaneous JS bridge~~ | Trivial | ✅ Closed — form `widget: slider`, `tts.beforeSpeaking`, `webview-plus.webViewString` |

## Verdict counts

- ✅ Covered: ~95% of the inventoried capabilities (all of voice/AI, sensors, games, drawing, reminders, stories, persistence, timers, string/URL work, Piped search→play, chain conditionals, plugin-screen I/O, drawer, slider, TTS/JS events).
- ⚠️ Partial (adaptation): choose-dialog → `confirm:` / detail screens (G7's remaining half).
- ❌ Real gaps: G1–G6 and G8 closed; G7 is the alert done + choose pending.
- Blockers before release: rotate the OpenAI keys + the Google service-account credential (in the `.aia`, out of this repo); on-device validation.
