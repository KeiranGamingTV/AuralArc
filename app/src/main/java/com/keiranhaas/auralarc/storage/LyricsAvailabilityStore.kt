package com.keiranhaas.auralarc.storage

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.keiranhaas.auralarc.data.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

object LyricsAvailabilityStore {

    private const val FILE_NAME =
        "lyrics_availability.json"

    private const val PUBLISH_INTERVAL =
        100

    private const val SAVE_INTERVAL =
        300

    data class LyricsFlags(
        val hasLyrics: Boolean,
        val hasDuet: Boolean
    )

    private class Entry(
        val stamp: String,
        val embedded: Boolean?,
        val hasLrc: Boolean,
        val hasDlrc: Boolean
    ) {
        fun toFlags(): LyricsFlags {
            return LyricsFlags(
                hasLyrics =
                hasLrc ||
                        hasDlrc ||
                        embedded == true,
                hasDuet =
                hasDlrc
            )
        }
    }

    private val noFlags =
        LyricsFlags(
            hasLyrics = false,
            hasDuet = false
        )

    private val records =
        ConcurrentHashMap<String, Entry>()

    private var published by mutableStateOf<Map<String, LyricsFlags>>(
        emptyMap()
    )

    val rescanGeneration =
        mutableIntStateOf(
            0
        )

    @Volatile
    private var loaded =
        false

    @Volatile
    private var lastScanKey: String? =
        null

    fun flagsFor(
        trackUri: String
    ): LyricsFlags {
        return published[trackUri]
            ?: noFlags
    }

    fun requestRescan() {
        lastScanKey =
            null

        rescanGeneration.intValue +=
            1
    }

    suspend fun scan(
        context: Context,
        tracks: List<MusicTrack>
    ) {
        withContext(
            Dispatchers.IO
        ) {
            val appContext =
                context.applicationContext

            ensureLoaded(
                appContext
            )

            val localTracks =
                tracks.filter { track ->
                    isLocalTrack(
                        track
                    )
                }

            if (
                localTracks.isEmpty()
            ) {
                return@withContext
            }

            val scanKey =
                "${rescanGeneration.intValue}:" +
                        "${localTracks.size}:" +
                        "${localTracks.first().uri}:" +
                        localTracks.last().uri

            if (
                scanKey == lastScanKey
            ) {
                return@withContext
            }

            try {
                localTracks.forEachIndexed { position, track ->
                    ensureActive()

                    val stamp =
                        stampFor(
                            track
                        )

                    val previous =
                        records[track.uri]
                            ?.takeIf { entry ->
                                entry.stamp == stamp
                            }

                    val sidecar =
                        LrcLyricsFinder.getSidecarAvailability(
                            context = appContext,
                            track = track
                        )

                    records[track.uri] =
                        Entry(
                            stamp = stamp,
                            embedded = previous?.embedded,
                            hasLrc = sidecar.hasLrc,
                            hasDlrc = sidecar.hasDlrc
                        )

                    if (
                        (position + 1) % PUBLISH_INTERVAL == 0
                    ) {
                        publish()
                    }
                }

                publish()

                var embeddedReads =
                    0

                for (
                track in localTracks
                ) {
                    ensureActive()

                    val entry =
                        records[track.uri]
                            ?: continue

                    if (
                        entry.embedded != null ||
                        entry.hasLrc ||
                        entry.hasDlrc
                    ) {
                        continue
                    }

                    records[track.uri] =
                        Entry(
                            stamp = entry.stamp,
                            embedded =
                            hasEmbeddedLyrics(
                                appContext,
                                track
                            ),
                            hasLrc = false,
                            hasDlrc = false
                        )

                    embeddedReads +=
                        1

                    if (
                        embeddedReads % PUBLISH_INTERVAL == 0
                    ) {
                        publish()
                    }

                    if (
                        embeddedReads % SAVE_INTERVAL == 0
                    ) {
                        save(
                            appContext
                        )
                    }

                    delay(
                        2
                    )
                }

                val currentUris =
                    localTracks
                        .map { track ->
                            track.uri
                        }
                        .toHashSet()

                records.keys.retainAll(
                    currentUris
                )

                lastScanKey =
                    scanKey
            } finally {
                withContext(
                    NonCancellable
                ) {
                    publish()

                    save(
                        appContext
                    )
                }
            }
        }
    }

    private fun hasEmbeddedLyrics(
        context: Context,
        track: MusicTrack
    ): Boolean {
        return try {
            EmbeddedLyricsExtractor
                .getEmbeddedLyrics(
                    context = context,
                    trackUri = track.uri
                )
                ?.text
                ?.isNotBlank() == true
        } catch (_: Throwable) {
            false
        }
    }

    private fun isLocalTrack(
        track: MusicTrack
    ): Boolean {
        return track.uri.isNotBlank() &&
                !track.uri.startsWith(
                    "http://",
                    ignoreCase = true
                ) &&
                !track.uri.startsWith(
                    "https://",
                    ignoreCase = true
                )
    }

    private fun stampFor(
        track: MusicTrack
    ): String {
        return "${track.dateModifiedMillis}:${track.fileSizeBytes}"
    }

    private fun publish() {
        published =
            records.mapValues { entry ->
                entry.value.toFlags()
            }
    }

    private fun file(
        context: Context
    ): File {
        return File(
            context.filesDir,
            FILE_NAME
        )
    }

    private fun ensureLoaded(
        context: Context
    ) {
        if (
            loaded
        ) {
            return
        }

        synchronized(
            this
        ) {
            if (
                loaded
            ) {
                return
            }

            try {
                val target =
                    file(
                        context
                    )

                if (
                    target.exists()
                ) {
                    val root =
                        JSONObject(
                            target.readText()
                        )

                    root.keys().forEach { uri ->
                        val row =
                            root.optJSONArray(
                                uri
                            ) ?: return@forEach

                        records[uri] =
                            Entry(
                                stamp = row.optString(0),
                                embedded =
                                when (
                                    row.optInt(
                                        1,
                                        -1
                                    )
                                ) {
                                    1 -> true
                                    0 -> false
                                    else -> null
                                },
                                hasLrc =
                                row.optInt(
                                    2,
                                    0
                                ) == 1,
                                hasDlrc =
                                row.optInt(
                                    3,
                                    0
                                ) == 1
                            )
                    }

                    publish()
                }
            } catch (_: Exception) {
            }

            loaded =
                true
        }
    }

    private fun save(
        context: Context
    ) {
        try {
            val root =
                JSONObject()

            for (
            (uri, entry) in records
            ) {
                root.put(
                    uri,
                    JSONArray()
                        .put(
                            entry.stamp
                        )
                        .put(
                            when (
                                entry.embedded
                            ) {
                                true -> 1
                                false -> 0
                                null -> -1
                            }
                        )
                        .put(
                            if (entry.hasLrc) 1 else 0
                        )
                        .put(
                            if (entry.hasDlrc) 1 else 0
                        )
                )
            }

            file(
                context
            ).writeText(
                root.toString()
            )
        } catch (_: Exception) {
        }
    }
}