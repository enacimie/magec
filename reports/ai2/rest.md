
---

# Blocks editor language surface (built-in drawers)

Docs: https://ai2.appinventor.mit.edu/reference/blocks/ — ten built-in drawers, always available; every component additionally contributes `when <comp>.<event>` / `call <comp>.<method>` / `get|set <comp>.<property>` blocks (see [any-component-blocks](https://ai2.appinventor.mit.edu/reference/other/any-component-blocks.html) — including “make any block”/“do it” fly-downs, typed blocks, and block-name search).

## Variables — [docs](https://ai2.appinventor.mit.edu/reference/blocks/variables.html)
- `initialize global name to` · `get <global>` · `set <global> to`
- `initialize local name to … in (do)` · `… in (return)` — block-scoped locals via fly-down
- Per-component property initializers (`initialize <comp>.<prop> to`) generated from property blocks. ❌ Old “lexical parameters / method locals” naming gone.

## Procedures — [docs](https://ai2.appinventor.mit.edu/reference/blocks/procedures.html)
- Named: `to <name> do` (no return) · `to <name> result` (returns value; local `return result`)
- Unnamed/first-class (nb205+, 2026): `procedure do` · `procedure result` · `call procedure with inputs` · `number of inputs procedure` · `get procedure (by name / dropdown)` — procedures are runtime values.
- `return from procedure` inside named procedures; mutual recursion; polymorphic params (any type).

## Control — [docs](https://ai2.appinventor.mit.edu/reference/blocks/control.html)
- Statements: `if a do b else if … else c` (chain) · `if … then`/`if … then … else` (block) · `for each <var> from <start> to <end> [by <step>]` · `for each <item> in <list> do` · `for each <key> with <value> in dictionary do` · `while … do` · `break` (exit while/for-each) · `do with result` (evaluate + store) · `evaluate but ignore result`
- Screen flow blocks (see §Behavior): `open another screen <name>` · `open another screen with start value <name, value>` · `get plain start text` · `get start value` · `close screen` · `close screen with plain text <text>` · `close screen with value <value>` · `close application`
- ❌ Removed vs history: `repeat <n> times` (fold into for-each), `open caller`, `open telnet`, app-inventory blocks. (`if a then b else c` *value* block = “if & else if”.)

## Logic — [docs](https://ai2.appinventor.mit.edu/reference/blocks/logic.html)
`true` · `false` · `not` · `=` · `≠` · `and` · `or` — dynamic typing; `=` compares any values; truthiness: 0/empty-text/false/empty-list are false.

## Math — [docs](https://ai2.appinventor.mit.edu/reference/blocks/math.html)
Number literals (decimal + radix/base-n) · `=` `≠` `>` `≥` `<` `≤` · `+ − × ÷ ^` · `random integer` · `random fraction` · `random set seed to` · `min` · `max` · `square root` · `abs` · `negate` · `log (base-10)` · `e^` · `round` · `ceiling` · `floor` · `modulo` · `remainder` · `quotient` · trig: `sin cos tan asin acos atan atan2` · `convert radians↔degrees` · `format as decimal` · `is a number?` · `convert number to text` (with radix) · bitwise `and`/`or (inclusive)`/`or (exclusive)`.

## Text — [docs](https://ai2.appinventor.mit.edu/reference/blocks/text.html)
`""` literal · multiline text · `join` · `length` · `is empty?` · `compare texts < >= = != >` · `trim` · `upcase` · `downcase` · `titlecase` · `starts at` · `contains` · `contains any of` · `contains all of` · `split at first` · `split at first of any` · `split at` (regex-ish) · `split at any` · `split at spaces` · `segment(text, start, len)` · `replace text`/`replace all` · `replace all mappings` (dictionary-driven) · `obfuscated text` (password display) · `is a string?` · `reverse`.

## Lists — [docs](https://ai2.appinventor.mit.edu/reference/blocks/lists.html) (1-based indexing)
`create empty list` · `make a list` · `add items to list` · `is in list?` · `length of list` · `is list empty?` · `pick a random item` · `index in list` · `select list item` · `insert list item` · `replace list item` · `remove list item` · `append to list` · `copy list` · `is a list?` · `reverse list` · `list to csv row` / `list to csv table` / `list from csv row` / `list from csv table` · `lookup in pairs` · `join with separator` · map/filter/reduce: `make new mapped list` · `make new filtered list` · `reduce list to a single value` · sorts: `sort list ascending`, `sort list with comparator`, `sort list with key` · `minimum/maximum value in list` · `all but first` · `all but last` · `list slices` (sublist). Dot-access sugar `list.item`/`list.1`. ❌ `select all items`, `sublist` legacy names gone.

## Dictionaries — [docs](https://ai2.appinventor.mit.edu/reference/blocks/dictionaries.html)
`create empty dictionary` · `make a dictionary` (`pair(key,value)`) · `get value for key` · `set value for key` · `delete entry for key` · path ops: `get value at key path` · `set value for key path` · `get keys` · `get values` · `is key in dictionary?` · `size of dictionary` · `list of pairs to dictionary` / `dictionary to list of pairs` · `copy dictionary` · `merge into dictionary` · traversal: `list by walking key path` · `walk all at level` · `is a dictionary?`. (JSON interop via `Web` component + lists↔json; no dedicated JSON blocks — text/list converters.)

