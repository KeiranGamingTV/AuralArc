package com.keiranhaas.auralarc.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Outline
import android.net.Uri
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import com.keiranhaas.auralarc.R
import com.keiranhaas.auralarc.navigation.Screen
import com.keiranhaas.auralarc.player.PlayerManager
import com.keiranhaas.auralarc.player.SmartShuffleState
import com.keiranhaas.auralarc.storage.AppearancePreferences
import com.keiranhaas.auralarc.storage.AudioBehaviorPreferences
import com.keiranhaas.auralarc.storage.DrivingModePreferences
import com.keiranhaas.auralarc.storage.FolderManager
import com.keiranhaas.auralarc.storage.LyricsPreferences
import com.keiranhaas.auralarc.storage.PowerSavingPreferences
import com.keiranhaas.auralarc.storage.TodaysPicksPreferences
import com.keiranhaas.auralarc.ui.components.AuralArcBackButton
import com.keiranhaas.auralarc.ui.components.AuralArcCard
import com.keiranhaas.auralarc.ui.components.AuralArcSlider
import com.keiranhaas.auralarc.ui.components.AuralArcSwitch
import com.keiranhaas.auralarc.ui.components.AuralArcTopBar
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import com.keiranhaas.auralarc.utils.CrashLogger
import com.keiranhaas.auralarc.utils.StorageAccess
import com.keiranhaas.auralarc.utils.UpdateChecker
import com.keiranhaas.auralarc.utils.UpdateResult
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keiranhaas.auralarc.storage.NavidromeEnabledPreferences
import com.keiranhaas.auralarc.ui.setup.FirstRunSetupScreen
import com.keiranhaas.auralarc.ui.components.ThemePickerCard

