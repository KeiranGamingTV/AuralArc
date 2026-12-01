package com.keiranhaas.auralarc.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.keiranhaas.auralarc.data.LibrarySource
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.data.Playlist
import com.keiranhaas.auralarc.navidrome.NavidromePlaylistManager
import com.keiranhaas.auralarc.storage.PlaylistArtworkStore
import com.keiranhaas.auralarc.storage.PlaylistStore
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class EditEntry(
    val id: Long,
    val track: MusicTrack
)

private val EditRowHeight =
    72.dp

@Composable
fun PlaylistEditDialog(
    playlist: Playlist,
    tracks: List<MusicTrack>,
    allTracks: List<MusicTrack>,
    librarySource: LibrarySource,
    hasCustomArtwork: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onSaved: () -> Unit
) {
    val context =
        LocalContext.current

    val scope =
        rememberCoroutineScope()

    val density =
        LocalDensity.current

    val rowPx =
        with(
            density
        ) {
            EditRowHeight.toPx()
        }

    val idCounter =
        remember {
            longArrayOf(
                0L
            )
        }

    val originalUris =
        remember {
            tracks.map { track ->
                track.uri
            }
        }

    val entries =
        remember {
            mutableStateListOf<EditEntry>().also { list ->
                tracks.forEach { track ->
                    list.add(
                        EditEntry(
                            idCounter[0]++,
                            track
                        )
                    )
                }
            }
        }

    var name by remember {
        mutableStateOf(
            playlist.name
        )
    }

    var pendingArtwork by remember {
        mutableStateOf<Uri?>(
            null
        )
    }

    var removeArtwork by remember {
        mutableStateOf(
            false
        )
    }

    var selectMode by remember {
        mutableStateOf(
            false
        )
    }

    var selectedIds by remember {
        mutableStateOf(
            emptySet<Long>()
        )
    }

    var showPicker by remember {
        mutableStateOf(
            false
        )
    }

    var saving by remember {
        mutableStateOf(
            false
        )
    }

    var message by remember {
        mutableStateOf<String?>(
            null
        )
    }

    var draggedId by remember {
        mutableStateOf<Long?>(
            null
        )
    }

    var dragOffset by remember {
        mutableFloatStateOf(
            0f
        )
    }

    val listState =
        rememberLazyListState()

    val artworkPicker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri ->
            if (
                uri != null
            ) {
                pendingArtwork =
                    uri

                removeArtwork =
                    false
            }
        }

    val hasChanges =
        name.trim() != playlist.name ||
                pendingArtwork != null ||
                removeArtwork ||
                entries.map { entry ->
                    entry.track.uri
                } != originalUris

    fun save() {
        if (
            saving
        ) {
            return
        }

        saving =
            true

        val cleanName =
            name.trim()

        val newTracks =
            entries.map { entry ->
                entry.track
            }

        val newUris =
            newTracks.map { track ->
                track.uri
            }

        val artworkUri =
            pendingArtwork

        val dropArtwork =
            removeArtwork

        scope.launch {
            var error: String? =
                null

            if (
                librarySource == LibrarySource.NAVIDROME
            ) {
                if (
                    cleanName != playlist.name
                ) {
                    val result =
                        withContext(
                            Dispatchers.IO
                        ) {
                            NavidromePlaylistManager.renamePlaylist(
                                context = context,
                                playlistId = playlist.id,
                                newName = cleanName
                            )
                        }

                    if (
                        !result.success
                    ) {
                        error =
                            result.message
                    }
                }

                if (
                    error == null &&
                    newUris != originalUris
                ) {
                    val result =
                        withContext(
                            Dispatchers.IO
                        ) {
                            NavidromePlaylistManager.replaceTracks(
                                context = context,
                                playlistId = playlist.id,
                                tracks = newTracks
                            )
                        }

                    if (
                        !result.success
                    ) {
                        error =
                            result.message
                    }
                }
            } else {
                withContext(
                    Dispatchers.IO
                ) {
                    if (
                        cleanName != playlist.name
                    ) {
                        PlaylistStore.renamePlaylist(
                            context = context,
                            playlistId = playlist.id,
                            newName = cleanName
                        )
                    }

                    if (
                        newUris != originalUris
                    ) {
                        PlaylistStore.setPlaylistTracks(
                            context = context,
                            playlistId = playlist.id,
                            trackUris = newUris
                        )
                    }
                }
            }

            if (
                error == null
            ) {
                withContext(
                    Dispatchers.IO
                ) {
                    if (
                        artworkUri != null
                    ) {
                        PlaylistArtworkStore.setCustomArtwork(
                            context = context,
                            playlist = playlist,
                            sourceUri = artworkUri
                        )
                    } else if (
                        dropArtwork
                    ) {
                        PlaylistArtworkStore.removeCustomArtwork(
                            context = context,
                            playlist = playlist
                        )
                    }
                }

                onSaved()
            } else {
                message =
                    error

                saving =
                    false
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (
                !saving
            ) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = AuralArcStyle.appBackgroundBrush()
                )
                .windowInsetsPadding(
                    WindowInsets.safeDrawing
                )
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !saving
                    ) {
                        Text(
                            text = "Cancel",
                            color = AuralArcStyle.TextPrimary
                        )
                    }

                    Spacer(
                        modifier = Modifier.weight(
                            1f
                        )
                    )

                    AuralArcButton(
                        onClick = {
                            save()
                        },
                        enabled =
                            hasChanges &&
                                    name.isNotBlank() &&
                                    !saving,
                        modifier = Modifier.height(
                            44.dp
                        )
                    ) {
                        Text(
                            text =
                                if (
                                    saving
                                ) {
                                    "Saving..."
                                } else {
                                    "Save"
                                },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(
                            1f
                        )
                        .fillMaxWidth()
                ) {
                    item(
                        key = "artwork"
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = 8.dp,
                                    bottom = 12.dp
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(
                                    200.dp
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                val picked =
                                    pendingArtwork

                                if (
                                    picked != null
                                ) {
                                    PickedImage(
                                        uri = picked,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(
                                                AuralArcStyle.CardShape
                                            )
                                    )
                                } else {
                                    PlaylistArtwork(
                                        playlist =
                                            if (
                                                removeArtwork
                                            ) {
                                                playlist.copy(
                                                    id = "no_custom_${playlist.id}"
                                                )
                                            } else {
                                                playlist
                                            },
                                        tracks =
                                            entries.map { entry ->
                                                entry.track
                                            },
                                        size = 200.dp
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(
                                            56.dp
                                        )
                                        .clip(
                                            CircleShape
                                        )
                                        .background(
                                            Color.White
                                        )
                                        .clickable {
                                            artworkPicker.launch(
                                                "image/*"
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Change playlist artwork",
                                        tint = Color.Black
                                    )
                                }
                            }

                            if (
                                pendingArtwork != null ||
                                (
                                        hasCustomArtwork &&
                                                !removeArtwork
                                        )
                            ) {
                                TextButton(
                                    onClick = {
                                        pendingArtwork =
                                            null

                                        removeArtwork =
                                            hasCustomArtwork
                                    }
                                ) {
                                    Text(
                                        text = "Use automatic artwork",
                                        color = AuralArcStyle.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    item(
                        key = "name"
                    ) {
                        TextField(
                            value = name,
                            onValueChange = {
                                name =
                                    it
                            },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = "Playlist name"
                                )
                            },
                            textStyle =
                                MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedTextColor = AuralArcStyle.TextPrimary,
                                unfocusedTextColor = AuralArcStyle.TextPrimary,
                                cursorColor = AuralArcStyle.PurpleBright,
                                focusedIndicatorColor = AuralArcStyle.PurpleBright,
                                unfocusedIndicatorColor = AuralArcStyle.Divider
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 16.dp
                                )
                        )
                    }

                    item(
                        key = "tools"
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = 16.dp,
                                    vertical = 14.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(
                                8.dp
                            )
                        ) {
                            if (
                                selectMode
                            ) {
                                AuralArcButton(
                                    onClick = {
                                        selectMode =
                                            false

                                        selectedIds =
                                            emptySet()
                                    },
                                    containerColor = AuralArcStyle.SurfaceSoft
                                ) {
                                    Text(
                                        text = "Done"
                                    )
                                }

                                AuralArcButton(
                                    onClick = {
                                        selectedIds =
                                            entries.map { entry ->
                                                entry.id
                                            }.toSet()
                                    },
                                    containerColor = AuralArcStyle.SurfaceSoft
                                ) {
                                    Text(
                                        text = "All"
                                    )
                                }

                                Spacer(
                                    modifier = Modifier.weight(
                                        1f
                                    )
                                )

                                AuralArcButton(
                                    enabled = selectedIds.isNotEmpty(),
                                    onClick = {
                                        val removing =
                                            selectedIds

                                        entries.removeAll { entry ->
                                            entry.id in removing
                                        }

                                        selectedIds =
                                            emptySet()

                                        selectMode =
                                            false
                                    },
                                    containerColor = AuralArcStyle.Error
                                ) {
                                    Text(
                                        text = "Remove (${selectedIds.size})",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                AuralArcButton(
                                    enabled = entries.isNotEmpty(),
                                    onClick = {
                                        selectMode =
                                            true
                                    },
                                    containerColor = AuralArcStyle.SurfaceSoft
                                ) {
                                    Text(
                                        text = "Select"
                                    )
                                }

                                AuralArcButton(
                                    onClick = {
                                        showPicker =
                                            true
                                    },
                                    containerColor = AuralArcStyle.SurfaceSoft
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null
                                    )

                                    Spacer(
                                        modifier = Modifier.width(
                                            6.dp
                                        )
                                    )

                                    Text(
                                        text = "Add Songs"
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = entries,
                        key = { entry ->
                            entry.id
                        }
                    ) { entry ->
                        val dragging =
                            draggedId == entry.id

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(
                                    EditRowHeight
                                )
                                .then(
                                    if (
                                        dragging
                                    ) {
                                        Modifier
                                    } else {
                                        Modifier.animateItem()
                                    }
                                )
                                .zIndex(
                                    if (
                                        dragging
                                    ) {
                                        1f
                                    } else {
                                        0f
                                    }
                                )
                                .graphicsLayer {
                                    translationY =
                                        if (
                                            dragging
                                        ) {
                                            dragOffset
                                        } else {
                                            0f
                                        }
                                }
                                .then(
                                    if (
                                        selectMode
                                    ) {
                                        Modifier.clickable {
                                            selectedIds =
                                                if (
                                                    entry.id in selectedIds
                                                ) {
                                                    selectedIds - entry.id
                                                } else {
                                                    selectedIds + entry.id
                                                }
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(
                                    horizontal = 16.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (
                                selectMode
                            ) {
                                Checkbox(
                                    checked = entry.id in selectedIds,
                                    onCheckedChange = { checked ->
                                        selectedIds =
                                            if (
                                                checked
                                            ) {
                                                selectedIds + entry.id
                                            } else {
                                                selectedIds - entry.id
                                            }
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = AuralArcStyle.PurpleBright,
                                        uncheckedColor = AuralArcStyle.TextMuted,
                                        checkmarkColor = AuralArcStyle.BackgroundBottom
                                    )
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = "Reorder",
                                    tint = AuralArcStyle.TextPrimary,
                                    modifier = Modifier
                                        .size(
                                            44.dp
                                        )
                                        .padding(
                                            10.dp
                                        )
                                        .pointerInput(
                                            entry.id
                                        ) {
                                            detectDragGestures(
                                                onDragStart = {
                                                    draggedId =
                                                        entry.id

                                                    dragOffset =
                                                        0f
                                                },
                                                onDrag = { change, amount ->
                                                    change.consume()

                                                    dragOffset +=
                                                        amount.y

                                                    var index =
                                                        entries.indexOfFirst { candidate ->
                                                            candidate.id == entry.id
                                                        }

                                                    while (
                                                        index >= 0 &&
                                                        dragOffset > rowPx / 2f &&
                                                        index < entries.lastIndex
                                                    ) {
                                                        entries.add(
                                                            index + 1,
                                                            entries.removeAt(
                                                                index
                                                            )
                                                        )

                                                        dragOffset -=
                                                            rowPx

                                                        index++
                                                    }

                                                    while (
                                                        index > 0 &&
                                                        dragOffset < -rowPx / 2f
                                                    ) {
                                                        entries.add(
                                                            index - 1,
                                                            entries.removeAt(
                                                                index
                                                            )
                                                        )

                                                        dragOffset +=
                                                            rowPx

                                                        index--
                                                    }

                                                    val info =
                                                        listState.layoutInfo.visibleItemsInfo
                                                            .firstOrNull { item ->
                                                                item.key == entry.id
                                                            }

                                                    if (
                                                        info != null
                                                    ) {
                                                        val top =
                                                            info.offset + dragOffset

                                                        val bottom =
                                                            top + info.size

                                                        val step =
                                                            when {
                                                                top < listState.layoutInfo.viewportStartOffset + 40f ->
                                                                    -24f

                                                                bottom > listState.layoutInfo.viewportEndOffset - 40f ->
                                                                    24f

                                                                else ->
                                                                    0f
                                                            }

                                                        if (
                                                            step != 0f
                                                        ) {
                                                            scope.launch {
                                                                dragOffset +=
                                                                    listState.scrollBy(
                                                                        step
                                                                    )
                                                            }
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    draggedId =
                                                        null

                                                    dragOffset =
                                                        0f
                                                },
                                                onDragCancel = {
                                                    draggedId =
                                                        null

                                                    dragOffset =
                                                        0f
                                                }
                                            )
                                        }
                                )
                            }

                            Spacer(
                                modifier = Modifier.width(
                                    10.dp
                                )
                            )

                            TrackArtwork(
                                albumArtPath = entry.track.albumArtPath,
                                size = 52.dp,
                                shape = AuralArcStyle.SmallShape
                            )

                            Spacer(
                                modifier = Modifier.width(
                                    14.dp
                                )
                            )

                            Column(
                                modifier = Modifier.weight(
                                    1f
                                )
                            ) {
                                Text(
                                    text = entry.track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = AuralArcStyle.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = entry.track.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuralArcStyle.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    item(
                        key = "delete"
                    ) {
                        TextButton(
                            onClick = onDelete,
                            enabled = !saving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    16.dp
                                )
                        ) {
                            Text(
                                text = "Delete Playlist",
                                color = AuralArcStyle.Error
                            )
                        }
                    }
                }
            }
        }
    }

    if (
        showPicker
    ) {
        AddSongsPickerDialog(
            allTracks = allTracks,
            alreadyAdded =
                entries.map { entry ->
                    entry.track.uri
                }.toSet(),
            onDismiss = {
                showPicker =
                    false
            },
            onConfirm = { picked ->
                picked.forEach { track ->
                    entries.add(
                        EditEntry(
                            idCounter[0]++,
                            track
                        )
                    )
                }

                showPicker =
                    false
            }
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = {
                message =
                    null
            },
            title = {
                Text(
                    text = "Couldn't Save Playlist"
                )
            },
            text = {
                Text(
                    text = text
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        message =
                            null
                    }
                ) {
                    Text(
                        text = "OK"
                    )
                }
            }
        )
    }
}

@Composable
private fun AddSongsPickerDialog(
    allTracks: List<MusicTrack>,
    alreadyAdded: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<MusicTrack>) -> Unit
) {
    var query by remember {
        mutableStateOf(
            ""
        )
    }

    val selected =
        remember {
            mutableStateListOf<MusicTrack>()
        }

    val filtered =
        remember(
            allTracks,
            query
        ) {
            val clean =
                query.trim().lowercase()

            if (
                clean.isEmpty()
            ) {
                allTracks
            } else {
                allTracks.filter { track ->
                    track.title.lowercase().contains(
                        clean
                    ) ||
                            track.artist.lowercase().contains(
                                clean
                            ) ||
                            track.album.lowercase().contains(
                                clean
                            )
                }
            }
        }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = AuralArcStyle.appBackgroundBrush()
                )
                .windowInsetsPadding(
                    WindowInsets.safeDrawing
                )
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 12.dp,
                            vertical = 8.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss
                    ) {
                        Text(
                            text = "Cancel",
                            color = AuralArcStyle.TextPrimary
                        )
                    }

                    Spacer(
                        modifier = Modifier.weight(
                            1f
                        )
                    )

                    AuralArcButton(
                        enabled = selected.isNotEmpty(),
                        onClick = {
                            onConfirm(
                                selected.toList()
                            )
                        },
                        modifier = Modifier.height(
                            44.dp
                        )
                    ) {
                        Text(
                            text = "Add (${selected.size})",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                TextField(
                    value = query,
                    onValueChange = {
                        query =
                            it
                    },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = "Search songs"
                        )
                    },
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = AuralArcStyle.Surface,
                        unfocusedContainerColor = AuralArcStyle.Surface,
                        focusedTextColor = AuralArcStyle.TextPrimary,
                        unfocusedTextColor = AuralArcStyle.TextPrimary,
                        cursorColor = AuralArcStyle.PurpleBright,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    shape = AuralArcStyle.SmallShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = 16.dp,
                            vertical = 8.dp
                        )
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(
                            1f
                        )
                        .fillMaxWidth()
                ) {
                    items(
                        items = filtered,
                        key = { track ->
                            track.uri
                        }
                    ) { track ->
                        val already =
                            track.uri in alreadyAdded

                        val checked =
                            selected.any { candidate ->
                                candidate.uri == track.uri
                            }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(
                                    EditRowHeight
                                )
                                .clickable(
                                    enabled = !already
                                ) {
                                    if (
                                        checked
                                    ) {
                                        selected.removeAll { candidate ->
                                            candidate.uri == track.uri
                                        }
                                    } else {
                                        selected.add(
                                            track
                                        )
                                    }
                                }
                                .padding(
                                    horizontal = 16.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked || already,
                                onCheckedChange = null,
                                enabled = !already,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = AuralArcStyle.PurpleBright,
                                    uncheckedColor = AuralArcStyle.TextMuted,
                                    checkmarkColor = AuralArcStyle.BackgroundBottom
                                )
                            )

                            Spacer(
                                modifier = Modifier.width(
                                    10.dp
                                )
                            )

                            TrackArtwork(
                                albumArtPath = track.albumArtPath,
                                size = 52.dp,
                                shape = AuralArcStyle.SmallShape
                            )

                            Spacer(
                                modifier = Modifier.width(
                                    14.dp
                                )
                            )

                            Column(
                                modifier = Modifier.weight(
                                    1f
                                )
                            ) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    color =
                                        if (
                                            already
                                        ) {
                                            AuralArcStyle.TextMuted
                                        } else {
                                            AuralArcStyle.TextPrimary
                                        },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text =
                                        if (
                                            already
                                        ) {
                                            "Already in playlist"
                                        } else {
                                            track.artist
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AuralArcStyle.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickedImage(
    uri: Uri,
    modifier: Modifier
) {
    val context =
        LocalContext.current

    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = uri
    ) {
        value =
            withContext(
                Dispatchers.IO
            ) {
                decodeSampledBitmap(
                    context,
                    uri,
                    1024
                )?.asImageBitmap()
            }
    }

    bitmap?.let { image ->
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

private fun decodeSampledBitmap(
    context: Context,
    uri: Uri,
    maxSide: Int
): Bitmap? {
    return try {
        val bounds =
            BitmapFactory.Options().apply {
                inJustDecodeBounds =
                    true
            }

        context.contentResolver.openInputStream(
            uri
        )?.use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                bounds
            )
        }

        var sample =
            1

        while (
            bounds.outWidth / sample > maxSide ||
            bounds.outHeight / sample > maxSide
        ) {
            sample *=
                2
        }

        val options =
            BitmapFactory.Options().apply {
                inSampleSize =
                    sample
            }

        context.contentResolver.openInputStream(
            uri
        )?.use { stream ->
            BitmapFactory.decodeStream(
                stream,
                null,
                options
            )
        }
    } catch (_: Exception) {
        null
    }
}