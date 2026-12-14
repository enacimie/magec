# Save announcement: device probe (2026-12-14)

The Layer 4 create audit of 2026-07-26 and its emulator replication of
2026-12-12 confirmed one defect: saving a project or a task navigated back
without announcing a status message (WCAG 4.1.3). The generator already had
the strings `a11y_item_saved` and `a11y_item_deleted`, but no code path used
them.

## Fix

`ScreenGenerator` now emits, in the `saveSuccess` effect of form and wizard
screens and in the `deleted` effect of form, wizard and detail screens:

```kotlin
a11yView.announceForAccessibility(context.getString(R.string.a11y_item_saved))
```

`a11yView` is `LocalView.current`, the activity view that survives the
navigation back. A live region inside the form would be destroyed before
TalkBack read it. The generated code is covered by
`ScreenGeneratorAnnouncementsTest` (four tests: form save, form delete, wizard
save, detail delete).

## Probe

- Emulator `magec` (Android 15, API 35, x86_64, 1080x2400 @ 420 dpi).
- APK: `examples/taskflow` debug, sha256
  `33882bc77042e800edd63daadc9849360944d20f1465ef1d8ff65eaceaca63c1`
  for this probe and the first post-fix create run (85 steps). The later
  summary-semantics fix produced
  `a8e9acc0519dcd4285d0e1bd7375686ab642cab5c93502a58b182013bfc863e0`,
  used for the repeat post-fix create run (78 steps).
- Accessibility service `com.magec.blindauditor` bound; TalkBack was disabled
  for this probe so the app could be driven with `adb shell input`. The event
  channel is the same one TalkBack consumes.
- Steps: launch TaskFlow, Projects tab, FAB `Add new item`, type
  `SaveFixProbe`, dismiss the keyboard, tap `Save`.

The service recorded two consecutive announcements after the save:

```
D/BlindAuditor: Event: EVT|TYPE_ANNOUNCEMENT|com.example.taskflow|Item saved successfully|android.view.ViewGroup
D/BlindAuditor: Event: EVT|TYPE_ANNOUNCEMENT|com.example.taskflow|Projects|android.view.ViewGroup
```

The first is the new status message; the second is the destination title
announcement that already existed. `ui-list-after-save.xml` and
`list-after-save.png` show the saved record. Before the fix, the emulator
create audit's step 65 recorded only the destination title
(`"Tasks" ... TYPE_ANNOUNCEMENT`) and the agent reported the missing save
confirmation (`blind-auditor-emulator/taskflow-create/steps.jsonl`).

## Scope

This probe verifies the event independently of the agent's navigation. Two
post-fix LLM create runs completed on the same day (85 and 78 steps); neither
reported the save finding. The first surfaced a separate summary-count defect,
fixed with `clearAndSetSemantics`; the repeat run removed it. See
`../blind-auditor-emulator/taskflow-create-postfix/`. The probe is the direct
event evidence that TalkBack receives the announcement.