@Composable
fun SettingsScreen(
    navController: NavHostController
) {
    val context =
        LocalContext.current

    var drivingModeEnabled by remember {
        mutableStateOf(
            DrivingModePreferences.isDrivingModeEnabled(context)
        )
    }


    PowerSavingPreferences.initialize(context)

    var powerSavingEnabled by remember {
        mutableStateOf(
            PowerSavingPreferences.isEnabled()
        )
    }

    var showPowerSavingConfirmation by remember {
        mutableStateOf(false)
    }

    var duetLyricsEnabled by remember {
        mutableStateOf(
            LyricsPreferences.getDuetLyricsEnabled(
                context
            )
        )
    }

    var allFilesAccess by remember {
        mutableStateOf(
            StorageAccess.hasAllFilesAccess()
        )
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
                    val granted =
                        StorageAccess.hasAllFilesAccess()

                    if (
                        granted != allFilesAccess
                    ) {
                        allFilesAccess =
                            granted

                        LyricsState.invalidateLyricsFileIndex()
                    }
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

    SettingsMenuScaffold(
        title = "Settings",
        navController = navController
    ) {
        SettingsToggleCard(
            title = "Power Saving Mode",
            subtitle = if (powerSavingEnabled) {
                "Enabled. Navidrome access is blocked and Fluid UI Motion is disabled."
            } else {
                "Reduce background network activity, interface motion, and visual effects."
            },
            checked = powerSavingEnabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    showPowerSavingConfirmation = true
                } else {
                    PowerSavingPreferences.setEnabled(
                        context,
                        false
                    )
                    powerSavingEnabled = false
                }
            }
        )

        if (showPowerSavingConfirmation) {
            AlertDialog(
                onDismissRequest = {
                    showPowerSavingConfirmation = false
                },
                title = {
                    Text(
                        text = "Enable Power Saving Mode?",
                        color = AuralArcStyle.TextPrimary
                    )
                },
                text = {
                    Text(
                        text = "This mode is designed to reduce battery use by disabling Navidrome access, " +
                                "turning off Fluid UI Motion, and using a black interface. " +
                                "Local music playback remains available. Audio quality for local files " +
                                "will not be changed.",
                        color = AuralArcStyle.TextSecondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            PowerSavingPreferences.setEnabled(
                                context,
                                true
                            )
                            PlayerManager.pauseNetworkPlaybackForPowerSaving()
                            powerSavingEnabled = true
                            showPowerSavingConfirmation = false
                        }
                    ) {
                        Text("Enable")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showPowerSavingConfirmation = false
                        }
                    ) {
                        Text("Keep Disabled")
                    }
                },
                containerColor = AuralArcStyle.Surface
            )
        }

        SettingsToggleCard(
            title = "Enable Duet Lyrics",
            subtitle = "Use matching .dlrc files with separate synchronized lyrics for two singers.",
            checked = duetLyricsEnabled,
            onCheckedChange = { enabled ->
                duetLyricsEnabled =
                    enabled

                LyricsPreferences.setDuetLyricsEnabled(
                    context = context,
                    enabled = enabled
                )

                                LyricsState.invalidateLyricsFileIndex()
            }
        )

        if (
            StorageAccess.isAllFilesAccessAvailable(
                context
            )
        ) {
            SettingsToggleCard(
                title = "Find Lyrics Automatically",
                subtitle = if (allFilesAccess) {
                    "On. AuralArc finds .lrc and .dlrc files next to your songs without the Folder Picker."
                } else {
                    "Off. Allow All files access so AuralArc can find .lrc and .dlrc files next to your songs. You can also use the Folder Picker instead."
                },
                checked = allFilesAccess,
                onCheckedChange = {
                    StorageAccess.openAllFilesAccessSettings(
                        context
                    )
                }
            )
        }

        SettingsToggleCard(
            title = "Driving Mode",
            subtitle = if (drivingModeEnabled) {
                "Enabled. Large driving controls and configured Bluetooth activation are available."
            } else {
                "Disabled. Enable this to use the simplified, high-visibility driving interface."
            },
            checked = drivingModeEnabled,
            onCheckedChange = { enabled ->
                DrivingModePreferences.setDrivingModeEnabled(
                    context,
                    enabled
                )

                drivingModeEnabled = enabled
            }
        )

        SettingsIconRow(
            title = "Driving Mode Bluetooth",
            icon = Icons.Default.Bluetooth,
            onClick = {
                navController.navigate(
                    Screen.DrivingModeSettings.route
                )
            }
        )

        SettingsIconRow(
            title = "Navidrome",
            icon = Icons.Default.Cloud,
            onClick = {
                navController.navigate(
                    Screen.NavidromeMenu.route
                )
            }
        )

        SettingsIconRow(
            title = "Library",
            icon = Icons.Default.LibraryMusic,
            onClick = {
                navController.navigate(
                    Screen.LibraryMenu.route
                )
            }
        )

        SettingsIconRow(
            title = "Appearance",
            icon = Icons.Default.Palette,
            onClick = {
                navController.navigate(
                    Screen.AppearanceSettings.route
                )
            }
        )

        SettingsIconRow(
            title = "Audio",
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            onClick = {
                navController.navigate(
                    Screen.AudioAdvancedMenu.route
                )
            }
        )

        var showSetupAgain by remember {
            mutableStateOf(
                false
            )
        }

        if (
            showSetupAgain
        ) {
            Dialog(
                onDismissRequest = {
                    showSetupAgain =
                        false
                },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false
                )
            ) {
                FirstRunSetupScreen(
                    optionalOnly = true,
                    onFinished = {
                        showSetupAgain =
                            false
                    }
                )
            }
        }

        SettingsIconRow(
            title = "Run Setup Again",
            icon = Icons.Default.Refresh,
            onClick = {
                showSetupAgain =
                    true
            }
        )

        SettingsIconRow(
            title = "About AuralArc",
            icon = Icons.Default.Info,
            onClick = {
                navController.navigate(
                    Screen.AboutSettings.route
                )
            }
        )
    }
}

@Composable
fun NavidromeSettingsScreen(
    navController: NavHostController
) {
    BasicSettingsSubScreen(
        title = "Navidrome Settings",
        navController = navController
    ) {
        NavidromeSettingsCard()
    }
}

@Composable
fun LibraryFolderSettingsScreen(
    navController: NavHostController
) {
    BasicSettingsSubScreen(
        title = "Library Folders",
        navController = navController
    ) {
        AuralArcCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 10.dp,
                    vertical = 8.dp
                ),
            shape = AuralArcStyle.CardShape,
            backgroundColor = AuralArcStyle.Surface,
            elevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(
                    14.dp
                )
            ) {
                Text(
                    text = "Local Library Folders",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AuralArcStyle.TextPrimary
                )

                Text(
                    text = "AuralArc currently scans these local folders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuralArcStyle.TextMuted,
                    modifier = Modifier.padding(
                        top = 4.dp
                    )
                )

                FolderManager.allowedFolders.forEach { folder ->
                    Text(
                        text = folder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AuralArcStyle.TextSecondary,
                        modifier = Modifier.padding(
                            top = 8.dp
                        )
                    )
                }

                AuralArcButton(
                    onClick = {
                        FolderManager.folders =
                            FolderManager.allowedFolders.toMutableList()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = 14.dp
                        ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Restore,
                        contentDescription = null,
                        tint = AuralArcStyle.TextPrimary
                    )

                    Spacer(
                        modifier = Modifier.width(
                            6.dp
                        )
                    )

                    Text(
                        text = "Reset Local Folders",
                        color = AuralArcStyle.TextPrimary
                    )
                }

                Text(
                    text = "After changing folder settings, refresh the library from the main screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuralArcStyle.TextMuted,
                    modifier = Modifier.padding(
                        top = 8.dp
                    )
                )
            }
        }
    }
}

