package com.keiranhaas.auralarc.analysis

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.keiranhaas.auralarc.data.MusicTrack
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.ByteOrder

object AudioAnalysisRunner {
    private const val PREFS = "audio_analysis_cache"
    private const val MAX_ENTRIES = 400
    private const val MAX_DURATION_MS = 45L * 60L * 1000L

    private val memory = HashMap<String, AudioAnalysisResult>()
    private val lock = Mutex()

    fun cacheKey(track: MusicTrack): String {
        return "v3|${track.uri}|${track.dateModifiedMillis}|${track.fileSizeBytes}"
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

        return lock.withLock {
            synchronized(memory) {
                memory[key]
            } ?: run {
                val result = try {
                    try {
                        decode(context, track, true)
                    } catch (_: SuspectFloatException) {
                        decode(context, track, false)
                    }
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

                result
            }
        }
    }

    private class SuspectFloatException : Exception()

    private suspend fun decode(
        context: Context,
        track: MusicTrack,
        requestFloat: Boolean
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

            val sourceEncoding =
                if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                    format.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else {
                    AudioFormat.ENCODING_PCM_16BIT
                }

            if (
                requestFloat &&
                mime != MediaFormat.MIMETYPE_AUDIO_RAW
            ) {
                format.setInteger(
                    MediaFormat.KEY_PCM_ENCODING,
                    AudioFormat.ENCODING_PCM_FLOAT
                )
            }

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
                    sourceEncoding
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
                                    val v = floats.get(i)

                                    if (
                                        !v.isFinite() ||
                                        v > 64f ||
                                        v < -64f
                                    ) {
                                        if (requestFloat) {
                                            throw SuspectFloatException()
                                        }

                                        scratch[i] = 0f
                                    } else {
                                        scratch[i] = v
                                    }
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

            val formatName = when (encoding) {
                AudioFormat.ENCODING_PCM_FLOAT -> "32 bit float"
                AudioFormat.ENCODING_PCM_8BIT -> "8 bit integer"
                21 -> "24 bit integer"
                22 -> "32 bit integer"
                else -> "16 bit integer"
            }

            return analyzer?.finish(formatName)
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
}