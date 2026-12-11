# MIT App Inventor 2 (AI2) — complete feature-surface inventory

> Compiled 2026-12-10 from the official reference: https://ai2.appinventor.mit.edu/reference/components/ (12 categories, **85 components**, LEGO MINDSTORMS excluded by request) and https://ai2.appinventor.mit.edu/reference/blocks/ (10 built-in drawers). Component URLs are per-category pages with `#ComponentName` anchors.
> 
> **Status marks:** ⚠️ deprecated/legacy but still shipped · ❌ removed from current AI2 (was in historical AI2 docs) · 🧪 experimental · 📦 official supported extension (not in core reference).
> 
> **Format per component:** `E:` events (name(args)), `M:` methods (name(args)), `P:` properties. `—` = none in docs. Every listed name has a getter block; most are settable (docs mark read-only ones individually).
> 
> **Cross-cutting UI geometry/vocabulary** (present on every visible component): `Width`, `Height`, `WidthPercent`, `HeightPercent` (responsive sizing, nb249+), `LayoutWeight` (arrangement children), `AlignHorizontal`/`AlignVertical`, `Left`, `Top`, `Visible`, `Enabled` (inputs), `BackgroundColor`, `TextColor`, `FontBold`/`FontItalic`/`FontSize`/`FontTypeface`. They are repeated per component below because each component's set differs slightly.

## User Interface — 18 components
Docs: https://ai2.appinventor.mit.edu/reference/components/userinterface.html
**Category status:** `Picker` ❌ removed (superseded by `ListPicker`/`Spinner`); `Form` ❌ renamed **`Screen`** (its `GotFocus`/`LostFocus` init events ❌ removed → `Screen.Initialize`). `WebViewer` lives here (was “Legacy”).

### `Button`  —  Visible click/long-press/touch button; text or image, styled.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Button)
- **E:** `Click()`, `GotFocus()`, `LongClick()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** —
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Left`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `CheckBox`  —  Visible boolean toggle with text label; tap flips state.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#CheckBox)
- **E:** `Changed()`, `GotFocus()`, `LostFocus()`
- **M:** —
- **P:** `BackgroundColor`, `Checked`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Left`, `Text`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `CircularProgress`  —  Visible Material indeterminate circular spinner (no API).
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#CircularProgress)
- **E:** —
- **M:** —
- **P:** `Color`, `Height`, `HeightPercent`, `Left`, `Top`, `Visible`, `Width`, `WidthPercent`

### `DatePicker`  —  Visible button opening system date dialog; returns year/month/day/instant.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#DatePicker)
- **E:** `AfterDateSet()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `LaunchPicker()`, `SetDateToDisplay(year,month,day)`, `SetDateToDisplayFromInstant(instant)`
- **P:** `BackgroundColor`, `Day`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Instant`, `Left`, `Month`, `MonthInText`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`, `Year`

### `Image`  —  Visible picture display (incl. animated GIFs) with click events.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Image)
- **E:** `Click()`
- **M:** `ResetAnimation()`
- **P:** `AlternateText`, `Animated`, `Animation`, `Clickable`, `Height`, `HeightPercent`, `Left`, `Picture`, `RotationAngle`, `ScalePictureToFit`, `Scaling`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Label`  —  Visible read-only text block; fonts, HTML option; no events.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Label)
- **E:** —
- **M:** —
- **P:** `BackgroundColor`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `HTMLContent`, `HTMLFormat`, `HasMargins`, `Height`, `HeightPercent`, `Left`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `LinearProgress`  —  Visible Material progress bar (determinate/indeterminate).
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#LinearProgress)
- **E:** `ProgressChanged(progress)`
- **M:** `IncrementProgressBy(value)`
- **P:** `Indeterminate`, `IndeterminateColor`, `Left`, `Maximum`, `Minimum`, `Progress`, `ProgressColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `ListPicker`  —  Visible button opening full-screen list-of-choices activity.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#ListPicker)
- **E:** `AfterPicking()`, `BeforePicking()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `Open()`
- **P:** `BackgroundColor`, `Elements`, `ElementsFromString`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `ItemBackgroundColor`, `ItemTextColor`, `Left`, `Selection`, `SelectionIndex`, `Shape`, `ShowFeedback`, `ShowFilterBar`, `Text`, `TextAlignment`, `TextColor`, `Title`, `Top`, `Visible`, `Width`, `WidthPercent`

### `ListView`  —  Visible scrolling list of text/image rows; filter, multi-select, rich layouts.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#ListView)
- **E:** `AfterPicking()`
- **M:** `AddItem(mainText,detailText,imageName)`, `AddItemAtIndex(index,mainText,detailText,imageName)`, `AddItems(itemsList)`, `AddItemsAtIndex(index,itemsList)`, `CreateElement(mainText,detailText,imageName)`, `GetDetailText(listElement)`, `GetImageName(listElement)`, `GetMainText(listElement)`, `RemoveItemAtIndex(index)`
- **P:** `BackgroundColor`, `BounceEdgeEffect`, `DividerColor`, `DividerThickness`, `ElementColor`, `ElementCornerRadius`, `ElementMarginsWidth`, `Elements`, `ElementsFromString`, `FontSize`, `FontSizeDetail`, `FontTypeface`, `FontTypefaceDetail`, `Height`, `HeightPercent`, `HintText`, `ImageHeight`, `ImageWidth`, `Left`, `ListData`, `ListViewLayout`, `MultiSelect`, `Orientation`, `SelectedItems`, `Selection`, `SelectionColor`, `SelectionDetailText`, `SelectionIndex`, `ShowFilterBar`, `TextAlignmentDetail`, `TextAlignmentMain`, `TextColor`, `TextColorDetail`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Notifier`  —  Non-visible: toasts, alerts, dialogs (choose/text/password/progress) + Android log.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Notifier)
- **E:** `AfterChoosing(choice)`, `AfterTextInput(response)`, `ChoosingCanceled()`, `TextInputCanceled()`
- **M:** `DismissProgressDialog()`, `LogError(message)`, `LogInfo(message)`, `LogWarning(message)`, `ShowAlert(notice)`, `ShowChooseDialog(message,title,button1Text,button2Text,cancelable)`, `ShowMessageDialog(message,title,buttonText)`, `ShowPasswordDialog(message,title,cancelable)`, `ShowProgressDialog(message,title)`, `ShowTextDialog(message,title,cancelable)`
- **P:** `BackgroundColor`, `NotifierLength`, `TextColor`

