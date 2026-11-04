# Alarms

A manual clock change onto a new local day still pays that day's wake reward once (S3-06). The claim key is `alarm:<local date>`. Moving from Monday to Tuesday can pay Tuesday. Moving back does not pay Monday a second time. The same key is shared with the manual wake quest, so the reward is still once per local day.

## Reward day

Dismissing during a pending snooze, after the alarm has rung and with 3 or fewer snoozes, pays the wake reward once per local day. This is S3-06 rule 1. A second dismiss the same day does not pay again.

The reward date is the local date at dismiss time. An alarm at 23:55 that is dismissed at 00:02 is credited to the new day, not the day the alarm was set.

## Scheduling

Inexact alarms use `setAndAllowWhileIdle`. They can ring late. On API 31 and newer an inexact alarm may not be allowed to start the foreground service, and then AsaLife posts a heads-up with Dismiss and Snooze instead of ringing in the foreground. That fallback uses the alarm-usage channel and `FLAG_INSISTENT`, so it keeps ringing until the user dismisses it, snoozes it, or the 10-minute timeout cancels it.

The ring timeout is `setExactAndAllowWhileIdle` when exact alarms are allowed, and the same while-idle inexact alarm otherwise. It is not `setAlarmClock`, so the timeout does not appear as the next alarm clock.

The list and the consent screen say that inexact mode can be late and can be notification-only.

The foreground service type is `mediaPlayback` only (D7). `setAlarmClock` is already exempt from the background foreground-service start limit, so `systemExempted` is not used. If that start is refused, the insistent notification above is the fallback.

## Direct Boot

Before the first unlock, the next trigger is kept in device-protected storage. The journal is an `AtomicFile` guarded by a mutex. Ringing and dismiss work from that copy. The reward and the Room write wait until `USER_UNLOCKED` or the next start after unlock. When the user is unlocked, every `AlarmActions` call applies the journal before it touches Room, on the same mutex as reschedule. Journal events are cleared only after that apply succeeds.

The bundled chime is copied from the APK into device-protected storage, so the real alarm sound can play before the first unlock. `AlarmRingingActivity` is `directBootAware` and does not open Room or credential-encrypted storage while the device is locked.

N7: the alarm label stays in credential storage. Before the first unlock, the notification and the ringing UI show only the time and the generic title “Báo thức”. They do not show the alarm label.
