package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

data class ChapterInfo(
    val positionInterval: Int,
    val name: String
)

@Preview
@Composable
fun BottomBarPreview() {
    var currentPosition by remember { mutableIntStateOf(5) }

    BottomBar(
        chapters = listOf(
            ChapterInfo(10, "Beginning"),
            ChapterInfo(20, "Middle"),
            ChapterInfo(50, "Convoluted End"),
        ),
        currentPosition = currentPosition,
        totalPositions = 80,
        onSliderEvent = { currentPosition = it }
    )
}

@Composable
fun BottomBar(
    chapters: List<ChapterInfo>,
    currentPosition: Int,
    totalPositions: Int,
    onSliderEvent: (position: Int) -> Unit,
    onChapterClick: () -> Unit = {}
) {
    val currentProgress =
        if (totalPositions > 0)
            currentPosition.toFloat() / totalPositions.toFloat()
        else
            0f

    val totalChapterPositions = chapters.sumOf { it.positionInterval }

    val breakpoints = chapters
        .dropLast(1)
        .runningFold(0f) { acc, chapter ->
            acc + chapter.positionInterval.toFloat() / totalChapterPositions
        }
        .drop(1)
        .toFloatArray()

    // Wrap in an M3 Surface container for proper tonal elevation and container background
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 100.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Using proper M3 typography token for primary labels
                Text(
                    text = findCurrentChapter(chapters, currentPosition),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    // Long chapter names shrink to one line so the counters always fit.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 12.dp)
                        .clickable(onClickLabel = "Contents", onClick = onChapterClick)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Replaced manual scale() with proper M3 typography token (labelSmall/bodySmall)
                    Text(
                        text = "pos. ${currentPosition + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = "${currentPosition + 1}/$totalPositions",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            BreakpointSlider(
                breakpoints = breakpoints,
                value = currentProgress,
                onValueChange = { fraction ->
                    val targetPosition =
                        (fraction * (totalPositions - 1))
                            .roundToInt()

                    onSliderEvent(targetPosition)
                }
            )
        }
    }
}

private fun findCurrentChapter(
    chapters: List<ChapterInfo>,
    position: Int
): String {
    var accumulated = 0

    for (chapter in chapters) {
        accumulated += chapter.positionInterval

        if (position < accumulated) {
            return chapter.name
        }
    }

    return chapters.lastOrNull()?.name ?: ""
}

@Preview
@Composable
fun BreakpointSliderPreview() {
    var value by remember { mutableFloatStateOf(0.6f) }
    BreakpointSlider(
        breakpoints = floatArrayOf(0.2f, 0.5f, 0.78312314f, 0.9f),
        value = value,
        onValueChange = { value = it }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreakpointSlider(
    breakpoints: FloatArray,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 3.dp,
    thumbSize: Dp = 10.dp,
    segmentGap: Dp = 2.dp,
) {
    // TODO: Remove padding on start and end of segments (this includes the split up inprogress segment too)
    val points = remember(breakpoints) { floatArrayOf(0f, *breakpoints, 1f) }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 32.dp) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            thumb = {
                Box(
                    Modifier.size(thumbSize + 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(thumbSize)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                CircleShape
                            )
                    )
                }
            },
            track = { sliderState ->
                val progressVal = sliderState.value
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0 until points.size - 1) {
                        val start = points[i]
                        val end = points[i + 1]
                        val size = end - start
                        
                        val startPadding = if (i == 0) 0.dp else segmentGap / 2
                        val endPadding = if (i == points.size - 2) 0.dp else segmentGap / 2

                        val segmentModifier = Modifier
                            .weight(size)
                            .height(trackHeight)
                            .padding(start = startPadding, end = endPadding)

                        when {
                            progressVal >= end -> Box(
                                segmentModifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                            progressVal <= start -> Box(
                                segmentModifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            )
                            else -> {
                                val fraction = (progressVal - start) / size
                                val activeEndPadding = if (i == points.size - 2) 0.dp else thumbSize / 2 + 2.dp
                                val inactiveStartPadding = if (i == 0) 0.dp else thumbSize / 2 + 2.dp

                                Row(segmentModifier) {
                                    Box(
                                        Modifier
                                            .weight(fraction)
                                            .fillMaxHeight()
                                            .padding(end = activeEndPadding)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    )
                                    Box(
                                        Modifier
                                            .weight(1f - fraction)
                                            .fillMaxHeight()
                                            .padding(start = inactiveStartPadding)
                                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        )
    }
}