@Composable
fun AppearanceSettingsScreen(
    navController: NavHostController
) {
    val context =
        LocalContext.current

    AppearancePreferences.initializePageAnimations(
        context
    )

    val pageAnimationsEnabled by
    AppearancePreferences.pageAnimationsEnabledState

    var compactRows by remember {
        mutableStateOf(
            AppearancePreferences.getCompactRows(
                context
            )
        )
    }

    var showArtwork by remember {
        mutableStateOf(
            AppearancePreferences.getShowArtwork(
                context
            )
        )
    }

    BasicSettingsSubScreen(
        title = "Appearance",
        navController = navController
    ) {
        ThemePickerCard()

        SettingsToggleCard(
            title = "Fluid UI Motion",
            subtitle = "Use soft fade-and-scale motion between app content. Turn this off to use fade-only transitions.",
            checked = pageAnimationsEnabled,
            onCheckedChange = { enabled ->
                AppearancePreferences.setPageAnimationsEnabled(
                    context = context,
                    enabled = enabled
                )
            }
        )

        SettingsToggleCard(
            title = "Compact Song Rows",
            subtitle = "Use shorter song rows in library lists.",
            checked = compactRows,
            onCheckedChange = { enabled ->
                compactRows =
                    enabled

                AppearancePreferences.setCompactRows(
                    context,
                    enabled
                )
            }
        )

        SettingsToggleCard(
            title = "Show Album Art in Lists",
            subtitle = "Show artwork thumbnails in song rows.",
            checked = showArtwork,
            onCheckedChange = { enabled ->
                showArtwork =
                    enabled

                AppearancePreferences.setShowArtwork(
                    context,
                    enabled
                )
            }
        )
    }
}

@UnstableApi
@Composable
fun AudioBehaviorSettingsScreen(
    navController: NavHostController
) {
    val context =
        LocalContext.current

    var stopWhenClosed by remember {
        mutableStateOf(
            AudioBehaviorPreferences.getStopWhenAppClosed(
                context
            )
        )
    }

    var pauseOnDisconnect by remember {
        mutableStateOf(
            AudioBehaviorPreferences.getPauseOnHeadphoneDisconnect(
                context
            )
        )
    }

    var useAudioFocus by remember {
        mutableStateOf(
            AudioBehaviorPreferences.getUseAudioFocus(
                context
            )
        )
    }

    var autoplayEnabled by remember {
        mutableStateOf(
            AudioBehaviorPreferences.getAutoplayEnabled(
                context
            )
        )
    }

    var smartShuffleLevel by remember {
        mutableIntStateOf(
            AudioBehaviorPreferences.getSmartShuffleLevel(
                context
            )
        )
    }

    BasicSettingsSubScreen(
        title = "Audio Behavior",
        navController = navController
    ) {
        SettingsToggleCard(
            title = "Stop Music When App Closes",
            subtitle = "When AuralArc is closed completely, stop playback and stop the background service.",
            checked = stopWhenClosed,
            onCheckedChange = { enabled ->
                stopWhenClosed =
                    enabled

                AudioBehaviorPreferences.setStopWhenAppClosed(
                    context,
                    enabled
                )
            }
        )

        SettingsToggleCard(
            title = "Pause on Headphone Disconnect",
            subtitle = "Pause playback when headphones, aux, or Bluetooth audio disconnects.",
            checked = pauseOnDisconnect,
            onCheckedChange = { enabled ->
                pauseOnDisconnect =
                    enabled

                AudioBehaviorPreferences.setPauseOnHeadphoneDisconnect(
                    context,
                    enabled
                )

                PlayerManager.applyAudioBehaviorPreferences(
                    context
                )
            }
        )

        SettingsToggleCard(
            title = "Use Android Audio Focus",
            subtitle = "Let Android pause or lower playback when another app needs audio.",
            checked = useAudioFocus,
            onCheckedChange = { enabled ->
                useAudioFocus =
                    enabled

                AudioBehaviorPreferences.setUseAudioFocus(
                    context,
                    enabled
                )

                PlayerManager.applyAudioBehaviorPreferences(
                    context
                )
            }
        )

        SettingsToggleCard(
            title = "Autoplay",
            subtitle = "When your queue ends, keep playing songs similar to what you were just listening to.",
            checked = autoplayEnabled,
            onCheckedChange = { enabled ->
                autoplayEnabled =
                    enabled

                AudioBehaviorPreferences.setAutoplayEnabled(
                    context,
                    enabled
                )
            }
        )

        SmartShuffleSliderCard(
            level = smartShuffleLevel,
            onLevelChange = { newLevel ->
                smartShuffleLevel =
                    newLevel

                AudioBehaviorPreferences.setSmartShuffleLevel(
                    context,
                    newLevel
                )

                SmartShuffleState.level.value =
                    newLevel
            }
        )
    }
}

