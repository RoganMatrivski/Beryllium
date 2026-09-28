package id.my.rgmtrv.beryllium.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt

data class ChapterInfo(
    val pagecount: Int,
    val name: String
)

@Preview
@Composable
fun BottomBarPreview() {
    var currentPage by remember { mutableIntStateOf(5) }
    BottomBar(
        listOf(
            ChapterInfo(10, "Beginning"),
            ChapterInfo(20, "Middle"),
            ChapterInfo(50, "Convoluted End"),
        ),
        currentPage,
        80,
    ) { currentPage = it }
}

//@Preview
@Composable
fun BottomBar(
    chapters: List<ChapterInfo>,
    currentPage: Int,
    totalPage: Int,
    onSliderEvent: (page: Int) -> Unit
) {
    val current by remember {mutableFloatStateOf(currentPage.toFloat() / totalPage.toFloat())}
    val totalChapterPage = chapters.sumOf { it.pagecount }
    val breakpoints = chapters.map { it.pagecount.toFloat() / totalChapterPage }.toFloatArray()

    Column(
        modifier = Modifier
            .defaultMinSize(minWidth = 100.dp)
            .padding(5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Chapter")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("pg. 10", modifier = Modifier.scale(0.8f))
                Text("10/120")
            }
        }
        BreakpointSlider(
            breakpoints = breakpoints,
            value = current,
            onValueChange = {
                val pageTarget = (totalPage * it).fastRoundToInt()
                onSliderEvent(pageTarget)
            }
        )
    }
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
                        val segmentModifier = Modifier
                            .weight(size)
                            .height(trackHeight)
                            .padding(horizontal = segmentGap / 2)

                        when {
                            progressVal >= end -> Box(
                                segmentModifier.background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                            progressVal <= start -> Box(
                                segmentModifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            )
                            else -> {
                                val fraction = (progressVal - start) / size
                                Row(segmentModifier) {
                                    Box(
                                        Modifier
                                            .weight(fraction)
                                            .fillMaxHeight()
                                            .padding(end = thumbSize / 2 + 2.dp)
                                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                                    )
                                    Box(
                                        Modifier
                                            .weight(1f - fraction)
                                            .fillMaxHeight()
                                            .padding(start = thumbSize / 2 + 2.dp)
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
