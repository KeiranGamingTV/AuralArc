package com.keiranhaas.auralarc.ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import com.keiranhaas.auralarc.data.LibrarySource
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.storage.NavigationPreferences

object LibraryRuntimeState {

    val rootTab =
        mutableStateOf(
            LibraryRootTab.HOME
        )

    val libraryMode =
        mutableStateOf(
            LibraryMode.ALBUMS
        )

    val localTracks =
        mutableStateOf<List<MusicTrack>?>(
            null
        )

    val navidromeTracks =
        mutableStateOf<List<MusicTrack>?>(
            null
        )

    val isLibraryLoading =
        mutableStateOf(
            false
        )

    val navidromeFailedToLoad =
        mutableStateOf(
            false
        )

    val pendingAlbum =
        mutableStateOf<String?>(
            null
        )

    val pendingArtist =
        mutableStateOf<String?>(
            null
        )

    private var localRefreshCompleted =
        false

    var lyricsIndexInvalidated =
        false

    private var cachedSearchIndexSource: List<MusicTrack>? =
        null

    private var cachedSearchIndex: List<Pair<MusicTrack, String>> =
        emptyList()

    fun searchIndexFor(
        tracks: List<MusicTrack>
    ): List<Pair<MusicTrack, String>> {
        if (
            cachedSearchIndexSource === tracks
        ) {
            return cachedSearchIndex
        }

        val built =
            tracks.map { track ->
                Pair(
                    track,
                    buildString {
                        append(track.title.lowercase())
                        append('\n')
                        append(track.artist.lowercase())
                        append('\n')
                        append(track.album.lowercase())
                    }
                )
            }

        cachedSearchIndexSource =
            tracks

        cachedSearchIndex =
            built

        return built
    }

    private var navidromeRefreshCompleted =
        false

    fun restoreNavigationState(
        context: Context
    ) {
        rootTab.value =
            NavigationPreferences.getLastRootTab(
                context
            )

        libraryMode.value =
            NavigationPreferences.getLastLibraryMode(
                context
            )
    }

    fun getTracks(
        source: LibrarySource
    ): List<MusicTrack> {
        return when (
            source
        ) {
            LibrarySource.LOCAL ->
                localTracks.value
                    ?: emptyList()

            LibrarySource.NAVIDROME ->
                navidromeTracks.value
                    ?: emptyList()
        }
    }

    fun hasCache(
        source: LibrarySource
    ): Boolean {
        return when (
            source
        ) {
            LibrarySource.LOCAL ->
                localTracks.value != null

            LibrarySource.NAVIDROME ->
                navidromeTracks.value != null
        }
    }

    fun hasCompletedRefresh(
        source: LibrarySource
    ): Boolean {
        return when (
            source
        ) {
            LibrarySource.LOCAL ->
                localRefreshCompleted

            LibrarySource.NAVIDROME ->
                navidromeRefreshCompleted
        }
    }

    fun markRefreshCompleted(
        source: LibrarySource
    ) {
        when (
            source
        ) {
            LibrarySource.LOCAL ->
                localRefreshCompleted =
                    true

            LibrarySource.NAVIDROME ->
                navidromeRefreshCompleted =
                    true
        }
    }

    fun setTracks(
        source: LibrarySource,
        tracks: List<MusicTrack>
    ) {
        when (
            source
        ) {
            LibrarySource.LOCAL ->
                localTracks.value =
                    tracks

            LibrarySource.NAVIDROME ->
                navidromeTracks.value =
                    tracks
        }
    }

    fun replaceTracks(
        updatedTracks: List<MusicTrack>
    ) {
        if (
            updatedTracks.isEmpty()
        ) {
            return
        }

        val replacements =
            updatedTracks.associateBy { track ->
                track.uri
            }

        localTracks.value =
            localTracks.value?.map { existingTrack ->
                replacements[existingTrack.uri]
                    ?: existingTrack
            }

        navidromeTracks.value =
            navidromeTracks.value?.map { existingTrack ->
                replacements[existingTrack.uri]
                    ?: existingTrack
            }
    }

    fun clearCache(
        source: LibrarySource
    ) {
        when (
            source
        ) {
            LibrarySource.LOCAL -> {
                localTracks.value =
                    null

                localRefreshCompleted =
                    false
            }

            LibrarySource.NAVIDROME -> {
                navidromeTracks.value =
                    null

                navidromeRefreshCompleted =
                    false
            }
        }
    }
}