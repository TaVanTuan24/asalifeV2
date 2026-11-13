package io.github.tavantuan24.asalife.tts.ami

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * C4 final chain at 48 kHz: DC removal, 70 Hz high-pass, shelves, de-esser,
 * -16 LUFS, and a 20 ms look-ahead true-peak limiter aimed at -1.2 dBTP.
 * Coefficients for the fixed-rate Butterworth sections match SciPy at 48 kHz.
 * Shelves use the RBJ cookbook. True-peak upsampling uses SciPy's default
 * Kaiser FIR (`firwin(81, 0.25, window=('kaiser', 5))`) scaled by 4.
 */
object C4FinalProcessor {
    const val SAMPLE_RATE = 48_000

    private val highPass = doubleArrayOf(
        0.99354174028193543, -1.9870834805638709, 0.99354174028193543,
        1.0, -1.9870417710103634, 0.98712519011737876,
    )
    private val bandPass = arrayOf(
        doubleArrayOf(
            0.039279232592149223, 0.078558465184298445, 0.039279232592149223,
            1.0, -0.75858658011534918, 0.69485459770946378,
        ),
        doubleArrayOf(1.0, -2.0, 1.0, 1.0, -1.2548684183007608, 0.7534306439916445),
    )

    fun process(samples: FloatArray, sampleRate: Int = SAMPLE_RATE, normalizePasses: Int = 8): FloatArray {
        require(sampleRate == SAMPLE_RATE) { "C4 final expects $SAMPLE_RATE Hz" }
        if (samples.isEmpty()) return FloatArray(0)
        var y = DoubleArray(samples.size) { samples[it].toDouble() }
        var mean = 0.0
        for (v in y) mean += v
        mean /= y.size
        for (i in y.indices) y[i] -= mean
        y = sos(highPass, y)
        y = sos(lowShelf(sampleRate.toDouble()), y)
        y = sos(highShelf(sampleRate.toDouble()), y)
        y = deEss(y, sampleRate.toDouble())
        return normalize(y, sampleRate.toDouble(), normalizePasses.coerceAtLeast(1))
    }

    private fun lowShelf(sr: Double) = rbjShelf(sr, 140.0, -1.5, 0.707, high = false)
    private fun highShelf(sr: Double) = rbjShelf(sr, 10_000.0, -2.5, 0.707, high = true)

    private fun rbjShelf(sr: Double, freq: Double, gainDb: Double, q: Double, high: Boolean): DoubleArray {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val cosw = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val two = 2.0 * sqrt(a) * alpha
        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double
        if (high) {
            b0 = a * ((a + 1) + (a - 1) * cosw + two)
            b1 = -2 * a * ((a - 1) + (a + 1) * cosw)
            b2 = a * ((a + 1) + (a - 1) * cosw - two)
            a0 = (a + 1) - (a - 1) * cosw + two
            a1 = 2 * ((a - 1) - (a + 1) * cosw)
            a2 = (a + 1) - (a - 1) * cosw - two
        } else {
            b0 = a * ((a + 1) - (a - 1) * cosw + two)
            b1 = 2 * a * ((a - 1) - (a + 1) * cosw)
            b2 = a * ((a + 1) - (a - 1) * cosw - two)
            a0 = (a + 1) + (a - 1) * cosw + two
            a1 = -2 * ((a - 1) + (a + 1) * cosw)
            a2 = (a + 1) + (a - 1) * cosw - two
        }
        return doubleArrayOf(b0 / a0, b1 / a0, b2 / a0, 1.0, a1 / a0, a2 / a0)
    }

    private fun sos(section: DoubleArray, input: DoubleArray): DoubleArray = sos(arrayOf(section), input)

    private fun sos(sections: Array<DoubleArray>, input: DoubleArray): DoubleArray {
        var y = input
        for (section in sections) {
            val a0 = section[3]
            val b0 = section[0] / a0
            val b1 = section[1] / a0
            val b2 = section[2] / a0
            val a1 = section[4] / a0
            val a2 = section[5] / a0
            val out = DoubleArray(y.size)
            var z1 = 0.0
            var z2 = 0.0
            for (i in y.indices) {
                val xi = y[i]
                val yi = b0 * xi + z1
                z1 = b1 * xi - a1 * yi + z2
                z2 = b2 * xi - a2 * yi
                out[i] = yi
            }
            y = out
        }
        return y
    }

