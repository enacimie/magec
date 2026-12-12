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
- [x] T5. `location` en form: editor real (lat/lng validados + "usar
  ubicación actual" vía `LocationManager` cuando `use: [location]`).
  Hoy solo-lectura.
- [x] T6. `visibleIf`/`enabledIf` en acciones `call`/`requestPermission` de
  form/wizard (en detail ya se emite predicado; replicar).
- [x] T7. Componentes embebidos (F4) en wizard (comparten runtime de form).
- [x] T8. Navegación `rail`: `NavigationRail` real en el scaffold generado.
- [x] T9. Filtros de lista `dateRange` (rango con dos selectores) y `toggle`
  (campo booleano) con UI real.
- [x] T10. `settings` numéricos con `min`/`max`: validación real en la
  pantalla de ajustes (desbloquear validador).
- [x] T11. Cadenas `call` en `onSave`/`onDelete` (post-guardado) — IMPLEMENTADO:
  el validador permite `call` (con cadenas y `${result.x}`) y rechaza `set`
  anidado (la pantalla se destruye); el codegen emite el `LaunchedEffect` de
  éxito ejecutando las cadenas ANTES del `onNavigate("back")`, con bandera
  `deleted` propia en el UiState de form/wizard (delete ya no reusa
  saveSuccess). El E2E cazó dos bugs de orden/props reales antes de cerrar.
- [x] T12. Acciones en list/dashboard/settings: DECISIÓN (2026-12-11) — se
  mantienen bloqueadas por diseño: la lista tiene un FAB único con `navigate`
  (icono respetado desde T15); las cadenas `call` ya viven en detail/form/
  wizard, donde AI2 tampoco las ofrece. El bloqueo es honesto y accionable.
- [x] T13. Residuos de andamiaje: `magec init` plugin scaffold (plugin.yaml
  con TODO, `trust`, marketplace no conectado) → eliminado lo que nada
  consume: `plugin create` falla honesto (no emite scaffold muerto),
  `extensions/` ya no se crea en init/create (sin punto de extensión real),
  publish/audit ya fallaban honesto.
- [x] T14. Paper EN+ES actualizado a la herramienta completa (2026-12-11):
  stage 3 con los 8 tipos reales y la política de rechazo de login/register;
  `tab:screens` sin Login/Register/Custom + párrafo `plugin` con ámbito honesto
  de auditoría; nueva §4.5 «Capabilities Layer» (23 módulos + mini-apps,
  acciones/eventos/componentes/rutas de mini-app, transferencia de garantías);
  §Expressiveness reescrito (ya no niega canvas/juegos/gestos; límites reales:
  lógica ad hoc, colaboración en tiempo real, servidores externos) con la
  evidencia de paridad AI2 añadida a §Evaluation (10 pantallas, 395 componentes,
  44 tipos, 113 eventos, 13 extensiones; G1–G8 cerrados, ≈97%, réplica de
  1.220 líneas/18 módulos; explícitamente NO auditada aún en dispositivo);
  Threats/Conclusion ampliados; ref35 AI2; apéndice YAML corregido (`dueDate`);
  figuras comprobadas (sin texto obsoleto); PDFs recompilados EN 24p / ES 25p
  (0 errores, paridad estructural verificada: secciones/labels/cites idénticos).
  La revisión destapó y cerró de paso un déficit de la herramienta: la Capa 3
  no tenía script archivado (creado `validation/static_conformance.py`, cableado
  a `validate.sh`) y el escáner encontró 17 violaciones reales en superficies
  nuevas (etiquetas de tabs/diálogos/permisos/componentes hardcodeadas y
  botones sin 48dp): fix canónico `Action.buttonLabel()` (codegen↔recursos),
  tests adaptados + test 48dp anti-regresión. PENDIENTES humanos del paper
  (no de herramienta): κ de doble codificación B2, panel VLM con capturas
  (requiere dispositivo), ref27 Interacción (datos de publicación), 2º experto
  evaluación experta, rotación de claves del `.aia` de Puntal.
- [x] T21. `settings`: `decimal`/`date`/`time` no persisten valor tipado —
  **FALSO POSITIVO**: la sub-audiencia afirmaba que "el round-trip con
  DataStore fallaba"; en realidad se guardan como String canónico (date→
  `LocalDate.toString()` vía picker T17, time→`HH:mm`, decimal→texto) y
  `getString` los devuelve fielmente. El codegen SÍ los persiste y recupera
  (testeado en T17). Cerrado sin cambio: no había bug. Queda como mejora
  futura tipar el UiState si hacen falta aritmética sobre ajustes.
