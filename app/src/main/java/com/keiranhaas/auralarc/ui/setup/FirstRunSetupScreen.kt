package com.keiranhaas.auralarc.ui.setup

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.keiranhaas.auralarc.data.LibrarySource
import com.keiranhaas.auralarc.scanner.LibraryManager
import com.keiranhaas.auralarc.scanner.ScanProgress
import com.keiranhaas.auralarc.storage.LibraryCacheStore
import com.keiranhaas.auralarc.storage.LibrarySourcePreferences
import com.keiranhaas.auralarc.storage.LyricsPreferences
import com.keiranhaas.auralarc.storage.NavidromeEnabledPreferences
import com.keiranhaas.auralarc.storage.PickedFolderStore
import com.keiranhaas.auralarc.ui.AuralArcButton
import com.keiranhaas.auralarc.ui.LibraryRuntimeState
import com.keiranhaas.auralarc.ui.LyricsState
import com.keiranhaas.auralarc.ui.NavidromeSettingsCard
import com.keiranhaas.auralarc.ui.SwitchSetting
import com.keiranhaas.auralarc.ui.components.AuralArcCard
import com.keiranhaas.auralarc.ui.theme.AuralArcContentTransition
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import com.keiranhaas.auralarc.utils.StorageAccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.Palette
import com.keiranhaas.auralarc.ui.components.ThemeSwatchRow

private enum class FirstRunSetupStep {
    WELCOME,
    MEDIA,
    NOTIFICATIONS,
    FOLDERS,
    LYRICS,
    APPEARANCE,
    NAVIDROME,
    SCAN,
    COMPLETE
}