    private fun deEss(y: DoubleArray, sr: Double): DoubleArray {
        val sib = sos(bandPass, y)
        val sibEnv = envelope(abs(sib), sr, 3.0, 40.0)
        val wide = envelope(abs(y), sr, 3.0, 40.0)
        val absThr = 10.0.pow(-32.0 / 20.0)
        val out = DoubleArray(y.size)
        for (i in y.indices) {
            val rel = 0.45 * wide[i] + 1e-12
            val thr = max(absThr, rel)
            val over = sibEnv[i] / thr
            val gr = (20.0 * log10(max(over, 1.0))).coerceIn(0.0, 3.0)
            val g = 10.0.pow(-gr / 20.0)
            out[i] = y[i] - sib[i] + sib[i] * g
        }
        return out
    }

    private fun abs(x: DoubleArray) = DoubleArray(x.size) { abs(x[it]) }

    private fun envelope(x: DoubleArray, sr: Double, attackMs: Double, releaseMs: Double): DoubleArray {
        val atk = exp(-1.0 / (sr * attackMs / 1000.0))
        val rel = exp(-1.0 / (sr * releaseMs / 1000.0))
        val env = DoubleArray(x.size)
        var state = 0.0
        for (i in x.indices) {
            val coef = if (x[i] > state) atk else rel
            state = coef * state + (1.0 - coef) * x[i]
            env[i] = state
        }
        return env
    }

    private fun normalize(y: DoubleArray, sr: Double, passes: Int = 8): FloatArray {
        var loud = integratedLufs(y, sr)
        if (!loud.isFinite()) {
            var energy = 0.0
            for (v in y) energy += v * v
            val rms = sqrt(energy / y.size + 1e-18)
            loud = 20.0 * log10(rms + 1e-12) - 0.7
        }
        var gain = -16.0 - loud
        var best = FloatArray(y.size)
        repeat(passes) {
            val scaled = DoubleArray(y.size) { y[it] * 10.0.pow(gain / 20.0) }
            var ceil = -1.2
            var limited = limit(scaled, sr, ceil, 20.0)
            while (true) {
                val pcm = quantize(limited)
                if (truePeakDb(pcm, sr) <= -1.0) break
                ceil -= 0.1
                if (ceil < -3.0) break
                limited = limit(scaled, sr, ceil, 20.0)
            }
            val pcm = quantize(limited)
            val measured = integratedLufs(DoubleArray(pcm.size) { pcm[it].toDouble() }, sr)
            val next = if (measured.isFinite()) measured else loud + gain
            best = pcm
            if (abs(next - (-16.0)) <= 0.05) return pcm
            gain += -16.0 - next
        }
        return best
    }

    private fun quantize(y: DoubleArray): FloatArray {
        val out = FloatArray(y.size)
        for (i in y.indices) {
            val rounded = round(y[i] * 32767.0).coerceIn(-32768.0, 32767.0)
            out[i] = (rounded / 32768.0).toFloat()
        }
        return out
    }

    private fun limit(y: DoubleArray, sr: Double, ceilDb: Double, winMs: Double): DoubleArray {
        val ceiling = 10.0.pow(ceilDb / 20.0)
        val env = truePeakEnvelope(y)
        var minReq = 1.0
        val req = DoubleArray(y.size) {
            val value = min(1.0, ceiling / max(env[it], 1e-9))
            if (value < minReq) minReq = value
            value
        }
        if (minReq >= 1.0) return y
        val window = (sr * winMs / 1000.0).toInt()
        val gained = minimumNearest(req, window * 2 + 1)
        val smoothed = uniformNearest(gained, window + 1)
        return DoubleArray(y.size) { y[it] * min(smoothed[it], 1.0) }
    }

    private fun truePeakDb(y: FloatArray, sr: Double): Double {
        val up = resample4(DoubleArray(y.size) { y[it].toDouble() })
        var peak = 0.0
        for (v in up) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        return 20.0 * log10(peak + 1e-12)
    }

