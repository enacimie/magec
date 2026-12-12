# Capa 4 — pantalla de capacidad (plugin TTS) en toolcheck

Auditoría experiencial de una **superficie de capacidad**: la pestaña `Voz` de
`examples/toolcheck` monta la pantalla `tts/speak` del plugin de síntesis de
voz. Es el caso que el paper declaraba pendiente (plugin screens fuera de la
muestra experiencial).

## Protocolo

- Emulador `magec` (API 35, x86_64), TalkBack 15.0.0.639625893, servicio
  `com.magec.blindauditor` enlazado junto a TalkBack.
- Perfil `toolcheck` en `validation/blind-auditor/app_tasks.py`; tarea
  `navigate`: abrir la pestaña `Voz`, explorar sus controles con TalkBack y
  volver a `Tareas`.
- Modelo `deepseek/deepseek-v4.1-flash-1017` vía OpenRouter, `temperature=0.1`.
  Estado limpio (`pm clear com.magec.toolcheck`) antes de cada corrida.

## Antes del fix (`before-fix/`)

`Toolcheck-navigate_20261212_190736`: 40 pasos, 131,9 s, `completed=false`.
El agente llegó a la pantalla, pero no oyó ningún anuncio al activar la
pestaña; reportó 1 × WCAG 4.1.3. Causa: las rutas de plugin se registraban
sin el `announceForAccessibility` que sí tienen las pantallas generadas.

## Fix

`AppGenerator` anuncia ahora la entrada en rutas de plugin estáticas
(`screen_<pantalla>_title`) y en las dinámicas (`a11y_screen_changed`). Antes
el bucle dinámico no cubría la pantalla declarada `type: plugin`, que se
registra en el bucle estático.

## Después del fix (`after-fix/`)

`Toolcheck-navigate_20261212_192854`: 29 pasos, 95,6 s, `completed=true`.
El log de eventos muestra, al activar la pestaña:

```
step 6: "Voz" (ViewGroup, TYPE_ANNOUNCEMENT)
step 7: "Pronunciar texto Pronunciar" (View, TYPE_VIEW_ACCESSIBILITY_FOCUSED)
step 8: "Detener voz Detener" (View, TYPE_VIEW_ACCESSIBILITY_FOCUSED)
```

El agente sigue declarando 4 bugs en su informe, pero su propio log los
desmiente en parte:

1. «No se anunció el cambio de pantalla»: el evento `TYPE_ANNOUNCEMENT` de
   `Voz` está en el paso 6; el agente lo interpreta como la etiqueta de la
   pestaña y no como cambio de pantalla.
2. «El campo de texto se anuncia como View sin rol editable»: el campo es
   editable (pasos 22–24: doble toque + `TYPE_TEXT_FAST` → «prueba») y su
   etiqueta se anuncia. Es el mismo patrón de semántica de Compose que los
   formularios generados (wrapper View + EditText hijo). Queda como posible
   mejora de rol, no como defecto confirmado.

Conclusión: la pantalla del plugin es alcanzable y operable con TalkBack; el
cambio de pantalla, que era el defecto real, se corrigió y se re-verificó con
el log de eventos. La auditoría experiencial de CRUD completo sobre
capacidades y mini-apps sigue pendiente.
