package io.github.tavantuan24.asalife.tts.ami

import android.content.Context
import io.github.tavantuan24.asalife.feature.settings.AmiVoiceQuality
import java.io.File
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Install root of the "Ami nhanh" int8 pack (kept from the debug int8 test so it is not re-downloaded). */
const val AMI_FAST_DIR = "ami-voice-int8"
internal val AMI_FAST_LEGACY_VERSIONS = setOf("app_offline_pack_int8_test")
/**
 * Pack the engine loads: the fast pack when the user chose it and it is
 * installed, otherwise v1. Choosing fast before it is downloaded keeps the
 * natural voice instead of dropping to the system voice.
 */
fun amiInstalledDir(context: Context): File {
    val app = context.applicationContext
    val prefs = app.getSharedPreferences("ami_voice", Context.MODE_PRIVATE)
    val fast = File(File(app.filesDir, AMI_FAST_DIR), "installed")
    if (amiQualityFrom(prefs) == AmiVoiceQuality.FAST && File(fast, "READY").isFile) return fast
    return File(File(app.filesDir, "ami-voice"), "installed")
}
object AmiEngines {
    /** Every run, warmup, close and pack swap goes through this gate (see [ExclusiveEngine]). */
    private val gate = ExclusiveEngine<String, OnnxAmiEngine>(
        open = { path -> openEngine(File(path)) },
        closeEngine = { it.close() },
    )

    @Volatile private var appContext: Context? = null

    fun synthesize(
        context: Context,
        text: String,
        cancelled: () -> Boolean,
        onPcm: ((FloatArray) -> Unit)? = null,
        timing: AmiStageTiming? = null,
        random: Random? = null,
    ): FloatArray {
        appContext = context.applicationContext
        return gate.run(amiInstalledDir(context).absolutePath) { engine ->
            engine.synthesize(text, cancelled, random = random ?: Random.Default, onPcm = onPcm, timing = timing)
        }
    }

    /**
     * Opens and warms the selected pack. Waits while a reply is being spoken
     * (never runs beside it), skips when already warm, and never throws: a
     * failed warmup just means the first reply warms up instead.
     */
    fun preload(context: Context) {
        val dir = amiInstalledDir(context)
        if (!File(dir, "READY").isFile) return
        appContext = context.applicationContext
        gate.runUnlessClosing(dir.absolutePath) { engine ->
            if (!engine.isWarm) engine.warmup()
        }
    }

    /** True when sessions for the currently selected pack are already open. */
    fun isLoaded(context: Context): Boolean = gate.isOpen(amiInstalledDir(context).absolutePath)

    fun closeIfIdle() = gate.closeIfIdle()

    fun close() = gate.close()

    private fun openEngine(dir: File): OnnxAmiEngine {
        val context = appContext ?: throw IllegalStateException("no context")
        val stored = context.getSharedPreferences("ami_voice", Context.MODE_PRIVATE).getString("ort_provider", null)
        val provider = if (stored == "cpu" || stored == "nnapi" || stored == "xnnpack") stored else "xnnpack"
        return OnnxAmiEngine.load(context, dir, provider)
    }
}
/** Typical length: about 3.3 frames per syllable, padded so gating stays safe. */
internal fun estimatedFrames(phonemes: String): Int {
    val syllables = syllableCount(phonemes)
    return max(1, ceil(3.6 * syllables).toInt() + 2)
}
private fun syllableCount(phonemes: String): Int {
    val stripped = Regex("<\\|emotion_\\d+\\|>|</?en>").replace(phonemes, "")
    val vowels = "aeiouyæɐɑɒɔəɘɛɜɤɯɵøœʉʊʌɪɨ"
    var syllables = 0
    for (token in stripped.split(' ')) {
        if (token.isBlank()) continue
        var groups = 0
        var inVowel = false
        var consonant = true
        for (ch in token) {
            if (ch in vowels) {
                if (!inVowel && consonant) groups += 1
                inVowel = true
                consonant = false
            } else if (ch !in "ːˈˌ" && !ch.isDigit()) {
                inVowel = false
                consonant = true
            }
        }
        syllables += if (groups == 0) 1 else groups
    }
    return max(1, syllables)
}
internal fun maxFrames(phonemes: String): Int {
    val stripped = Regex("<\\|emotion_\\d+\\|>|</?en>").replace(phonemes, "")
    val cap = 24 + ceil(2.0 * stripped.length).toInt()
    val vowels = "aeiouyæɐɑɒɔəɘɛɜɤɯɵøœʉʊʌɪɨ"
    var syllables = 0
    for (token in stripped.split(' ')) {
        if (token.isBlank()) continue
        var groups = 0
        var inVowel = false
        var consonant = true
        for (ch in token) {
            if (ch in vowels) {
                if (!inVowel && consonant) groups += 1
                inVowel = true
                consonant = false
            } else if (ch !in "ːˈˌ" && !ch.isDigit()) {
                inVowel = false
                consonant = true
            }
        }
        syllables += if (groups == 0) 1 else groups
    }
    syllables = max(1, syllables)
    val limited = if (!phonemes.contains("<|emotion_") && syllables <= 4 && stripped.length <= 24 * syllables) {
        min(cap, 13 + 5 * (syllables - 1))
    } else {
        cap
    }
    return max(1, min(300, limited))
}
internal class CodecStreamSpec(
    val inputs: List<Entry>,
    val links: List<Pair<String, String>>,
) {
    class Entry(val name: String, val shape: LongArray, val isFloat: Boolean, val fill: Int)

    companion object {
        fun read(json: String): CodecStreamSpec {
            val root = Json.parseToJsonElement(json).jsonObject
            val spec = root.getValue("streaming_decode").jsonObject
            val inputs = ArrayList<Entry>()
            val links = ArrayList<Pair<String, String>>()
            fun shape(value: kotlinx.serialization.json.JsonElement): LongArray =
                value.jsonArray.map { it.jsonPrimitive.long }.toLongArray()
            for (element in spec.getValue("transformer_offsets").jsonArray) {
                val item = element.jsonObject
                val name = item.getValue("input_name").jsonPrimitive.content
                inputs += Entry(name, shape(item.getValue("shape")), isFloat = false, fill = 0)
                links += name to item.getValue("output_name").jsonPrimitive.content
            }
            for (element in spec.getValue("attention_caches").jsonArray) {
                val item = element.jsonObject
                fun name(key: String) = item.getValue(key).jsonPrimitive.content
                inputs += Entry(name("offset_input_name"), shape(item.getValue("offset_shape")), isFloat = false, fill = 0)
                inputs += Entry(name("cached_keys_input_name"), shape(item.getValue("cache_shape")), isFloat = true, fill = 0)
                inputs += Entry(name("cached_values_input_name"), shape(item.getValue("cache_shape")), isFloat = true, fill = 0)
                inputs += Entry(name("cached_positions_input_name"), shape(item.getValue("positions_shape")), isFloat = false, fill = -1)
                links += name("offset_input_name") to name("offset_output_name")
                links += name("cached_keys_input_name") to name("cached_keys_output_name")
                links += name("cached_values_input_name") to name("cached_values_output_name")
                links += name("cached_positions_input_name") to name("cached_positions_output_name")
            }
            require(inputs.isNotEmpty()) { "streaming_decode has no state" }
            return CodecStreamSpec(inputs, links)
        }
    }
}