@Composable
fun AboutSettingsScreen(
    navController: NavHostController
) {
    val context =
        LocalContext.current

    val appVersion =
        remember {
            getAppVersionName(
                context
            )
        }

    val sourceCodeUrl =
        "https://github.com/KeiranGamingTV/AuralArc"

    var releaseNotesExpanded by remember {
        mutableStateOf(
            false
        )
    }

    val releaseNotes =
        ReleaseNotes.entries

    val coroutineScope =
        rememberCoroutineScope()

    var updateStatus by remember {
        mutableStateOf(
            "Check GitHub for a newer version"
        )
    }

    var updateUrl by remember {
        mutableStateOf<String?>(
            null
        )
    }

    var checkingForUpdate by remember {
        mutableStateOf(
            false
        )
    }

    SettingsMenuScaffold(
        title = "About AuralArc",
        navController = navController
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 22.dp,
                    vertical = 28.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "AuralArc",
                style = MaterialTheme.typography.displayLarge,
                fontSize = 48.sp,
                lineHeight = 56.sp,
                fontWeight = FontWeight.Bold,
                color = AuralArcStyle.TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(
                modifier = Modifier.height(
                    18.dp
                )
            )

            AndroidView(
                modifier = Modifier.size(
                    132.dp
                ),
                factory = { viewContext ->
                    val cornerRadiusPx =
                        34f * viewContext.resources.displayMetrics.density

                    ImageView(
                        viewContext
                    ).apply {
                        setImageResource(
                            R.mipmap.ic_launcher
                        )

                        scaleType =
                            ImageView.ScaleType.CENTER_CROP

                        clipToOutline =
                            true

                        outlineProvider =
                            object : ViewOutlineProvider() {
                                override fun getOutline(
                                    view: View,
                                    outline: Outline
                                ) {
                                    outline.setRoundRect(
                                        0,
                                        0,
                                        view.width,
                                        view.height,
                                        cornerRadiusPx
                                    )
                                }
                            }
                    }
                }
            )

            Spacer(
                modifier = Modifier.height(
                    26.dp
                )
            )

            Text(
                text = "Version $appVersion",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AuralArcStyle.TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(
                modifier = Modifier.height(
                    16.dp
                )
            )

            AuralArcCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AuralArcStyle.CardShape,
                backgroundColor = AuralArcStyle.Surface,
                elevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .auralArcClickable {
                                releaseNotesExpanded =
                                    !releaseNotesExpanded
                            }
                            .padding(
                                horizontal = 16.dp,
                                vertical = 14.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "View Release Notes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AuralArcStyle.TextPrimary,
                            modifier = Modifier.weight(
                                1f
                            )
                        )

                        Icon(
                            imageVector =
                                if (
                                    releaseNotesExpanded
                                ) {
                                    Icons.Default.ExpandLess
                                } else {
                                    Icons.Default.ExpandMore
                                },
                            contentDescription =
                                if (
                                    releaseNotesExpanded
                                ) {
                                    "Collapse release notes"
                                } else {
                                    "Expand release notes"
                                },
                            tint = AuralArcStyle.TextSecondary
                        )
                    }

                    if (
                        releaseNotesExpanded
                    ) {
                        HorizontalDivider(
                            color = AuralArcStyle.TextMuted.copy(
                                alpha = 0.25f
                            )
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = 18.dp,
                                    end = 18.dp,
                                    top = 14.dp,
                                    bottom = 16.dp
                                )
                        ) {
                            Text(
                                text = "--- Release Notes ---",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = AuralArcStyle.TextPrimary,
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.Center
                            )

                            Spacer(
                                modifier = Modifier.height(
                                    12.dp
                                )
                            )

                            releaseNotes.forEachIndexed { index, entry ->
                                if (
                                    index > 0
                                ) {
                                    Spacer(
                                        modifier = Modifier.height(
                                            18.dp
                                        )
                                    )
                                }

                                Text(
                                    text = "Version ${entry.version}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = AuralArcStyle.PurpleBright
                                )

                                Spacer(
                                    modifier = Modifier.height(
                                        8.dp
                                    )
                                )

                                ReleaseNoteBullets(
                                    notes = entry.notes
                                )
                            }
                        }
                    }
                }
            }

            Spacer(
                modifier = Modifier.height(
                    16.dp
                )
            )

            AuralArcCard(
                modifier = Modifier.fillMaxWidth(),
                shape = AuralArcStyle.CardShape,
                backgroundColor = AuralArcStyle.Surface,
                elevation = 6.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AboutActionRow(
                        title = "Send Feedback",
                        subtitle = "Opens a GitHub issue with your app and device info filled in",
                        onClick = {
                            openFeedback(
                                context
                            )
                        }
                    )

                    HorizontalDivider(
                        color = AuralArcStyle.TextMuted.copy(
                            alpha = 0.25f
                        )
                    )

                    AboutActionRow(
                        title = "Share Crash Log",
                        subtitle = "Send the crash reports saved on this device",
                        onClick = {
                            shareCrashLog(
                                context
                            )
                        }
                    )

                    HorizontalDivider(
                        color = AuralArcStyle.TextMuted.copy(
                            alpha = 0.25f
                        )
                    )

                    AboutActionRow(
                        title = "Check for Updates",
                        subtitle = updateStatus,
                        onClick = {
                            val url =
                                updateUrl

                            if (url != null) {
                                openUrl(
                                    context,
                                    url
                                )
                            } else if (!checkingForUpdate) {
                                checkingForUpdate =
                                    true

                                updateStatus =
                                    "Checking..."

                                coroutineScope.launch {
                                    when (
                                        val result =
                                            UpdateChecker.check(
                                                appVersion
                                            )
                                    ) {
                                        is UpdateResult.Available -> {
                                            updateUrl =
                                                result.url

                                            updateStatus =
                                                "Version ${result.version} is available. Tap to open the download page."
                                        }

                                        UpdateResult.UpToDate ->
                                            updateStatus =
                                                "You're on the latest version."

                                        UpdateResult.NoReleases ->
                                            updateStatus =
                                                "No releases have been published yet."

                                        UpdateResult.Failed ->
                                            updateStatus =
                                                "Couldn't check for updates. Check your connection and try again."
                                    }

                                    checkingForUpdate =
                                        false
                                }
                            }
                        }
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(
                    30.dp
                )
            )

            Box(
                modifier = Modifier
                    .size(
                        72.dp
                    )
                    .auralArcClickable {
                        val intent =
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(
                                    sourceCodeUrl
                                )
                            )

                        context.startActivity(
                            intent
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(
                        id = R.drawable.ic_github
                    ),
                    contentDescription = "Open GitHub source code",
                    tint = AuralArcStyle.TextPrimary,
                    modifier = Modifier.size(
                        46.dp
                    )
                )
            }
        }
    }
}

