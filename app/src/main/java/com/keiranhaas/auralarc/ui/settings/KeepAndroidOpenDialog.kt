package com.keiranhaas.auralarc.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import java.time.LocalDate

private const val KEEP_ANDROID_OPEN_URL =
    "https://keepandroidopen.org"

private val KEEP_ANDROID_OPEN_END_DATE: LocalDate =
    LocalDate.of(
        2027,
        1,
        1
    )

@Composable
fun KeepAndroidOpenDialogHost() {
    val context =
        LocalContext.current

    var visible by rememberSaveable {
        mutableStateOf(
            LocalDate.now().isBefore(
                KEEP_ANDROID_OPEN_END_DATE
            )
        )
    }

    if (
        !visible
    ) {
        return
    }

    AlertDialog(
        onDismissRequest = {
            visible =
                false
        },
        containerColor = AuralArcStyle.Surface,
        title = {
            Text(
                text = "Keep Android Open",
                color = AuralArcStyle.TextPrimary
            )
        },
        text = {
            Text(
                text = "Google plans to require every Android developer to register with Google, and to verify their identity, before their apps can be installed on certified Android devices, even apps shared outside the Play Store. This would end the freedom to install software from independent developers, and it affects apps like AuralArc.\n\nThe Keep Android Open campaign explains what is changing and how you can speak up.",
                color = AuralArcStyle.TextSecondary
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(
                                    KEEP_ANDROID_OPEN_URL
                                )
                            )
                        )
                    } catch (_: Exception) {
                    }

                    visible =
                        false
                }
            ) {
                Text(
                    text = "Learn More",
                    color = AuralArcStyle.PurpleBright
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    visible =
                        false
                }
            ) {
                Text(
                    text = "Dismiss",
                    color = AuralArcStyle.TextSecondary
                )
            }
        }
    )
}