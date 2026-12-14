# Prueba de infraestructura multilocale

Variante de TaskFlow con el plugin `i18n` configurado para `en, ar, hi, th`.
Generada con `magec build` el 2026-12-14 (CLI con el anuncio de guardado),
instalada en el emulador Android 15 (API 35).

## Comandos

```bash
adb install -r examples/taskflow-i18n/.android-generated/app/build/outputs/apk/debug/app-debug.apk
adb shell cmd locale set-app-locales com.example.taskflowi18n --locales ar
adb shell am force-stop com.example.taskflowi18n
adb shell monkey -p com.example.taskflowi18n -c android.intent.category.LAUNCHER 1
```

## Resultado

- `magec_locale_config.xml` declara `en, ar, hi, th`.
- `cmd locale get-app-locales` confirma el locale aplicado.
- Árabe: diseño RTL (título, tarjetas y barra inferior invertidos).
- Hindi y tailandés: LTR, sin crashes.
- TMF: 168 claves, 0 sin contexto/tono/audiencia/procedencia, seis categorías CLDR. La clave adicional es `a11y_no_options`, añadida al corregir el desplegable de relaciones vacío.

## Límite

La prueba verifica el cableado de locales y RTL, no la calidad de la traducción.
Las cadenas caen al locale de origen porque no hay traducciones aportadas.
No hubo juicio de hablantes nativos.