- [x] T22. `data.auth.apiKey`: **FALSO POSITIVO verificado en código** —
  AppGenerator sí cablea `auth: apiKey` a `HttpClientFactory.create(apiKeyName,
  apiKeyValue, apiKeyIn)` (con resolución `secret.NAME`→constante) y el runtime
  inyecta header/query. Refuerzo añadido: el validador ahora exige `apiKeyName`
  y `apiKey` cuando `auth: apiKey` (antes, sin ellos, la config quedaba
  silenciosamente inofensiva). No había gap de cableado.
- [x] T23. `use: [biometrics]`: token de manifiesto sin ningún consumidor en
  runtime (no hay BiometricPrompt generado) → RESUELTO retirando el token
  del vocabulario (UseCatalog + schema + copias Studio + AGENTS +
  ARCHITECTURE note), mismo criterio de higiene de manifiesto que P9
  (CAMERA). Volverá con una puerta biométrica real (AuthManager ya existe
  pero está sin cablear).
- [x] T24. `validate: false` en acciones save: IMPLEMENTADO y testeado — el
  codegen lee el flag del `save` en `onSave` y, si es false, omite los checks
  (test `onSave save action with validate false skips validation`).
- [x] T25. Acción `if` con `op: matches` usa `containsMatched(input)` (semántica
  de contención, no regex) → decisión: se MANTIENE `containsMatchIn` (los tests
  codifican búsqueda deliberadamente; `^…$` ancla si se quiere full-match) y
  queda documentada en KDoc de ConditionEval/TextOps y AGENTS.
- [x] T26. Dashboard `stat` con `count(<e> where <cond>)`: el codegen hace
  `items.size` e IGNORA el where (el validador lo acepta) → aplicar la
  condición (reutilizar `summaryUpdateExpression`).
- [x] T27. Detail de `file` resuelto: `FormMedia.storedName` (nombre, nunca
  la ruta) + botón «Abrir» con `ACTION_VIEW` vía `FileProvider` (nuevo
  `FormMedia.open`, MIME por extensión, permiso concedido; fichero perdido /
  URI fuera del provider / ninguna app = snackbar con el motivo). El
  pipeline declara el provider + `magec_file_paths.xml` cuando hay campos
  `file` (antes solo con `file-storage`). `persist` conserva ahora el nombre
  original saneado (`<token>-Nombre.ext`) en vez de un UUID opaco. E2E
  destapó además un bug de infra real: el marcador `~/.magec/runtime` era
  solo la versión, así que recompilar el CLI con runtime modificado SIN
  subir `PLATFORM_VERSION` dejaba fuentes viejas «up to date» — el marcador
  incluye hoy el digest SHA-256 del bundle (`BundleInstaller.expectedMarker`,
  test de obsolescencia añadida). Tests: codegen (nombre+botón+snackbar,
  detail sin `file` sin maquinaria), runtime (`destFileName`), bundle (3);
  E2E detail con `file` sin acciones → APK.
- [x] T28. FAB de lista: el icono de la acción `navigate` SÍ se respeta
  (`CodegenUtils.iconRef`, T15); `confirm` en ese destino queda RECHAZADO por
  el validador (no está cableado en la ruta del FAB → sería decorativo), que
  es el cierre honesto del hallazgo.

Notas del cruce con la subauditoría final (claims NO confirmados, verificados
en output generado): el wizard SÍ emite launcher media, toggle de password y
envoltorios `if(...)` (media-e2e/cond-e2e), `sum()` del dashboard funciona
(Long es Number), y GradleGenerator sí emite `material-icons-extended` cuando
se usan iconos fuera del subset core.

## Cola ampliada (inventario de superficie, subagente 2026-12-10)

- [x] T15. **`action.confirm` sin cablear**: AGENTS dice «shows dialog before
  executing»; hoy genera recursos de string decorativos y delete/save ejecuta
  directo (`ScreenGenerator.kt` no consume `action.confirm`). Wirear diálogo
  real (patrón `emitDialogStateAndHost`) en detail/form/list. **(0-stubs)**
- [x] T16. Dashboard: `chart.kind` pie/bar/line renderiza idéntico (filas
  label/valor) y el widget `list` muestra solo `item.id`. Charts reales
  (barras/linea con Canvas, pie con arcos) o quitar `kind` del vocabulario;
  título del list widget por campo title/name/label.