    private fun truePeakEnvelope(y: DoubleArray): DoubleArray {
        val up = resample4(y)
        val env = DoubleArray(y.size)
        val usable = min(up.size, y.size * 4)
        for (i in env.indices) {
            var peak = 0.0
            val base = i * 4
            if (base >= usable) break
            val end = min(base + 4, usable)
            for (k in base until end) {
                val a = abs(up[k])
                if (a > peak) peak = a
            }
            env[i] = peak
        }
        return env
    }

    private fun resample4(y: DoubleArray): DoubleArray {
        if (y.isEmpty()) return DoubleArray(0)
        val h = resampleH
        val full = DoubleArray((y.size - 1) * 4 + h.size)
        for (i in y.indices) {
            val base = i * 4
            val sample = y[i]
            val end = min(h.size, full.size - base)
            for (k in 0 until end) full[base + k] += sample * h[k]
        }
        val remove = 41
        val count = y.size * 4
        return DoubleArray(count) { index -> full.getOrElse(remove + index) { 0.0 } }
    }

    private fun minimumNearest(x: DoubleArray, size: Int): DoubleArray {
        val radius = size / 2
        val out = DoubleArray(x.size)
        for (i in x.indices) {
            var value = x[i]
            val start = i - radius
            val end = i + radius
            for (k in start..end) {
                val index = when {
                    k < 0 -> 0
                    k >= x.size -> x.size - 1
                    else -> k
                }
                if (x[index] < value) value = x[index]
            }
            out[i] = value
        }
        return out
    }

    private fun uniformNearest(x: DoubleArray, size: Int): DoubleArray {
        val radius = size / 2
        val out = DoubleArray(x.size)
        for (i in x.indices) {
            var sum = 0.0
            for (k in (i - radius)..(i + radius)) {
                val index = when {
                    k < 0 -> 0
                    k >= x.size -> x.size - 1
                    else -> k
                }
                sum += x[index]
            }
            out[i] = sum / size
        }
        return out
    }

    private fun integratedLufs(y: DoubleArray, sr: Double): Double {
        if (y.isEmpty()) return Double.NEGATIVE_INFINITY
        val weighted = kWeight(y, sr)
        val block = 0.4
        val step = 0.25
        val seconds = y.size / sr
        val blocks = round(((seconds - block) / (block * step)) + 1.0).toInt()
        if (blocks <= 0) return Double.NEGATIVE_INFINITY
        val power = DoubleArray(blocks)
        for (j in 0 until blocks) {
            val start = (block * (j * step) * sr).toInt()
            val end = (block * (j * step + 1.0) * sr).toInt().coerceAtMost(weighted.size)
            var sum = 0.0
            for (i in start until end) sum += weighted[i] * weighted[i]
            power[j] = sum / (block * sr)
        }
        val loud = DoubleArray(blocks) { -0.691 + 10.0 * log10(power[it] + 1e-30) }
        var count = 0
        var sum = 0.0
        for (j in loud.indices) {
            if (loud[j] >= -70.0) {
                sum += power[j]
                count += 1
            }
        }
        if (count == 0) return Double.NEGATIVE_INFINITY
        val relative = -0.691 + 10.0 * log10(sum / count) - 10.0
        count = 0
        sum = 0.0
        for (j in loud.indices) {
            if (loud[j] > relative && loud[j] > -70.0) {
                sum += power[j]
                count += 1
            }
        }
        if (count == 0) return Double.NEGATIVE_INFINITY
        return -0.691 + 10.0 * log10(sum / count)
    }

    private fun kWeight(y: DoubleArray, sr: Double): DoubleArray {
        val shelf = biquad(4.0, 1.0 / sqrt(2.0), 1500.0, sr, highShelf = true)
        val high = biquad(0.0, 0.5, 38.0, sr, highShelf = false)
        return lfilter(high, lfilter(shelf, y))
    }

