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

## Reaching a ring when its notification is hidden

With exact alarms allowed, the foreground service can still play when notifications are denied. The ring notification is then hidden, so dismiss and snooze have to happen on the ringing screen before the 10-minute timeout.

`AlarmRingingNow` keeps every alarm the service is actually playing. A session is the alarm id plus the scheduled time of that occurrence. The label is not stored there, and this tracker is not written to disk, so before the first unlock the screen still shows only the time and “Báo thức”.

Starting or updating one alarm does not drop the others. The current session is the one most recently started or updated, including when its scheduled time is earlier than another alarm that is still ringing. Clearing an occurrence removes only that id and scheduled time: a stop for an older occurrence cannot hide a newer one, and clearing the current session makes the previous one current. The service records a session when that alarm's playback starts, clears that occurrence when playback stops, and clears every session when the service is destroyed.

The ringing screen also clears its own occurrence as soon as the user dismisses or snoozes, so returning to the app does not reopen a ring that already stopped. While Main is resumed it watches the current session. The open is posted after resume, then it checks that Main is still resumed and not finishing, and the same session is not opened twice during that resume. A ring already playing when the app opens, and a ring that starts while the app is already visible, both open the ringing screen. After Main stops, a new ring does not. Dismissing the newest of two rings leaves the earlier one current, so the next resume opens that ring's controls. Snooze, the wake reward, and the timeout are unchanged.

## Occurrence ownership

`AlarmRingingActivity` is `singleInstance`, so a notification or full-screen intent for another ring reuses it. A new intent with a valid alarm id and scheduled time retargets the screen: it reloads that session and Tắt/Hoãn go to that occurrence. The screen state, including the challenge tap count, is keyed by occurrence, so a new occurrence starts from the full count and the same occurrence keeps its progress.

The service keeps, per alarm id, the scheduled time of the ring job that owns its job and audio. A dismiss, snooze or timeout for any other scheduled time of that alarm is stale: it does not cancel or replace the job, stop the audio, change the foreground notification or clear the tracker. `AlarmActions` cancels an alarm's snooze and timeout only while the command's own session is ringing or snoozed, so a late command for an older occurrence cannot cancel a newer occurrence's schedules. A command with no live ring, for example from the notification-only fallback, still goes through `AlarmActions` and its session check.

Each ringing-screen offer from Main gets a generation. A new offer, a null session and pause each invalidate older posted offers, so A→B→A queued before they run opens A once, and an offer posted before a pause does not open after a later resume; the resume makes its own offer.
