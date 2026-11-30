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

class AudioAnalysisResult(
    val samplePeakDb: Double,
    val rmsDb: Double,
    val loudnessLufs: Double?,
    val dynamicRange: Int?,
    val clippedRuns: Int,
    val clippedSamples: Long,
    val totalSamples: Long,
    val cutoffHz: Int?,
    val nyquistHz: Int,
    val sampleRate: Int,
    val analyzedSeconds: Double
) {
    fun serialize(): String {
        return listOf(
            "1",
            samplePeakDb.toString(),
            rmsDb.toString(),
            loudnessLufs?.toString() ?: "-",
            dynamicRange?.toString() ?: "-",
            clippedRuns.toString(),
            clippedSamples.toString(),
            totalSamples.toString(),
            cutoffHz?.toString() ?: "-",
            nyquistHz.toString(),
            sampleRate.toString(),
            analyzedSeconds.toString()
        ).joinToString("|")
    }

    companion object {
        fun parse(text: String): AudioAnalysisResult? {
            return try {
                val p = text.split("|")

                if (p.size != 12 || p[0] != "1") {
                    return null
                }

                AudioAnalysisResult(
                    samplePeakDb = p[1].toDouble(),
                    rmsDb = p[2].toDouble(),
                    loudnessLufs = if (p[3] == "-") null else p[3].toDouble(),
                    dynamicRange = if (p[4] == "-") null else p[4].toInt(),
                    clippedRuns = p[5].toInt(),
                    clippedSamples = p[6].toLong(),
                    totalSamples = p[7].toLong(),
                    cutoffHz = if (p[8] == "-") null else p[8].toInt(),
                    nyquistHz = p[9].toInt(),
                    sampleRate = p[10].toInt(),
                    analyzedSeconds = p[11].toDouble()
                )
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
        when {
            ch == 6 -> doubleArrayOf(1.0, 1.0, 1.0, 0.0, 1.41, 1.41)[index]
            else -> 1.0
        }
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
    private var sumSq = 0.0
    private var frames = 0L

    private val runLen = IntArray(ch)
    private var clippedRuns = 0
    private var clippedSamples = 0L

    private val fftSize = 2048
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

            for (c in 0 until ch) {
                val x = data[idx++].toDouble()
                val ax = abs(x)

                if (ax > peak) peak = ax

                sumSq += x * x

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

    private fun loudness(): Double? {
        if (hopTotal < 4) {
            return null
        }

        val blocks = ArrayList<Double>()

        for (i in 0..hopTotal - 4) {
            blocks.add(
                (hopEnergies[i] + hopEnergies[i + 1] + hopEnergies[i + 2] + hopEnergies[i + 3]) / 4.0
            )
        }

        fun lk(ms: Double) = -0.691 + 10.0 * log10(ms)

        val absGated = blocks.filter { it > 0.0 && lk(it) > -70.0 }

        if (absGated.isEmpty()) {
            return null
        }

        val relThreshold = lk(absGated.average()) - 10.0
        val relGated = absGated.filter { lk(it) > relThreshold }

        if (relGated.isEmpty()) {
            return null
        }

        return lk(relGated.average())
    }

    private fun dynamicRange(): Int? {
        if (drCount >= sampleRate && drPeaks[0].size < 1) {
            closeDrBlock()
        }

        val n = drPeaks[0].size

        if (n < 1) {
            return null
        }

        var total = 0.0
        var used = 0

        for (c in 0 until ch) {
            val sortedPeaks = drPeaks[c].sortedDescending()
            val p = if (sortedPeaks.size > 1) sortedPeaks[1] else sortedPeaks[0]

            val top = max(1, n / 5)
            val loud = drRms[c].sortedDescending().take(top)
            val rms = sqrt(loud.map { it * it }.average())

            if (p > 0.0 && rms > 0.0) {
                total += 20.0 * log10(p / rms)
                used++
            }
        }

        return if (used == 0) null else Math.round(total / used).toInt()
    }

    private fun cutoff(): Int? {
        if (windows < 3) {
            return null
        }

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

        if (refEnd <= refStart) {
            return null
        }

        val ref = (refStart until refEnd).map { levels[it] }.average()

        var cut = bandCount

        for (b in bandCount - 1 downTo refEnd) {
            if (levels[b] < ref - 55.0) {
                cut = b
            } else {
                break
            }
        }

        return if (cut >= bandCount) {
            null
        } else {
            cut * 1000 - 500
        }
    }

    fun finish(): AudioAnalysisResult? {
        if (frames < sampleRate / 2) {
            return null
        }

        val total = frames * ch

        return AudioAnalysisResult(
            samplePeakDb = db(peak),
            rmsDb = db(sqrt(sumSq / total)),
            loudnessLufs = loudness(),
            dynamicRange = dynamicRange(),
            clippedRuns = clippedRuns,
            clippedSamples = clippedSamples,
            totalSamples = total,
            cutoffHz = cutoff(),
            nyquistHz = sampleRate / 2,
            sampleRate = sampleRate,
            analyzedSeconds = frames / fs
        )
    }
}