- [x] T17. `settings` de tipo `date`/`time`/`datetime`: sin editor dedicado
  (caen a texto). Reutilizar los pickers de T2 en la pantalla de ajustes.
  (datetime no existe como SettingType; solo date/time.)
- [x] T18. Login/register: codegen, strings y TMF cosméticos ELIMINADOS
  (`2c24862`): el dispatch ahora errora como PLUGIN (bloqueados por el
  validador, sin superficie falsa). Solo queda el bloqueo documentado.
- [x] T19. `data.backend: rest`: el E2E destapó que la sync REST **nunca
  compiló** (la API generada usaba anotaciones `@GET` estilo Retrofit que Ktor
  no procesa y el DI instanciaba una interfaz; cero examples lo ejercitaban).
  Reparado de verdad: entidades REST `@Serializable` con serializadores ISO
  para date/time/datetime/Instant (nuevo `IsoSerializers.kt`, cable ISO-8601
  igual que el DSL), API generada como clase concreta Ktor
  (`client.get(...).body()`), y se RETIRÓ la maquinaria de write-back sin
  consumidor (`sync_state`, `getPendingSync`, enum `SyncState`). Sync queda
  documentada como **pull-only** (NetworkBoundResource + tombstones
  `deleted_at` + identidad `server_id`). Tests: serializers (round-trip +
  fallo con basura), codegen REST (entidad/API/columnas), E2E rest app → APK.
- [x] T20. Mini-apps vs app.yaml (amplía P8) — CERRADO: wizard con
  **paginación real por paso** (barra `LinearProgressIndicator` + «paso N de
  M» en región viva + Atrás/Siguiente/Guardar; modelo de valores compartido
  entre pasos, sin `steps:` = un solo paso). `search`/`sort`/`items.image`/
  `confirm`/`cancelable` ya se cablearon en P8. **Entrada real a las
  mini-apps empaquetadas**: el CLI lee los `manifest.json` de
  `assets/miniapps/` y el validador admite `<miniAppId>/<screenId>` como
  destino de `navigate`/tabs solo si la capacidad `miniapps` está declarada y
  un zip la aporta (fallback a `screens/*.yaml` como en runtime; zip ilegible
  no rompe el build, lo reportará la instalación). **Registros solo-cadena
  queda como límite documentado del formato** (el modelo runtime no declara
  tipos de campo; para tipos se define la entidad en el `app.yaml` del
  anfitrión) y se añadió a AGENTS. Eliminado el andamiaje huérfano
  `StoreService` (+test): un cliente de catálogo que nada consume (la
  instalación desde red ya falla honesto en el DI sin backend de store; los
  docs de diseño son planes, no superficie). Tests: host Robolectric
  (paginación + persistencia entre pasos + el existente de componente
  adaptado), validador (2), pipeline (zip declarado/fallback/negativa);
  E2E host con tab a mini-app wizard → APK con el zip empaquetado.

## Se mantienen bloqueados (honestos, con motivo; NO son stubs)

- `login`/`register` y `data.auth: bearer`: requieren flujo de auth real con
  backend; sin él el bloqueo es la respuesta correcta. El paper debe decir 8
  tipos + `plugin`, no 10 con login/register.
- Fuentes de plugin `git`/`maven`: resolver/build de código externo es
  plataforma (marketplace), fuera del alcance del paper.
- Plugins `push`/`social-auth`/`chat`/`sync`: exigen FCM/OAuth/backend.

## Frente P — huecos de plugins (dos auditorías independientes, 2026-12-10)

Prioridad: **[H]** high, **[M]** medium, **[L]** low/doc.

- [x] P1. **[H]** `i18n`: `config.languages` sin validar se inyecta crudo en
  `magec_locale_config.xml` (`CodegenPipeline.kt:392-406`) → un valor
  malicioso o con `>` rompe la compilación del proyecto generado (incluso
  inyección de recursos). Validar tags BCP-47 + escapar en el builder.
  (Cerrado en `a34a8a0`.)
- [x] P2. **[H]** `sensors`: `start` Success `{running:true}` sin
  SensorManager/sensores (`SensorsPlugin.kt:81-95` + `SensorHub.kt:126`) →
  debe decir lo que arrancó o fallar; `read` sin `start` devuelve mapa
  vacío-presentado-como-éxito; `motion` emite con el hub parado (silencio);
  `shake` nunca llega fuera de la pantalla `live`; sin `onTeardown` (único
  plugin con apagado muerto: `SensorHub.shutdown()` no lo llama nadie).
