package com.keiranhaas.auralarc.analysis

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.utils.formatBitrate
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.nio.ByteOrder
import java.util.Locale

object AudioAnalysisRunner {
    private const val PREFS = "audio_analysis_cache"
    private const val MAX_ENTRIES = 400
    private const val MAX_DURATION_MS = 45L * 60L * 1000L

    private val memory = HashMap<String, AudioAnalysisResult>()

    fun cacheKey(track: MusicTrack): String {
        return "${track.uri}|${track.dateModifiedMillis}|${track.fileSizeBytes}"
    }

    suspend fun analyze(
        context: Context,
        track: MusicTrack
    ): AudioAnalysisResult? {
        val key = cacheKey(track)

        synchronized(memory) {
            memory[key]
        }?.let {
            return it
        }

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        prefs.getString(key, null)
            ?.let { AudioAnalysisResult.parse(it) }
            ?.let { cached ->
                synchronized(memory) {
                    memory[key] = cached
                }

                return cached
            }

        if (track.duration > MAX_DURATION_MS) {
            return null
        }

        val result = try {
            decode(context, track)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Throwable) {
            null
        }

        if (result != null) {
            synchronized(memory) {
                memory[key] = result
            }

            val editor = prefs.edit()

            if (prefs.all.size >= MAX_ENTRIES) {
                prefs.all.keys.take(MAX_ENTRIES / 4).forEach {
                    editor.remove(it)
                }
            }

            editor.putString(key, result.serialize()).apply()
        }

        return result
    }

