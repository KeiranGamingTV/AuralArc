package com.keiranhaas.auralarc.analysis

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

class ChannelStat(
    val peakDb: Double,
    val rmsDb: Double,
    val crestDb: Double,
    val dynamicRange: Int?
)

class AudioAnalysisResult(
    val values: Map<String, String>,
    val channelStats: List<ChannelStat>
) {
    fun text(key: String): String? = values[key]

    fun num(key: String): Double? = values[key]?.toDoubleOrNull()

    fun int(key: String): Int? = values[key]?.toIntOrNull()

    fun long(key: String): Long? = values[key]?.toLongOrNull()

    val sampleRate: Int get() = int("sampleRate") ?: 0
    val channels: Int get() = int("channels") ?: 0
    val frames: Long get() = long("frames") ?: 0L

    fun serialize(): String {
        val parts = ArrayList<String>()

        parts += "v=2"

        for ((k, v) in values) {
            parts += "$k=$v"
        }

        parts += "cs=" + channelStats.joinToString("/") {
            "${it.peakDb},${it.rmsDb},${it.crestDb},${it.dynamicRange ?: "-"}"
        }

        return parts.joinToString(";")
    }

    companion object {
        fun parse(text: String): AudioAnalysisResult? {
            return try {
                val map = LinkedHashMap<String, String>()
                var stats = emptyList<ChannelStat>()

                for (part in text.split(";")) {
                    val i = part.indexOf('=')

                    if (i <= 0) continue

                    val k = part.substring(0, i)
                    val v = part.substring(i + 1)

                    if (k == "cs") {
                        stats = if (v.isEmpty()) {
                            emptyList()
                        } else {
                            v.split("/").map {
                                val f = it.split(",")

                                ChannelStat(
                                    f[0].toDouble(),
                                    f[1].toDouble(),
                                    f[2].toDouble(),
                                    f[3].toIntOrNull()
                                )
                            }
                        }
                    } else {
                        map[k] = v
                    }
                }

                if (map["v"] != "2") {
                    null
                } else {
                    map.remove("v")
                    AudioAnalysisResult(map, stats)
                }
            } catch (_: Exception) {
                null
            }
        }
    }
}

private class Biquad(
    val b0: Double,
    val b1: Double,
    val b2: Double,
    val a1: Double,
    val a2: Double
) {
    private var z1 = 0.0
    private var z2 = 0.0

    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }
}

private fun kWeightingStages(fs: Double): Pair<Biquad, Biquad> {
    val g = 3.999843853973347
    val q1 = 0.7071752369554196
    val f1 = 1681.974450955533

    val k1 = tan(PI * f1 / fs)
    val vh = 10.0.pow(g / 20.0)
    val vb = vh.pow(0.4996667741545416)
    val a0 = 1.0 + k1 / q1 + k1 * k1

    val shelf = Biquad(
        (vh + vb * k1 / q1 + k1 * k1) / a0,
        2.0 * (k1 * k1 - vh) / a0,
        (vh - vb * k1 / q1 + k1 * k1) / a0,
        2.0 * (k1 * k1 - 1.0) / a0,
        (1.0 - k1 / q1 + k1 * k1) / a0
    )

    val q2 = 0.5003270373238773
    val f2 = 38.13547087602444
    val k2 = tan(PI * f2 / fs)
    val c0 = 1.0 + k2 / q2 + k2 * k2

    val high = Biquad(
        1.0,
        -2.0,
        1.0,
        2.0 * (k2 * k2 - 1.0) / c0,
        (1.0 - k2 / q2 + k2 * k2) / c0
    )

    return shelf to high
}

