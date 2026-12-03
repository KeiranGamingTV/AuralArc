package com.keiranhaas.auralarc.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keiranhaas.auralarc.audio.NativeAudioEngine
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

@Composable
fun DecoderTestDialog(
    onDismiss: () -> Unit
) {
    val context =
        LocalContext.current

    val scope =
        rememberCoroutineScope()

    var fileName by remember {
        mutableStateOf<String?>(
            null
        )
    }

    var report by remember {
        mutableStateOf(
            ""
        )
    }

    var running by remember {
        mutableStateOf(
            false
        )
    }

    val picker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (
                uri != null
            ) {
                val name =
                    queryDisplayName(
                        context,
                        uri
                    )

                fileName =
                    name

                report =
                    ""

                running =
                    true

                scope.launch {
                    val result =
                        withContext(
                            Dispatchers.IO
                        ) {
                            runDecoderCheck(
                                context,
                                uri,
                                name
                            )
                        }

                    report =
                        result

                    running =
                        false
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
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        16.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(
                    12.dp
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Decoder Test",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AuralArcStyle.TextPrimary
                    )

                    TextButton(
                        onClick = onDismiss
                    ) {
                        Text(
                            text = "Close",
                            color = AuralArcStyle.TextPrimary
                        )
                    }
                }

                AuralArcButton(
                    onClick = {
                        picker.launch(
                            arrayOf(
                                "audio/*",
                                "application/octet-stream"
                            )
                        )
                    },
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Choose Audio File",
                        fontWeight = FontWeight.Bold
                    )
                }

                AuralArcButton(
                    onClick = {
                        fileName =
                            "Resampler test (no file needed)"

                        report =
                            ""

                        running =
                            true

                        scope.launch {
                            val result =
                                withContext(
                                    Dispatchers.IO
                                ) {
                                    try {
                                        if (
                                            NativeAudioEngine.isAvailable
                                        ) {
                                            "AuralArc ${getAppVersionName(context)}\n" +
                                                    "Engine ${NativeAudioEngine.version()} (${NativeAudioEngine.abi()})\n" +
                                                    "Device ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n\n" +
                                                    NativeAudioEngine.runResamplerCheck()
                                        } else {
                                            "RESULT: FAIL\nThe native audio engine did not load.\n"
                                        }
                                    } catch (error: Throwable) {
                                        "RESULT: FAIL\nError: ${error.message}\n"
                                    }
                                }

                            report =
                                result

                            running =
                                false
                        }
                    },
                    enabled = !running,
                    containerColor = AuralArcStyle.SurfaceSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Run Resampler Test",
                        fontWeight = FontWeight.Bold
                    )
                }

                fileName?.let { name ->
                    Text(
                        text = name,
                        color = AuralArcStyle.TextSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                if (
                    running
                ) {
                    CircularProgressIndicator(
                        color = AuralArcStyle.PurpleBright
                    )
                }

                if (
                    report.isNotEmpty()
                ) {
                    Column(
                        modifier = Modifier
                            .weight(
                                1f
                            )
                            .fillMaxWidth()
                            .verticalScroll(
                                rememberScrollState()
                            )
                    ) {
                        SelectionContainer {
                            Text(
                                text = report,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = AuralArcStyle.TextPrimary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(
                            8.dp
                        )
                    ) {
                        AuralArcButton(
                            onClick = {
                                val clipboard =
                                    context.getSystemService(
                                        ClipboardManager::class.java
                                    )

                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "Decoder test report",
                                        report
                                    )
                                )
                            },
                            containerColor = AuralArcStyle.SurfaceSoft,
                            modifier = Modifier.weight(
                                1f
                            )
                        ) {
                            Text(
                                text = "Copy"
                            )
                        }

                        AuralArcButton(
                            onClick = {
                                val send =
                                    Intent(
                                        Intent.ACTION_SEND
                                    ).apply {
                                        type =
                                            "text/plain"

                                        putExtra(
                                            Intent.EXTRA_SUBJECT,
                                            "AuralArc decoder test"
                                        )

                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            report
                                        )
                                    }

                                context.startActivity(
                                    Intent.createChooser(
                                        send,
                                        "Share report"
                                    )
                                )
                            },
                            modifier = Modifier.weight(
                                1f
                            )
                        ) {
                            Text(
                                text = "Share"
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun queryDisplayName(
    context: Context,
    uri: Uri
): String {
    return try {
        context.contentResolver.query(
            uri,
            arrayOf(
                OpenableColumns.DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            if (
                cursor.moveToFirst()
            ) {
                cursor.getString(
                    0
                )
            } else {
                null
            }
        } ?: "Selected file"
    } catch (_: Exception) {
        "Selected file"
    }
}

private fun runDecoderCheck(
    context: Context,
    uri: Uri,
    name: String
): String {
    val header =
        buildString {
            appendLine(
                "AuralArc ${getAppVersionName(context)}"
            )

            appendLine(
                "Engine ${NativeAudioEngine.version()} (${NativeAudioEngine.abi()})"
            )

            appendLine(
                "Device ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
            )

            appendLine(
                "File: $name"
            )

            appendLine()
        }

    if (
        !NativeAudioEngine.isAvailable
    ) {
        return header + "RESULT: FAIL\nThe native audio engine did not load.\n"
    }

    return try {
        val descriptor =
            context.contentResolver.openFileDescriptor(
                uri,
                "r"
            ) ?: return header + "RESULT: FAIL\nThe file could not be opened.\n"

        descriptor.use {
            header +
                    NativeAudioEngine.runDecodeCheck(
                        it.fd
                    ) +
                    "\n" +
                    bridgeCheck(
                        it.fd
                    )
        }
    } catch (error: Throwable) {
        header + "RESULT: FAIL\nError: ${error.message}\n"
    }
}

private fun bridgeCheck(
    fd: Int
): String {
    val handle =
        NativeAudioEngine.open(
            fd
        )

    if (
        handle == 0L
    ) {
        return "App bridge: FAIL (${NativeAudioEngine.lastError()})\n"
    }

    return try {
        val info =
            NativeAudioEngine.info(
                handle
            )

        val channels =
            info[1].toInt()

        val buffer =
            FloatArray(
                4096 * channels
            )

        val got =
            NativeAudioEngine.read(
                handle,
                buffer,
                4096
            )

        var peak =
            0f

        for (
        index in 0 until got * channels
        ) {
            peak =
                maxOf(
                    peak,
                    abs(
                        buffer[index]
                    )
                )
        }

        val seeked =
            NativeAudioEngine.seek(
                handle,
                0L
            )

        val ok =
            got > 0 && seeked

        "App bridge: ${if (ok) "OK" else "FAIL"} (read $got frames, peak %.4f, seek $seeked)\n".format(
            peak
        )
    } finally {
        NativeAudioEngine.close(
            handle
        )
    }
}
