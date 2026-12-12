# Toolcheck — verificación integral de la herramienta

App de prueba que ejercita **todo lo desarrollado en la tanda
`COMPLETE-TOOL-2026-12`** en una sola compilación. Nacida de los fixtures
E2E desechables de esa tanda (password, pickers, relationList, media,
location, rail, filtros, charts, confirm, cadenas onSave/onDelete, settings
con rango y pickers, componente embebido en wizard).

## Qué cubre

| Zona | Superficie |
|---|---|
| Campos de formulario | `password` (máscara + Mostrar/Ocultar), `date`/`time`/`datetime` (pickers M3), `location` (validado + «Usar ubicación actual» con `use: [location]`), `image`/`file` (picker del sistema → copia privada), `relation` (dropdown) y `relationList` (multiselección con checkbox) |
| Componentes F4 | `palette/swatches` embebido en form **y wizard** (escribe `color`) |
| Listas | filtro `toggle` (boolean) + `dateRange` (rango ISO) + `chips`, `summary` con `where`, FAB |
| Detail | `confirm` real en delete/set/call, `visibleIf` sobre botón call, ocultación de `password`, `file` con nombre legible + «Abrir» (intent) |
| Guardado | cadenas `call` en `onSave`/`onDelete` ejecutadas ANTES del back (con `onSuccess` → snackbar); señal `deleted` propia |
| Wizard | pasos + picker + multiselección + componente + botones condicionados (entrable desde el botón «Asistente» del detail) |
| Settings | `min`/`max` validados al escribir (no persiste fuera de rango), pickers date/time, teclado numérico |
| Navegación | `type: rail` (NavigationRail real con 4 destinos, uno de ellos pantalla de plugin) |
| Plugins | tts (acción + pantalla speak), palette (componente) |

## Uso

```bash
cd examples/toolcheck
magec build            # APK de verificación (compilación completa)
magec run              # instalar en dispositivo para validación manual
```

Para la validación en dispositivo (pendiente de hardware) esta app es la
lista de comprobación única: recorrerla con TalkBack cubre los puntos de
auditoría de accesibilidad por construcción.