    private fun biquad(gainDb: Double, q: Double, freq: Double, sr: Double, highShelf: Boolean): DoubleArray {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sr
        val cosw = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        if (!highShelf) {
            val b0 = (1 + cosw) / 2
            val b1 = -(1 + cosw)
            val b2 = (1 + cosw) / 2
            val a0 = 1 + alpha
            return doubleArrayOf(b0 / a0, b1 / a0, b2 / a0, 1.0, -2 * cosw / a0, (1 - alpha) / a0)
        }
        val two = 2 * sqrt(a) * alpha
        val b0 = a * ((a + 1) + (a - 1) * cosw + two)
        val b1 = -2 * a * ((a - 1) + (a + 1) * cosw)
        val b2 = a * ((a + 1) + (a - 1) * cosw - two)
        val a0 = (a + 1) - (a - 1) * cosw + two
        val a1 = 2 * ((a - 1) - (a + 1) * cosw)
        val a2 = (a + 1) - (a - 1) * cosw - two
        return doubleArrayOf(b0 / a0, b1 / a0, b2 / a0, 1.0, a1 / a0, a2 / a0)
    }

    private fun lfilter(ba: DoubleArray, x: DoubleArray): DoubleArray {
        val b0 = ba[0]
        val b1 = ba[1]
        val b2 = ba[2]
        val a1 = ba[4]
        val a2 = ba[5]
        val out = DoubleArray(x.size)
        var z1 = 0.0
        var z2 = 0.0
        for (i in x.indices) {
            val xi = x[i]
            val yi = b0 * xi + z1
            z1 = b1 * xi - a1 * yi + z2
            z2 = b2 * xi - a2 * yi
            out[i] = yi
        }
        return out
    }

    private val FIR_TAPS = doubleArrayOf(
        -3.5799115519692397e-19, -0.0002826493947961155, -0.00052579196542946907, -0.00047541698372319285,
        9.2726027350597422e-19, 0.00073162852724047199, 0.0012546327308679554, 0.0010630797667137766,
        -1.7472805760904004e-18, -0.0014830129609459291, -0.0024477084927997236, -0.0020065313653163737,
        2.8035592572493556e-18, 0.002651272519201363, 0.0042787887572440291, 0.0034384897676579384,
        -4.0459880955907583e-18, -0.0043947913127893616, -0.0069958192527395293, -0.0055549713919249401,
        5.3912076618757558e-18, 0.0069667290898802201, 0.011012871024959067, 0.0086988136875902813,
        -6.7306397836470481e-18, -0.010855771610528713, -0.017172133746420345, -0.01360637276719563,
        7.9432457364957966e-18, 0.017243084699543745, 0.027647432518231367, 0.022320837133011542,
        -8.9111641394119549e-18, -0.030033587538636729, -0.050471105705763838, -0.043494435742885133,
        9.5357833560552989e-18, 0.074135704901093794, 0.15836902171996836, 0.22490814275255214,
        0.25015914127227801, 0.22490814275255214, 0.15836902171996836, 0.074135704901093794,
        9.5357833560552989e-18, -0.043494435742885133, -0.050471105705763838, -0.030033587538636729,
        -8.9111641394119549e-18, 0.022320837133011542, 0.027647432518231367, 0.017243084699543745,
        7.9432457364957966e-18, -0.01360637276719563, -0.017172133746420345, -0.010855771610528713,
        -6.7306397836470481e-18, 0.0086988136875902813, 0.011012871024959067, 0.0069667290898802201,
        5.3912076618757558e-18, -0.0055549713919249401, -0.0069958192527395293, -0.0043947913127893616,
        -4.0459880955907583e-18, 0.0034384897676579384, 0.0042787887572440291, 0.002651272519201363,
        2.8035592572493556e-18, -0.0020065313653163737, -0.0024477084927997236, -0.0014830129609459291,
        -1.7472805760904004e-18, 0.0010630797667137766, 0.0012546327308679554, 0.00073162852724047199,
        9.2726027350597422e-19, -0.00047541698372319285, -0.00052579196542946907, -0.0002826493947961155,
        -3.5799115519692397e-19,
    )

    private val resampleH: DoubleArray = DoubleArray(FIR_TAPS.size + 1).also { taps ->
        for (index in FIR_TAPS.indices) taps[index + 1] = FIR_TAPS[index] * 4.0
    }
}