- [x] P3. **[M]** `alarms`: `AlarmReceiver` ignora `config.channelName`
  (`AlarmRuntime.kt:183`); `schedule`/`notify` Success con notificaciones
  bloqueadas (`AlarmsPlugin.kt:87-102`) → `notificationsBlocked` en el
  resultado + fallo del receiver propagado al menos a logcat.
- [x] P4. **[M]** `webview-plus`: `load` Success sin WebView vivo
  (`WebViewPlusPlugin.kt:102-105` + `BrowserScreen.kt:80-85`); `blockHosts`
  Success con lista vacía que no bloquea nada (:135-142); `evalJs` devuelve
  `"null"` como éxito si la pantalla cerró (:113-122).
- [x] P5. **[M]** `canvas`: `clear`/`undo` Success sin lienzo medido (ramas
  no alcanzables) y `toBase64` en lienzo vacío dice «abre la pantalla»
  cuando sí está abierto — mensajes que mienten; además `clear`/`undo`
  operan estado global del plugin sin pantalla abierta (sorprendente).
- [x] P6. **[M]** `openai`: `generateVideo` timeout → Success con
  `videoUrl:""` (`OpenAiPlugin.kt:227-231` + `pollForVideo:484-490`) —
  consumidor con solo `${result.videoUrl}` no distingue; cadena
  camera→converse envía JPEG etiquetado `image/png` (el payload sí acepta
  mime, falta pasarlo); `transcribe` hardcodea `audio.m4a`.
- [x] P7. **[M]** `file-storage`: subida http(s) sin timeouts ni tope de
  bytes (`URL(source).openStream()`, `FileStoragePlugin.kt:152`); `list`
  disco en Main (:112).
- [x] P8. **[M]** Mini-apps: pantalla `settings` decorativa (nombres sin
  input, `MiniAppScreenHost.kt:932-954`) — contradice «mismo vocabulario»;
  `screen.search`/`sort`, `items.image`, `action.confirm` parseados y
  descartados en list (`MiniAppScreenController.kt:39-51`); records
  solo-string. IMPLEMENTADO: settings con inputs + persistencia (entidad
  reservada `_settings` del store), list aplica search (campos declarados)
  +sort+`items.image` (coil en el módulo), `confirm` abre diálogo real en
  botones y `cancelable:false` se honra en showChoose. Records solo-string
  queda como límite documentado (el modelo de pantalla mini-app no declara
  tipos) — no stub. Tests: controller (search/sort/image, settings
  round-trip) + host Robolectric (settings escribe y persiste); E2E host
  con dibujo-ia empaquetado → APK.
- [x] P9. **[L]** `camera`: `CAMERA` declarado «por política» conviviendo
  con un comentario que dice que no se usa (`CameraPlugin.kt:42-46`) →
  decidir: quitar del catálogo o arreglar la justificación/doc.
- [x] P10. **[L]** `sound.monitor`: Success `{monitoring:true}` antes del
  primer frame (aceptable si se documenta el retardo; el `{error}` del evento
  `level` es indocumentado → AGENTS o quitar).
- [x] P11. **[L]** `PluginResults`: ahora publican `camera/capture` (URI),
  `canvas/draw` (base64 al copiar) y `speech/listen` (texto dictado); AGENTS
  lista explícitamente los publicadores.
- [x] P12. **[L]** `payments`: la pantalla tiene inputs de importe/concepto
  que rellenan `{amount}`/`{description}` (antes solo la acción podía);
  config `currency` documentada; placeholders documentados en AGENTS.
- [x] P13. **[L]** Docs: KDoc de JsonPath corregido (`[*]` no distribuye
  campos; encadena `[0]`), KDoc de TextPlugin (`http`+`tick` → `timer`),
  AGENTS: payments/canvas/openai/alarms/sensors/settings/filtros/confirm/
  onSave-call actualizados durante la tanda.
- [x] T12. Acciones en list/dashboard/settings: DECISIÓN — ver T12 en la cola
  (bloqueo por diseño, honesto con mensaje accionable). Sin cambio de código.
- [x] P14. **[L]** `media`: sin `onTeardown` explícito — sin fuga confirmada
  (dispose de pantalla libera), pero añadir `onTeardown { stop() }` como
  garantía barata igual que tts.
