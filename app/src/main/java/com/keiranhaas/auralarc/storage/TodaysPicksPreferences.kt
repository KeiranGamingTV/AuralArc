package com.keiranhaas.auralarc.storage

import android.content.Context
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.data.TrackIdentity
import java.time.LocalDate
import kotlin.math.roundToInt

object TodaysPicksPreferences {

    private const val PREFS_NAME =
        "todays_picks_prefs"

    private const val KEY_ENABLED =
        "todays_picks_enabled"

    private const val KEY_PICK_DATE =
        "todays_picks_date"

    private const val KEY_PICK_TRACK_IDS =
        "todays_picks_track_ids"

    private const val UNKNOWN_GENRE =
        "unknown"

    fun getEnabled(
        context: Context
    ): Boolean {
        return context.applicationContext
            .getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )
            .getBoolean(
                KEY_ENABLED,
                true
            )
    }

    fun setEnabled(
        context: Context,
        enabled: Boolean
    ) {
        context.applicationContext
            .getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )
            .edit()
            .putBoolean(
                KEY_ENABLED,
                enabled
            )
            .apply()
    }

    fun getOrCreateTodaysPicks(
        context: Context,
        availableTracks: List<MusicTrack>,
        source: String,
        count: Int = 30
    ): List<MusicTrack> {
        val eligibleTracks =
            availableTracks.filter { track ->
                track.uri.isNotBlank()
            }

        if (
            eligibleTracks.isEmpty()
        ) {
            return emptyList()
        }

        val applicationContext =
            context.applicationContext

        val preferences =
            applicationContext
                .getSharedPreferences(
                    PREFS_NAME,
                    Context.MODE_PRIVATE
                )

        val today =
            LocalDate.now()
                .toString()

        val savedDate =
            preferences.getString(
                dateKey(
                    source
                ),
                null
            )

        val savedTrackIds =
            preferences
                .getString(
                    idsKey(
                        source
                    ),
                    ""
                )
                .orEmpty()
                .lineSequence()
                .map { id ->
                    id.trim()
                }
                .filter { id ->
                    id.isNotBlank()
                }
                .toList()

        val tracksByStableId =
            eligibleTracks.associateBy { track ->
                TrackIdentity.getStableId(
                    track
                )
            }

        val desiredCount =
            minOf(
                count,
                eligibleTracks.size
            )

        if (
            savedDate == today &&
            savedTrackIds.isNotEmpty()
        ) {
            val restoredTracks =
                savedTrackIds
                    .mapNotNull { stableId ->
                        tracksByStableId[
                            stableId
                        ]
                    }
                    .toMutableList()

            if (
                restoredTracks.size <
                desiredCount
            ) {
                val restoredIds =
                    restoredTracks
                        .map { track ->
                            TrackIdentity.getStableId(
                                track
                            )
                        }
                        .toHashSet()

                restoredTracks.addAll(
                    selectPicks(
                        context = applicationContext,
                        tracks =
                            eligibleTracks.filter { track ->
                                TrackIdentity.getStableId(
                                    track
                                ) !in restoredIds
                            },
                        count =
                            desiredCount -
                                    restoredTracks.size
                    )
                )

                saveTodaysPicks(
                    context = applicationContext,
                    source = source,
                    date = today,
                    tracks = restoredTracks
                )
            }

            if (
                restoredTracks.isNotEmpty()
            ) {
                return restoredTracks.take(
                    desiredCount
                )
            }
        }

        val newPicks =
            selectPicks(
                context = applicationContext,
                tracks = eligibleTracks,
                count = desiredCount
            )

        saveTodaysPicks(
            context = applicationContext,
            source = source,
            date = today,
            tracks = newPicks
        )

        return newPicks
    }

    private fun selectPicks(
        context: Context,
        tracks: List<MusicTrack>,
        count: Int
    ): List<MusicTrack> {
        val desiredCount =
            minOf(
                count,
                tracks.size
            )

        if (
            desiredCount <= 0
        ) {
            return emptyList()
        }

        val tracksByGenre =
            tracks.groupBy { track ->
                genreKey(
                    track
                )
            }

        val favoriteGenre =
            favoriteGenres(
                context
            ).firstOrNull { genre ->
                genre in tracksByGenre
            } ?: return tracks
                .shuffled()
                .take(
                    desiredCount
                )

        val playCountsByUri =
            ListeningStatsStore
                .getAllTrackStats(
                    context
                )
                .associate { stat ->
                    stat.trackUri to
                            stat.playCount
                }

        val otherTarget =
            if (
                desiredCount < 5
            ) {
                0
            } else {
                (desiredCount * 0.2f).roundToInt()
            }

        val favoriteTarget =
            desiredCount - otherTarget

        val favoritePicks =
            tracksByGenre
                .getValue(
                    favoriteGenre
                )
                .shuffled()
                .sortedBy { track ->
                    playCountsByUri[
                        track.uri
                    ] ?: 0
                }
                .take(
                    favoriteTarget
                )

        val otherPicks =
            tracks
                .filter { track ->
                    genreKey(
                        track
                    ) != favoriteGenre
                }
                .shuffled()
                .take(
                    otherTarget
                )

        val picks =
            (favoritePicks + otherPicks)
                .toMutableList()

        if (
            picks.size < desiredCount
        ) {
            val usedUris =
                picks
                    .map { track ->
                        track.uri
                    }
                    .toHashSet()

            picks.addAll(
                tracks
                    .filter { track ->
                        track.uri !in usedUris
                    }
                    .shuffled()
                    .take(
                        desiredCount - picks.size
                    )
            )
        }

        return picks.shuffled()
    }

    private fun favoriteGenres(
        context: Context
    ): Sequence<String> {
        return sequenceOf(
            ListeningStatsRange.WEEKLY,
            ListeningStatsRange.MONTHLY,
            ListeningStatsRange.ALL_TIME
        )
            .flatMap { range ->
                ListeningStatsStore
                    .getSummary(
                        context = context,
                        range = range
                    )
                    .genres
                    .asSequence()
            }
            .map { genre ->
                genre.name
                    .trim()
                    .lowercase()
            }
            .filter { genre ->
                genre.isNotBlank() &&
                        genre != UNKNOWN_GENRE
            }
            .distinct()
    }

    private fun genreKey(
        track: MusicTrack
    ): String {
        return track.genre
            .trim()
            .lowercase()
            .ifBlank {
                UNKNOWN_GENRE
            }
    }

    private fun dateKey(
        source: String
    ): String {
        return "${KEY_PICK_DATE}_$source"
    }

    private fun idsKey(
        source: String
    ): String {
        return "${KEY_PICK_TRACK_IDS}_$source"
    }

    private fun saveTodaysPicks(
        context: Context,
        source: String,
        date: String,
        tracks: List<MusicTrack>
    ) {
        val stableIds =
            tracks.joinToString(
                separator = "\n"
            ) { track ->
                TrackIdentity.getStableId(
                    track
                )
            }

        context.applicationContext
            .getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )
            .edit()
            .putString(
                dateKey(
                    source
                ),
                date
            )
            .putString(
                idsKey(
                    source
                ),
                stableIds
            )
            .apply()
    }
}