package com.keiranhaas.auralarc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.keiranhaas.auralarc.storage.ColorThemePreferences
import com.keiranhaas.auralarc.storage.PowerSavingPreferences
import com.keiranhaas.auralarc.ui.theme.AuralArcColorTheme
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle

@Composable
fun ThemeSwatchRow() {
    val context =
        LocalContext.current

    val selected =
        ColorThemePreferences.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(
            4.dp
        )
    ) {
        AuralArcColorTheme.entries.forEach { theme ->
            val isSelected =
                theme == selected

            Column(
                modifier = Modifier
                    .weight(
                        1f
                    )
                    .clip(
                        RoundedCornerShape(
                            14.dp
                        )
                    )
                    .clickable {
                        ColorThemePreferences.setTheme(
                            context,
                            theme
                        )
                    }
                    .padding(
                        vertical = 8.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(
                            52.dp
                        )
                        .clip(
                            CircleShape
                        )
                        .background(
                            theme.surfaceBright
                        )
                        .border(
                            width =
                                if (
                                    isSelected
                                ) {
                                    3.dp
                                } else {
                                    1.dp
                                },
                            color =
                                if (
                                    isSelected
                                ) {
                                    theme.accentBright
                                } else {
                                    theme.divider
                                },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(
                                28.dp
                            )
                            .clip(
                                CircleShape
                            )
                            .background(
                                theme.accent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (
                            isSelected
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = theme.textPrimary,
                                modifier = Modifier.size(
                                    18.dp
                                )
                            )
                        }
                    }
                }

                Spacer(
                    modifier = Modifier.height(
                        6.dp
                    )
                )

                Text(
                    text = theme.label,
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (
                            isSelected
                        ) {
                            AuralArcStyle.TextPrimary
                        } else {
                            AuralArcStyle.TextMuted
                        },
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ThemePickerCard() {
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
                text = "Color Theme",
                style = MaterialTheme.typography.titleMedium,
                color = AuralArcStyle.TextPrimary
            )

            Spacer(
                modifier = Modifier.height(
                    4.dp
                )
            )

            Text(
                text =
                    if (
                        PowerSavingPreferences.isEnabled()
                    ) {
                        "Power Saving is on, so the theme is paused until you turn it off."
                    } else {
                        "Choose the accent and background colors used across the app."
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = AuralArcStyle.TextMuted
            )

            Spacer(
                modifier = Modifier.height(
                    10.dp
                )
            )

            ThemeSwatchRow()
        }
    }
}