@Composable
fun FirstRunSetupScreen(
    optionalOnly: Boolean = false,
    onFinished: () -> Unit
) {
    val context =
        LocalContext.current

    val steps =
        remember(
            optionalOnly
        ) {
            if (
                optionalOnly
            ) {
                listOf(
                    FirstRunSetupStep.FOLDERS,
                    FirstRunSetupStep.LYRICS,
                    FirstRunSetupStep.APPEARANCE,
                    FirstRunSetupStep.NAVIDROME,
                    FirstRunSetupStep.SCAN,
                    FirstRunSetupStep.COMPLETE
                )
            } else {
                FirstRunSetupStep.entries.toList()
            }
        }

    var currentStepName by rememberSaveable {
        mutableStateOf(
            steps.first().name
        )
    }

    var navidromeAnswer by rememberSaveable {
        mutableStateOf(
            ""
        )
    }

    var folderCount by remember {
        mutableIntStateOf(
            PickedFolderStore.getFolderUris(
                context
            ).size
        )
    }

    var duetEnabled by remember {
        mutableStateOf(
            LyricsPreferences.getDuetLyricsEnabled(
                context
            )
        )
    }

    var allFilesGranted by remember {
        mutableStateOf(
            StorageAccess.hasAllFilesAccess()
        )
    }

    var lyricsTouched by rememberSaveable {
        mutableStateOf(
            false
        )
    }

    val currentStep =
        FirstRunSetupStep.valueOf(
            currentStepName
        )

    fun goNext() {
        val index =
            steps.indexOf(
                FirstRunSetupStep.valueOf(
                    currentStepName
                )
            )

        steps.getOrNull(
            index + 1
        )?.let {
            currentStepName =
                it.name
        }
    }

    fun goBack() {
        val step =
            FirstRunSetupStep.valueOf(
                currentStepName
            )

        if (
            step == FirstRunSetupStep.NAVIDROME &&
            navidromeAnswer == "yes"
        ) {
            navidromeAnswer =
                ""

            return
        }

        val index =
            steps.indexOf(
                step
            )

        steps.getOrNull(
            index - 1
        )?.let {
            currentStepName =
                it.name
        }
    }

    val lifecycleOwner =
        LocalLifecycleOwner.current

    DisposableEffect(
        lifecycleOwner
    ) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (
                    event == Lifecycle.Event.ON_RESUME
                ) {
                    allFilesGranted =
                        StorageAccess.hasAllFilesAccess()
                }
            }

        lifecycleOwner.lifecycle.addObserver(
            observer
        )

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(
                observer
            )
        }
    }

    val mediaPermission =
        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU
        ) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    val mediaPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) {
            goNext()
        }

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) {
            goNext()
        }

    val folderLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val uri =
                result.data?.data
                    ?: return@rememberLauncherForActivityResult

            persistReadPermissionIfPossible(
                context = context,
                uri = uri,
                resultIntent = result.data
            )

            PickedFolderStore.addFolderUri(
                context,
                uri
            )

            folderCount =
                PickedFolderStore.getFolderUris(
                    context
                ).size

            LyricsState.invalidateLyricsFileIndex()
        }

    val canGoBack =
        steps.indexOf(
            currentStep
        ) > 0 &&
                currentStep != FirstRunSetupStep.SCAN &&
                currentStep != FirstRunSetupStep.COMPLETE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = AuralArcStyle.appBackgroundBrush()
            )
            .padding(
                horizontal = 22.dp,
                vertical = 28.dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(
                    rememberScrollState()
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "AuralArc",
                style = MaterialTheme.typography.displayLarge,
                fontWeight = FontWeight.Bold,
                color = AuralArcStyle.TextPrimary
            )

            Spacer(
                modifier = Modifier.height(
                    14.dp
                )
            )

            SetupProgressIndicator(
                steps = steps,
                currentStep = currentStep
            )

            Spacer(
                modifier = Modifier.height(
                    24.dp
                )
            )

            AuralArcCard(
                modifier = Modifier
                    .fillMaxWidth(),
                shape = AuralArcStyle.CardShape,
                backgroundColor = AuralArcStyle.SurfaceBright,
                elevation = 10.dp
            ) {
                AuralArcContentTransition(
                    targetState = currentStep
                ) { step ->
                    when (
                        step
                    ) {
                        FirstRunSetupStep.WELCOME -> {
                            SetupStepContent(
                                icon = Icons.Default.MusicNote,
                                title = "Welcome to AuralArc",
                                message = "AuralArc brings your local music and Navidrome library together in one focused music player.",
                                buttonText = "Get Started",
                                onButtonClick = {
                                    goNext()
                                }
                            )
                        }

                        FirstRunSetupStep.MEDIA -> {
                            SetupStepContent(
                                icon = Icons.Default.LibraryMusic,
                                title = "Media Access",
                                message = "Allow AuralArc to read audio on this device so it can find, organize, and play your local music library.",
                                buttonText = "Grant Media Access",
                                onButtonClick = {
                                    val alreadyGranted =
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            mediaPermission
                                        ) == PackageManager.PERMISSION_GRANTED

                                    if (
                                        alreadyGranted
                                    ) {
                                        goNext()
                                    } else {
                                        mediaPermissionLauncher.launch(
                                            mediaPermission
                                        )
                                    }
                                }
                            )
                        }

                        FirstRunSetupStep.NOTIFICATIONS -> {
                            SetupStepContent(
                                icon = Icons.Default.Notifications,
                                title = "Playback Notifications",
                                message = "Allow notifications so AuralArc can show playback controls and the current song while music is playing.",
                                buttonText =
                                    if (
                                        Build.VERSION.SDK_INT >=
                                        Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        "Grant Notification Access"
                                    } else {
                                        "Continue"
                                    },
                                onButtonClick = {
                                    if (
                                        Build.VERSION.SDK_INT <
                                        Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        goNext()
                                    } else {
                                        val alreadyGranted =
                                            ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.POST_NOTIFICATIONS
                                            ) == PackageManager.PERMISSION_GRANTED

                                        if (
                                            alreadyGranted
                                        ) {
                                            goNext()
                                        } else {
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS
                                            )
                                        }
                                    }
                                },
                                secondaryText =
                                    if (
                                        Build.VERSION.SDK_INT >=
                                        Build.VERSION_CODES.TIRAMISU
                                    ) {
                                        "Skip"
                                    } else {
                                        null
                                    },
                                onSecondaryClick = {
                                    goNext()
                                }
                            )
                        }

                        FirstRunSetupStep.FOLDERS -> {
                            SetupStepContent(
                                icon = Icons.Default.Folder,
                                title = "Music Folders",
                                message = "AuralArc already scans the Music and AuralArc folders on your phone. If your music lives somewhere else, like an SD card or USB drive, you can add extra folders.",
                                buttonText =
                                    if (
                                        folderCount > 0
                                    ) {
                                        "Continue"
                                    } else {
                                        "Skip"
                                    },
                                onButtonClick = {
                                    goNext()
                                },
                                extra = {
                                    Text(
                                        text =
                                            if (
                                                folderCount == 0
                                            ) {
                                                "No extra folders added"
                                            } else if (
                                                folderCount == 1
                                            ) {
                                                "1 extra folder added"
                                            } else {
                                                "$folderCount extra folders added"
                                            },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AuralArcStyle.TextMuted,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(
                                        modifier = Modifier.height(
                                            12.dp
                                        )
                                    )

                                    AuralArcButton(
                                        onClick = {
                                            folderLauncher.launch(
                                                createReadOnlyFolderPickerIntent()
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(
                                                48.dp
                                            ),
                                        containerColor =
                                            AuralArcStyle.PurpleDark
                                    ) {
                                        Text(
                                            text = "Choose a Folder",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            )
                        }

                        FirstRunSetupStep.LYRICS -> {
                            SetupStepContent(
                                icon = Icons.Default.MusicNote,
                                title = "Lyrics",
                                message = "AuralArc shows synced lyrics from LRC files and from lyrics stored inside your songs. To find separate .lrc and .dlrc files, Android needs your permission. Pick one of the two options below.",
                                buttonText =
                                    if (
                                        lyricsTouched ||
                                        allFilesGranted ||
                                        folderCount > 0
                                    ) {
                                        "Continue"
                                    } else {
                                        "Skip"
                                    },
                                onButtonClick = {
                                    goNext()
                                },
                                extra = {
                                    SwitchSetting(
                                        title = "Duet Lyrics",
                                        subtitle = "Use .dlrc files with separate synchronized lyrics for two singers.",
                                        checked = duetEnabled,
                                        onCheckedChange = { enabled ->
                                            duetEnabled =
                                                enabled

                                            lyricsTouched =
                                                true

                                            LyricsPreferences.setDuetLyricsEnabled(
                                                context = context,
                                                enabled = enabled
                                            )

                                            LyricsState.invalidateLyricsFileIndex()
                                        }
                                    )

                                    Spacer(
                                        modifier = Modifier.height(
                                            10.dp
                                        )
                                    )

                                    Text(
                                        text = "Option 1: Pick a folder. AuralArc can only see the folder you choose, which is the more private option.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AuralArcStyle.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )

                                    Spacer(
                                        modifier = Modifier.height(
                                            8.dp
                                        )
                                    )

                                    AuralArcButton(
                                        onClick = {
                                            lyricsTouched =
                                                true

                                            folderLauncher.launch(
                                                createReadOnlyFolderPickerIntent()
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(
                                                48.dp
                                            ),
                                        containerColor =
                                            AuralArcStyle.PurpleDark
                                    ) {
                                        Text(
                                            text = "Pick Lyrics Folder",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (
                                        StorageAccess.isAllFilesAccessAvailable(
                                            context
                                        )
                                    ) {
                                        Spacer(
                                            modifier = Modifier.height(
                                                14.dp
                                            )
                                        )

                                        Text(
                                            text = "Option 2: Allow all files access. AuralArc can then find lyric files anywhere on your phone, but Android treats this as a broad permission.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AuralArcStyle.TextSecondary,
                                            textAlign = TextAlign.Center
                                        )

                                        Spacer(
                                            modifier = Modifier.height(
                                                8.dp
                                            )
                                        )

                                        AuralArcButton(
                                            enabled = !allFilesGranted,
                                            onClick = {
                                                lyricsTouched =
                                                    true

                                                StorageAccess.openAllFilesAccessSettings(
                                                    context
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(
                                                    48.dp
                                                ),
                                            containerColor =
                                                AuralArcStyle.PurpleDark
                                        ) {
                                            Text(
                                                text =
                                                    if (
                                                        allFilesGranted
                                                    ) {
                                                        "All Files Access Granted"
                                                    } else {
                                                        "Allow All Files Access"
                                                    },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            )
                        }

                                                FirstRunSetupStep.APPEARANCE -> {
                            SetupStepContent(
                                icon = Icons.Default.Palette,
                                title = "Pick Your Look",
                                message = "Choose a color theme for AuralArc. The whole app changes right away, and you can switch any time in Settings.",
                                buttonText = "Continue",
                                onButtonClick = {
                                    goNext()
                                },
                                extra = {
                                    ThemeSwatchRow()
                                }
                            )
                        }

                        FirstRunSetupStep.NAVIDROME -> {
                            if (
                                navidromeAnswer == "yes"
                            ) {
                                SetupStepContent(
                                    icon = Icons.Default.Cloud,
                                    title = "Connect Navidrome",
                                    message = "Enter your server details and tap Save & Test. You can change them later in Settings.",
                                    buttonText = "Continue",
                                    onButtonClick = {
                                        goNext()
                                    },
                                    extra = {
                                        NavidromeSettingsCard()
                                    }
                                )
                            } else {
                                SetupStepContent(
                                    icon = Icons.Default.Cloud,
                                    title = "Do You Use Navidrome?",
                                    message = "AuralArc can also stream from a Navidrome server. If you don't use one, Navidrome stays hidden until you turn it on in Settings.",
                                    buttonText = "Yes, Set It Up",
                                    onButtonClick = {
                                        NavidromeEnabledPreferences.setEnabled(
                                            context,
                                            true
                                        )

                                        navidromeAnswer =
                                            "yes"
                                    },
                                    secondaryText = "No, I Don't",
                                    onSecondaryClick = {
                                        NavidromeEnabledPreferences.setEnabled(
                                            context,
                                            false
                                        )

                                        LibrarySourcePreferences.saveLibrarySource(
                                            context,
                                            LibrarySource.LOCAL
                                        )

                                        goNext()
                                    }
                                )
                            }
                        }

                        FirstRunSetupStep.SCAN -> {
                            ScanStep(
                                onContinue = {
                                    goNext()
                                }
                            )
                        }

                        FirstRunSetupStep.COMPLETE -> {
                            SetupStepContent(
                                icon = Icons.Default.CheckCircle,
                                title = "You're All Set",
                                message = "AuralArc is ready. You can change library, notification, playback, and appearance settings at any time from Settings.",
                                buttonText =
                                    if (
                                        optionalOnly
                                    ) {
                                        "Done"
                                    } else {
                                        "Open AuralArc"
                                    },
                                onButtonClick = onFinished
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        56.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (
                    canGoBack
                ) {
                    TextButton(
                        onClick = {
                            goBack()
                        }
                    ) {
                        Text(
                            text = "Back",
                            color = AuralArcStyle.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanStep(
    onContinue: () -> Unit
) {
    val context =
        LocalContext.current

    var finished by rememberSaveable {
        mutableStateOf(
            false
        )
    }

    var foundCount by rememberSaveable {
        mutableIntStateOf(
            0
        )
    }

    val total by ScanProgress.total.collectAsState()
    val done by ScanProgress.done.collectAsState()

    LaunchedEffect(
        Unit
    ) {
        if (
            finished
        ) {
            return@LaunchedEffect
        }

        ScanProgress.reset()

        val tracks =
            try {
                LibraryManager.loadLibrary(
                    context.applicationContext
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }

        LibraryRuntimeState.setTracks(
            source = LibrarySource.LOCAL,
            tracks = tracks
        )

        withContext(
            Dispatchers.IO
        ) {
            LibraryCacheStore.saveTracks(
                context = context.applicationContext,
                source = LibrarySource.LOCAL,
                tracks = tracks
            )
        }

        LibraryRuntimeState.lyricsIndexInvalidated =
            true

        foundCount =
            tracks.size

        finished =
            true
    }

    SetupStepContent(
        icon = Icons.Default.LibraryMusic,
        title =
            if (
                finished
            ) {
                "Your Library Is Ready"
            } else {
                "Building Your Library"
            },
        message =
            if (
                finished &&
                foundCount == 0
            ) {
                "No songs were found yet. You can add folders or check media access from Settings at any time."
            } else if (
                finished
            ) {
                "AuralArc found your music and is ready to play."
            } else {
                "Reading your songs. This only takes a moment, and it's faster the next time."
            },
        buttonText = "Continue",
        buttonEnabled = finished,
        onButtonClick = onContinue,
        extra = {
            if (
                finished
            ) {
                LinearProgressIndicator(
                    progress = {
                        1f
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = AuralArcStyle.PurpleBright,
                    trackColor = AuralArcStyle.Surface
                )
            } else if (
                total > 0
            ) {
                LinearProgressIndicator(
                    progress = {
                        (done.toFloat() / total).coerceIn(
                            0f,
                            1f
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = AuralArcStyle.PurpleBright,
                    trackColor = AuralArcStyle.Surface
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = AuralArcStyle.PurpleBright,
                    trackColor = AuralArcStyle.Surface
                )
            }

            Spacer(
                modifier = Modifier.height(
                    10.dp
                )
            )

            Text(
                text =
                    if (
                        finished
                    ) {
                        "$foundCount songs found"
                    } else if (
                        total > 0
                    ) {
                        "$done of $total songs checked"
                    } else {
                        "Looking for music..."
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = AuralArcStyle.TextSecondary,
                textAlign = TextAlign.Center
            )
        }
    )
}

@Composable
private fun SetupStepContent(
    icon: ImageVector,
    title: String,
    message: String,
    buttonText: String,
    onButtonClick: () -> Unit,
    buttonEnabled: Boolean = true,
    secondaryText: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    extra: (@Composable ColumnScope.() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                24.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AuralArcCard(
            modifier = Modifier.size(
                82.dp
            ),
            shape = CircleShape,
            backgroundColor = AuralArcStyle.PurpleDark,
            elevation = 6.dp
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AuralArcStyle.TextPrimary,
                    modifier = Modifier.size(
                        42.dp
                    )
                )
            }
        }

        Spacer(
            modifier = Modifier.height(
                22.dp
            )
        )

        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = AuralArcStyle.TextPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(
            modifier = Modifier.height(
                10.dp
            )
        )

        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = AuralArcStyle.TextSecondary,
            textAlign = TextAlign.Center
        )

        if (
            extra != null
        ) {
            Spacer(
                modifier = Modifier.height(
                    18.dp
                )
            )

            extra()
        }

        Spacer(
            modifier = Modifier.height(
                26.dp
            )
        )

        AuralArcButton(
            onClick = onButtonClick,
            enabled = buttonEnabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(
                    52.dp
                ),
            shape = AuralArcStyle.SmallShape,
            containerColor =
                AuralArcStyle.Purple,
            contentColor =
                AuralArcStyle.TextPrimary
        ) {
            Text(
                text = buttonText,
                fontWeight = FontWeight.Bold
            )
        }

        if (
            secondaryText != null &&
            onSecondaryClick != null
        ) {
            TextButton(
                onClick = onSecondaryClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = 6.dp
                    )
            ) {
                Text(
                    text = secondaryText,
                    color = AuralArcStyle.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SetupProgressIndicator(
    steps: List<FirstRunSetupStep>,
    currentStep: FirstRunSetupStep
) {
    val currentIndex =
        steps.indexOf(
            currentStep
        )

    Row(
        horizontalArrangement = Arrangement.spacedBy(
            8.dp
        ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        steps.forEachIndexed { index, _ ->
            Box(
                modifier = Modifier
                    .size(
                        if (
                            index == currentIndex
                        ) {
                            10.dp
                        } else {
                            8.dp
                        }
                    )
                    .background(
                        color =
                            if (
                                index <= currentIndex
                            ) {
                                AuralArcStyle.PurpleBright
                            } else {
                                AuralArcStyle.Divider
                            },
                        shape = CircleShape
                    )
            )
        }
    }
}

private fun createReadOnlyFolderPickerIntent(): Intent {
    return Intent(
        Intent.ACTION_OPEN_DOCUMENT_TREE
    ).apply {
        addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )

        addFlags(
            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )

        addFlags(
            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
        )
    }
}

private fun persistReadPermissionIfPossible(
    context: Context,
    uri: Uri,
    resultIntent: Intent?
) {
    val readFlag =
        Intent.FLAG_GRANT_READ_URI_PERMISSION

    val persistableFlag =
        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION

    val flags =
        resultIntent?.flags
            ?: 0

    val canPersistRead =
        flags and readFlag != 0 &&
                flags and persistableFlag != 0

    if (
        !canPersistRead
    ) {
        return
    }

    try {
        context.contentResolver.takePersistableUriPermission(
            uri,
            readFlag
        )
    } catch (_: Exception) {
    }
}