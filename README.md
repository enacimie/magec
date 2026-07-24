# Simploid

**Declarative Android app development. CLI-first. No Android Studio required.**

Write your app in YAML. Simploid generates native Kotlin/Compose + Room + Ktor source code and builds APKs/AABs.

## Quick Start

```bash
curl -sSL https://get.simploid.dev | bash
simploid init
simploid create my-app
simploid run
```

## Architecture

Simploid reads `app.yaml`, validates it against a JSON Schema, transpiles SEL expressions to Kotlin, and generates a complete Android project with KotlinPoet. The generated code lives in `.android-generated/` and is compiled by Gradle/AGP.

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
| `simploid init` | Initialize project |
| `simploid create <name>` | Scaffold from template |
| `simploid doctor` | Diagnose environment |
| `simploid run` | Build and run |
| `simploid build debug` | Build debug APK |
| `simploid build release` | Build release APK |
| `simploid build aab` | Build Android App Bundle |
| `simploid test` | Run tests |
| `simploid preview` | Paparazzi screenshots |
| `simploid dashboard` | Local dev server |
| `simploid plugin create` | Scaffold plugin |
| `simploid plugin publish` | Publish plugin |

## License

Apache-2.0. Generated code has no license restrictions — it belongs to you.