import json, re

e = json.load(open('extracted.json'))
by = {c['name']: c for c in e}

PAGE = {c['name']: cat for c in e for cat in [c['cat']]}
SLUG = {
 'User Interface':'userinterface','Layout':'layout','Media':'media','Animation':'animation',
 'Maps':'maps','Charts':'charts','Data Science':'datascience','Sensors':'sensors',
 'Social':'social','Storage':'storage','Connectivity':'connectivity','Experimental':'experimental'}
URL = lambda c: f"https://ai2.appinventor.mit.edu/reference/components/{SLUG[c['cat']]}.html#{c['name']}"

# one-line purposes (curated; docs-derived)
PURPOSE = {
 'Button':'Visible click/long-press/touch button; text or image, styled.',
 'CheckBox':'Visible boolean toggle with text label; tap flips state.',
 'CircularProgress':'Visible Material indeterminate circular spinner (no API).',
 'DatePicker':'Visible button opening system date dialog; returns year/month/day/instant.',
 'Image':'Visible picture display (incl. animated GIFs) with click events.',
 'Label':'Visible read-only text block; fonts, HTML option; no events.',
 'LinearProgress':'Visible Material progress bar (determinate/indeterminate).',
 'ListPicker':'Visible button opening full-screen list-of-choices activity.',
 'ListView':'Visible scrolling list of text/image rows; filter, multi-select, rich layouts.',
 'Notifier':'Non-visible: toasts, alerts, dialogs (choose/text/password/progress) + Android log.',
 'PasswordTextBox':'Visible masked text input; same surface as TextBox.',
 'Screen':'Top-level container per screen (formerly “Form”): lifecycle, theme, back, permissions.',
 'Slider':'Visible draggable-thumb slider reporting continuous position.',
 'Spinner':'Visible Android spinner dropdown; selection events.',
 'Switch':'Visible on/off toggle; identical API to CheckBox.',
 'TextBox':'Visible editable single/multiline text input.',
 'TimePicker':'Visible button opening system time dialog; returns hour/minute/instant.',
 'WebViewer':'Visible embedded browser (legacy component, maintained) with JS bridge.',
 'AbsoluteArrangement':'Container positioning children by explicit Left/Top (ex AbsoluteLayout).',
 'HorizontalArrangement':'Container laying children left→right.',
 'HorizontalScrollArrangement':'Horizontal container that scrolls when overflowing.',
 'TableArrangement':'Table/grid container: place children in rows×columns cells.',
 'VerticalArrangement':'Container laying children top→bottom.',
 'VerticalScrollArrangement':'Vertical container that scrolls when overflowing.',
 'Camcorder':'Non-visible (legacy/deprecated): record video via system camcorder intent.',
 'Camera':'Non-visible: take photo via system camera intent (image filename path).',
 'FilePicker':'Visible button launching system file picker; returns filename/content URI.',
 'ImagePicker':'Visible button launching gallery picker; returns image path.',
 'Player':'Non-visible: play audio/video file, loop, seek, volume, phone/ringer state, vibrate.',
 'Sound':'Non-visible: play sound file once (stream/pool) + vibrate.',
 'SoundRecorder':'Non-visible: record audio to a file (start/stop).',
 'SpeechRecognizer':'Non-visible: speech→text via device recognizer, returns result list.',
 'TextToSpeech':'Non-visible: text→speech, language list, pitch/rate.',
 'Translator':'Non-visible: online word/sentence translation (text in → text out).',
 'VideoPlayer':'Visible inline video playback surface with media controls.',
 'Ball':'Non-visible sprite on Canvas: position, color, collision/touch/drag events.',
 'Canvas':'Visible 2-D touch drawing panel hosting Balls/ImageSprites.',
 'ImageSprite':'Non-visible sprite on Canvas: image, position, collision/touch/drag events.',
 'Circle':'Map overlay circle with radius (meters), fill/stroke, drag/click events.',
 'FeatureCollection':'Groups map features; re-broadcasts their events.',
 'LineString':'Map overlay open polyline; length, drag/click events.',
 'Map':'Visible map container (tiles): camera lat/lng/zoom/bearing, clustering, events.',
 'Marker':'Map overlay point with info window, icon, drag/click events.',
 'Navigation':'Non-visible: route/directions via OpenRouteService (API key).',
 'Polygon':'Map overlay closed area (vertices), fill/stroke, events.',
 'Rectangle':'Map overlay axis-aligned rectangle (NSWE bounds), events.',
 'Chart':'Visible plotting component: Line/Bar/Area/Scatter/Pie.',
 'ChartData2D':'Non-visible: single 2-D data series feeding a Chart.',
 'Trendline':'Non-visible: regression trendline overlay for a series.',
 'AnomalyDetection':'Non-visible: anomaly detection models over data source.',
 'Regression':'Non-visible: regression models over data source.',
 'AccelerometerSensor':'Non-visible 3-axis accelerometer + shake event.',
 'BarcodeScanner':'Visible button launching QR/barcode scan activity; returns text.',
 'Barometer':'Non-visible ambient air-pressure sensor (hardware dependent).',
 'Clock':'Non-visible: Timer event + full date/time arithmetic library (instant-based).',
 'GyroscopeSensor':'Non-visible gyroscope (rotation rate) sensor.',
 'Hygrometer':'Non-visible humidity sensor.',
 'LightSensor':'Non-visible ambient light sensor.',
 'LocationSensor':'Non-visible GPS/network location (lat/lng/altitude/speed/heading) + geocoder.',
 'MagneticFieldSensor':'Non-visible magnetometer (3-axis).',
 'NearField':'Non-visible NFC read/write of text tags.',
 'OrientationSensor':'Non-visible device orientation (X/Y/Z) sensor.',
 'Pedometer':'Non-visible step counter (accelerometer-based).',
 'ProximitySensor':'Non-visible screen-proximity sensor (cm).',
 'Thermometer':'Non-visible ambient temperature sensor.',
 'ContactPicker':'Visible button choosing a device contact; returns name/number/email.',
 'EmailPicker':'Visible email-entry text box with contacts autocomplete.',
 'PhoneCall':'Non-visible: place calls; start/end/incoming-call events.',
 'PhoneNumberPicker':'Visible button choosing a contact phone number.',
 'Sharing':'Non-visible: share text/file/URI or list of them via other apps.',
 'Texting':'Non-visible: send SMS via messaging app intent; optional receive event.',
 'CloudDB':'Non-visible: MIT/Redis-backed cloud model DB: tags, filtering, search, files, aggregates.',
 'DataFile':'Non-visible: load CSV/JSON dataset for charts/data-science components.',
 'File':'Non-visible: read/write app files (scoped storage), dirs, copy/share/export.',
 'Spreadsheet':'Non-visible: read/write Google Sheets via Sheets API (OAuth in app).',
 'TinyDB':'Non-visible: local persistent tag→value store.',
 'TinyWebDB':'Non-visible: tag→value store/retrieve web service protocol (own server or template).',
 'ActivityStarter':'Non-visible: launch any Android activity via explicit/implicit intent + extras; get result.',
 'BluetoothClient':'Non-visible: SPP Bluetooth client connect/send/receive.',
 'BluetoothServer':'Non-visible: SPP Bluetooth server advertise/accept connections.',
 'Serial':'Non-visible: USB serial device read/write.',
 'Web':'Non-visible: HTTP GET/POST/PUT/DELETE with headers, files, JSON helpers.',
 'ChatBot':'Non-visible (experimental): ChatGPT-style chat via MIT proxy (Gemini/OpenAI).',
 'FirebaseDB':'Non-visible (experimental): Firebase Realtime DB key→value store.',
 'ImageBot':'Non-visible (experimental): DALL·E image generation/editing (own OpenAI key).',
}

