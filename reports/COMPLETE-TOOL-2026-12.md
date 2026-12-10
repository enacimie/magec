# Herramienta completa — cola (2026-12-10)

Objetivo: cerrar TODO lo que falte por desarrollar en Magec con política
**cero stubs**, para actualizar el paper (`paper/`) a la herramienta completa.
Un paso por commit; cada paso con tests y sincronizando `AGENTS.md` +
JSON schema + guía donde aplique.

Inventario obtenido de los bloqueos honestos del `SemanticValidator` y del
render de campos del `ScreenGenerator` (verificado en código, no en docs).

## Cola ordenada

- [x] T1. `password` en form: máscara real (`PasswordVisualTransformation`)
  + toggle de visibilidad accesible. Hoy se escribe en claro en pantalla.
- [x] T2. `date`/`datetime`/`time` en form: selectores reales (Material3
  `DatePickerDialog`/`TimePickerDialog`). Hoy son solo-lectura con icono
  `DateRange` que sugiere clic falso (anti-afordancia).
- [x] T3. `relationList` en form: multiselección real (opciones de la
  relación + checkboxes), como `relation`. Hoy solo-lectura.
- [x] T4. `image`/`file` en form: picker real (photo picker / `GetContent`,
  URI persistible) sobre el preview que ya existe. Hoy no hay forma de
  asignarlos desde el form.