- [x] P15. **[M]** `tts`: la pantalla `speak` descarta el String de error de
  `engine.speak` (`TtsSpeakScreen.kt:106`): idioma no soportado = cero
  feedback (la acción sí lo propaga). Añadir snackbar + KDoc del patrón.

## Registro

- 📋 (2026-12-10) Inventario AI2 (subagente, 85 componentes + lenguaje de
  bloques, permanente en `reports/ai2/AI2-inventory.md`) y auditoría de plugins
  (subagente): el catálogo coincide con el código en los 23 plugins; huecos
  reales volcados como P1–P11. Cruce AI2↔Magec pendiente de consolidar con
  el inventario de superficie Magec (subagente en curso).
- 🔧 (2026-12-10) Tanda anti-fake-success de plugins (P3, P4, P6, P7, P10,
  P15): alarms (canal del receiver persistido en prefs + `notificationsBlocked`
  en schedule + log en disparo sin permiso), webview-plus (`load`/`blockHosts`
  devuelven Error honesto sin WebView vivo; interfaz `BrowserSession` ahora
  informa), openai (`generateVideo` timeout → Error con jobId en vez de
  success con `videoUrl:""`; `converse` sniffea el MIME de la imagen
  (camera=JPEG) y `transcribe` acepta `mimeType` con sniff de audio — ya no
  miente con `audio/m4a`), file-storage (timeouts 15/30 s ANTES de conectar,
  tope 128 MB con borrado del parcial, `list` fuera de Main), sound
  (`monitor` espera inicialización real del mic: success solo con grabadora
  abierta), tts (la pantalla speak muestra el error del motor en estado vivo).
  P1/P2 cerrados en `a34a8a0`. Pendientes de la lista: P5 (canvas), P8
  (mini-apps), P9 (camera-permission), P11 (PluginResults), P12 (payments),
  P13 (docs), P14 (media onTeardown).
- 🔧 (2026-12-10) Tanda 2 de plugins + stats: canvas (P5: `clear/undo/setColor`
  exigen pantalla `draw` abierta — antes operaban estado global a ciegas;
  `toBase64` distingue lienzo vacío de cerrado), camera (P9: permiso
  `CAMERA` fuera del catálogo — ACTION_IMAGE_CAPTURE no lo usa; verificado en
  manifiesto E2E: 0 apariciones), media (P14: `onTeardown { stop() }` libera
  el MediaPlayer del plugin), dashboard stats (T26: `where` respetado
  reutilizando `summaryUpdateExpression` — cazado por el fixture expenses,
  cuya expresión inline `sum(tasks where …, amount)` destapó dos fallos míos:
  regex que tragaba el campo y emisión sin nombre de prop), validador (nuevo:
  `value` de sum/avg debe ser numérico), `matches` (T25: decisión documentada
  — semántica de búsqueda sin anclar, KDoc + AGENTS). Suite completa verde.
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
- ✅ T6 (2026-12-10): `visibleIf`/`enabledIf` en botones `call`,
  `requestPermission`, `showDialog` y `showChoose` de form/wizard: el codegen
  envuelve el botón en `if (cond)` (estado vivo del form) y pasa
  `enabled = cond` a los emitidores (dialog/choose ganan el parámetro). El
  E2E destapó un bug de redondo: SelHelper.transpileCondition(Strict)
  **descartaba** `nullableFields` al delegar, y el guard clásico
  (`x != null && x > 3`) no smart-castea sobre cadenas delegadas
  (`state.form?.entity?.count`) → las comparaciones de orden con operandos
  nullable ahora se emiten `x?.let { it > 3 } == true` (mismo significado:
  null no ordena). Fix aplica también a detail (misma llamada) y a reglas
  (pasaban nullableFields correctamente por transpileStrict). Tests: validador
  (ya no bloquea), transpiler (formas nuevas), codegen con mutation-check.
  E2E: form+wizard con call/permission/dialog condicionados → APK.
- ✅ T7 (2026-12-10): componentes embebidos (F4) también en wizard. Nativo:
  el componente se renderiza dentro del paso que contiene su campo objetivo
  (justo tras el campo); el validador lo permite en wizard y rechaza
  objetivo no visible en ningún paso. Mini-app en paridad: `componentCapableTypes`
  gana WIZARD y `MiniAppWizardScreen` renderiza el componente tras su campo
  con escritura viva. AGENTS y tabla palette actualizadas.
  Tests: codegen wizard, validador (permitir/rechazar), host Robolectric
  wizard-component → registro guardado; E2E wizard+palette → APK. Label
  `common_change_file` corregido (usaba change_image también en ficheros).