### `PasswordTextBox`  —  Visible masked text input; same surface as TextBox.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#PasswordTextBox)
- **E:** `GotFocus()`, `LostFocus()`, `TextChanged()`
- **M:** `MoveCursorTo(position)`, `MoveCursorToEnd()`, `MoveCursorToStart()`, `RequestFocus()`
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Hint`, `HintColor`, `Left`, `NumbersOnly`, `PasswordVisible`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Screen`  —  Top-level container per screen (formerly “Form”): lifecycle, theme, back, permissions.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Screen)
- **E:** `BackPressed()`, `ErrorOccurred(component,functionName,errorNumber,message)`, `Initialize()`, `OtherScreenClosed(otherScreenName,result)`, `PermissionDenied(component,functionName,permissionName)`, `PermissionGranted(permissionName)`, `ScreenOrientationChanged()`
- **M:** `AskForPermission(permissionName)`, `HideKeyboard()`
- **P:** `AboutScreen`, `AccentColor`, `AlignHorizontal`, `AlignVertical`, `AndroidMinSdk`, `AppName`, `BackgroundColor`, `BackgroundImage`, `BigDefaultText`, `BlocksToolkit`, `CloseScreenAnimation`, `DefaultFileScope`, `Height`, `HighContrast`, `Icon`, `IosMinSdk`, `NSBluetoothAlwaysUsageDescription`, `NSBluetoothPeripheralUsageDescription`, `NSCameraUsageDescription`, `NSContactsUsageDescription`, `NSLocationWhenInUseUsageDescription`, `NSMicrophoneUsageDescription`, `NSSpeechRecognitionUsageDescription`, `OpenScreenAnimation`, `Platform`, `PlatformVersion`, `PrimaryColor`, `PrimaryColorDark`, `ScreenOrientation`, `Scrollable`, `ShowListsAsJson`, `ShowStatusBar`, `Sizing`, `Theme`, `Title`, `TitleVisible`, `TutorialURL`, `VersionCode`, `VersionName`, `Width`

### `Slider`  —  Visible draggable-thumb slider reporting continuous position.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Slider)
- **E:** `PositionChanged(thumbPosition)`, `TouchDown()`, `TouchUp()`
- **M:** —
- **P:** `ColorLeft`, `ColorRight`, `HeightPercent`, `Left`, `MaxValue`, `MinValue`, `NumberOfSteps`, `ThumbColor`, `ThumbEnabled`, `ThumbPosition`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Spinner`  —  Visible Android spinner dropdown; selection events.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Spinner)
- **E:** `AfterSelecting(selection)`, `TouchDown()`, `TouchUp()`
- **M:** `DisplayDropdown()`
- **P:** `BackgroundColor`, `Elements`, `ElementsFromString`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Left`, `Prompt`, `Selection`, `SelectionIndex`, `ShowFeedback`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Switch`  —  Visible on/off toggle; identical API to CheckBox.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#Switch)
- **E:** `Changed()`, `GotFocus()`, `LostFocus()`
- **M:** —
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Left`, `On`, `Text`, `TextColor`, `ThumbColorActive`, `ThumbColorInactive`, `Top`, `TrackColorActive`, `TrackColorInactive`, `Visible`, `Width`, `WidthPercent`

