# Puntal — app de equivalencia

Replica con Magec los flujos de la app Puntal (App Inventor): asistente por
voz, música, juegos web, videollamada, avisos, dibujo con IA, movimiento con
sensores, relatos con IA y ajustes. **Sin stubs**: todo lo declarado se
ejecuta de verdad; lo que el framework aún no puede expresar está listado
abajo como límite conocido, no silenciado.

## Probarla

```bash
cd examples/puntal
cp .env.local.ejemplo .env.local   # pon tu clave de OpenAI
java -jar ~/.magec/magec-cli-0.3.0-all.jar build
```

Sin `OPENAI_API_KEY` válida el asistente y los relatos fallan con error
honesto (snackbar); todo lo demás funciona sin clave.

## Cobertura por pantalla de Puntal

| Puntal | Aquí | Cómo |
|---|---|---|
| Screen1 (menú + asistente) | `Asistente` (form) + `Inicio` (dashboard) | `speech.listen → openai.converse → tts.speak` encadenado; `translate.text`; evento `tts.done` |
| Juegos ChatGPT | `ChatLibre` (pantalla `openai/chat`) | Chat libre con historial |
| Música (Piped + player) | `Musica` + `CancionDetail` | Entidad local + `media.play/pause/stop`, evento `media.completed`, `http.get` de descubrimiento |
| JuegosWeb | `Juegos` (pantalla `webview-plus/browser`) | WebView real (2048, uno de los juegos de Puntal) |
| VideoCall | `Videollamada` (`browser` con Jitsi) | WebRTC con `use: [camera, microphone]` |
| Recordatorios | `Avisos` + `AlarmaDetail` + `AvisosSistema` | `alarms.schedule` con **`date`+`time`** (nuevo: fecha/hora de los campos del form), `cancel`, `notify`, permiso `notifications` |
| Dibujar | `Dibujos` + `Lienzo` (`canvas/draw`) + `DibujoDetail` | `palette` embebida, `canvas.setColor/toBase64`, `http.post` a `image2image.php`, `http.get` a `getImage.php` |
| Movimientos | `Movimiento` + `PartidaDetail` + `Sensores` | `sensors.start/stop/read`, evento `sensors.motion` con `throttleMs`, `sound.tone`, `tts.speak` |
| Memoria (juego) | `Marcas` + `Memoria` (`arcade/arena`) | `arcade.deal` (20 cartas con fotos, `faceImages`+`backImage`), volteo por toque, lógica de parejas en el motor; eventos `match`/`mismatch`/`win` (sonido + puntos persistidos). Cambia las fotos por las tuyas (cámara/galería vía `content://`, ficheros o `assets/`) para memoria terapéutica personalizada |
| Laberinto (juego) | `Laberinto` (`arcade/arena`) + `LaberintoDetail` | `arcade.loadLayout` + `spawn`, `sensors.motion` → `arcade.setVelocity` (tilt drive), `collide` (sonido) y `goal` (fanfarria + TTS) |
| Soplo (juego) | `SoploDetail` | `sound.monitor` + evento `sound.level` (dB en vivo; base para control por soplo/respiración: `level` → `arcade.setVelocity`) |
| Relatos | `Relatos` + `RelatoForm` | `speech.listen`, `openai.converse`, `tts.speak`, persistencia local Room |
| Ajustes | `Ajustes` (settings) + `Idioma` + `Tema` + `Datos` + `Foto` | DataStore, `i18n`, `theme`, `keyvalue`, `camera/capture` |

## Contratos con el servidor

- `DibujoDetail` espera que `image2image.php` / `getImage.php` devuelvan
  JSON con `{"url": "…"}` (extraído con `jsonpath: "$.url"`). Si tu PHP
  devuelve otro formato, cambia el `jsonpath`.
- `Relatos` persiste en Room. Para publicar en hoja de cálculo o backend,
  añade un botón `http.post` a tu endpoint o `data: {backend: rest}`.
- `Musica → Buscar en Piped` usa una instancia pública como ejemplo; adapta
  la URL a tu instancia (las instancias Piped cambian con el tiempo).

## Límites conocidos (no silenciados)

1. **Minijuegos jugables** (memoria de parejas, laberinto con física):
   ~~necesitan pantallas Kotlin a medida (un plugin `puntal-games` con
   `type: plugin`); el YAML no expresa bucles de juego. Los sensores, el
   sonido y la voz que los rodean sí están aquí.~~
   ✅ Resuelto el 2026-10-15 con el plugin genérico `arcade` (motor 2D:
   arena, sprites, tick, colisiones por flanco, metas, memoria con su
   lógica; eventos `tick/touch/collide/goal/match/mismatch/win`). Los
   sensores (`motion`, `shake`, proximidad, presión…) son entradas
   directas (`setVelocity` con `scale`). Ver `examples/puntal/` (Memoria,
   Laberinto).
2. **Campos `image` en formularios**: se muestran pero no capturan; la foto
   se hace desde la pantalla `camera/capture`.
3. **Manos libres por Bluetooth**: `speech.listen` usa el servicio del
   dispositivo; la ruta de audio BT depende del sistema.