def sig(x): return x[0].replace('()', '()')

def line_names(items):
    return ', '.join('`'+sig(x).replace(' ','')+'`' for x in items)

out = []
A = out.append
A("# MIT App Inventor 2 (AI2) — complete feature-surface inventory")
A("")
A("> Compiled 2026-12-10 from the official reference: https://ai2.appinventor.mit.edu/reference/components/ (12 categories, **85 components**, LEGO MINDSTORMS excluded by request) and https://ai2.appinventor.mit.edu/reference/blocks/ (10 built-in drawers). Component URLs are per-category pages with `#ComponentName` anchors.")
A("> ")
A("> **Status marks:** ⚠️ deprecated/legacy but still shipped · ❌ removed from current AI2 (was in historical AI2 docs) · 🧪 experimental · 📦 official supported extension (not in core reference).")
A("> ")
A("> **Format per component:** `E:` events (name(args)), `M:` methods (name(args)), `P:` properties. `—` = none in docs. Every listed name has a getter block; most are settable (docs mark read-only ones individually).")
A("> ")
A("> **Cross-cutting UI geometry/vocabulary** (present on every visible component): `Width`, `Height`, `WidthPercent`, `HeightPercent` (responsive sizing, nb249+), `LayoutWeight` (arrangement children), `AlignHorizontal`/`AlignVertical`, `Left`, `Top`, `Visible`, `Enabled` (inputs), `BackgroundColor`, `TextColor`, `FontBold`/`FontItalic`/`FontSize`/`FontTypeface`. They are repeated per component below because each component's set differs slightly.")