@Composable
private fun AboutActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .auralArcClickable(
                onClick = onClick
            )
            .padding(
                horizontal = 16.dp,
                vertical = 14.dp
            )
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = AuralArcStyle.TextPrimary
        )

        Spacer(
            modifier = Modifier.height(
                4.dp
            )
        )

        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AuralArcStyle.TextMuted
        )
    }
}

private fun openUrl(
    context: Context,
    url: String
) {
    try {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse(
                    url
                )
            )
        )
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "No app found to open this link",
            Toast.LENGTH_SHORT
        ).show()
    }
}

private fun openFeedback(
    context: Context
) {
    val uri =
        Uri.parse(
            "https://github.com/KeiranGamingTV/AuralArc/issues/new"
        ).buildUpon()
            .appendQueryParameter(
                "title",
                "Feedback"
            )
            .appendQueryParameter(
                "body",
                "What happened, or what would you like to see?\n\n---\n" +
                        CrashLogger.deviceSummary()
            )
            .build()

    openUrl(
        context,
        uri.toString()
    )
}

private fun shareCrashLog(
    context: Context
) {
    val log =
        CrashLogger.readLog(
            context
        )

    if (log.isBlank()) {
        Toast.makeText(
            context,
            "No crashes have been recorded",
            Toast.LENGTH_SHORT
        ).show()

        return
    }

    val sendIntent =
        Intent(
            Intent.ACTION_SEND
        ).apply {
            type =
                "text/plain"

            putExtra(
                Intent.EXTRA_SUBJECT,
                "AuralArc crash log"
            )

            putExtra(
                Intent.EXTRA_TEXT,
                log
            )
        }

    try {
        context.startActivity(
            Intent.createChooser(
                sendIntent,
                "Share crash log"
            )
        )
    } catch (_: Exception) {
        Toast.makeText(
            context,
            "No app found to share with",
            Toast.LENGTH_SHORT
        ).show()
    }
}