- ✅ T5 (2026-12-10): `location` editor real en form/wizard — campo «lat, lng»
  con escritura validada (`LocationCurrent.parse`, estados `*Text`
  incondicionales + resync `LaunchedEffect`), y botón «Usar ubicación actual»
  solo si `use: [location]`: launcher de permiso real (RequestPermission con
  ACCESS_FINE_LOCATION) + `LocationCurrent.fetch` (last-known → una
  actualización con timeout 10 s; sin fix, error honesto por snackbar;
  denegación anunciada). Runtime `LocationCurrent` nuevo; E2E cazó dos bugs
  reales: retornos no locales dentro de `withContext` y orden de
  declaración (estados antes que launchers — reordenado el form).
  Tests form (con/sin use); E2E form+wizard+detail → APK.
- 🔧 (2026-12-10) T15 `confirm` cableado de verdad (era decorativo): delete
  (detail+form), call/requestPermission (detail/form/wizard) y navigate/set/
  back (detail) con `confirm` emiten un AlertDialog con el mensaje del YAML;
  el botón abre el diálogo y SOLO Aceptar ejecuta. En call/permission el
  cuerpo vive en un lambda capturado una vez (sin duplicar el dispatch). El
  validador rechaza `confirm` en tipos no cableados (save, showDialog,
  showChoose, if, cadenas, onSave, navigate de lista): nunca decorativo.
  Tests: codegen (detail delete + form call), validator (delete ok, save
  rejected). E2E detail+form con 3 confirms → APK.
- ✅ T10 (2026-12-10): `min`/`max` en ajustes numéricos validados al escribir
  (fuera de rango o no numérico no persiste + error en vivo por liveRegion;
  teclado Number/Decimal). El validador solo rechaza ya lo que no puede
  funcionar (min/max en no-numéricos, bounds no parseables, min>max). El E2E
  destapó un bug preexistente: una app sin entidades (solo ajustes) fallaba en
  KSP porque `@Database` exige >=1 entidad; ahora AppDatabase no se genera y
  databaseModule queda vacío. Tests: codegen (2), validator (reescrito el
  bloqueo + allow), app solo-ajustes → APK.
- ✅ T8 (2026-12-10): navegación `rail` con `NavigationRail` real (fila
  carril+NavHost, `NavigationRailItem` por tab, misma semántica de backstack
  que bottomTabs). Desbloqueado en el validador (sigue exigiendo tabs),
  añadido a `appspec-v1.json` + `NavType` de Studio, copias del schema
  resincronizadas, `REJECTED_NAV_TYPES` queda vacío (guard activo). Tests:
  codegen rail + validator (allow con tabs / reject sin tabs); E2E rail
  2-tabs → APK (NavigationRailItem x2 + import).
- ✅ T9 (2026-12-10): filtros `toggle` (chip de dos estados sobre boolean,
  aplica `== true`) y `dateRange` (dos campos ISO con claves
  `<field>.from/.to` en activeFilters, rango inclusivo parseado en el VM;
  bound vacío o inválido no oculta la lista). VM `setDateBound`. Validador:
  ya no rechaza estos tipos pero exige el kind de campo (toggle→boolean,
  dateRange→date, chips/select→enum+values). Strings common_filter_from/to.
  AGENTS actualizado. Tests: validator (4 casos), codegen, E2E con los tres
  filtros → APK.
- ✅ T17 (2026-12-10): ajustes `date`/`time` con selectores M3 reales
  (DatePickerDialog / AlertDialog+TimePicker) en la pantalla de ajustes,
  persistiendo ISO canónico (date→`LocalDate.toString()`, time→`HH:mm`) que
  redondea fielmente por DataStore String. Imports de picker disparados también
  por tipos de ajuste. `SettingType` no tiene datetime (solo date/time). KotlinPoet
  escapó `%02d`→`%%02d`. Test + E2E settings-only(date/time/decimal) → APK.
- 🔎 (2026-12-10) T22 y T23 auditados con evidencia de código:
  - T22 era FALSO POSITIVO: `data.auth: apiKey` ya se cablea al
    `HttpClientFactory` (header/query + `secret.NAME`→constante, verificado en
    AppGenerator:790-811 y HttpClientFactory:60-63). Refuerzo: el validador exige
    ahora `apiKeyName`+`apiKey` (antes silencio si faltaban). Test del gate.
  - T23 (biometrics) resuelto RETIRANDO el token `use: [biometrics]` (UseCatalog +
    appspec-v1.json + copias studio + AGENTS + ARCHITECTURE): ningún código genera
    BiometricPrompt, era permiso huérfano (mismo criterio que P9/CAMERA). Volverá
    con puerta biométrica real. Suite completa + studio (30 tests) verdes.
