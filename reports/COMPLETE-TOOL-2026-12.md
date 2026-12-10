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
- [ ] T2. `date`/`datetime`/`time` en form: selectores reales (Material3
  `DatePickerDialog`/`TimePickerDialog`). Hoy son solo-lectura con icono
  `DateRange` que sugiere clic falso (anti-afordancia).
- [ ] T3. `relationList` en form: multiselección real (opciones de la
  relación + checkboxes), como `relation`. Hoy solo-lectura.
- [ ] T4. `image`/`file` en form: picker real (photo picker / `GetContent`,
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

## Se mantienen bloqueados (honestos, con motivo; NO son stubs)

- `login`/`register` y `data.auth: bearer`: requieren flujo de auth real con
  backend; sin él el bloqueo es la respuesta correcta. El paper debe decir 8
  tipos + `plugin`, no 10 con login/register.
- Fuentes de plugin `git`/`maven`: resolver/build de código externo es
  plataforma (marketplace), fuera del alcance del paper.
- Plugins `push`/`social-auth`/`chat`/`sync`: exigen FCM/OAuth/backend.

## Registro

- ✅ T1 (2026-12-10): `password` enmascarada en form/wizard con toggle
  accesible Texto (no icono: el proyecto depende solo de `icons-core`; el
  E2E lo demostró al descartar `Visibility/VisibilityOff`); detail nunca la
  imprime en claro. `MagecOutlinedTextField` gana `visualTransformation`.
  Tests: codegen (form/detail/wizard) + E2E scratch app → APK.
