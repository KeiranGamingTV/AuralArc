package com.keiranhaas.auralarc.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.keiranhaas.auralarc.ui.theme.AuralArcStyle
import kotlin.math.abs
import androidx.compose.material3.ExperimentalMaterial3Api

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuralArcSeekBar(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    dragging: Boolean,
    playing: Boolean,
    speed: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var shown by remember {
        mutableFloatStateOf(
            value
        )
    }

    val maxValue =
        valueRange.endInclusive

    LaunchedEffect(
        value,
        dragging,
        playing,
        speed
    ) {
        if (
            dragging ||
            !playing
        ) {
            shown =
                value

            return@LaunchedEffect
        }

        shown =
            if (
                abs(
                    shown - value
                ) > 400f
            ) {
                value
            } else {
                shown + (value - shown) * 0.25f
            }

        val base =
            shown

        val start =
            withFrameNanos {
                it
            }

        while (true) {
            withFrameNanos { now ->
                shown =
                    (
                            base +
                                    (now - start) / 1_000_000f * speed
                            ).coerceIn(
                            0f,
                            maxValue
                        )
            }
        }
    }

    val interactionSource =
        remember {
            MutableInteractionSource()
        }

    val colors =
        SliderDefaults.colors(
            thumbColor =
                AuralArcStyle.PurpleBright,

            activeTrackColor =
                AuralArcStyle.PurpleBright,

            inactiveTrackColor =
                AuralArcStyle.SurfaceBright,

            activeTickColor =
                AuralArcStyle.PurpleBright,

            inactiveTickColor =
                AuralArcStyle.TextMuted
        )

    Slider(
        value =
            (
                    if (dragging) value else shown
                    ).coerceIn(
                    valueRange.start,
                    maxValue
                ),
        onValueChange =
            onValueChange,
        onValueChangeFinished =
            onValueChangeFinished,
        valueRange =
            valueRange,
        modifier =
            modifier,
        colors =
            colors,
        interactionSource =
            interactionSource,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = interactionSource,
                colors = colors
            )
        },
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                colors = colors,
                thumbTrackGapSize = 0.dp
            )
        }
    )
}