- 🔧 (2026-12-10) T13 andamiaje honesto: `magec plugin create` ya no escribe
  un `plugin.yaml` que nada consume (falla honesto como publish/audit);
  `magec init`/`create` dejaron de crear `extensions/` (no hay punto de
  extensión documentado; era promesa vacía). CLI tests verdes.
- ✅ P8 (2026-12-10): mini-apps sin superficie decorativa: `settings` con
  inputs persistentes (`_settings`), `search`/`sort`/`items.image` aplicados
  en list (coil al módulo), `confirm` como diálogo real en botones y
  `cancelable:false` honrado en showChoose; records solo-string queda como
  límite documentado del modelo. Tests: controller + host Robolectric; E2E
  dibujo-ia empaquetado → APK.
- ✅ T11 (2026-12-11): cadenas `call` reales en `onSave`/`onDelete` (ver
  cola). E2E destapó orden de emisión (cadena antes del snackbar) y prop
  `deleted` añadida al UiState de form/wizard.
- 🔧 (2026-12-11) P11–P13/T12: canvas/draw y speech/listen publican
  `PluginResults` (AGENTS lista publicadores); pantalla de pagos con inputs
  importe/concepto que rellenan `{amount}`/`{description}`; KDocs corregidos
  (JsonPath `[*]`, TextPlugin→timer); T12 cerrado como decisión de diseño
  (bloqueo honesto). Suite completa verde.
- ✅ T27 (2026-12-11): detail de `file` con nombre legible + botón «Abrir»
  (`FormMedia.open`, FileProvider declarado por el pipeline al haber campos
  `file`); `persist` conserva el nombre original saneado. E2E destapó que el
  marcador de `~/.magec/runtime` era solo la versión: ahora lleva el digest
  del bundle (`expectedMarker`) para no dar por bueno un runtime obsoleto.
  Tests codegen+runtime+bundle; suite JVM + studio (30) verde; E2E → APK.
- ✅ T20 (2026-12-11): paginación real del wizard en mini-apps (host
  Robolectric), entrada navegable a las mini-apps empaquetadas (CLI descubre
  `<id>/<screen>` desde los zips; validador lo admite en navigate/tabs solo
  con capacidad declarada), `StoreService` huérfano eliminado y límite
  solo-cadena documentado en AGENTS. E2E host+tab→wizard → APK con zip
  empaquetado. Suite completa verde.
- ✅ T14 (2026-12-11): paper EN+ES actualizado a la herramienta completa
  (stage 3 con los 8 tipos reales y la política de rechazo, `tab:screens`
  corregido + párrafo `plugin`, nueva §4.5 «Capabilities Layer»,
  §Expressiveness reescrito con la evidencia de paridad AI2 en §Evaluation,
  Threats/Conclusion ampliados, ref35, apéndice corregido, figuras verificadas,
  PDFs recompilados 24/25 págs con paridad estructural EN↔ES). La verificación
  de claims destapó además dos déficits de la propia herramienta: la Capa 3 no
  tenía script archivado (creado `validation/static_conformance.py`, cableado a
  `validate.sh` como paso 6/8) y 17 violaciones reales en superficies
  recientes: textos hardcodeados (tabs del NavGraph —los recursos `nav_tab_*`
  se emitían sin consumirse—, títulos de diálogos de confirmación, botones
  call/permission/showDialog/showChoose, fallbacks de componente/evento,
  placeholder ISO del filtro dateRange) y botones media/location sin
  `heightIn(min = 48.dp)` (verificado en el AAR de Material 3 1.3.1: NO aplica
  mínimo táctil a TextButton/OutlinedButton, solo a IconButton). Fix de raíz:
  `Action.buttonLabel()` canónico en dsl-model, compartido por ScreenGenerator y
  ResourceGenerator (la clave de recurso siempre existe), recursos nuevos
  (+TMF) `hint_date_iso`, `error_event_unavailable`, `error_component_unavailable`,
  `error_component_needs_field`. toolcheck generado: 0 errores/0 avisos;
  116 ficheros de capacidades: 0 errores. Tests: 4 aserciones a la forma
  recurso + test anti-regresión de 48dp. Suite JVM + studio (30) verde.