order = ['User Interface','Layout','Media','Animation','Maps','Charts','Data Science','Sensors','Social','Storage','Connectivity','Experimental']
CAT_NOTES = {
 'User Interface': "**Category status:** `Picker` ❌ removed (superseded by `ListPicker`/`Spinner`); `Form` ❌ renamed **`Screen`** (its `GotFocus`/`LostFocus` init events ❌ removed → `Screen.Initialize`). `WebViewer` lives here (was “Legacy”).",
 'Layout': "**Category status:** `AbsoluteLayout` → renamed **`AbsoluteArrangement`**; `FrameLayout` ❌ removed (AbsoluteArrangement covers it); `TableGridArrangement` ❌ removed (TableArrangement now supports grid/merge). Scroll variants: `HorizontalScrollArrangement`/`VerticalScrollArrangement`.",
 'Media': "**Category status:** `Recorder` ❌ removed (→ `SoundRecorder`); `Camcorder` ⚠️ legacy; `Camera` now only photos (`TakeVideo` gone from docs); `Translator` new.",
 'Animation': "Docs page “Drawing and Animation”. Canvas drawing methods are extensive; sprites are non-visible.",
 'Maps': "Docs page “Map components”. Overlays (Marker/Circle/LineString/Polygon/Rectangle) share a common event/method vocabulary (`Clicked`, `Changed`, `PlaceAt`, `MoveToPoint`, bounds/length).",
 'Charts': "Docs page “Chart components”.",
 'Data Science': "Docs page “Data Science”; both components consume `DataFile`.",
 'Sensors': "**Category status:** `GPS` renamed **`LocationSensor`**; `Compass` ❌ removed (heading folded into LocationSensor); `BatteryMeter`/`BatteryDemo` ❌ removed; `LightSensor` intensity in lx; `Clock` is here although it is a utility.",
 'Social': "**Category status:** `Twitter` ❌ deprecated→removed (X API); `Facebook` ❌ removed (~2015); `Email` ❌ removed (2020s, Gmail app-password shutdown → `EmailPicker`+`Sharing`/`Web`); `BarcodeScanner` moved to Sensors; `Texting` direct-send mode reduced to intent-based send.",
 'Storage': "**Category status:** `FusionTablesControl` ❌ removed (Nov 2019, service shutdown); `LocalDatabase`/`LocalBase` ❌ left core (community **SQLite extension** 📦); `CloudDB` moved Connectivity→Storage; `Spreadsheet` + `DataFile` new.",
 'Connectivity': "**Category status:** `WebApp` ❌ removed (in-app HTTP server; use TinyWebDB/Web); `ActivityPicker` ❌ removed (→ `ActivityStarter`); `BluetoothLE` 📦 official extension (not core palette); `Email` ❌ removed. `Serial` new (USB).",
 'Experimental': "Current experimental page = AI components. Old “Experimental/Legacy” page (ActivityPicker, BatteryDemo, Component, FormClosing, Javascript/JSInterface, OpenCv, Twitter) ❌ gone — `othercomponents.html` returns 404.",
}

for cat in order:
    comps = [c for c in e if c['cat']==cat]
    A("")
    A(f"## {cat} — {len(comps)} components")
    A(f"Docs: {URL(comps[0]).rsplit('#',1)[0]}")
    if CAT_NOTES.get(cat): A(CAT_NOTES[cat])
    for c in comps:
        DEP = {
          'Camcorder':' ⚠️ legacy',
          'WebViewer':' (ex-Legacy category; maintained)',
          'NearField':' ⚠️ (text tags only)',
          'TinyWebDB':' ⚠️ (docs: “very limited”; prefer Web/CloudDB)',
          'ChatBot':' 🧪','FirebaseDB':' 🧪 ⚠️ deprecated Firebase access — CloudDB recommended','ImageBot':' 🧪',
        }
        dep = DEP.get(c['name'],'')
        A("")
        A(f"### `{c['name']}`{dep}  —  {PURPOSE[c['name']]}")
        A(f"[docs]({URL(c)})")
        ev = line_names(c['events']) or '—'
        md = line_names(c['methods']) or '—'
        pr = line_names(c['props']) or '—'
        A(f"- **E:** {ev}")
        A(f"- **M:** {md}")
        A(f"- **P:** {pr}")

open('components_section.md','w').write('\n'.join(out))
print('written', sum(len(x) for x in out), 'chars')