@Composable
fun NavidromeMenuScreen(
    navController: NavHostController
) {
    val context =
        LocalContext.current

    var navidromeEnabled by remember {
        mutableStateOf(
            NavidromeEnabledPreferences.isEnabled(
                context
            )
        )
    }

    SettingsMenuScaffold(
        title = "Navidrome",
        navController = navController
    ) {
        SettingsToggleCard(
            title = "Enable Navidrome",
            subtitle = "Show the Navidrome option in your library and unlock server settings.",
            checked = navidromeEnabled,
            onCheckedChange = { enabled ->
                navidromeEnabled =
                    enabled

                NavidromeEnabledPreferences.setEnabled(
                    context,
                    enabled
                )

                if (
                    !enabled
                ) {
                    com.keiranhaas.auralarc.storage.LibrarySourcePreferences.saveLibrarySource(
                        context,
                        com.keiranhaas.auralarc.data.LibrarySource.LOCAL
                    )
                }
            }
        )

        if (
            navidromeEnabled
        ) {
            SettingsIconRow(
                title = "Server Settings",
                icon = Icons.Default.Settings,
                onClick = {
                    navController.navigate(
                        Screen.NavidromeSettings.route
                    )
                }
            )

            SettingsIconRow(
                title = "Diagnostics",
                icon = Icons.Default.BugReport,
                onClick = {
                    navController.navigate(
                        Screen.NavidromeDiagnostics.route
                    )
                }
            )
        }
    }
}

@Composable
fun LibraryMenuScreen(
    navController: NavHostController
) {
    val context =
        LocalContext.current

    var todaysPicksEnabled by remember {
        mutableStateOf(
            TodaysPicksPreferences.getEnabled(
                context
            )
        )
    }

    SettingsMenuScaffold(
        title = "Library",
        navController = navController
    ) {
        SettingsToggleCard(
            title = "Today's Picks",
            subtitle = "Show or hide the Today's Picks section on the Home page.",
            checked = todaysPicksEnabled,
            onCheckedChange = { enabled ->
                todaysPicksEnabled =
                    enabled

                TodaysPicksPreferences.setEnabled(
                    context,
                    enabled
                )
            }
        )

        PlaylistTransferSettingsSection()

        SettingsIconRow(
            title = "Default Folders",
            icon = Icons.Default.Folder,
            onClick = {
                navController.navigate(
                    Screen.LibraryFolderSettings.route
                )
            }
        )

        SettingsIconRow(
            title = "Clean-Up",
            icon = Icons.Default.Build,
            onClick = {
                navController.navigate(
                    Screen.LibraryCleanupSettings.route
                )
            }
        )

        SettingsIconRow(
            title = "Folder Picker",
            icon = Icons.Default.CreateNewFolder,
            onClick = {
                navController.navigate(
                    Screen.FolderPickerSettings.route
                )
            }
        )
    }
}

@Composable
fun AudioMenuScreen(
    navController: NavHostController
) {
    SettingsMenuScaffold(
        title = "Audio",
        navController = navController
    ) {
        SettingsIconRow(
            title = "Audio Behavior",
            icon = Icons.AutoMirrored.Filled.VolumeUp,
            onClick = {
                navController.navigate(
                    Screen.AudioBehaviorSettings.route
                )
            }
        )

        SettingsIconRow(
            title = "Advanced Audio",
            icon = Icons.Default.GraphicEq,
            onClick = {
                navController.navigate(
                    Screen.AudioAdvancedMenu.route
                )
            }
        )
    }
}