### `TextBox`  —  Visible editable single/multiline text input.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#TextBox)
- **E:** `GotFocus()`, `LostFocus()`, `TextChanged()`
- **M:** `HideKeyboard()`, `MoveCursorTo(position)`, `MoveCursorToEnd()`, `MoveCursorToStart()`, `RequestFocus()`
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Hint`, `HintColor`, `Left`, `MultiLine`, `NumbersOnly`, `ReadOnly`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `TimePicker`  —  Visible button opening system time dialog; returns hour/minute/instant.
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#TimePicker)
- **E:** `AfterTimeSet()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `LaunchPicker()`, `SetTimeToDisplay(hour,minute)`, `SetTimeToDisplayFromInstant(instant)`
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Hour`, `Image`, `Instant`, `Left`, `Minute`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `WebViewer` (ex-Legacy category)  —  Visible embedded browser with JS bridge (`webviewstring`).
[docs](https://ai2.appinventor.mit.edu/reference/components/userinterface.html#WebViewer)
- **E:** `BeforePageLoad(url)`, `ErrorOccurred(errorCode,description,failingUrl)`, `PageLoaded(url)`, `WebViewStringChange(value)`
- **M:** `CanGoBack()`, `CanGoForward()`, `ClearCaches()`, `ClearCookies()`, `ClearLocations()`, `GoBack()`, `GoForward()`, `GoHome()`, `GoToUrl(url)`, `Reload()`, `RunJavaScript(js)`, `StopLoading()`
- **P:** `CurrentPageTitle`, `CurrentUrl`, `FollowLinks`, `Height`, `HeightPercent`, `HomeUrl`, `IgnoreSslErrors`, `Left`, `PromptforPermission`, `Top`, `UsesCamera`, `UsesLocation`, `UsesMicrophone`, `Visible`, `WebViewString`, `Width`, `WidthPercent`

## Layout — 6 components
Docs: https://ai2.appinventor.mit.edu/reference/components/layout.html
**Category status:** `AbsoluteLayout` → renamed **`AbsoluteArrangement`**; `FrameLayout` ❌ removed (AbsoluteArrangement covers it); `TableGridArrangement` ❌ removed (TableArrangement now supports grid/merge). Scroll variants: `HorizontalScrollArrangement`/`VerticalScrollArrangement`.

### `AbsoluteArrangement`  —  Container positioning children by explicit Left/Top (ex AbsoluteLayout).
[docs](https://ai2.appinventor.mit.edu/reference/components/layout.html#AbsoluteArrangement)
- **E:** —
- **M:** —
- **P:** `BackgroundColor`, `Height`, `HeightPercent`, `Image`, `Left`, `Top`, `Visible`, `Width`, `WidthPercent`

### `HorizontalArrangement`  —  Container laying children left→right.
[docs](https://ai2.appinventor.mit.edu/reference/components/layout.html#HorizontalArrangement)
- **E:** —
- **M:** —
- **P:** `AlignHorizontal`, `AlignVertical`, `BackgroundColor`, `Height`, `HeightPercent`, `Image`, `Left`, `Top`, `Visible`, `Width`, `WidthPercent`

### `HorizontalScrollArrangement`  —  Horizontal container that scrolls when overflowing.
[docs](https://ai2.appinventor.mit.edu/reference/components/layout.html#HorizontalScrollArrangement)
- **E:** —
- **M:** —
- **P:** `AlignHorizontal`, `AlignVertical`, `BackgroundColor`, `Height`, `HeightPercent`, `Image`, `Left`, `Top`, `Visible`, `Width`, `WidthPercent`

### `TableArrangement`  —  Table/grid container: place children in rows×columns cells.
[docs](https://ai2.appinventor.mit.edu/reference/components/layout.html#TableArrangement)
- **E:** —
- **M:** —
- **P:** `Columns`, `Height`, `HeightPercent`, `Left`, `Rows`, `Top`, `Visible`, `Width`, `WidthPercent`

### `VerticalArrangement`  —  Container laying children top→bottom.
[docs](https://ai2.appinventor.mit.edu/reference/components/layout.html#VerticalArrangement)
- **E:** —
- **M:** —
- **P:** `AlignHorizontal`, `AlignVertical`, `BackgroundColor`, `Height`, `HeightPercent`, `Image`, `Left`, `Top`, `Visible`, `Width`, `WidthPercent`

### `VerticalScrollArrangement`  —  Vertical container that scrolls when overflowing.
[docs](https://ai2.appinventor.mit.edu/reference/components/layout.html#VerticalScrollArrangement)
- **E:** —
- **M:** —
- **P:** `AlignHorizontal`, `AlignVertical`, `BackgroundColor`, `Height`, `HeightPercent`, `Image`, `Left`, `Top`, `Visible`, `Width`, `WidthPercent`

## Media — 11 components
Docs: https://ai2.appinventor.mit.edu/reference/components/media.html
**Category status:** `Recorder` ❌ removed (→ `SoundRecorder`); `Camcorder` ⚠️ legacy; `Camera` now only photos (`TakeVideo` gone from docs); `Translator` new.

### `Camcorder` ⚠️ legacy  —  Non-visible (legacy/deprecated): record video via system camcorder intent.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#Camcorder)
- **E:** `AfterRecording(clip)`
- **M:** `RecordVideo()`
- **P:** —

### `Camera`  —  Non-visible: take photo via system camera intent (image filename path).
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#Camera)
- **E:** `AfterPicture(image)`
- **M:** `TakePicture()`
- **P:** —

### `FilePicker`  —  Visible button launching system file picker; returns filename/content URI.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#FilePicker)
- **E:** `AfterPicking()`, `BeforePicking()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `Open()`
- **P:** `Action`, `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Left`, `MimeType`, `Selection`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `ImagePicker`  —  Visible button launching gallery picker; returns image path.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#ImagePicker)
- **E:** `AfterPicking()`, `BeforePicking()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `Open()`
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Left`, `Selection`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Player`  —  Non-visible: play audio/video file, loop, seek, volume, phone/ringer state, vibrate.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#Player)
- **E:** `Completed()`, `OtherPlayerStarted()`
- **M:** `Pause()`, `Start()`, `Stop()`, `Vibrate(milliseconds)`
- **P:** `IsPlaying`, `Loop`, `PlayOnlyInForeground`, `Source`, `Volume`

### `Sound`  —  Non-visible: play sound file once (stream/pool) + vibrate.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#Sound)
- **E:** —
- **M:** `Pause()`, `Play()`, `Resume()`, `Stop()`, `Vibrate(millisecs)`
- **P:** `MinimumInterval`, `Source`

### `SoundRecorder`  —  Non-visible: record audio to a file (start/stop).
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#SoundRecorder)
- **E:** `AfterSoundRecorded(sound)`, `StartedRecording()`, `StoppedRecording()`
- **M:** `Start()`, `Stop()`
- **P:** `SavedRecording`

### `SpeechRecognizer`  —  Non-visible: speech→text via device recognizer, returns result list.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#SpeechRecognizer)
- **E:** `AfterGettingText(result,partial)`, `BeforeGettingText()`
- **M:** `GetText()`, `Stop()`
- **P:** `AvailableCountries`, `AvailableLanguages`, `Language`, `Result`, `UseLegacy`

### `TextToSpeech`  —  Non-visible: text→speech, language list, pitch/rate.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#TextToSpeech)
- **E:** `AfterSpeaking(result)`, `BeforeSpeaking()`
- **M:** `Speak(message)`, `Stop()`
- **P:** `AvailableCountries`, `AvailableLanguages`, `Country`, `Language`, `Pitch`, `Result`, `SpeechRate`

### `Translator`  —  Non-visible: online word/sentence translation (text in → text out).
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#Translator)
- **E:** `GotTranslation(responseCode,translation)`
- **M:** `RequestTranslation(languageToTranslateTo,textToTranslate)`
- **P:** `ApiKey`

### `VideoPlayer`  —  Visible inline video playback surface with media controls.
[docs](https://ai2.appinventor.mit.edu/reference/components/media.html#VideoPlayer)
- **E:** `Completed()`
- **M:** `GetDuration()`, `Pause()`, `SeekTo(ms)`, `Start()`, `Stop()`
- **P:** `FullScreen`, `Height`, `HeightPercent`, `Left`, `Source`, `Top`, `Visible`, `Volume`, `Width`, `WidthPercent`

## Animation — 3 components
Docs: https://ai2.appinventor.mit.edu/reference/components/animation.html
Docs page “Drawing and Animation”. Canvas drawing methods are extensive; sprites are non-visible.

### `Ball`  —  Non-visible sprite on Canvas: position, color, collision/touch/drag events.
[docs](https://ai2.appinventor.mit.edu/reference/components/animation.html#Ball)
- **E:** `CollidedWith(other)`, `Dragged(startX,startY,prevX,prevY,currentX,currentY)`, `EdgeReached(edge)`, `Flung(x,y,speed,heading,xvel,yvel)`, `NoLongerCollidingWith(other)`, `TouchDown(x,y)`, `TouchUp(x,y)`, `Touched(x,y)`
- **M:** `Bounce(edge)`, `CollidingWith(other)`, `MoveIntoBounds()`, `MoveTo(x,y)`, `MoveToPoint(coordinates)`, `PointInDirection(x,y)`, `PointTowards(target)`
- **P:** `Enabled`, `Heading`, `Interval`, `OriginAtCenter`, `PaintColor`, `Radius`, `Speed`, `Visible`, `X`, `Y`, `Z`

### `Canvas`  —  Visible 2-D touch drawing panel hosting Balls/ImageSprites.
[docs](https://ai2.appinventor.mit.edu/reference/components/animation.html#Canvas)
- **E:** `Dragged(startX,startY,prevX,prevY,currentX,currentY,draggedAnySprite)`, `Flung(x,y,speed,heading,xvel,yvel,flungSprite)`, `TouchDown(x,y)`, `TouchUp(x,y)`, `Touched(x,y,touchedAnySprite)`
- **M:** `Clear()`, `DrawArc(left,top,right,bottom,startAngle,sweepAngle,useCenter,fill)`, `DrawCircle(centerX,centerY,radius,fill)`, `DrawLine(x1,y1,x2,y2)`, `DrawPoint(x,y)`, `DrawShape(pointList,fill)`, `DrawText(text,x,y)`, `DrawTextAtAngle(text,x,y,angle)`, `GetBackgroundPixelColor(x,y)`, `GetPixelColor(x,y)`, `Save()`, `SaveAs(fileName)`, `SetBackgroundPixelColor(x,y,color)`
- **P:** `BackgroundColor`, `BackgroundImage`, `BackgroundImageinBase64`, `ExtendMovesOutsideCanvas`, `FontSize`, `Height`, `HeightPercent`, `Left`, `LineWidth`, `PaintColor`, `TapThreshold`, `TextAlignment`, `Top`, `Visible`, `Width`, `WidthPercent`

### `ImageSprite`  —  Non-visible sprite on Canvas: image, position, collision/touch/drag events.
[docs](https://ai2.appinventor.mit.edu/reference/components/animation.html#ImageSprite)
- **E:** `CollidedWith(other)`, `Dragged(startX,startY,prevX,prevY,currentX,currentY)`, `EdgeReached(edge)`, `Flung(x,y,speed,heading,xvel,yvel)`, `NoLongerCollidingWith(other)`, `TouchDown(x,y)`, `TouchUp(x,y)`, `Touched(x,y)`
- **M:** `Bounce(edge)`, `CollidingWith(other)`, `MoveIntoBounds()`, `MoveTo(x,y)`, `MoveToPoint(coordinates)`, `PointInDirection(x,y)`, `PointTowards(target)`, `ResetAnimation()`
- **P:** `Animated`, `Enabled`, `Heading`, `Height`, `Interval`, `MarkOrigin`, `OriginX`, `OriginY`, `Picture`, `Rotates`, `Speed`, `Visible`, `Width`, `X`, `Y`, `Z`

## Maps — 8 components
Docs: https://ai2.appinventor.mit.edu/reference/components/maps.html
Docs page “Map components”. Overlays (Marker/Circle/LineString/Polygon/Rectangle) share a common event/method vocabulary (`Clicked`, `Changed`, `PlaceAt`, `MoveToPoint`, bounds/length).

### `Circle`  —  Map overlay circle with radius (meters), fill/stroke, drag/click events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#Circle)
- **E:** `Click()`, `Drag()`, `LongClick()`, `StartDrag()`, `StopDrag()`
- **M:** `DistanceToFeature(mapFeature,centroids)`, `DistanceToPoint(latitude,longitude,centroid)`, `HideInfobox()`, `SetLocation(latitude,longitude)`, `ShowInfobox()`
- **P:** `Description`, `Draggable`, `EnableInfobox`, `FillColor`, `FillOpacity`, `Latitude`, `Longitude`, `Radius`, `StrokeColor`, `StrokeOpacity`, `StrokeWidth`, `Title`, `Type`, `Visible`

### `FeatureCollection`  —  Groups map features; re-broadcasts their events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#FeatureCollection)
- **E:** `FeatureClick(feature)`, `FeatureDrag(feature)`, `FeatureLongClick(feature)`, `FeatureStartDrag(feature)`, `FeatureStopDrag(feature)`, `GotFeatures(url,features)`, `LoadError(url,responseCode,errorMessage)`
- **M:** `FeatureFromDescription(description)`, `LoadFromURL(url)`
- **P:** `Features`, `FeaturesFromGeoJSON`, `Height`, `HeightPercent`, `Left`, `Source`, `Top`, `Visible`, `Width`, `WidthPercent`

### `LineString`  —  Map overlay open polyline; length, drag/click events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#LineString)
- **E:** `Click()`, `Drag()`, `LongClick()`, `StartDrag()`, `StopDrag()`
- **M:** `DistanceToFeature(mapFeature,centroids)`, `DistanceToPoint(latitude,longitude,centroid)`, `HideInfobox()`, `ShowInfobox()`
- **P:** `Description`, `Draggable`, `EnableInfobox`, `Points`, `PointsFromString`, `StrokeColor`, `StrokeOpacity`, `StrokeWidth`, `Title`, `Type`, `Visible`

### `Map`  —  Visible map container (tiles): camera lat/lng/zoom/bearing, clustering, events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#Map)
- **E:** `BoundsChange()`, `DoubleTapAtPoint(latitude,longitude)`, `FeatureClick(feature)`, `FeatureDrag(feature)`, `FeatureLongClick(feature)`, `FeatureStartDrag(feature)`, `FeatureStopDrag(feature)`, `GotFeatures(url,features)`, `InvalidPoint(message)`, `LoadError(url,responseCode,errorMessage)`, `LongPressAtPoint(latitude,longitude)`, `Ready()`, `TapAtPoint(latitude,longitude)`, `ZoomChange()`
- **M:** `CreateMarker(latitude,longitude)`, `FeatureFromDescription(description)`, `LoadFromURL(url)`, `PanTo(latitude,longitude,zoom)`, `Save(path)`
- **P:** `BoundingBox`, `CenterFromString`, `CustomUrl`, `EnablePan`, `EnableRotation`, `EnableZoom`, `Features`, `Height`, `HeightPercent`, `Latitude`, `Left`, `LocationSensor`, `Longitude`, `MapType`, `Rotation`, `ScaleUnits`, `ShowCompass`, `ShowScale`, `ShowUser`, `ShowZoom`, `Top`, `UserLatitude`, `UserLongitude`, `Visible`, `Width`, `WidthPercent`, `ZoomLevel`

### `Marker`  —  Map overlay point with info window, icon, drag/click events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#Marker)
- **E:** `Click()`, `Drag()`, `LongClick()`, `StartDrag()`, `StopDrag()`
- **M:** `BearingToFeature(mapFeature,centroids)`, `BearingToPoint(latitude,longitude)`, `DistanceToFeature(mapFeature,centroids)`, `DistanceToPoint(latitude,longitude)`, `HideInfobox()`, `SetLocation(latitude,longitude)`, `ShowInfobox()`
- **P:** `AnchorHorizontal`, `AnchorVertical`, `Description`, `Draggable`, `EnableInfobox`, `FillColor`, `FillOpacity`, `Height`, `HeightPercent`, `ImageAsset`, `Latitude`, `Longitude`, `StrokeColor`, `StrokeOpacity`, `StrokeWidth`, `Title`, `Type`, `Visible`, `Width`, `WidthPercent`

### `Navigation`  —  Non-visible: route/directions via OpenRouteService (API key).
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#Navigation)
- **E:** `GotDirections(directions,points,distance,duration)`
- **M:** `RequestDirections()`
- **P:** `ApiKey`, `EndLatitude`, `EndLocation`, `EndLongitude`, `Language`, `ResponseContent`, `StartLatitude`, `StartLocation`, `StartLongitude`, `TransportationMethod`

### `Polygon`  —  Map overlay closed area (vertices), fill/stroke, events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#Polygon)
- **E:** `Click()`, `Drag()`, `LongClick()`, `StartDrag()`, `StopDrag()`
- **M:** `Centroid()`, `DistanceToFeature(mapFeature,centroids)`, `DistanceToPoint(latitude,longitude,centroid)`, `HideInfobox()`, `ShowInfobox()`
- **P:** `Description`, `Draggable`, `EnableInfobox`, `FillColor`, `FillOpacity`, `HolePoints`, `HolePointsFromString`, `Points`, `PointsFromString`, `StrokeColor`, `StrokeOpacity`, `StrokeWidth`, `Title`, `Type`, `Visible`

### `Rectangle`  —  Map overlay axis-aligned rectangle (NSWE bounds), events.
[docs](https://ai2.appinventor.mit.edu/reference/components/maps.html#Rectangle)
- **E:** `Click()`, `Drag()`, `LongClick()`, `StartDrag()`, `StopDrag()`
- **M:** `Bounds()`, `Center()`, `DistanceToFeature(mapFeature,centroids)`, `DistanceToPoint(latitude,longitude,centroid)`, `HideInfobox()`, `SetCenter(latitude,longitude)`, `ShowInfobox()`
- **P:** `Description`, `Draggable`, `EastLongitude`, `EnableInfobox`, `FillColor`, `FillOpacity`, `NorthLatitude`, `SouthLatitude`, `StrokeColor`, `StrokeOpacity`, `StrokeWidth`, `Title`, `Type`, `Visible`, `WestLongitude`

## Charts — 3 components
Docs: https://ai2.appinventor.mit.edu/reference/components/charts.html
Docs page “Chart components”.

### `Chart`  —  Visible plotting component: Line/Bar/Area/Scatter/Pie.
[docs](https://ai2.appinventor.mit.edu/reference/components/charts.html#Chart)
- **E:** `EntryClick(series,x,y)`
- **M:** `ExtendDomainToInclude(x)`, `ExtendRangeToInclude(y)`, `ResetAxes()`, `SetDomain(minimum,maximum)`, `SetRange(minimum,maximum)`
- **P:** `AxesTextColor`, `BackgroundColor`, `Description`, `GridEnabled`, `Height`, `HeightPercent`, `Labels`, `LabelsFromString`, `Left`, `LegendEnabled`, `PieRadius`, `Top`, `Type`, `ValueFormat`, `Visible`, `Width`, `WidthPercent`, `XFromZero`, `YFromZero`

### `ChartData2D`  —  Non-visible: single 2-D data series feeding a Chart.
[docs](https://ai2.appinventor.mit.edu/reference/components/charts.html#ChartData2D)
- **E:** `EntryClick(x,y)`
- **M:** `AddEntry(x,y)`, `ChangeDataSource(source,keyValue)`, `Clear()`, `DoesEntryExist(x,y)`, `GetAllEntries()`, `GetEntriesWithXValue(x)`, `GetEntriesWithYValue(y)`, `HighlightDataPoints(dataPoints,color)`, `ImportFromCloudDB(cloudDB,tag)`, `ImportFromDataFile(dataFile,xValueColumn,yValueColumn)`, `ImportFromList(list)`, `ImportFromSpreadsheet(spreadsheet,xColumn,yColumn,useHeaders)`, `ImportFromTinyDB(tinyDB,tag)`, `ImportFromWeb(web,xValueColumn,yValueColumn)`, `RemoveDataSource()`, `RemoveEntry(x,y)`
- **P:** `Color`, `Colors`, `DataFileXColumn`, `DataFileYColumn`, `DataLabelColor`, `DataSourceKey`, `ElementsFromPairs`, `Label`, `LineType`, `PointShape`, `Source`, `SpreadsheetUseHeaders`, `SpreadsheetXColumn`, `SpreadsheetYColumn`, `WebXColumn`, `WebYColumn`

### `Trendline`  —  Non-visible: regression trendline overlay for a series.
[docs](https://ai2.appinventor.mit.edu/reference/components/charts.html#Trendline)
- **E:** `Updated(results)`
- **M:** `DisconnectFromChartData()`, `GetResultValue(value)`
- **P:** `ChartData`, `Color`, `CorrelationCoefficient`, `ExponentialBase`, `ExponentialCoefficient`, `Extend`, `LinearCoefficient`, `LogarithmCoefficient`, `LogarithmConstant`, `Model`, `Predictions`, `QuadraticCoefficient`, `RSquared`, `Results`, `StrokeStyle`, `StrokeWidth`, `Visible`, `XIntercepts`, `YIntercept`

## Data Science — 2 components
Docs: https://ai2.appinventor.mit.edu/reference/components/datascience.html
Docs page “Data Science”; both components consume `DataFile`.

### `AnomalyDetection`  —  Non-visible: anomaly detection models over data source.
[docs](https://ai2.appinventor.mit.edu/reference/components/datascience.html#AnomalyDetection)
- **E:** —
- **M:** `CleanData(anomaly,xList,yList)`, `DetectAnomalies(dataList,threshold)`, `DetectAnomaliesInChartData(chartData,threshold)`
- **P:** —

### `Regression`  —  Non-visible: regression models over data source.
[docs](https://ai2.appinventor.mit.edu/reference/components/datascience.html#Regression)
- **E:** —
- **M:** `CalculateLineOfBestFitValue(xList,yList,value)`
- **P:** —

## Sensors — 14 components
Docs: https://ai2.appinventor.mit.edu/reference/components/sensors.html
**Category status:** `GPS` renamed **`LocationSensor`**; `Compass` ❌ removed (heading folded into LocationSensor); `BatteryMeter`/`BatteryDemo` ❌ removed; `LightSensor` intensity in lx; `Clock` is here although it is a utility.

### `AccelerometerSensor`  —  Non-visible 3-axis accelerometer + shake event.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#AccelerometerSensor)
- **E:** `AccelerationChanged(xAccel,yAccel,zAccel)`, `Shaking()`
- **M:** —
- **P:** `Available`, `Enabled`, `LegacyMode`, `MinimumInterval`, `Sensitivity`, `XAccel`, `YAccel`, `ZAccel`

### `BarcodeScanner`  —  Visible button launching QR/barcode scan activity; returns text.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#BarcodeScanner)
- **E:** `AfterScan(result)`
- **M:** `DoScan()`
- **P:** `Result`, `UseExternalScanner`

### `Barometer`  —  Non-visible ambient air-pressure sensor (hardware dependent).
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#Barometer)
- **E:** `AirPressureChanged(pressure)`
- **M:** —
- **P:** `AirPressure`, `Available`, `Enabled`, `RefreshTime`

### `Clock`  —  Non-visible: Timer event + full date/time arithmetic library (instant-based).
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#Clock)
- **E:** `Timer()`
- **M:** `AddDays(instant,quantity)`, `AddDuration(instant,quantity)`, `AddHours(instant,quantity)`, `AddMinutes(instant,quantity)`, `AddMonths(instant,quantity)`, `AddSeconds(instant,quantity)`, `AddWeeks(instant,quantity)`, `AddYears(instant,quantity)`, `DayOfMonth(instant)`, `Duration(start,end)`, `DurationToDays(duration)`, `DurationToHours(duration)`, `DurationToMinutes(duration)`, `DurationToSeconds(duration)`, `DurationToWeeks(duration)`, `FormatDate(instant,pattern)`, `FormatDateTime(instant,pattern)`, `FormatTime(instant)`, `GetMillis(instant)`, `Hour(instant)`, `MakeDate(year,month,day)`, `MakeInstant(from)`, `MakeInstantFromMillis(millis)`, `MakeInstantFromParts(year,month,day,hour,minute,second)`, `MakeTime(hour,minute,second)`, `Minute(instant)`, `Month(instant)`, `MonthName(instant)`, `Now()`, `Second(instant)`, `SystemTime()`, `Weekday(instant)`, `WeekdayName(instant)`, `Year(instant)`
- **P:** `TimerAlwaysFires`, `TimerEnabled`, `TimerInterval`

### `GyroscopeSensor`  —  Non-visible gyroscope (rotation rate) sensor.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#GyroscopeSensor)
- **E:** `GyroscopeChanged(xAngularVelocity,yAngularVelocity,zAngularVelocity,timestamp)`
- **M:** —
- **P:** `Available`, `Enabled`, `XAngularVelocity`, `YAngularVelocity`, `ZAngularVelocity`

### `Hygrometer`  —  Non-visible humidity sensor.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#Hygrometer)
- **E:** `HumidityChanged(humidity)`
- **M:** —
- **P:** `Available`, `Enabled`, `Humidity`, `RefreshTime`

### `LightSensor`  —  Non-visible ambient light sensor.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#LightSensor)
- **E:** `LightChanged(lux)`
- **M:** —
- **P:** `Available`, `AverageLux`, `Enabled`, `Lux`, `RefreshTime`

### `LocationSensor`  —  Non-visible GPS/network location (lat/lng/altitude/speed/heading) + geocoder.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#LocationSensor)
- **E:** `GotAddress(address)`, `GotLocationFromAddress(address,latitude,longitude)`, `LocationChanged(latitude,longitude,altitude,speed)`, `StatusChanged(provider,status)`
- **M:** `Geocode(address)`, `LatitudeFromAddress(locationName)`, `LongitudeFromAddress(locationName)`, `ReverseGeocode(latitude,longitude)`
- **P:** `Accuracy`, `Altitude`, `AvailableProviders`, `CurrentAddress`, `DistanceInterval`, `Enabled`, `HasAccuracy`, `HasAltitude`, `HasLongitudeLatitude`, `LastTimestamp`, `Latitude`, `Longitude`, `ProviderLocked`, `ProviderName`, `TimeInterval`

### `MagneticFieldSensor`  —  Non-visible magnetometer (3-axis).
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#MagneticFieldSensor)
- **E:** `MagneticChanged(xStrength,yStrength,zStrength,absoluteStrength)`
- **M:** —
- **P:** `AbsoluteStrength`, `Available`, `Enabled`, `MaximumRange`, `XStrength`, `YStrength`, `ZStrength`

### `NearField` ⚠️ (text tags only)  —  Non-visible NFC read/write of text tags.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#NearField)
- **E:** `TagRead(message)`, `TagWritten()`
- **M:** —
- **P:** `LastMessage`, `ReadMode`, `TextToWrite`, `WriteType`

### `OrientationSensor`  —  Non-visible device orientation (X/Y/Z) sensor.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#OrientationSensor)
- **E:** `OrientationChanged(azimuth,pitch,roll)`
- **M:** —
- **P:** `Angle`, `Available`, `Azimuth`, `Enabled`, `Magnitude`, `Pitch`, `Roll`

### `Pedometer`  —  Non-visible step counter (accelerometer-based).
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#Pedometer)
- **E:** `SimpleStep(simpleSteps,distance)`, `WalkStep(walkSteps,distance)`
- **M:** `Reset()`, `Save()`, `Start()`, `Stop()`
- **P:** `Distance`, `ElapsedTime`, `SimpleSteps`, `StopDetectionTimeout`, `StrideLength`, `WalkSteps`

### `ProximitySensor`  —  Non-visible screen-proximity sensor (cm).
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#ProximitySensor)
- **E:** `ProximityChanged(distance)`
- **M:** —
- **P:** `Available`, `Distance`, `Enabled`, `KeepRunningWhenOnPause`, `MaximumRange`

### `Thermometer`  —  Non-visible ambient temperature sensor.
[docs](https://ai2.appinventor.mit.edu/reference/components/sensors.html#Thermometer)
- **E:** `TemperatureChanged(temperature)`
- **M:** —
- **P:** `Available`, `Enabled`, `RefreshTime`, `Temperature`

## Social — 6 components
Docs: https://ai2.appinventor.mit.edu/reference/components/social.html
**Category status:** `Twitter` ❌ deprecated→removed (X API); `Facebook` ❌ removed (~2015); `Email` ❌ removed (2020s, Gmail app-password shutdown → `EmailPicker`+`Sharing`/`Web`); `BarcodeScanner` moved to Sensors; `Texting` direct-send mode reduced to intent-based send.

### `ContactPicker`  —  Visible button choosing a device contact; returns name/number/email.
[docs](https://ai2.appinventor.mit.edu/reference/components/social.html#ContactPicker)
- **E:** `AfterPicking()`, `BeforePicking()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `Open()`, `ViewContact(uri)`
- **P:** `BackgroundColor`, `ContactName`, `ContactUri`, `EmailAddress`, `EmailAddressList`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Left`, `PhoneNumber`, `PhoneNumberList`, `Picture`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `EmailPicker`  —  Visible email-entry text box with contacts autocomplete.
[docs](https://ai2.appinventor.mit.edu/reference/components/social.html#EmailPicker)
- **E:** `GotFocus()`, `LostFocus()`, `TextChanged()`
- **M:** `MoveCursorTo(position)`, `MoveCursorToEnd()`, `MoveCursorToStart()`, `RequestFocus()`
- **P:** `BackgroundColor`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Hint`, `HintColor`, `Left`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `PhoneCall`  —  Non-visible: place calls; start/end/incoming-call events.
[docs](https://ai2.appinventor.mit.edu/reference/components/social.html#PhoneCall)
- **E:** `IncomingCallAnswered(phoneNumber)`, `PhoneCallEnded(status,phoneNumber)`, `PhoneCallStarted(status,phoneNumber)`
- **M:** `MakePhoneCall()`, `MakePhoneCallDirect()`
- **P:** `PhoneNumber`

### `PhoneNumberPicker`  —  Visible button choosing a contact phone number.
[docs](https://ai2.appinventor.mit.edu/reference/components/social.html#PhoneNumberPicker)
- **E:** `AfterPicking()`, `BeforePicking()`, `GotFocus()`, `LostFocus()`, `TouchDown()`, `TouchUp()`
- **M:** `Open()`, `ViewContact(uri)`
- **P:** `BackgroundColor`, `ContactName`, `ContactUri`, `EmailAddress`, `EmailAddressList`, `Enabled`, `FontBold`, `FontItalic`, `FontSize`, `FontTypeface`, `Height`, `HeightPercent`, `Image`, `Left`, `PhoneNumber`, `PhoneNumberList`, `Picture`, `Shape`, `ShowFeedback`, `Text`, `TextAlignment`, `TextColor`, `Top`, `Visible`, `Width`, `WidthPercent`

### `Sharing`  —  Non-visible: share text/file/URI or list of them via other apps.
[docs](https://ai2.appinventor.mit.edu/reference/components/social.html#Sharing)
- **E:** —
- **M:** `CopyToClipboard(text)`, `ShareFile(file)`, `ShareFileWithMessage(file,message)`, `ShareMessage(message)`
- **P:** —

### `Texting`  —  Non-visible: send SMS via messaging app intent; optional receive event.
[docs](https://ai2.appinventor.mit.edu/reference/components/social.html#Texting)
- **E:** `MessageReceived(number,messageText)`
- **M:** `SendMessage()`, `SendMessageDirect()`
- **P:** `GoogleVoiceEnabled`, `Message`, `PhoneNumber`, `ReceivingEnabled`

## Storage — 6 components
Docs: https://ai2.appinventor.mit.edu/reference/components/storage.html
**Category status:** `FusionTablesControl` ❌ removed (Nov 2019, service shutdown); `LocalDatabase`/`LocalBase` ❌ left core (community **SQLite extension** 📦); `CloudDB` moved Connectivity→Storage; `Spreadsheet` + `DataFile` new.

### `CloudDB`  —  Non-visible: MIT/Redis-backed cloud model DB: tags, filtering, search, files, aggregates.
[docs](https://ai2.appinventor.mit.edu/reference/components/storage.html#CloudDB)
- **E:** `CloudDBError(message)`, `DataChanged(tag,value)`, `FirstRemoved(value)`, `GotValue(tag,value)`, `TagList(value)`, `UpdateDone(tag,operation)`
- **M:** `AppendValueToList(tag,itemToAdd)`, `ClearTag(tag)`, `CloudConnected()`, `GetTagList()`, `GetValue(tag,valueIfTagNotThere)`, `RemoveFirstFromList(tag)`, `StoreValue(tag,valueToStore)`
- **P:** `ProjectID`, `RedisPort`, `RedisServer`, `Token`, `UseSSL`

### `DataFile`  —  Non-visible: load CSV/JSON dataset for charts/data-science components.
[docs](https://ai2.appinventor.mit.edu/reference/components/storage.html#DataFile)
- **E:** —
- **M:** `ReadFile(fileName)`
- **P:** `ColumnNames`, `Columns`, `DefaultScope`, `Rows`, `SourceFile`

### `File`  —  Non-visible: read/write app files (scoped storage), dirs, copy/share/export.
[docs](https://ai2.appinventor.mit.edu/reference/components/storage.html#File)
- **E:** `AfterFileSaved(fileName)`, `GotText(text)`
- **M:** `AppendToFile(text,fileName)`, `CopyFile(fromScope,fromFileName,toScope,toFileName)`, `Delete(fileName)`, `Exists(scope,path)`, `IsDirectory(scope,path)`, `ListDirectory(scope,directoryName)`, `MakeDirectory(scope,directoryName)`, `MakeFullPath(scope,path)`, `MoveFile(fromScope,fromFileName,toScope,toFileName)`, `ReadFrom(fileName)`, `RemoveDirectory(scope,directoryName,recursive)`, `SaveFile(text,fileName)`
- **P:** `DefaultScope`, `ReadPermission`, `Scope`, `WritePermission`

### `Spreadsheet`  —  Non-visible: read/write Google Sheets via Sheets API (OAuth in app).
[docs](https://ai2.appinventor.mit.edu/reference/components/storage.html#Spreadsheet)
- **E:** `ErrorOccurred(errorMessage)`, `FinishedAddColumn(columnNumber)`, `FinishedAddRow(rowNumber)`, `FinishedAddSheet(sheetName)`, `FinishedClearRange()`, `FinishedDeleteSheet(sheetName)`, `FinishedRemoveColumn()`, `FinishedRemoveRow()`, `FinishedWriteCell()`, `FinishedWriteColumn()`, `FinishedWriteRange()`, `FinishedWriteRow()`, `GotCellData(cellData)`, `GotColumnData(columnData)`, `GotRangeData(rangeData)`, `GotRowData(rowDataList)`, `GotSheetData(sheetData)`, `GotSheetList(sheetNames)`
- **M:** `AddColumn(sheetName,data)`, `AddRow(sheetName,data)`, `AddSheet(sheetName)`, `ClearRange(sheetName,rangeReference)`, `DeleteSheet(sheetName)`, `GetCellReference(row,column)`, `GetRangeReference(row1,column1,row2,column2)`, `ListSheets()`, `ReadCell(sheetName,cellReference)`, `ReadColumn(sheetName,column)`, `ReadRange(sheetName,rangeReference)`, `ReadRow(sheetName,rowNumber)`, `ReadSheet(sheetName)`, `ReadWithExactFilter(sheetName,colID,value)`, `ReadWithPartialFilter(sheetName,colID,value)`, `RemoveColumn(sheetName,column)`, `RemoveRow(sheetName,rowNumber)`, `WriteCell(sheetName,cellReference,data)`, `WriteColumn(sheetName,column,data)`, `WriteRange(sheetName,rangeReference,data)`, `WriteRow(sheetName,rowNumber,data)`
- **P:** `ApplicationName`, `CredentialsJson`, `SpreadsheetID`

### `TinyDB`  —  Non-visible: local persistent tag→value store.
[docs](https://ai2.appinventor.mit.edu/reference/components/storage.html#TinyDB)
- **E:** —
- **M:** `ClearAll()`, `ClearTag(tag)`, `GetEntries()`, `GetTags()`, `GetValue(tag,valueIfTagNotThere)`, `StoreValue(tag,valueToStore)`
- **P:** `Namespace`

### `TinyWebDB` ⚠️ (docs: “very limited”; prefer Web/CloudDB)  —  Non-visible: tag→value store/retrieve web service protocol (own server or template).
[docs](https://ai2.appinventor.mit.edu/reference/components/storage.html#TinyWebDB)
- **E:** `GotValue(tagFromWebDB,valueFromWebDB)`, `ValueStored()`, `WebServiceError(message)`
- **M:** `GetValue(tag)`, `StoreValue(tag,valueToStore)`
- **P:** `ServiceURL`

## Connectivity — 5 components
Docs: https://ai2.appinventor.mit.edu/reference/components/connectivity.html
**Category status:** `WebApp` ❌ removed (in-app HTTP server; use TinyWebDB/Web); `ActivityPicker` ❌ removed (→ `ActivityStarter`); `BluetoothLE` 📦 official extension (not core palette); `Email` ❌ removed. `Serial` new (USB).

### `ActivityStarter`  —  Non-visible: launch any Android activity via explicit/implicit intent + extras; get result.
[docs](https://ai2.appinventor.mit.edu/reference/components/connectivity.html#ActivityStarter)
- **E:** `ActivityCanceled()`, `AfterActivity(result)`
- **M:** `ResolveActivity()`, `StartActivity()`
- **P:** `Action`, `ActivityClass`, `ActivityPackage`, `DataType`, `DataUri`, `ExtraKey`, `ExtraValue`, `Extras`, `Result`, `ResultName`, `ResultType`, `ResultUri`

### `BluetoothClient`  —  Non-visible: SPP Bluetooth client connect/send/receive.
[docs](https://ai2.appinventor.mit.edu/reference/components/connectivity.html#BluetoothClient)
- **E:** —
- **M:** `BytesAvailableToReceive()`, `Connect(address)`, `ConnectWithUUID(address,uuid)`, `Disconnect()`, `IsDevicePaired(address)`, `ReceiveSigned1ByteNumber()`, `ReceiveSigned2ByteNumber()`, `ReceiveSigned4ByteNumber()`, `ReceiveSignedBytes(numberOfBytes)`, `ReceiveText(numberOfBytes)`, `ReceiveUnsigned1ByteNumber()`, `ReceiveUnsigned2ByteNumber()`, `ReceiveUnsigned4ByteNumber()`, `ReceiveUnsignedBytes(numberOfBytes)`, `Send1ByteNumber(number)`, `Send2ByteNumber(number)`, `Send4ByteNumber(number)`, `SendBytes(list)`, `SendText(text)`
- **P:** `AddressesAndNames`, `Available`, `CharacterEncoding`, `DelimiterByte`, `DisconnectOnError`, `Enabled`, `HighByteFirst`, `IsConnected`, `NoLocationNeeded`, `PollingRate`, `Secure`

### `BluetoothServer`  —  Non-visible: SPP Bluetooth server advertise/accept connections.
[docs](https://ai2.appinventor.mit.edu/reference/components/connectivity.html#BluetoothServer)
- **E:** `ConnectionAccepted()`
- **M:** `AcceptConnection(serviceName)`, `AcceptConnectionWithUUID(serviceName,uuid)`, `BytesAvailableToReceive()`, `Disconnect()`, `ReceiveSigned1ByteNumber()`, `ReceiveSigned2ByteNumber()`, `ReceiveSigned4ByteNumber()`, `ReceiveSignedBytes(numberOfBytes)`, `ReceiveText(numberOfBytes)`, `ReceiveUnsigned1ByteNumber()`, `ReceiveUnsigned2ByteNumber()`, `ReceiveUnsigned4ByteNumber()`, `ReceiveUnsignedBytes(numberOfBytes)`, `Send1ByteNumber(number)`, `Send2ByteNumber(number)`, `Send4ByteNumber(number)`, `SendBytes(list)`, `SendText(text)`, `StopAccepting()`
- **P:** `Available`, `CharacterEncoding`, `DelimiterByte`, `Enabled`, `HighByteFirst`, `IsAccepting`, `IsConnected`, `Secure`

### `Serial`  —  Non-visible: USB serial device read/write.
[docs](https://ai2.appinventor.mit.edu/reference/components/connectivity.html#Serial)
- **E:** —
- **M:** `CloseSerial()`, `InitializeSerial()`, `OpenSerial()`, `PrintSerial(data)`, `ReadSerial()`, `WriteSerial(data)`
- **P:** `BaudRate`, `BufferSize`, `IsInitialized`, `IsOpen`

### `Web`  —  Non-visible: HTTP GET/POST/PUT/DELETE with headers, files, JSON helpers.
[docs](https://ai2.appinventor.mit.edu/reference/components/connectivity.html#Web)
- **E:** `GotFile(url,responseCode,responseType,fileName)`, `GotText(url,responseCode,responseType,responseContent)`, `TimedOut(url)`
- **M:** `BuildRequestData(list)`, `ClearCookies()`, `Delete()`, `Get()`, `HtmlTextDecode(htmlText)`, `JsonObjectEncode(jsonObject)`, `JsonTextDecode(jsonText)`, `JsonTextDecodeWithDictionaries(jsonText)`, `PatchFile(path)`, `PatchText(text)`, `PatchTextWithEncoding(text,encoding)`, `PostFile(path)`, `PostText(text)`, `PostTextWithEncoding(text,encoding)`, `PutFile(path)`, `PutText(text)`, `PutTextWithEncoding(text,encoding)`, `UriDecode(text)`, `UriEncode(text)`, `XMLTextDecode(XmlText)`, `XMLTextDecodeAsDictionary(XmlText)`
- **P:** `AllowCookies`, `RequestHeaders`, `ResponseFileName`, `ResponseTextEncoding`, `SaveResponse`, `Timeout`, `Url`

## Experimental — 3 components
Docs: https://ai2.appinventor.mit.edu/reference/components/experimental.html
Current experimental page = AI components. Old “Experimental/Legacy” page (ActivityPicker, BatteryDemo, Component, FormClosing, Javascript/JSInterface, OpenCv, Twitter) ❌ gone — `othercomponents.html` returns 404.

### `ChatBot` 🧪  —  Non-visible (experimental): ChatGPT-style chat via MIT proxy (Gemini/OpenAI).
[docs](https://ai2.appinventor.mit.edu/reference/components/experimental.html#ChatBot)
- **E:** `ErrorOccurred(responseCode,responseText)`, `GotModels(models)`, `GotProviders(providers)`, `GotResponse(responseText)`, `GotResponseWithImage(responseText,fileName)`
- **M:** `Converse(question)`, `ConverseWithImage(question,source)`, `CreateImage(description)`, `GetModels()`, `GetProviders()`, `ResetConversation()`
- **P:** `ApiKey`, `Model`, `Provider`, `ServiceURL`, `System`, `Token`

### `FirebaseDB` 🧪 ⚠️ deprecated Firebase access — CloudDB recommended  —  Non-visible (experimental): Firebase Realtime DB key→value store.
[docs](https://ai2.appinventor.mit.edu/reference/components/experimental.html#FirebaseDB)
- **E:** `DataChanged(tag,value)`, `FirebaseError(message)`, `FirstRemoved(value)`, `GotValue(tag,value)`, `TagList(value)`
- **M:** `AppendValue(tag,valueToAdd)`, `ClearTag(tag)`, `GetTagList()`, `GetValue(tag,valueIfTagNotThere)`, `RemoveFirst(tag)`, `StoreValue(tag,valueToStore)`, `Unauthenticate()`
- **P:** `DeveloperBucket`, `FirebaseToken`, `FirebaseURL`, `Persist`, `ProjectBucket`

### `ImageBot` 🧪  —  Non-visible (experimental): DALL·E image generation/editing (own OpenAI key).
[docs](https://ai2.appinventor.mit.edu/reference/components/experimental.html#ImageBot)
- **E:** `ErrorOccurred(responseCode,responseText)`, `ImageCreated(fileName)`, `ImageEdited(fileName)`
- **M:** `CreateImage(description)`, `EditImageWithMask(imageSource,maskSource,prompt)`
- **P:** `ApiKey`, `InvertMask`, `Size`, `Token`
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
