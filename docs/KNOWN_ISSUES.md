# Known issues

## Pending device checks (WP2)

Host tests do not replace a device pass. This environment has no emulator or KVM, so the WP2 device gate stays pending for the final acceptance pass. Record the model, API level, result, and any limitation for each check:

- Fresh install opens welcome, then Home, with one gift and no inserted gender, age, or occupation.
- Upgrade from a Room 12 database opens Home, including an install that never finished the old wizard.
- Vietnamese IME and system Back on welcome and the optional profile editor.
- System font scale 200%.
- TalkBack reading order and actions.
- Animator duration scale 0.
- System process restoration with the task retained.
- Direct ringing entry while welcome is still unfinished.

Until those results are recorded, call WP2 host-ready only. Do not treat it as fully complete.

## Pending device checks (WP3)

Host tests do not replace a device pass. This environment has no emulator or device. On 2026-11-11 the owner waived the WP3 device gate for that reason and carried it to WP8 acceptance. No model, API level, or observed device result is attached, because none was collected. An earlier pixel_api36 emulator stayed adb-offline. Do not invent those results, and do not treat the missing device pass as a WP3 merge failure.

Record the model, API level, result, and any limitation for each check during WP8:

- Uncoached path: open the app, find the alarm, go back, and complete a task. Note completion, taps, and hesitation.
- System Back, including an open schedule sheet.
- Tab and scroll restoration, including process restoration.
- Bubble alarm and quest entry, and a chat notification draft.
- Rotation, the schedule sheet open and close, and font scale 200%.
- TalkBack reading order and actions.
- Animator duration scale 0.
- Real sprite and Live2D feet, aspect, and lifecycle. Host screenshots do not satisfy this.

Until those results are recorded, call WP3 host-ready only. Do not treat the device gate as complete.
