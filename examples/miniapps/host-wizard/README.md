# host-wizard — anfitrión con mini-app de wizard (T20)

Ejemplo mínimo de **integración host ↔ mini-app**: un `app.yaml` normal cuya
navegación abre las pantallas de una mini-app empaquetada, y una mini-app cuyo
wizard pagina por paso (a diferencia de `dibujo-ia`, que demuestra el paquete
rico; aquí se demuestra la entrada del anfitrión, la capacidad recién cerrada).

Cubre el E2E con el que se validó T20 (compiló a APK el 2026-12-11).

## Qué demuestra

- `plugins: [miniapps]` + `assets/miniapps/wiz.zip` → la app instala la
  mini-app al arrancar (`BundledMiniApps`).
- Rutas de mini-app como destinos reales: el tab `Wizard` y la acción
  `navigate` del anfitrión apuntan a `com.ejemplo.wiz/lista`; el CLI descubre
  la ruta leyendo el manifiesto del zip y el validador la admite (sin zip que
  la declare, seguiría siendo error).
- La mini-app `wiz` define un **wizard de dos pasos** (`alta`: Uno→nombre,
  Dos→detalle) y una lista con `search`: el wizard renderiza un paso cada vez
  con progreso, Atrás/Siguiente y Guardar al final; los valores persisten al
  cambiar de paso.

## Estructura

```
app.yaml                     # host (entidad Nota + tabs)
miniapp/manifest.json        # fuente del paquete (id com.ejemplo.wiz)
miniapp/screens/*.yaml       # lista (lista) + wizard (alta)
assets/miniapps/wiz.zip      # paquete empaquetado (viaja al APK)
```

## Regenerar el zip

```bash
cd miniapp && rm -f ../assets/miniapps/wiz.zip && \
  zip -qr ../assets/miniapps/wiz.zip manifest.json screens && cd ..
```

## Probar

```bash
cd examples/miniapps/host-wizard
magec build          # APK; validar en dispositivo: tab Wizard → Alta →
                     # Atrás/Siguiente conservan lo escrito → Finish guarda
```
