# Magec

**Accessibility-by-construction for native Android.**

Magec generates complete Kotlin/Compose applications — Room persistence, Koin dependency injection, WCAG AAA-conformant UI, and multilingual resources — from a single declarative `app.yaml` specification. Accessibility is not audited after the fact: contrast (7:1), touch-target size (48dp), content descriptions, focus order, and screen-reader announcements are **guaranteed by the generator**, so every artifact ships conformant by construction.

## Highlights

- **One file → full app**: entities, screens (list, detail, form, wizard, dashboard, settings), navigation, and rules expressed in `app.yaml`
- **AAA by construction**: 7:1 contrast enforced at generation time; all interactive elements labeled; merged semantics for composite widgets
- **Linguistic universality**: Translation Manifest Format with CLDR plural rules and script-adaptive typography for 11 writing systems
- **Four-layer automated validation**: deterministic accessibility-tree analysis, VLM visual assessment, static code conformance, and an instrumented blind-user interaction audit driving TalkBack on real hardware ([enacimie/blind-auditor](https://github.com/enacimie/blind-auditor))
- **Visual editor**: browser-based Studio for editing specifications live

## Quick start

```bash
./gradlew :cli:magec-cli:shadowJar
cd examples/taskflow
java -jar ../../cli/magec-cli/build/libs/magec-cli-*-all.jar run   # builds + installs on a connected device
```

Each directory in [`examples/`](examples/) is a complete, buildable app specification.

## Validation pipeline

`validation/validate.sh <device> <package> <outdir>` runs the seven-step pipeline (TalkBack audit → UI dump → screenshot → navigation → static analysis → AAA contrast → report) against any installed app. The Blind Auditor subproject implements the simulated blind-user agent used in the accompanying research.

## Documentation

- [`docs/guide.md`](docs/guide.md) — full `app.yaml` reference
- [`docs/studio.md`](docs/studio.md) — visual editor

## License

[AGPL-3.0](LICENSE). Generated application code belongs entirely to the app author.
