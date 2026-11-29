package com.keiranhaas.auralarc.utils

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.keiranhaas.auralarc.storage.CustomTagIO
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

private val albumArtLocks =
    ConcurrentHashMap<String, Any>()

fun extractEmbeddedAlbumArt(
    context: Context,
    audioUriString: String,
    trackId: Long,
    albumId: Long = 0L
): String? {
    val key =
        if (
            albumId > 0L
        ) {
            "album_$albumId"
        } else {
            "track_$trackId"
        }

    val lock =
        albumArtLocks.getOrPut(
            key
        ) {
            Any()
        }

    return synchronized(
        lock
    ) {
        extractEmbeddedAlbumArtUnlocked(
            context = context,
            audioUriString = audioUriString,
            trackId = trackId,
            albumId = albumId
        )
    }
}

fun extractEmbeddedAlbumArtUnlocked(
    context: Context,
    audioUriString: String,
    trackId: Long,
    albumId: Long = 0L
): String? {
    val artDirectory =
        File(
            context.cacheDir,
            "album_art"
        )

    if (
        !artDirectory.exists()
    ) {
        artDirectory.mkdirs()
    }

    val artFile =
        File(
            artDirectory,
            if (
                albumId > 0L
            ) {
                "album_$albumId.jpg"
            } else {
                "track_$trackId.jpg"
            }
        )

    if (
        artFile.exists() &&
        artFile.length() > 0L
    ) {
        return artFile.absolutePath
    }

    if (
        artFile.exists()
    ) {
        artFile.delete()
    }

    val audioUri =
        Uri.parse(
            audioUriString
        )

    val retriever =
        MediaMetadataRetriever()

    return try {
        context.contentResolver.openFileDescriptor(
            audioUri,
            "r"
        )?.use { parcelFileDescriptor ->
            retriever.setDataSource(
                parcelFileDescriptor.fileDescriptor
            )

            val pictureBytes =
                retriever.embeddedPicture
                    ?: readCustomArtworkBytes(
                        context = context,
                        uri = audioUri
                    )
            if (
                pictureBytes == null || pictureBytes.isEmpty()
            ) {
                Log.d(
                    "AuralArc",
                    "No embedded album art found for $audioUriString"
                )

                return@use null
            }

            FileOutputStream(
                artFile
            ).use { outputStream ->
                outputStream.write(
                    pictureBytes
                )
            }

            Log.d(
                "AuralArc",
                "Embedded album art saved: ${artFile.absolutePath}"
            )

            artFile.absolutePath
        }
    } catch (e: Exception) {
        Log.e(
            "AuralArc",
            "Failed to extract embedded album art for $audioUriString",
            e
        )

        null
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

private fun readCustomArtworkBytes(
    context: Context,
    uri: Uri
): ByteArray? {
    return try {
        context.contentResolver
            .openFileDescriptor(
                uri,
                "r"
            )
            ?.let { descriptor ->
                ParcelFileDescriptor
                    .AutoCloseInputStream(
                        descriptor
                    )
                    .use { stream ->
                        CustomTagIO.readArtwork(
                            stream.channel
                        )?.data
                    }
            }
    } catch (_: Exception) {
        null
    }
}

fun clearCachedEmbeddedAlbumArt(
    context: Context,
    trackId: Long
) {
    val artFile =
        File(
            File(
                context.cacheDir,
                "album_art"
            ),
            "track_$trackId.jpg"
        )

    try {
        if (
            artFile.exists()
        ) {
            artFile.delete()
        }
    } catch (_: Exception) {
    }
}