class AudioAnalyzer(
    private val sampleRate: Int,
    private val channels: Int
) {
    private val ch = max(1, channels)
    private val fs = sampleRate.toDouble()

    private val shelves = Array(ch) { kWeightingStages(fs).first }
    private val highs = Array(ch) { kWeightingStages(fs).second }

    private val weights = DoubleArray(ch) { index ->
        if (ch == 6) doubleArrayOf(1.0, 1.0, 1.0, 0.0, 1.41, 1.41)[index] else 1.0
    }

    private val hopLen = max(1, sampleRate / 10)
    private var hopCount = 0
    private var hopSum = 0.0
    private var hopEnergies = DoubleArray(1024)
    private var hopTotal = 0

    private val drBlockLen = max(1, sampleRate * 3)
    private var drCount = 0
    private val drPeak = DoubleArray(ch)
    private val drSq = DoubleArray(ch)
    private val drPeaks = Array(ch) { ArrayList<Double>() }
    private val drRms = Array(ch) { ArrayList<Double>() }

    private var peak = 0.0
    private var peakFrame = 0L
    private var sumSq = 0.0
    private var frames = 0L
    private val chPeak = DoubleArray(ch)
    private val chSq = DoubleArray(ch)
    private val chSum = DoubleArray(ch)

    private var sumLR = 0.0
    private var sumSide = 0.0
    private var sumMid = 0.0

    private val runLen = IntArray(ch)
    private var clippedRuns = 0
    private var clippedSamples = 0L

    private val tpTaps = 12
    private val tpCoef = Array(3) { phase ->
        val f = (phase + 1) / 4.0
        val c = DoubleArray(tpTaps) { idx ->
            val j = idx - 5
            val t = j - f
            val sinc = if (abs(t) < 1e-9) 1.0 else sin(PI * t) / (PI * t)
            sinc * (0.5 + 0.5 * cos(PI * t / 6.0))
        }
        val total = c.sum()
        DoubleArray(tpTaps) { c[it] / total }
    }
    private val hist = Array(ch) { DoubleArray(tpTaps) }
    private var histPos = 0
    private var truePeak = 0.0
    private var truePeakFrame = 0.0

    private val silenceThreshold = 0.001
    private var leadingFrames = -1L
    private var silentRun = 0L
    private var gapCount = 0
    private var gapFrames = 0L

    private val fftSize = 8192
    private val window = DoubleArray(fftSize) { 0.5 - 0.5 * cos(2.0 * PI * it / (fftSize - 1)) }
    private val fftRe = DoubleArray(fftSize)
    private val fftIm = DoubleArray(fftSize)
    private val spectrum = DoubleArray(fftSize / 2 + 1)
    private val winBuf = DoubleArray(fftSize)
    private var winFill = -1
    private var windows = 0
    private val winStride = max(fftSize * 2, sampleRate / 2)

    fun addInterleaved(data: FloatArray, count: Int) {
        val frameCount = count / ch
        var idx = 0

        for (f in 0 until frameCount) {
            var mono = 0.0
            var weighted = 0.0
            var frameMax = 0.0

            val slot = histPos % tpTaps

            for (c in 0 until ch) {
                val x = data[idx++].toDouble()
                val ax = abs(x)

                if (ax > peak) {
                    peak = ax
                    peakFrame = frames
                }

                if (ax > chPeak[c]) chPeak[c] = ax
                if (ax > frameMax) frameMax = ax

                sumSq += x * x
                chSq[c] += x * x
                chSum[c] += x

                if (ax >= 0.9999) {
                    runLen[c]++

                    if (runLen[c] == 3) {
                        clippedRuns++
                        clippedSamples += 3
                    } else if (runLen[c] > 3) {
                        clippedSamples++
                    }
                } else {
                    runLen[c] = 0
                }

                if (ax > drPeak[c]) drPeak[c] = ax
                drSq[c] += x * x

                val k = highs[c].process(shelves[c].process(x))
                weighted += weights[c] * k * k
                mono += x

                hist[c][slot] = x
            }

            if (ch == 2) {
                val l = data[idx - 2].toDouble()
                val r = data[idx - 1].toDouble()
                sumLR += l * r
                val s = (l - r) / 2.0
                val m = (l + r) / 2.0
                sumSide += s * s
                sumMid += m * m
            }

            histPos++
            trackTruePeak()

            if (frameMax >= silenceThreshold) {
                if (leadingFrames < 0) {
                    leadingFrames = frames
                } else if (silentRun >= sampleRate) {
                    gapCount++
                    gapFrames += silentRun
                }

                silentRun = 0
            } else {
                silentRun++
            }

            hopSum += weighted
            hopCount++

            if (hopCount >= hopLen) {
                pushHop(hopSum / hopLen)
                hopSum = 0.0
                hopCount = 0
            }

            drCount++

            if (drCount >= drBlockLen) {
                closeDrBlock()
            }

            feedSpectrum(mono / ch, frames)
            frames++
        }
    }

    private fun sampleAt(c: Int, back: Int): Double {
        return hist[c][((histPos - 1 - back) % tpTaps + tpTaps) % tpTaps]
    }

    private fun trackTruePeak() {
        if (histPos < tpTaps) {
            for (c in 0 until ch) {
                val v = abs(sampleAt(c, 0))

                if (v > truePeak) {
                    truePeak = v
                    truePeakFrame = (histPos - 1).toDouble()
                }
            }

            return
        }

        for (c in 0 until ch) {
            val newest = abs(sampleAt(c, 0))

            if (newest > truePeak) {
                truePeak = newest
                truePeakFrame = (histPos - 1).toDouble()
            }

            val a = abs(sampleAt(c, 6))
            val b = abs(sampleAt(c, 5))

            if (max(a, b) * 1.5 <= truePeak) {
                continue
            }

            for (phase in 0 until 3) {
                var y = 0.0
                val coef = tpCoef[phase]

                for (i in 0 until tpTaps) {
                    y += coef[i] * sampleAt(c, tpTaps - 1 - i)
                }

                val ay = abs(y)

                if (ay > truePeak) {
                    truePeak = ay
                    truePeakFrame = (histPos - 6 - 1).toDouble() + (phase + 1) / 4.0
                }
            }
        }
    }

    private fun pushHop(energy: Double) {
        if (hopTotal == hopEnergies.size) {
            hopEnergies = hopEnergies.copyOf(hopEnergies.size * 2)
        }

        hopEnergies[hopTotal++] = energy
    }

    private fun closeDrBlock() {
        for (c in 0 until ch) {
            drPeaks[c].add(drPeak[c])
            drRms[c].add(sqrt(2.0 * drSq[c] / drCount))
            drPeak[c] = 0.0
            drSq[c] = 0.0
        }

        drCount = 0
    }

    private fun feedSpectrum(sample: Double, frameIndex: Long) {
        if (winFill < 0) {
            if (frameIndex % winStride == 0L) {
                winFill = 0
            } else {
                return
            }
        }

        winBuf[winFill++] = sample

        if (winFill == fftSize) {
            winFill = -1
            runFft()
        }
    }

    private fun runFft() {
        var energy = 0.0

        for (i in 0 until fftSize) {
            fftRe[i] = winBuf[i] * window[i]
            fftIm[i] = 0.0
            energy += winBuf[i] * winBuf[i]
        }

        if (energy / fftSize < 1e-9) {
            return
        }

        fft(fftRe, fftIm)

        for (i in 0..fftSize / 2) {
            spectrum[i] += fftRe[i] * fftRe[i] + fftIm[i] * fftIm[i]
        }

        windows++
    }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0

        for (i in 1 until n) {
            var bit = n shr 1

            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }

            j = j xor bit

            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2

        while (len <= n) {
            val ang = -2.0 * PI / len
            val wr = cos(ang)
            val wi = sin(ang)

            var i = 0

            while (i < n) {
                var cr = 1.0
                var ci = 0.0

                for (k in 0 until len / 2) {
                    val ur = re[i + k]
                    val ui = im[i + k]
                    val vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr

                    re[i + k] = ur + vr
                    im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr
                    im[i + k + len / 2] = ui - vi

                    val nr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr
                    cr = nr
                }

                i += len
            }

            len = len shl 1
        }
    }

    private fun db(x: Double): Double {
        return if (x <= 1e-12) -120.0 else 20.0 * log10(x)
    }

    private fun lk(ms: Double): Double = -0.691 + 10.0 * log10(ms)

    private fun windowEnergies(size: Int): DoubleArray {
        if (hopTotal < size) {
            return DoubleArray(0)
        }

        val out = DoubleArray(hopTotal - size + 1)
        var sum = 0.0

        for (i in 0 until size) sum += hopEnergies[i]

        out[0] = sum / size

        for (i in 1 until out.size) {
            sum += hopEnergies[i + size - 1] - hopEnergies[i - 1]
            out[i] = max(sum, 0.0) / size
        }

        return out
    }

    private fun integratedLoudness(blocks: DoubleArray): Double? {
        val absGated = blocks.filter { it > 0.0 && lk(it) > -70.0 }

        if (absGated.isEmpty()) return null

        val threshold = lk(absGated.average()) - 10.0
        val relGated = absGated.filter { lk(it) > threshold }

        return if (relGated.isEmpty()) null else lk(relGated.average())
    }

    private fun loudnessRange(shortTerm: DoubleArray): Double? {
        val absGated = shortTerm.filter { it > 0.0 && lk(it) > -70.0 }

        if (absGated.size < 2) return null

        val threshold = lk(absGated.average()) - 20.0
        val levels = absGated.map { lk(it) }.filter { it > threshold }.sorted()

        if (levels.size < 2) return null

        val low = levels[((levels.size - 1) * 0.10).toInt()]
        val high = levels[((levels.size - 1) * 0.95).toInt()]

        return high - low
    }

    private fun dynamicRangeFor(c: Int): Double? {
        val n = drPeaks[c].size

        if (n < 1) return null

        val sortedPeaks = drPeaks[c].sortedDescending()
        val p = if (sortedPeaks.size > 1) sortedPeaks[1] else sortedPeaks[0]

        val top = max(1, n / 5)
        val loud = drRms[c].sortedDescending().take(top)
        val rms = sqrt(loud.map { it * it }.average())

        return if (p > 0.0 && rms > 0.0) 20.0 * log10(p / rms) else null
    }

    private fun cutoff(): Int? {
        if (windows < 3) return null

        val bins = fftSize / 2
        val binHz = fs / fftSize
        val bandBins = max(1, (1000.0 / binHz).toInt())
        val bandCount = bins / bandBins

        val levels = DoubleArray(bandCount) { band ->
            var s = 0.0

            for (b in band * bandBins until (band + 1) * bandBins) {
                s += spectrum[b]
            }

            10.0 * log10(max(s / bandBins / windows, 1e-30))
        }

        val refStart = 2
        val refEnd = minOf(6, bandCount)

        if (refEnd <= refStart) return null

        val ref = (refStart until refEnd).map { levels[it] }.average()

        var cut = bandCount

        for (b in bandCount - 1 downTo refEnd) {
            if (levels[b] < ref - 55.0) cut = b else break
        }

        return if (cut >= bandCount) null else cut * 1000 - 500
    }

    private fun bandDb(fromHz: Double, toHz: Double, total: Double): Double? {
        val binHz = fs / fftSize
        val lo = max(1, (fromHz / binHz).toInt())
        val hi = minOf(fftSize / 2, (toHz / binHz).toInt())

        if (hi < lo || total <= 0.0) return null

        var s = 0.0

        for (b in lo..hi) s += spectrum[b]

        return 10.0 * log10(max(s / total, 1e-12))
    }

    fun finish(decodedFormat: String): AudioAnalysisResult? {
        if (frames < sampleRate / 2) return null

        if (drPeaks[0].isEmpty() && drCount >= sampleRate) closeDrBlock()

        val v = LinkedHashMap<String, String>()
        val total = frames * ch

        v["sampleRate"] = sampleRate.toString()
        v["channels"] = ch.toString()
        v["frames"] = frames.toString()
        v["nyquist"] = (sampleRate / 2).toString()
        v["format"] = decodedFormat

        v["peakDb"] = db(peak).toString()
        v["peakTime"] = (peakFrame / fs).toString()
        v["truePeakDb"] = db(max(truePeak, peak)).toString()
        v["truePeakTime"] = (truePeakFrame / fs).toString()
        v["rmsDb"] = db(sqrt(sumSq / total)).toString()
        v["dcPercent"] = (chSum.average() / frames * 100.0).toString()

        val stats = ArrayList<ChannelStat>()
        val drValues = ArrayList<Double>()

        for (c in 0 until ch) {
            val rms = db(sqrt(chSq[c] / frames))
            val pk = db(chPeak[c])
            val dr = dynamicRangeFor(c)

            if (dr != null) drValues += dr

            stats += ChannelStat(pk, rms, pk - rms, dr?.let { Math.round(it).toInt() })
        }

        if (drValues.isNotEmpty()) {
            v["dr"] = Math.round(drValues.average()).toInt().toString()
        }

        if (ch == 2) {
            val l = chSq[0]
            val r = chSq[1]

            if (l > 0.0 && r > 0.0) {
                v["correlation"] = (sumLR / sqrt(l * r)).toString()
                v["balanceDb"] = (10.0 * log10(l / r)).toString()
            }

            if (sumMid > 0.0 && sumSide > 0.0) {
                v["sideMidDb"] = (10.0 * log10(sumSide / sumMid)).toString()
            }
        }

        if (leadingFrames >= 0) {
            v["leading"] = (leadingFrames / fs).toString()
            v["trailing"] = (silentRun / fs).toString()
        } else {
            v["leading"] = (frames / fs).toString()
            v["trailing"] = "0.0"
        }

        v["gapCount"] = gapCount.toString()
        v["gapSeconds"] = (gapFrames / fs).toString()

        val momentary = windowEnergies(4)
        val shortTerm = windowEnergies(30)

        integratedLoudness(momentary)?.let { v["lufs"] = it.toString() }
        loudnessRange(shortTerm)?.let { v["lra"] = it.toString() }

        if (momentary.isNotEmpty()) {
            var best = 0
            for (i in momentary.indices) if (momentary[i] > momentary[best]) best = i

            if (momentary[best] > 0.0) {
                v["momentaryMax"] = lk(momentary[best]).toString()
                v["momentaryTime"] = (best * 0.1 + 0.2).toString()
            }
        }

        if (shortTerm.isNotEmpty()) {
            var best = 0
            for (i in shortTerm.indices) if (shortTerm[i] > shortTerm[best]) best = i

            if (shortTerm[best] > 0.0) {
                v["shortTermMax"] = lk(shortTerm[best]).toString()
                v["shortTermTime"] = (best * 0.1 + 1.5).toString()
            }
        }

        v["clipRuns"] = clippedRuns.toString()
        v["clipSamples"] = clippedSamples.toString()

        cutoff()?.let { v["cutoffHz"] = it.toString() }

        if (windows >= 1) {
            var totalPower = 0.0

            for (b in 1..fftSize / 2) totalPower += spectrum[b]

            bandDb(1.0, 20.0, totalPower)?.let { v["subsonicDb"] = it.toString() }
            bandDb(20.0, 250.0, totalPower)?.let { v["bassDb"] = it.toString() }
            bandDb(250.0, 4000.0, totalPower)?.let { v["midDb"] = it.toString() }
            bandDb(4000.0, 20000.0, totalPower)?.let { v["trebleDb"] = it.toString() }
        }

        return AudioAnalysisResult(v, stats)
    }
}