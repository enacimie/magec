# Magec (ⵎⴰⴳⴻⴽ)

**Declarative Android app development. CLI-first. No Android Studio required.**

Write your app in YAML. Magec generates native Kotlin/Compose + Room + Ktor source code and builds APKs/AABs.

## Quick Start

```bash
curl -sSL https://get.magec.dev | bash
magec init
magec create my-app
magec run
```

## Architecture

Magec reads `app.yaml`, validates it against a JSON Schema, transpiles SEL expressions to Kotlin, and generates a complete Android project with KotlinPoet. The generated code lives in `.android-generated/` and is compiled by Gradle/AGP.

### Stack

- **UI:** Jetpack Compose + Material 3
- **Navigation:** Compose Navigation (type-safe)
- **Database:** Room
- **Network:** Ktor Client
- **DI:** Koin (no annotations)
- **Images:** Coil
- **Pagination:** Paging 3
- **Background:** WorkManager

### Project Layout

```
my-app/
├── app.yaml           # The only file you edit
├── assets/            # Images, fonts
├── extensions/        # Custom Kotlin code (escape hatch)
├── plugins/           # Local plugins
└── .android-generated/  # GENERATED — do not edit
```

## Commands

| Command | Description |
|---------|------------|
| `magec init` | Initialize project |
| `magec create <name>` | Scaffold from template |
| `magec doctor` | Diagnose environment |
| `magec run` | Build and run |
| `magec build debug` | Build debug APK |
| `magec build release` | Build release APK |
| `magec build aab` | Build Android App Bundle |
| `magec test` | Run tests |
| `magec preview` | Paparazzi screenshots |
| `magec dashboard` | Local dev server *(planned — fails honestly for now)* |
| `magec plugin create` | Scaffold plugin *(planned)* |
| `magec plugin publish` | Publish plugin *(planned)* |

Global flags (before or after the command name): `--verbose`/`-v` (extra
diagnostics, full Gradle output) and `--quiet`/`-q` (errors only).

## Magec Studio

Prefer a visual editor over YAML? **Magec Studio** (`studio/`) is an accessible,
no-code web UI that produces the same `app.yaml` and can build the APK in the
browser — a deliberately simpler App Inventor with no programming logic.

- **User guide:** [docs/studio.md](docs/studio.md)
- **Setup & architecture:** [studio/README.md](studio/README.md)

## License

AGPL-3.0-only. Generated code has no license restrictions - it belongs to you.