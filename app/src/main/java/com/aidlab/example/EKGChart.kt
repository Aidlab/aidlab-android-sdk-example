@file:Suppress("FunctionName")

package com.aidlab.example

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun EKGChart(ecgSamples: List<Float>) {
    val minSample = ecgSamples.minOrNull() ?: 0f
    val maxSample = ecgSamples.maxOrNull() ?: 0f

    val buffer = (maxSample - minSample) * 0.1f
    val adjustedMinSample = minSample - buffer
    val adjustedMaxSample = maxSample + buffer
    val range = (adjustedMaxSample - adjustedMinSample).takeIf { it > 0f } ?: 1f

    Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
        val maxSamples = 2000
        val sampleSpacing = size.width / maxSamples
        val visible = ecgSamples.takeLast(maxSamples)

        fun scaleSample(sample: Float): Float = (sample - adjustedMinSample) / range * size.height

        var lastX = 0f
        visible.forEachIndexed { index, sample ->
            if (index > 0) {
                val startX = lastX
                val startY = size.height - scaleSample(visible[index - 1])
                val stopX = startX + sampleSpacing
                val stopY = size.height - scaleSample(sample)

                drawLine(
                    color = Color.Blue,
                    start = Offset(startX, startY),
                    end = Offset(stopX, stopY),
                    strokeWidth = 2.dp.toPx(),
                )
            }
            lastX += sampleSpacing
        }
    }
}