## Colors — [docs](https://ai2.appinventor.mit.edu/reference/blocks/colors.html)
14 basic color constants (BLACK, BLUE, BROWN, CYAN, GRAY, GREEN, MAGENTA, ORANGE, RED, ROSE, YELLOW, WHITE, none, picker) · `make color(red, green, blue, [alpha])` · `split color(color, part)` part∈{red,green,blue,alpha,hue,saturation,value} — colors are packed ARGB integers.

## Matrices — [docs](https://ai2.appinventor.mit.edu/reference/blocks/matrices.html) (new drawer, 2026)
`create a matrix` · `create multidimensional matrix` · `get matrix cell` · `set matrix cell` · `get matrix row/column` · `get matrix dimensions` · `matrix + − × ^` · `matrix inverse` · `matrix transpose` · `rotate left/right` · `is a matrix?`.

## Not drawer-documented but core to the language
- **Dynamic typing** everywhere; “any” sockets; coercion at component property sets.
- **Filenames/assets**: strings used as file paths accept `asset:<MediaName>` for bundled media, `file://`, `content://` URIs; `Screen.DefaultFileScope` + per-File-component scope; assets ≤5 MB.
- **`any` component blocks / “call a method on any component”**, `do it` bubble, collapse/mutation fly-downs, typed-block search palette.
- **Timers**: only via `Clock.Timer` event (`TimerEnabled`, `Interval` ms) — no language-level timer block.

---

# Project / behavior features

## Screen model, lifecycle & navigation (docs: [userinterface.html#Screen](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Screen), control drawer)
- One Screen = one Android Activity; `Screen.Initialize` (once per screen, ex-`Form.GotFocus` ❌); `Screen.BackPressed`; `Screen.ScreenOrientationChanged`; `Screen.OtherScreenClosed(otherScreenName, result)`; `Screen.ErrorOccurred(component, functionName, errorNumber, message)` (global error hook; replaces ❌ legacy `Component` error component); permission events below.
- Open: `open another screen("name")` / `open another screen with start value(name, value)` → receiver `get start value` / `get plain start text`; close: `close screen` / `close screen with plain text` / `close screen with value` → caller sees `OtherScreenClosed`; `close application` (kills process). ❌ `OpenCaller`, ❌ `OpenTelnet`, ❌ AppInventory/`ClearAllActivities`, ❌ `OpenSharing` (→ `Sharing` component).
- Title bar/menu: `Title`, `TitleVisible`, `ShowStatusBar`, `AboutScreen` (system menu entry), per-screen theme colors (`PrimaryColor`, `PrimaryColorDark`, `AccentColor`, `Theme` ∈ Classic/DeviceDefault/BlackTitleText/Dark), `OpenScreenAnimation`/`CloseScreenAnimation`, `ScreenOrientation` (landscape/portrait/sensor/user/unspecified), `Scrollable` (❌ old HorzScroll removed; scroll containers instead).
- Project-level: `AppName`, `Icon`, `VersionCode`/`VersionName`, `AndroidMinSdk`/`IosMinSdk`, `Sizing` (responsive|fixed), `ShowListsAsJson`, `BlocksToolkit` (Beginner/All), `TutorialURL`; AI2 also builds for iOS (companion v2.78.x, iOS privacy strings `NSCameraUsageDescription` etc.).

## Permissions handling
- Components request dangerous permissions automatically at use; app-wide: `Screen.AskForPermission(permissionName)` → `Screen.PermissionGranted(permissionName)` / `Screen.PermissionDenied(component, functionName, permissionName)`; `Screen.ErrorOccurred` for runtime failures; iOS needs the NS\*UsageDescription strings on Screen1; `DefaultFileScope` governs storage access model (scoped storage, `content:` URIs).

## Camera / gallery / system intents
- `Camera.TakePicture` → `AfterPicture(image path)`; `Camcorder.RecordVideo` ⚠️ → `AfterRecording(clip)`; `BarcodeScanner.FromCamera` + `GotResult`; `ImagePicker`/`FilePicker` → `AfterPicking`; `ContactPicker`/`PhoneNumberPicker`/`EmailPicker`; `Sharing.ShareActivity`(+ list); `Texting.SendMessage` (intent-based); `PhoneCall.PlaceCall[Direct]`; `VideoPlayer.Play` external app; generic escape hatch `ActivityStarter` (`ComponentName`, `Action`, `Data`, `Category`, `Extras…`, `PackageName`, result via `ActivityCompleted`/`ActivityResult`; ⚠️ iOS-implicit intents limited) — docs also `other/activitystarter.html`.

