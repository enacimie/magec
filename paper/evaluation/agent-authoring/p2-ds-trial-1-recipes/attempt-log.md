# Attempt log — Recipe Box

Build command (always, from the workspace):
`cd <workspace> && flock .../.build-lock -c "/home/x/Escritorio/Code/Simploid/dist/magec build"`

## Attempt 1 — SUCCESS
- Result: `BUILD SUCCESSFUL in 11s` (codegen: 35 files; validate + assembleDebug OK).
- Blocking errors: none.
- Changes: initial `app.yaml` as written.
- Artifact: `.android-generated/app/build/outputs/apk/debug/app-debug.apk` (22 MB, produced 2026-12-13 15:07).

Total build attempts: 1. Error categories per iteration: attempt 1 = none.

Notes on first-try choices that were validated but had no direct reference guidance
(recorded in decisions.md): hex colour syntax for `theme`, `avg` stat requiring
`value:`, boolean `toggle` filter, summary expressions using the lowercase entity
collection name (`recipes`), delete action on the detail screen, and `save` + `back`
in `onSave`.