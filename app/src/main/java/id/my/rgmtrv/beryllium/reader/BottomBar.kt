package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

@Preview
@Composable
fun BottomBar(current: Float = .5f) {
    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 100.dp)
            .padding(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(5.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Chapter")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("pg. 10", modifier = Modifier.scale(0.8f))
                Text("10/120")
            }
        }
        BreakpointSlider(breakpoints = floatArrayOf(0.3f, 0.7f), value = current, onValueChange = {})
    }
}

inline fun FloatArray.forEachPair(block: (Float, Float) -> Unit) {
    var i = 0
    while (i + 1 < size) {
        block(this[i], this[i + 1])
        i += 2
    }
}

enum class IntervalState {
    Read,
    NotRead,
    InProgress
}

data class Interval(
    val size: Float,
    val state: IntervalState,
    val progress: Float = 0f
)

fun calculateIntervals(
    breakpoints: FloatArray,
    progress: Float
): List<Interval> {
    val points = floatArrayOf(0f, *breakpoints, 1f)

    return buildList {
        for (i in 0 until points.lastIndex) {
            val start = points[i]
            val end = points[i + 1]
            val size = end - start

            add(
                when {
                    progress >= end -> {
                        Interval(
                            size = size,
                            state = IntervalState.Read
                        )
                    }

                    progress <= start -> {
                        Interval(
                            size = size,
                            state = IntervalState.NotRead
                        )
                    }

                    else -> {
                        Interval(
                            size = size,
                            state = IntervalState.InProgress,
                            progress = (progress - start) / size
                        )
                    }
                }
            )
        }
    }
}

@Preview
@Composable
fun BreakpointSliderPreview() {
    var value by remember {mutableFloatStateOf(0.6f)}
    BreakpointSlider(floatArrayOf(
        0.2f,
        0.5f,
        0.78312314f,
        0.9f
    ), value ) { value=it }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreakpointSlider(
    breakpoints: FloatArray,
    value: Float,
    onValueChange: (Float) -> Unit
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        thumb = {
            Box(
                Modifier.size(15.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(10.dp)
                        .background(
                            MaterialTheme.colorScheme.primary,
                            CircleShape
                        )
                )
            }
        },
        track = { sliderState ->

            val intervals = calculateIntervals(
                breakpoints = breakpoints,
                progress = sliderState.value
            )

            Row(
                Modifier.fillMaxWidth()
            ) {
                intervals.forEach { interval ->

                    when (interval.state) {
                        IntervalState.InProgress -> {
                            Row(
                                Modifier
                                    .weight(interval.size)
                                    .height(3.dp)
                                    .padding(1.dp, 0.dp)
                            ) {
                                Box(
                                    Modifier
                                        .weight(interval.progress)
                                        .fillMaxHeight()
                                        .padding(end=7.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary,
                                            CircleShape
                                        )
                                )

                                Box(
                                    Modifier
                                        .weight(1f - interval.progress)
                                        .fillMaxHeight()
                                        .padding(start=7.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant,
                                            CircleShape
                                        )
                                )
                            }
                        }

                        IntervalState.Read -> {
                            Box(
                                Modifier
                                    .weight(interval.size)
                                    .height(3.dp)
                                    .padding(1.dp, 0.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        CircleShape
                                    )
                            )
                        }

                        IntervalState.NotRead -> {
                            Box(
                                Modifier
                                    .weight(interval.size)
                                    .height(3.dp)
                                    .padding(1.dp, 0.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        }
    )
}