- 🔚 **Sesión 2026-12-11 cierra la cola (44/44).** Commits de la sesión:
  sincronización ledger (`41d5705`), T27 (`576e41e`), T20 (`e053210`), T14 +
  fixes de conformidad estática (`6b05b10`), y este cierre. Handoff completo
  para la próxima sesión en `paper/ROADMAP.md` §«Estado (2026-12-11) —
  HANDOFF» (dispositivo/ética/expertos/ref27/keys/Zenodo). Todo lo
  importante vive en el repo (incluidos los fixtures E2E: `examples/toolcheck`,
  `examples/miniapps/host-wizard`); nada queda en /tmp.
- 🔧 **Sesión 2026-12-12 — hardening con la app real en emulador (post-cola).**
  AVD API 35 (`emulator-5554`) con TalkBack y animaciones a 0. Barrida
  guionizada de `examples/toolcheck` en 4 piernas (`validation/sweeps/
  toolcheck*.json`, driver `a89449f`): 47 estados con árbol + captura, de la
  creación de proyecto al guardado con cadena `onSave`, detail con
  confirm/set/visibleIf, wizard, ajustes con rango, pickers nativos y
  DocumentsUI/photo picker. Hallazgos corregidos de raíz: required de
  file/enum/relationList y location nullable honesto (`e165f2d`), dropdowns
  de relación que se quedaban en «Content is loading» (`e165f2d`), form con
  ruta /{id} que perdía el registro de creación al editar (`570c11d`), nombre
  de fichero como texto y no campo readOnly (`9cf9ad4`), y analizador de
  Capa 1 con filtro `--package` y sin medir nodos recortados (`9ef4f1c`).
  Evidencia: `paper/evaluation/device-validation/toolcheck/` — **44 pantallas
  del paquete, 0 errores, 0 avisos, 100% cobertura de etiquetas**. Suite JVM
  y E2E a APK verdes.
  Corregidos después: el detail se refresca solo (Room Flow) y las
  relaciones muestran etiquetas en vez de ids (barrida b4, 2026-12-12).
  Límites conocidos (no bloquean): la Capa 4 (Blind Auditor/TalkBack) sobre
  toolcheck y puntal sigue pendiente, igual que la ampliación del baseline
  a 40–60 pantallas.
- 🔧 **Capa 4 sobre una superficie de capacidad (2026-12-12).** Perfil `toolcheck`
  (pestaña Voz → plugin `tts/speak`): la primera navegación no anunciaba el cambio
  de pantalla (WCAG 4.1.3). Fix: las rutas de plugin —estáticas y dinámicas— anuncian
  la entrada (`screen_<pantalla>_title` / `a11y_screen_changed`). Re-verificado:
  29 pasos, tarea completada y evento «Voz» `TYPE_ANNOUNCEMENT` en el log; el agente
  sigue emitiendo falsos positivos (4.1.3/4.1.2) que su propio log desmiente.
  Evidencia en `paper/evaluation/device-validation/blind-auditor-emulator/toolcheck-plugin/`.
- 🔧 **Bibliografía del paper saneada (2026-12-12).** Ocho referencias no verificables
  (ref1, ref2, ref9, ref10, ref16, ref17, ref24, ref35) sustituidas por fuentes reales
  con DOI comprobado (OpenAlex/Crossref); retiradas dos cifras no atribuibles (87%, 73%)
  y reescritas con datos verificados. 34/34 citas ↔ bibitems; PDFs 24/26 págs, 0 errores.
  Detalle en `paper/REVIEW-Q1.md`.
- 🔧 **Capa 4 replicada en emulador (2026-12-12, post-cierre).** Con el
  servicio del Blind Auditor enlazado junto a TalkBack 15 (API 35), TaskFlow
  completó navegación (17 pasos, 67 s) y creación de proyecto + tarea con
  relación por dropdown (66 pasos, 164 s), con 2 hallazgos WCAG 4.1.3
  (guardar no anuncia confirmación), consistentes con el dispositivo físico.
  El triaje congeló un fallo del instrumento en popups de Compose (buscaba
  el nodo por bounds solo en la ventana activa y encontraba el formulario
  debajo): corregido en `059cafa`; el prompt nativo y la tarea de expenses,
  en `5f6a55d`. Evidencia en
  `paper/evaluation/device-validation/blind-auditor-emulator/`.
  Sigue pendiente la Capa 4 de las superficies de capacidades (toolcheck/
  puntal) y la ampliación del baseline.