    private suspend fun decode(
        context: Context,
        track: MusicTrack
    ): AudioAnalysisResult? {
        val extractor = MediaExtractor()

        var codec: MediaCodec? = null

        try {
            extractor.setDataSource(context, Uri.parse(track.uri), null)

            var trackIndex = -1
            var format: MediaFormat? = null

            for (i in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(i)

                if (candidate.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIndex = i
                    format = candidate
                    break
                }
            }

            if (trackIndex < 0 || format == null) {
                return null
            }

            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null

            format.setInteger(
                MediaFormat.KEY_PCM_ENCODING,
                AudioFormat.ENCODING_PCM_FLOAT
            )

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()

            var analyzer: AudioAnalyzer? = null
            var channels = 0
            var encoding = AudioFormat.ENCODING_PCM_16BIT
            var scratch = FloatArray(0)

            var inputDone = false
            var outputDone = false

            fun readFormat(outFormat: MediaFormat) {
                val rate = outFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val count = outFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                encoding = if (outFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    outFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }

                if (analyzer == null) {
                    channels = count
                    analyzer = AudioAnalyzer(rate, count)
                }
            }

            while (!outputDone) {
                currentCoroutineContext().ensureActive()

                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(5000)

                    if (inputIndex >= 0) {
                        val inputBuffer = codec.getInputBuffer(inputIndex)
                        val size = if (inputBuffer != null) {
                            extractor.readSampleData(inputBuffer, 0)
                        } else {
                            -1
                        }

                        if (size < 0) {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )

                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inputIndex,
                                0,
                                size,
                                extractor.sampleTime,
                                0
                            )

                            extractor.advance()
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(info, 5000)

                if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    readFormat(codec.outputFormat)
                } else if (outputIndex >= 0) {
                    if (analyzer == null) {
                        readFormat(codec.outputFormat)
                    }

                    val buffer = codec.getOutputBuffer(outputIndex)

                    if (buffer != null && info.size > 0 && analyzer != null) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        buffer.order(ByteOrder.nativeOrder())

                        val count = when (encoding) {
                            AudioFormat.ENCODING_PCM_FLOAT -> info.size / 4
                            AudioFormat.ENCODING_PCM_8BIT -> info.size
                            21 -> info.size / 3
                            22 -> info.size / 4
                            else -> info.size / 2
                        }

                        if (scratch.size < count) {
                            scratch = FloatArray(count)
                        }

                        when (encoding) {
                            AudioFormat.ENCODING_PCM_FLOAT -> {
                                val floats = buffer.asFloatBuffer()

                                for (i in 0 until count) {
                                    scratch[i] = floats.get(i)
                                }
                            }

                            AudioFormat.ENCODING_PCM_8BIT -> {
                                for (i in 0 until count) {
                                    scratch[i] = ((buffer.get(info.offset + i).toInt() and 0xFF) - 128) / 128f
                                }
                            }

                            21 -> {
                                for (i in 0 until count) {
                                    val p = info.offset + i * 3

                                    val v = (buffer.get(p).toInt() and 0xFF) or
                                            ((buffer.get(p + 1).toInt() and 0xFF) shl 8) or
                                            (buffer.get(p + 2).toInt() shl 16)

                                    scratch[i] = v / 8388608f
                                }
                            }

                            22 -> {
                                val ints = buffer.asIntBuffer()

                                for (i in 0 until count) {
                                    scratch[i] = ints.get(i) / 2147483648f
                                }
                            }

                            else -> {
                                val shorts = buffer.asShortBuffer()

                                for (i in 0 until count) {
                                    scratch[i] = shorts.get(i) / 32768f
                                }
                            }
                        }

                        analyzer?.addInterleaved(scratch, count - count % channels)
                    }

                    codec.releaseOutputBuffer(outputIndex, false)

                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }

            return analyzer?.finish()
        } finally {
            try {
                codec?.stop()
            } catch (_: Throwable) {
            }

            try {
                codec?.release()
            } catch (_: Throwable) {
            }

            extractor.release()
        }
    }

    fun buildRows(
        track: MusicTrack,
        result: AudioAnalysisResult?
    ): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<String, String>>()

        if (result != null) {
            rows += "Sample Peak" to formatDb(result.samplePeakDb, "dBFS")

            result.loudnessLufs?.let {
                rows += "Loudness (est.)" to String.format(Locale.US, "%.1f LUFS", it)
            }

            rows += "Average Level (RMS)" to formatDb(result.rmsDb, "dBFS")

            rows += "Crest Factor" to String.format(
                Locale.US,
                "%.1f dB",
                result.samplePeakDb - result.rmsDb
            )

            result.dynamicRange?.let {
                rows += "Dynamic Range (est.)" to "DR $it"
            }

            rows += "Clipping" to if (result.clippedRuns == 0) {
                "None detected"
            } else {
                "${result.clippedRuns} spots, ${result.clippedSamples} samples (${
                    String.format(
                        Locale.US,
                        "%.4f",
                        result.clippedSamples * 100.0 / result.totalSamples
                    )
                }%)"
            }

            val nyquist = String.format(Locale.US, "%.2f kHz", result.nyquistHz / 1000.0)

            rows += "Content Bandwidth" to if (result.cutoffHz != null) {
                String.format(Locale.US, "~%.1f kHz (limit %s)", result.cutoffHz / 1000.0, nyquist)
            } else {
                "Full range (limit $nyquist)"
            }

            if (track.lossless == true) {
                rows += "Source Check" to when {
                    result.cutoffHz != null && result.cutoffHz <= 19500 ->
                        "Possible lossy source: content stops near ${
                            String.format(Locale.US, "%.1f", result.cutoffHz / 1000.0)
                        } kHz"

                    result.cutoffHz != null && result.sampleRate >= 88200 && result.cutoffHz <= 22500 ->
                        "Possibly upsampled: content stops near ${
                            String.format(Locale.US, "%.1f", result.cutoffHz / 1000.0)
                        } kHz"

                    else ->
                        "Looks like true lossless"
                }
            }
        }

        if (track.duration > 0L && track.fileSizeBytes > 0L) {
            val actual = (track.fileSizeBytes * 8.0 / (track.duration / 1000.0)).toInt()

            if (track.bitrate > 0) {
                rows += "Claimed Bitrate" to formatBitrate(track.bitrate)
            }

            rows += "Actual Average Bitrate" to formatBitrate(actual)

            if (track.bitrate > 0 && track.lossless != true) {
                val diff = (actual - track.bitrate) * 100.0 / track.bitrate

                rows += "Bitrate Check" to if (kotlin.math.abs(diff) <= 10.0) {
                    "Matches"
                } else {
                    String.format(
                        Locale.US,
                        "Average is %.0f%% %s than claimed (VBR, or a re-encoded file)",
                        kotlin.math.abs(diff),
                        if (diff < 0) "lower" else "higher"
                    )
                }
            }
        }

        if (rows.isEmpty()) {
            rows += "Status" to "This file could not be analyzed."
        }

        return rows
    }

    private fun formatDb(value: Double, unit: String): String {
        return String.format(Locale.US, "%.1f %s", value, unit)
    }
}