package io.github.tavantuan24.asalife.fixtures

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Intent
import android.os.Bundle
import io.github.tavantuan24.asalife.alarm.AlarmEventReceiver
import java.util.concurrent.TimeUnit
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowBroadcastPendingResult
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

fun deliverAlarmBroadcast(app: TestAsaLifeApplication, action: String) {
    val receiver = AlarmEventReceiver()
    // Calling onReceive directly bypasses Android's creation of a pending result.
    val pending = ReflectionHelpers.callStaticMethod<BroadcastReceiver.PendingResult>(
        ShadowBroadcastPendingResult::class.java,
        "create",
        ClassParameter.from(Int::class.java, Activity.RESULT_OK),
        ClassParameter.from(String::class.java, null),
        ClassParameter.from(Bundle::class.java, null),
        ClassParameter.from(Boolean::class.java, true),
    )
    ReflectionHelpers.callInstanceMethod<Any?>(
        receiver,
        "setPendingResult",
        ClassParameter.from(BroadcastReceiver.PendingResult::class.java, pending),
    )
    receiver.onReceive(app, Intent(action))
    shadowOf(pending).future.get(10, TimeUnit.SECONDS)
    shadowOf(app.mainLooper).idle()
}
