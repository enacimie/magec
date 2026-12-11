# Dibujo IA — mini-app de ejemplo

Dibuja en un lienzo, pide a la IA que describa el dibujo y guarda la nota.
Lee la descripción en voz alta al abrirla.

## Estructura

```
dibujo-ia/
├── manifest.json          # id, versión y capacidades que necesita (uses)
└── screens/
    ├── inicio.yaml        # lista de dibujos; cada fila abre el detalle
    ├── crear.yaml         # formulario + botones "Abrir lienzo" y "Describir con IA"
    ├── lienzo.yaml        # pantalla del plugin canvas (dibujo libre)
    ├── detalle.yaml       # detalle + "Leer en voz alta" (tts)
    └── ayuda.yaml         # pantalla web real (WebView)
```

## Capacidades

`manifest.json` declara `uses: ["canvas", "openai", "tts"]`: la app anfitriona
debe incluir esos plugins en `app.yaml` o **la instalación se rechaza** con un
mensaje que dice exactamente qué falta.

```yaml
plugins:
  - {id: miniapps, version: "1.0.0"}
  - {id: canvas, version: "1.0.0"}
  - {id: openai, version: "1.0.0", config: {apiKey: "secret.OPENAI_API_KEY"}}
  - {id: tts, version: "1.0.0"}
```

## Empaquetar e instalar

El paquete es un ZIP con `manifest.json` y `screens/` en la raíz:

```bash
cd examples/miniapps/dibujo-ia
zip -r dibujo-ia.zip manifest.json screens
# cópialo al proyecto de la app:
mkdir -p ../../mi-app/assets/miniapps
cp dibujo-ia.zip ../../mi-app/assets/miniapps/
```

Al arrancar, la app instala las mini-apps empaquetadas en `assets/miniapps/`
(confianza: van dentro del propio APK). El store remoto llegará después; la
instalación desde red exige hash + firma ECDSA del paquete.

Para **abrir** la mini-app desde el anfitrión, sus pantallas son destinos de
navegación con la ruta `<id>/<pantalla>` (el CLI valida contra los zips
empaquetados):

```yaml
screens:
  Home:
    type: list
    entity: Nota
    actions:
      - {type: navigate, label: Dibujo IA, route: com.magec.miniapps.dibujo/inicio}
```

## Vocabulario de pantallas

El mismo que `app.yaml`:

- `type: list|detail|form|wizard|dashboard|settings|web|plugin`
- `actions:` con `call` (a un plugin del anfitrión), `set`, `navigate`
  (ruta relativa a la mini-app), `back`, `openUrl`, `share`, `showSnackbar`
- params: literal, `=campo` (del formulario o del registro) y `${result.clave}`
  en cadenas (`call` → `call` → `set`), hasta 4 niveles
- `type: plugin` renderiza la pantalla de un plugin: `plugin: canvas`,
  `screen: draw`, `params: {…}` opcional

En este ejemplo, "Describir con IA" encadena:
`canvas.toBase64` → `openai.converse(imageBase64)` → `set descripcion`.
