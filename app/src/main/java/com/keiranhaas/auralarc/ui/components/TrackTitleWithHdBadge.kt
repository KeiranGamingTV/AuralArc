package com.keiranhaas.auralarc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keiranhaas.auralarc.data.MusicTrack
import com.keiranhaas.auralarc.storage.LyricsAvailabilityStore
import com.keiranhaas.auralarc.storage.LyricsPreferences
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle

private val DlrcBadgeColor =
    Color(
        0xFF00E5FF
    )

@Composable
fun TrackTitleWithHdBadge(
    track: MusicTrack,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = AuralArcStyle.TextPrimary,
    maxLines: Int = 1,
    horizontalArrangement: Arrangement.Horizontal =
        Arrangement.Start,
    marqueeWhenOverflow: Boolean = false,
    textAlign: TextAlign = TextAlign.Start,
    centerTitleIndependently: Boolean = false,
    badgeScale: Float = 1f
) {
    val context =
        LocalContext.current

    val duetLyricsEnabled =
        LyricsPreferences.getDuetLyricsEnabled(
            context
        )

    val lyricsFlags =
        if (
            centerTitleIndependently
        ) {
            null
        } else {
            LyricsAvailabilityStore.flagsFor(
                track.uri
            )
        }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = horizontalArrangement
    ) {
        if (
            centerTitleIndependently &&
            track.isHighResolution
        ) {
            AuralArcHdBadge(
                modifier = Modifier
                    .alpha(
                        0f
                    )
                    .clearAndSetSemantics {
                    }
            )

            Spacer(
                modifier = Modifier.width(
                    7.dp
                )
            )
        }

        val titleModifier =
            Modifier.weight(
                1f
            )

        if (
            marqueeWhenOverflow &&
            maxLines == 1
        ) {
            OscillatingMarqueeText(
                text = track.title,
                modifier = titleModifier,
                style = style,
                color = color,
                fontWeight = FontWeight.Bold,
                textAlign = textAlign
            )
        } else {
            Text(
                text = track.title,
                modifier = titleModifier,
                style = style,
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign
            )
        }

        val showDlrcBadge =
            lyricsFlags != null &&
                    duetLyricsEnabled &&
                    lyricsFlags.hasDuet

        val showLrcBadge =
            lyricsFlags != null &&
                    !showDlrcBadge &&
                    lyricsFlags.hasLyrics

        if (
            showDlrcBadge
        ) {
            Spacer(
                modifier = Modifier.width(
                    5.dp
                )
            )

            AuralArcLabelBadge(
                text = "DLRC",
                color = DlrcBadgeColor,
                scale = badgeScale
            )
        }

        if (
            showLrcBadge
        ) {
            Spacer(
                modifier = Modifier.width(
                    5.dp
                )
            )

            AuralArcLabelBadge(
                text = "LRC",
                color = AuralArcStyle.PurpleBright,
                scale = badgeScale
            )
        }

        if (
            track.isHighResolution
        ) {
            Spacer(
                modifier = Modifier.width(
                    7.dp
                )
            )

            AuralArcHdBadge(
                scale = badgeScale
            )
        }
    }
}

@Composable
fun AuralArcHdBadge(
    modifier: Modifier = Modifier,
    scale: Float = 1f
) {
    Box(
        modifier = modifier
            .height(
                (18f * scale).dp
            )
            .background(
                color = AuralArcStyle.PurpleBright,
                shape = RoundedCornerShape(
                    50
                )
            )
            .padding(
                horizontal = (7f * scale).dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "HD",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = MaterialTheme.typography.labelSmall.fontSize * scale
            ),
            fontWeight = FontWeight.Bold,
            color = AuralArcStyle.TextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun AuralArcLabelBadge(
    text: String,
    color: Color,
    scale: Float = 1f
) {
    Box(
        modifier = Modifier
            .height(
                (16f * scale).dp
            )
            .background(
                color = color.copy(
                    alpha = 0.22f
                ),
                shape = RoundedCornerShape(
                    50
                )
            )
            .border(
                width = 1.dp,
                color = color.copy(
                    alpha = 0.6f
                ),
                shape = RoundedCornerShape(
                    50
                )
            )
            .padding(
                horizontal = (6f * scale).dp
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = (10f * scale).sp
            ),
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1
        )
    }
}