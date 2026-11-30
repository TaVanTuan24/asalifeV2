package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.util.AtomicFile
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.ASA_SNOOZE_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.ASA_WAKE_UP_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.alarm.asaSnoozeGreeting
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpCallName
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpGreeting
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpSchedule
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.time.TimeSnapshot
import io.github.tavantuan24.asalife.tts.ami.AmiEngines
import io.github.tavantuan24.asalife.tts.ami.C4FinalProcessor
import io.github.tavantuan24.asalife.tts.ami.amiInstalledDir
import io.github.tavantuan24.asalife.tts.ami.amiPlaybackChunk
import io.github.tavantuan24.asalife.tts.ami.amiSentences
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

internal class AsaWakeUpBriefing(context: Context) {
    private val app = context.applicationContext
    private val greetingDirectory = File(app.createDeviceProtectedStorageContext().filesDir, "asa-wake-up")
    // Schedule audio and forecast locations stay in credential-protected cache.
    private val cache get() = File(app.cacheDir, "asa-wake-up")
    private val weather get() = AlarmWeather(cache)
    private val preparation = Mutex()

    /** Renders tomorrow's clips; with [snoozeAt], only the greeting for that snoozed ring. */
    suspend fun prepare(container: AppContainer, alarmId: String, snoozeAt: Instant? = null): Unit = withContext(Dispatchers.IO) {
        preparation.withLock {
            if (!app.deviceUserUnlocked()) return@withLock
            val alarm = container.alarmRepository?.find(alarmId) ?: return@withLock
            // A one-time alarm is already off when its snooze is prepared.
            if ((snoozeAt == null && !alarm.enabled) || !alarm.asaWakeUp.enabled) return@withLock
            if (!File(amiInstalledDir(app), "READY").isFile) return@withLock
            val time = container.timeEnvironment.snapshot()
            val trigger = snoozeAt ?: NextTriggerCalculator.nextTrigger(
                alarm.hour, alarm.minute, alarm.weekdays, true, time.instant, time.zone,
            ) ?: return@withLock
            val date = trigger.toLocalDateTime(time.zone).date.toString()
            cache.listFiles()?.filter { entry ->
                entry.isDirectory && runCatching { LocalDate.parse(entry.name) < time.localDate }.getOrDefault(false)
            }?.forEach { it.deleteRecursively() }
            File(cache, "weather").listFiles()?.filter {
                it.lastModified() < time.instant.toEpochMilliseconds() - 14.days.inWholeMilliseconds
            }?.forEach { it.delete() }
            val keepEngineWarm = AmiEngines.isLoaded(app)
            try {
                val name = callName(container)
                safely {
                    val text = greetingText(trigger, time, name, snoozeAt != null)
                    render(personalFile(alarm, trigger, time, text), text)
                }
                if (snoozeAt != null) return@withLock
                safely { render(greetingFile(false), ASA_WAKE_UP_GENERIC) }
                safely { render(greetingFile(true), ASA_SNOOZE_GENERIC) }
                safely {
                    val text = scheduleText(container, alarm, time, trigger)
                    render(scheduleFile(alarm, time, date, text), text)
                }
                if (alarm.asaWakeUp.weatherCity.isBlank()) return@withLock
                safely { weather.refresh(alarm.asaWakeUp.weatherCity, time.instant, trigger) }
                safely {
                    weather.speech(alarm.asaWakeUp.weatherCity, time.instant, trigger)?.let { text ->
                        render(weatherFile(alarm, time, date, text), text)
                    }
                }
            } finally {
                if (!keepEngineWarm && AmiEngines.isLoaded(app)) AmiEngines.closeIfIdle()
            }
        }
    }

    /** The generic clip, readable before the first unlock; null until the Ami voice made it once. */
    suspend fun genericGreeting(snoozed: Boolean): File? = withContext(Dispatchers.IO) {
        greetingFile(snoozed).takeIf { it.isFile && it.length() > WAV_HEADER_SIZE }
    }

    /** The clip with the time (and name) for a ring at [ringAt], else the generic one. */
    suspend fun greeting(container: AppContainer?, alarmId: String, ringAt: Instant, snoozed: Boolean): File? =
        withContext(Dispatchers.IO) {
            val personal = if (container != null && app.deviceUserUnlocked()) safely {
                val alarm = container.alarmRepository?.find(alarmId) ?: return@safely null
                val time = container.timeEnvironment.snapshot()
                personalFile(alarm, ringAt, time, greetingText(ringAt, time, callName(container), snoozed))
            } else null
            personal?.takeIf { it.isFile && it.length() > WAV_HEADER_SIZE } ?: genericGreeting(snoozed)
        }