@Composable
private fun SmartShuffleSliderCard(
    level: Int,
    onLevelChange: (Int) -> Unit
) {
    AuralArcCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 10.dp,
                vertical = 7.dp
            ),
        shape = AuralArcStyle.CardShape,
        backgroundColor = AuralArcStyle.Surface,
        elevation = 8.dp
    ) {
        Column(
            modifier = Modifier.padding(
                14.dp
            )
        ) {
            Text(
                text = "Smart Shuffle",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AuralArcStyle.TextPrimary
            )

            Text(
                text = smartShuffleDescription(
                    level
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = AuralArcStyle.TextMuted,
                modifier = Modifier.padding(
                    top = 4.dp,
                    bottom = 8.dp
                )
            )

            AuralArcSlider(
                value = level.toFloat(),
                onValueChange = { value ->
                    onLevelChange(
                        value.roundToInt().coerceIn(
                            0,
                            4
                        )
                    )
                },
                valueRange = 0f..4f,
                steps = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Random",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuralArcStyle.TextMuted
                )

                Text(
                    text = "Balanced",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuralArcStyle.TextMuted
                )

                Text(
                    text = "Least Played",
                    style = MaterialTheme.typography.bodySmall,
                    color = AuralArcStyle.TextMuted
                )
            }
        }
    }
}

private fun smartShuffleDescription(
    level: Int
): String {
    return when (
        level.coerceIn(
            0,
            4
        )
    ) {
        0 ->
            "Completely random shuffle."

        1 ->
            "Mostly random with a small least-played boost."

        2 ->
            "Balanced between random and least-played songs."

        3 ->
            "Strongly favors songs you have listened to less."

        else ->
            "Mostly least-played songs, with a little randomness."
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    AuralArcCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 10.dp,
                vertical = 7.dp
            ),
        shape = AuralArcStyle.CardShape,
        backgroundColor = AuralArcStyle.Surface,
        elevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    14.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(
                    1f
                )
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AuralArcStyle.TextPrimary
                )

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AuralArcStyle.TextMuted,
                    modifier = Modifier.padding(
                        top = 4.dp
                    )
                )
            }

            AuralArcSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun BasicSettingsSubScreen(
    title: String,
    navController: NavHostController,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.background(
            brush = AuralArcStyle.appBackgroundBrush()
        ),
        topBar = {
            AuralArcTopBar(
                title = title,
                navigationIcon = {
                    AuralArcBackButton(
                        onClick = {
                            navController.safePopBackStack()
                        }
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    innerPadding
                )
                .verticalScroll(
                    rememberScrollState()
                )
                .padding(
                    bottom = 18.dp
                )
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsMenuScaffold(
    title: String,
    navController: NavHostController,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = Color.Transparent,
        modifier = Modifier.background(
            brush = AuralArcStyle.appBackgroundBrush()
        ),
        topBar = {
            AuralArcTopBar(
                title = title,
                navigationIcon = {
                    AuralArcBackButton(
                        onClick = {
                            navController.safePopBackStack()
                        }
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    innerPadding
                )
                .verticalScroll(
                    rememberScrollState()
                )
                .padding(
                    bottom = 18.dp
                )
        ) {
            content()
        }
    }
}

@Composable
fun SettingsIconRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    AuralArcCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 10.dp,
                vertical = 7.dp
            )
            .auralArcClickable {
                onClick()
            },
        shape = AuralArcStyle.CardShape,
        backgroundColor = AuralArcStyle.Surface,
        elevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = 14.dp,
                    vertical = 16.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AuralArcStyle.TextSecondary
            )

            Spacer(
                modifier = Modifier.width(
                    14.dp
                )
            )

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = AuralArcStyle.TextPrimary
            )
        }
    }
}

internal fun getAppVersionName(
    context: Context
): String {
    return try {
        val packageInfo =
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(
                        0
                    )
                )
            } else {
                @Suppress(
                    "DEPRECATION"
                )
                context.packageManager.getPackageInfo(
                    context.packageName,
                    0
                )
            }

        packageInfo.versionName ?: "1.0"
    } catch (_: Exception) {
        "1.0"
    }
}