## Storage backends & app data
- Per-app persistent KV: `TinyDB`; own web-DB protocol: `TinyWebDB` (+ open-source TinyWebDB server templates, `other/tinywebdb.html`); model-backed cloud: `CloudDB` (MIT server, deprecated→self-host Redis); Google Sheets: `Spreadsheet` (OAuth); files: `File` component (`app://`, `file://`, `content://` scopes; dirs, export/import `exportDb`/`importDb`, pickers); `DataFile` for CSV/JSON datasets feeding charts/ML components. ❌ LocalDatabase (community **SQLite** extension), ❌ FusionTables, ❌ WebApp.

## Extensions API (add custom components/blocks)
- Docs: [reference/other/extensions.html](https://ai2.appinventor.mit.edu/reference/other/extensions.html). `.aix` package = compiled Java (YAML-annotated `SimpleExtension`/`NonVisibleExtension` subclasses) + assets; import via Designer “Extensions” button; may declare Android permissions/min-SDK; appear as palette categories with normal events/properties/methods blocks; “Extension blocks” drawer for arbitrary extension classes; **officially supported** first-party extensions: `BluetoothLE` (SPP alternative) plus documented gesture/multitouch/rotation extension guides (`extensionsGestures|Multitouch|Rotation.html`); MIT Extension Builder (PEx successor) compiles on demand. Gallery/sharing historically rejected extension-using projects.
- Companion: live debugging on device/emulator/`Test in Web` browser emulator (beta, nb207+, 2026); `AI Test` automated blocks testing (`other/testing.html`).

## Project tooling
- AIFF project export/import, APK/AIB (Play) builds, BackPack (asset/component sharing, selective delete), **Merger** tool to combine projects (`other/merger.html`), XML project format (`other/xml.html`), responsive design guide (`other/responsiveDesign.html`), sizes guide (`other/sizes.html`), JSON/Web APIs cookbook (`other/json-web-apis.html`), ListView layouts (`other/advanced-listview.html`), Firebase/CloudDB guides, iOS build docs (`other/build-ios-apps.html`).

---

# Material components — status

**Not in the official AI2 component reference** (as of 2026). Only `CircularProgress` and `LinearProgress` (Kodular-derived) were merged into the core User Interface category. The `*2`/Material family below ships as **community/bundled “Material” extensions** (`.aix`); APIs vary by vendor, so cross-reference loosely. Known surface:
`Button2` (filled/outlined/text/tonal button; `Click`, Text/Icon/Shape) · `Label2` (Material text w/ custom font files) · `Switch2`/`CheckBox2` · `Slider2` (continuous/discrete) · `Spinner2` · `TextBox2`/`FormInput`/`TextInputLayout` (outlined input, error text) · `CardView` (elevation/corner container) · `BottomNavigation`/`NavigationBar` (menu items, badge, `Click(position,name)`) · `TabRow`+`ViewPager`/`Carousel` · `SideMenu`/`DrawerList` (nav drawer w/ items, checked state) · `CheckerLayout` (checkerboard grid container) · `Gridview`/`SimpleGrid` · `ListView2` · `FloatingActionButton` · `Chip`/`Chips` (filter chips) · `Badge` (count dots) · `Banner` · `ExpansionPanel` (accordion) · `RatingBar` · `Snackbar` · `DatePicker2`/`TimePicker2` · `MarkdownLabel` · `Style` (shared typography/theme) · `LinearProgress2`/`CircularProgress2`.

# Historical crosswalk (task’s category list → 2026 AI2)

| Name asked | 2026 status |
|---|---|
| Form (+TitleBar/Back/HorzScroll/VertScroll, GotFocus) | renamed `Screen`; `TitleVisible`/`ShowStatusBar`; `BackPressed`; Scrollable+Scroll arrangements; ❌Form.GotFocus/LostFocus, ❌HorzScroll |
| Picker | ❌ removed (ListPicker/Spinner) |
| FrameLayout · TableGridArrangement · AbsoluteLayout | ❌ · ❌ · renamed `AbsoluteArrangement` |
| Recorder · Camera.TakeVideo | ❌ (SoundRecorder) · ❌ (Camcorder ⚠️) |
| WebApp · Email · Twitter · Facebook · OpenCv · JSInterface · ActivityPicker · Component · AppInventory/ClearAllActivities · Compass · BatteryMeter/BatteryDemo | all ❌ removed (respectively: Web/TinyWebDB · EmailPicker+Sharing · EmailPicker+Web · — · OpenCV extensions · WebViewer.RunJavaScript+`webviewstring` · ActivityStarter · Screen.ErrorOccurred · ❌ · LocationSensor.Heading · ❌) |
| LocalDatabase | ❌ core; 📦 community SQLite extension |
| TinyWebDB / NearField | still shipped ⚠️ (limited) |
| WebViewer | shipped (User Interface) |
| GPS | `LocationSensor` |
| Clock/Timer · Notifier | shipped (Sensors / User Interface pages) |
| Material (Button2 etc.) | not official — extensions (§ above) |
| LEGO robotics | excluded by request (`legomindstorms.html` exists, ignored) |
