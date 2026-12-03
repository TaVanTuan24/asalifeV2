package io.github.tavantuan24.asalife.alarm

import android.content.Context
import android.util.AtomicFile
import io.github.tavantuan24.asalife.app.AppContainer
import io.github.tavantuan24.asalife.domain.alarm.ASA_NAP_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.ASA_REMIND_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.ASA_REMIND_SNOOZE_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.ASA_SNOOZE_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.ASA_WAKE_UP_GENERIC
import io.github.tavantuan24.asalife.domain.alarm.AsaRingKind
import io.github.tavantuan24.asalife.domain.alarm.NextTriggerCalculator
import io.github.tavantuan24.asalife.domain.alarm.asaNapSpeech
import io.github.tavantuan24.asalife.domain.alarm.asaReminderSpeech
import io.github.tavantuan24.asalife.domain.alarm.asaRingMoment
import io.github.tavantuan24.asalife.domain.alarm.asaSnoozeGreeting
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpCallName
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpGreeting
import io.github.tavantuan24.asalife.domain.alarm.asaWakeUpSchedule
import io.github.tavantuan24.asalife.domain.model.Alarm
import io.github.tavantuan24.asalife.domain.schedule.ScheduleInterval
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
import kotlin.math.abs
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
                val rules = safely { container.scheduleRepository.list(alarm.userId) }.orEmpty()
                // A snooze keeps the kind its ring used; a new ring reads the schedule at its own time.
                val kind = if (snoozeAt != null) storedKind(alarmId, null)
                else kindAt(alarm, trigger, time, rules).also { saveKind(alarmId, trigger, it) }
                val name = callName(container)
                safely {
                    val text = greetingText(alarm, trigger, time, name, snoozeAt != null, kind, rules)
                    render(personalFile(alarm, trigger, time, text), text)
                }
                if (snoozeAt != null) return@withLock
                // The plain wake-up clip comes first: the ring takes it as the sign that the Ami voice is ready.
                safely { render(greetingFile(AsaRingKind.WAKE, false), ASA_WAKE_UP_GENERIC) }
                safely { render(greetingFile(AsaRingKind.WAKE, true), ASA_SNOOZE_GENERIC) }
                when (kind) {
                    AsaRingKind.WAKE -> Unit
                    AsaRingKind.NAP -> safely { render(greetingFile(kind, false), ASA_NAP_GENERIC) }
                    AsaRingKind.REMIND -> {
                        safely { render(greetingFile(kind, false), ASA_REMIND_GENERIC) }
                        safely { render(greetingFile(kind, true), ASA_REMIND_SNOOZE_GENERIC) }
                    }
                }
                // Only a wake-up reads the day and the weather.
                if (kind != AsaRingKind.WAKE) return@withLock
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
    suspend fun genericGreeting(snoozed: Boolean, kind: AsaRingKind = AsaRingKind.WAKE): File? = withContext(Dispatchers.IO) {
        greetingFile(kind, snoozed).takeIf { it.isFile && it.length() > WAV_HEADER_SIZE }
    }

    /**
     * How the ring at [scheduledAt] talks. Unlocked, the schedule decides and the answer is kept in
     * device-protected storage, so a ring before the first unlock still knows it.
     */
    suspend fun ringKind(container: AppContainer?, alarmId: String, scheduledAt: Instant): AsaRingKind =
        withContext(Dispatchers.IO) {
            val live = if (container != null && app.deviceUserUnlocked()) safely {
                val alarm = container.alarmRepository?.find(alarmId) ?: return@safely null
                val time = container.timeEnvironment.snapshot()
                kindAt(alarm, scheduledAt, time, container.scheduleRepository.list(alarm.userId))
            } else null
            live?.also { saveKind(alarmId, scheduledAt, it) } ?: storedKind(alarmId, scheduledAt)
        }

    /** The clip with the time (and name) for a ring at [ringAt], else the generic one. */
    suspend fun greeting(
        container: AppContainer?,
        alarmId: String,
        ringAt: Instant,
        snoozed: Boolean,
        kind: AsaRingKind = AsaRingKind.WAKE,
    ): File? = withContext(Dispatchers.IO) {
        val personal = if (container != null && app.deviceUserUnlocked()) safely {
            val alarm = container.alarmRepository?.find(alarmId) ?: return@safely null
            val time = container.timeEnvironment.snapshot()
            val rules = if (kind == AsaRingKind.WAKE) emptyList() else container.scheduleRepository.list(alarm.userId)
            personalFile(alarm, ringAt, time, greetingText(alarm, ringAt, time, callName(container), snoozed, kind, rules))
        } else null
        personal?.takeIf { it.isFile && it.length() > WAV_HEADER_SIZE } ?: genericGreeting(snoozed, kind)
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

    private fun greetingFile(kind: AsaRingKind, resume: Boolean) = File(
        greetingDirectory,
        when {
            kind == AsaRingKind.REMIND -> if (resume) "remind-snooze-v2.wav" else "remind-v2.wav"
            kind == AsaRingKind.NAP && !resume -> "nap-v2.wav"
            resume -> "snooze-v3.wav"
            else -> "greeting-v3.wav"
        },
    )

    private fun kindAt(alarm: Alarm, at: Instant, time: TimeSnapshot, rules: List<ScheduleInterval>): AsaRingKind {
        val local = at.toLocalDateTime(time.zone)
        return asaRingMoment(local.date, local.hour * 60 + local.minute, rules).kind
    }

    // Only the kind is kept before unlock, never the schedule. shortcut: one tiny file per alarm stays after the alarm is deleted.
    private fun kindFile(alarmId: String) = File(greetingDirectory, "kind-${wakeUpCacheKey(alarmId).take(16)}")

    private fun saveKind(alarmId: String, at: Instant, kind: AsaRingKind) {
        runCatching {
            greetingDirectory.mkdirs()
            AtomicFile(kindFile(alarmId)).writeBytes("${at.toEpochMilliseconds()} ${kind.name}".encodeToByteArray())
        }
    }

    /** The kept kind for the ring at [at] (any ring when null); a wake-up when nothing matches. */
    private fun storedKind(alarmId: String, at: Instant?): AsaRingKind = runCatching {
        val (millis, name) = AtomicFile(kindFile(alarmId)).readFully().decodeToString().split(' ', limit = 2)
        if (at != null && millis.toLong() != at.toEpochMilliseconds()) null else AsaRingKind.valueOf(name.trim())
    }.getOrNull() ?: AsaRingKind.WAKE

    private suspend fun callName(container: AppContainer): String? = safely {
        container.profileRepository.initialize().let { asaWakeUpCallName(it.displayName, it.nameProvided) }
    }

    private fun greetingText(
        alarm: Alarm,
        at: Instant,
        time: TimeSnapshot,
        name: String?,
        snoozed: Boolean,
        kind: AsaRingKind,
        rules: List<ScheduleInterval>,
    ): String {
        val local = at.toLocalDateTime(time.zone)
        val moment by lazy { asaRingMoment(local.date, local.hour * 60 + local.minute, rules) }
        return when (kind) {
            AsaRingKind.REMIND -> asaReminderSpeech(alarm.label, local.hour, local.minute, name, moment, snoozed)
            AsaRingKind.NAP -> asaNapSpeech(local.hour, local.minute, name, moment, snoozed)
            AsaRingKind.WAKE -> if (snoozed) asaSnoozeGreeting(local.hour, local.minute, name)
            else asaWakeUpGreeting(local.hour, local.minute, local.date, name)
        }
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
        val sentences = amiSentences(text, streaming = false)
        val samples = sentences.map { sentence ->
            execution.ensureActive()
            val raw = AmiEngines.synthesize(app, sentence, cancelled = { !execution.isActive })
            execution.ensureActive()
            if (raw.isEmpty()) return
            amiPlaybackChunk(trimSpeechSilence(raw), pad = false)
        }
        if (samples.isEmpty()) return
        file.parentFile?.mkdirs()
        AtomicFile(file).writeBytes(wave(withPauses(samples, sentences)))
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

    /** Rings that are reminders, by alarm: after their stop no morning card shows. */
    private val reminders = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun ringingAs(alarmId: String, scheduledAt: Long, kind: AsaRingKind) {
        if (kind == AsaRingKind.REMIND) reminders[alarmId] = scheduledAt else reminders.remove(alarmId)
    }

    fun isReminder(alarmId: String, scheduledAt: Long): Boolean = reminders[alarmId] == scheduledAt
}

/**
 * The voice model pads every piece with silence; joined as is, a short call like "Tuấn ơi" is followed by
 * half a second of dead air. Keeps the voice plus a short lead-in and tail.
 */
internal fun trimSpeechSilence(samples: FloatArray, sampleRate: Int = C4FinalProcessor.SAMPLE_RATE): FloatArray {
    val peak = samples.maxOfOrNull { abs(it) } ?: return samples
    if (peak <= 0f) return samples
    val floor = peak * 0.02f
    val first = samples.indexOfFirst { abs(it) > floor }
    val last = samples.indexOfLast { abs(it) > floor }
    val start = (first - sampleRate / 50).coerceAtLeast(0)
    val end = (last + sampleRate * 6 / 100).coerceAtMost(samples.lastIndex)
    return samples.copyOfRange(start, end + 1)
}

/** A breath after a comma, a fuller pause after a sentence, nothing after the last one. */
internal fun withPauses(
    chunks: List<FloatArray>,
    sentences: List<String>,
    sampleRate: Int = C4FinalProcessor.SAMPLE_RATE,
): List<FloatArray> = chunks.flatMapIndexed { index, chunk ->
    if (index == chunks.lastIndex) return@flatMapIndexed listOf(chunk)
    val comma = sentences.getOrNull(index)?.trimEnd()?.lastOrNull() in setOf(',', ';', ':')
    listOf(chunk, FloatArray(sampleRate * (if (comma) 15 else 32) / 100))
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
