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
