# Validación TalkBack en dispositivo físico (blind-auditor)

Fecha: 2026-08-24 · Dispositivo: Motorola ZY22JBTS9B (Android 15)
Método: `validation/validate.sh <serial> <package>` — 7 pasos:
TalkBack activado por adb → dump UI → screenshot → segunda captura →
análisis estático (analyze_tree.py) → contraste AAA (check_contrast.py,
sobre colores del tema) → VLM (opcional, requiere API key).

Corrección metodológica aplicada antes de estas corridas: el script
ahora **lanza el paquete objetivo en primer plano** (resolve-activity +
am start -W) porque la versión anterior auditaba lo que hubiera en
pantalla (se detectó al auditar accidentalmente la app Alarmas del
teléfono — árboles idénticos de 43 nodos en dos apps distintas).

## Resultados (apps release R8 firmadas con debug-key)

| App | Pantallas | Etiquetas | Errores/Warnings | Contraste AAA |
|---|---|---|---|---|
| wiztest (wizard+AAR+icons-core) | 2 | 100% | 0 / 0 | 5/5 pares ≥7:1 |
| taskflow (insignia) | 2 | 100% | 0 / 0 | 5/5 pares ≥7:1 |

Verificación de identidad: los árboles contienen contenido propio de
cada app ("Compra galletas"/"Home" y "Total tasks"/"Tasks by status").