- [ ] T5. `location` en form: editor real (lat/lng validados + "usar
  ubicación actual" vía `LocationManager` cuando `use: [location]`).
  Hoy solo-lectura.
- [ ] T6. `visibleIf`/`enabledIf` en acciones `call`/`requestPermission` de
  form/wizard (en detail ya se emite predicado; replicar).
- [ ] T7. Componentes embebidos (F4) en wizard (comparten runtime de form).
- [ ] T8. Navegación `rail`: `NavigationRail` real en el scaffold generado.
- [ ] T9. Filtros de lista `dateRange` (rango con dos selectores) y `toggle`
  (campo booleano) con UI real.
- [ ] T10. `settings` numéricos con `min`/`max`: validación real en la
  pantalla de ajustes (desbloquear validador).
- [ ] T11. Cadenas `call` en `onSave`/`onDelete` (post-guardado), si la
  semántica queda limpia; si no, documentar el bloqueo como diseño.
- [ ] T12. Acciones en list/dashboard/settings (FAB múltiple/botones) —
  evaluar valor real vs. mantener bloqueo documentado.
- [ ] T13. Residuos de andamiaje: `magec init` plugin scaffold (plugin.yaml
  con TODO, `trust`, marketplace no conectado) → eliminar lo que nada
  consume o conectarlo a algo real (store de mini-apps sí existe).
- [ ] T14. Paper EN+ES a herramienta completa: stage 3 (tipos de pantalla
  reales + `plugin`), `tab:screens`, §Expressiveness (capa de capacidades:
  21 plugins, eventos, mini-apps, evidencia Puntal), figures, recompilar.

## Cola ampliada (inventario de superficie, subagente 2026-12-10)

- [ ] T15. **`action.confirm` sin cablear**: AGENTS dice «shows dialog before
  executing»; hoy genera recursos de string decorativos y delete/save ejecuta
  directo (`ScreenGenerator.kt` no consume `action.confirm`). Wirear diálogo
  real (patrón `emitDialogStateAndHost`) en detail/form/list. **(0-stubs)**
- [ ] T16. Dashboard: `chart.kind` pie/bar/line renderiza idéntico (filas
  label/valor) y el widget `list` muestra solo `item.id`. Charts reales
  (barras/linea con Canvas, pie con arcos) o quitar `kind` del vocabulario;
  título del list widget por campo title/name/label.
- [ ] T17. `settings` de tipo `date`/`time`/`datetime`: sin editor dedicado
  (caen a texto). Reutilizar los pickers de T2 en la pantalla de ajustes.
- [ ] T18. Login/register: el codegen sigue emitiendo pantallas cosméticas
  (ScreenGenerator ~2498–2561) aunque el validador las bloquea → eliminar
  código muerto + sus strings/TMF (política B5).
- [ ] T19. `data.backend: rest` es pull-only: columnas `SyncState`/
  `PENDING_UPLOAD` sin pipeline de escritura. Decidir: implementar push
  write-back real (WorkManager ya en catálogo pero sin uso) o reducir el
  modelo/docs a sync de lectura honesta.
- [ ] T20. Mini-apps vs app.yaml (amplía P8): wizard sin paginación por paso;
  registros solo-string (sin tipos de campo); `screen.search`/`sort`/
  `items.image`/`confirm`/`cancelable` parseados sin efecto; instalador de
  red sin UI de store cableada (el downloader del DI lanza error honesto).

## Se mantienen bloqueados (honestos, con motivo; NO son stubs)

- `login`/`register` y `data.auth: bearer`: requieren flujo de auth real con
  backend; sin él el bloqueo es la respuesta correcta. El paper debe decir 8
  tipos + `plugin`, no 10 con login/register.
- Fuentes de plugin `git`/`maven`: resolver/build de código externo es
  plataforma (marketplace), fuera del alcance del paper.
- Plugins `push`/`social-auth`/`chat`/`sync`: exigen FCM/OAuth/backend.

## Frente P — huecos de plugins (auditoría 2026-12-10)

- [ ] P1. `media`: sin `onTeardown` → MediaPlayer sigue sonando/tras teardown
  (`MediaPlugin.kt:65-73,304`). Override `onTeardown { stop() }`. **(High)**
- [ ] P2. `sensors`: sin `onTeardown` (listeners de `start` nunca se liberan;
  `SensorHub.shutdown()` es código muerto) **(High)**; `start` devuelve
  `{running:true}` sin SensorManager/sensores (fake-success,
  `SensorsPlugin.kt:77-85`) **(Med)**; `read` todo-null indistinguible de
  "no iniciado".
- [ ] P3. `alarms`: `AlarmReceiver` ignora `config.channelName`
  (`AlarmRuntime.kt:182`); `schedule` Success con notificaciones bloqueadas
  (reminder invisible) → reportar `notificationsBlocked` en el resultado.
- [ ] P4. `webview-plus`: `load` fake-Success sin WebView vivo
  (`BrowserScreen.kt:81-84` + `WebViewPlusPlugin.kt:102-105`) → Error honesto.
- [ ] P5. `tts`: pantalla speak descarta el error de `engine.speak`
  (`TtsSpeakScreen.kt:100`) → mostrar snackbar.
- [ ] P6. `openai`: JPEG de camera/canvas etiquetado `data:image/png`
  (`OpenAiPayloads.kt:133` no recibe mimeType del `toBase64` que sí devuelve
  `mimeType`); `transcribe` hardcodea `audio.m4a`.
- [ ] P7. `file-storage`: upload http(s) sin timeouts (`FileStoragePlugin.kt:152-153`);
  `list` IO en Main.
- [ ] P8. Mini-apps: pantalla `settings` placeholder (texto estático sin
  inputs — `MiniAppScreenHost.kt:932-952`); claves declaradas sin efecto en
  list (`search`, `sort`, `items.image`, `action.confirm`, `action.cancelable`,
  `manifest.permissions`) → implementar o bloquear en la instalación (0 stubs).
- [ ] P9. `camera`: `android.permission.CAMERA` declarado sin uso (se usa
  intent del sistema) → quitar del catálogo.
- [ ] P10. `sound.monitor`: Success `{monitoring:true}` antes de abrir el mic;
  fallo solo vía evento `level {error}` no documentado → propagar error.
- [ ] P11. `PluginResults`: solo `camera/capture` publica; `resultField` se
  documenta genérico → publicar desde canvas/draw, speech/listen, file
  picker (o acotar docs). Menor: drift `throttledEvents` validator vs
  miniapps; docs faltantes (config keys, payloads); KDoc JsonPath
  `$.items[*].url` falsa; claims 44dp canvas.

## Registro

- 📋 (2026-12-10) Inventario AI2 (subagente, 85 componentes + lenguaje de
  bloques, en `/tmp/opencode/ai2/AI2-inventory.md`) y auditoría de plugins
  (subagente): el catálogo coincide con el código en los 23 plugins; huecos
  reales volcados como P1–P11. Cruce AI2↔Magec pendiente de consolidar con
  el inventario de superficie Magec (subagente en curso).
- ✅ T1 (2026-12-10): `password` enmascarada en form/wizard con toggle
  accesible Texto (no icono: el proyecto depende solo de `icons-core`; el
  E2E lo demostró al descartar `Visibility/VisibilityOff`); detail nunca la
  imprime en claro. `MagecOutlinedTextField` gana `visualTransformation`.
  Tests: codegen (form/detail/wizard) + E2E scratch app → APK.
- ✅ T2 (2026-12-10): `date`/`time`/`datetime` con selectores reales Material 3
  en form/wizard: `DatePickerDialog` (+`DatePicker`) y `AlertDialog`
  (+`TimePicker`); tocar el campo o el icono accesible abre el selector;
  opcional → «Limpiar» (null), requerido → «Cancelar». `datetime` = fecha→hora
  combinadas en la zona del dispositivo (`ZonedDateTime.of(… ).toInstant()`).
  Estados `*Picking`/`*PendingDate` declarados incondicionales (M12b).
  El E2E cazó dos fallos reales: `AlertDialog` sin import (se emite con FQN) y
  strings `a11y_pick_*` que faltaban en `strings.xml`. Tests codegen form +
  wizard; scratch app con 2 entidades → APK.
- ✅ T3 (2026-12-10): `relationList` con multiselección real en form/wizard
  (`Checkbox` por opción en `ExposedDropdownMenu`, toggle de pertenencia,
  opciones `relationOptions_*` ya cargadas; DI ahora pasa el repo del destino
  también a `relationList`). El E2E destapó un bug latente: los `Converters`
  de `relationList` referenciaban un inexistente
  `kotlinx.serialization.builtins.StringSerializer` — se serializa ahora con
  `Json.encodeToString<List<String>>` (+import de la extensión; test nuevo en
  el módulo entity, que no tenía tests). Detail: `joinToString` en lugar de
  `List.toString`. Tests: form/wizard/detail + entity converters; E2E → APK.
- ✅ T4 (2026-12-10): `image`/`file` con picker del sistema en form/wizard.
  Runtime nuevo `FormMedia` (copia a `filesDir/magec_form_media` con límites
  32/128 MB, nombre vía DISPLAY_NAME, limpieza del parcial en fallo); el
  campo launcher se emite incondicional (M12) y la pantalla gana runtime de
  snackbar aunque no declare acciones (fail loud, nunca silencio). Botonera
  Seleccionar/Cambiar + Quitar (si opcional). AGENTS.md: nota de que los
  strings base son EN y se localizan por TMF (sugerencia de la re-audiación).
  Tests codegen (form/wizard/gates); E2E scratch (image+file, form y wizard)
  → APK con el AAR republicado (FormMedia verificado dentro).