    suspend fun sections(container: AppContainer, alarmId: String): List<File> = withContext(Dispatchers.IO) {
        if (!app.deviceUserUnlocked()) return@withContext emptyList()
        val alarm = safely { container.alarmRepository?.find(alarmId) }
            ?.takeIf { it.asaWakeUp.enabled }
            ?: return@withContext emptyList()
        val time = container.timeEnvironment.snapshot()
        val date = time.localDate.toString()
        val schedule = safely {
            scheduleFile(alarm, time, date, scheduleText(container, alarm, time, time.instant))
        }
        val forecast = safely {
            weather.speech(alarm.asaWakeUp.weatherCity, time.instant, time.instant)?.let {
                weatherFile(alarm, time, date, it)
            }
        }
        listOfNotNull(schedule, forecast).filter { it.isFile && it.length() > WAV_HEADER_SIZE }
    }

    private suspend fun scheduleText(
        container: AppContainer,
        alarm: Alarm,
        time: TimeSnapshot,
        target: Instant,
    ): String {
        val rules = container.scheduleRepository.list(alarm.userId)
        return asaWakeUpSchedule(target.toLocalDateTime(time.zone).date, rules)
    }

    private fun greetingFile(resume: Boolean) = File(
        greetingDirectory,
        if (resume) "snooze-v2.wav" else "greeting-v2.wav",
    )

    private suspend fun callName(container: AppContainer): String? = safely {
        container.profileRepository.initialize().let { asaWakeUpCallName(it.displayName, it.nameProvided) }
    }

    private fun greetingText(at: Instant, time: TimeSnapshot, name: String?, snoozed: Boolean): String {
        val local = at.toLocalDateTime(time.zone)
        return if (snoozed) asaSnoozeGreeting(local.hour, local.minute, name)
        else asaWakeUpGreeting(local.hour, local.minute, local.date, name)
    }

    // The name and the time stay in credential-protected cache, like the schedule.
    private fun personalFile(alarm: Alarm, at: Instant, time: TimeSnapshot, text: String): File = File(
        File(cache, at.toLocalDateTime(time.zone).date.toString()),
        "${wakeUpCacheKey("greeting", alarm.userId, time.zone.id, text)}.wav",
    )

    private fun scheduleFile(alarm: Alarm, time: TimeSnapshot, date: String, text: String): File =
        File(File(cache, date), "${wakeUpCacheKey("schedule", alarm.userId, time.zone.id, text)}.wav")

    private fun weatherFile(alarm: Alarm, time: TimeSnapshot, date: String, text: String): File =
        File(File(cache, date), "${wakeUpCacheKey("weather", alarm.asaWakeUp.weatherCity, time.zone.id, text)}.wav")

    private suspend fun render(file: File, text: String) {
        if (file.isFile && file.length() > WAV_HEADER_SIZE) return
        val execution = currentCoroutineContext()
        val samples = amiSentences(text).map { sentence ->
            execution.ensureActive()
            val raw = AmiEngines.synthesize(app, sentence, cancelled = { !execution.isActive })
            execution.ensureActive()
            if (raw.isEmpty()) return
            amiPlaybackChunk(raw)
        }
        if (samples.isEmpty()) return
        file.parentFile?.mkdirs()
        AtomicFile(file).writeBytes(wave(samples))
    }

    private fun wave(chunks: List<FloatArray>): ByteArray {
        val dataSize = chunks.sumOf { it.size } * 2
        val rate = C4FinalProcessor.SAMPLE_RATE
        val audio = ByteBuffer.allocate(WAV_HEADER_SIZE + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        audio.put("RIFF".encodeToByteArray()).putInt(dataSize + 36)
        audio.put("WAVEfmt ".encodeToByteArray()).putInt(16)
        audio.putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        audio.put("data".encodeToByteArray()).putInt(dataSize)
        chunks.forEach { chunk ->
            chunk.forEach { sample -> audio.putShort((sample.coerceIn(-1f, 1f) * 32767).roundToInt().toShort()) }
        }
        return audio.array()
    }

    private companion object {
        const val WAV_HEADER_SIZE = 44
    }
}

/** Asa's talk that goes on after a stop, so the morning card can quiet it. */
internal object AsaBriefingNow {
    private val jobs = java.util.concurrent.ConcurrentHashMap.newKeySet<Job>()
    private val state = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = state.asStateFlow()

    fun track(job: Job) {
        jobs += job
        state.value = true
        job.invokeOnCompletion {
            jobs -= job
            state.value = jobs.isNotEmpty()
        }
    }

    fun hush() {
        jobs.toList().forEach { it.cancel() }
    }
}

internal fun wakeUpCacheKey(vararg values: String): String =
    MessageDigest.getInstance("SHA-256").digest(values.joinToString("\u0000").encodeToByteArray())
        .joinToString("") { "%02x".format(it) }

private suspend fun <T> safely(block: suspend () -> T): T? = try {
    block()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    null
} catch (_: LinkageError) {
    null
}
