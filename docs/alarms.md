# Alarms

A manual clock change onto a new local day still pays that day's wake reward once (S3-06). The claim key is `alarm:<local date>`. Moving from Monday to Tuesday can pay Tuesday. Moving back does not pay Monday a second time. The same key is shared with the manual wake quest, so the reward is still once per local day.

Dismissing while a snooze is pending counts as a dismiss when the alarm has already rung and the snooze count is 1, 2, or 3. That pays the same daily reward, once, and a second dismiss the same day does not pay again.

Inexact alarms use `setAndAllowWhileIdle`. They can ring late. On API 31 and newer an inexact alarm may not be allowed to start the foreground service, and then AsaLife posts a heads-up with Dismiss and Snooze instead of ringing in the foreground. The alarm list and the consent screen say that this mode can be late and can be notification-only.

Before the first unlock, the next trigger is kept in device-protected storage. Ringing and dismiss work from that copy. The reward and the Room write wait until `USER_UNLOCKED` or the next start after unlock, and they use the local date of the dismiss rather than the unlock instant.
