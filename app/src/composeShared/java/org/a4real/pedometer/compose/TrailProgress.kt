/*
    Privacy Friendly Pedometer is licensed under the GPLv3.
    Copyright (C) 2017  Tobias Neidig

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program. If not, see <http://www.gnu.org/licenses/>.
*/
package org.a4real.pedometer.compose

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun TrailProgress(
    goalSteps: Int,
    fraction: Float,
    accent: Color,
    track: Color,
    progressDescription: String,
    modifier: Modifier = Modifier,
) {
    val boundedFraction = (if (fraction.isFinite()) fraction else 0f).coerceIn(0f, 1f)
    val targetFraction = if (goalSteps > 0) boundedFraction else 0f
    val animatedFraction = remember { Animatable(targetFraction) }
    val motionEnabled = animationsEnabled() && goalSteps > 0
    LaunchedEffect(targetFraction, motionEnabled) {
        val delta = abs(targetFraction - animatedFraction.targetValue)
        if (motionEnabled && delta >= SMALL_DELTA) {
            animatedFraction.animateTo(targetFraction, PROGRESS_SPRING, initialVelocity = 0f)
        } else {
            animatedFraction.snapTo(targetFraction)
        }
    }
    Spacer(
        modifier = modifier
            .semantics {
                contentDescription = progressDescription
                if (goalSteps > 0) {
                    progressBarRangeInfo = ProgressBarRangeInfo(boundedFraction, 0f..1f)
                }
            }
            .drawWithCache {
                val path = Path()
                buildTrailPath(path, size)
                val measure = PathMeasure().apply { setPath(path, false) }
                val length = measure.length
                val segment = Path()
                val stroke = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    val progress = animatedFraction.value.coerceIn(0f, 1f)
                    drawPath(path, color = track, style = stroke)
                    if (progress > 0f && goalSteps > 0) {
                        segment.reset()
                        measure.getSegment(0f, length * progress, segment, true)
                        drawPath(
                            path = segment,
                            color = accent,
                            style = stroke,
                        )
                    }
                }
            },
    )
}

private const val SMALL_DELTA = 0.01f
private val PROGRESS_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
    visibilityThreshold = 0.0005f,
)

private val TrailPoints = listOf(
    Offset(0.04f, 0.82f),
    Offset(0.20f, 0.74f),
    Offset(0.37f, 0.56f),
    Offset(0.53f, 0.50f),
    Offset(0.69f, 0.42f),
    Offset(0.83f, 0.25f),
    Offset(0.96f, 0.16f),
)

private fun buildTrailPath(path: Path, size: Size) {
    val points = TrailPoints.map { point ->
        Offset(point.x * size.width, point.y * size.height)
    }
    path.reset()
    buildSmoothPath(path, points)
}

private fun buildSmoothPath(path: Path, points: List<Offset>) {
    if (points.size < 2) return
    path.moveTo(points.first().x, points.first().y)
    for (index in 0 until points.size - 1) {
        val previous = points[if (index > 0) index - 1 else index]
        val start = points[index]
        val end = points[index + 1]
        val next = points[if (index + 2 < points.size) index + 2 else index + 1]
        path.cubicTo(
            start.x + (end.x - previous.x) / 6f,
            start.y + (end.y - previous.y) / 6f,
            end.x - (next.x - start.x) / 6f,
            end.y - (next.y - start.y) / 6f,
            end.x,
            end.y,
        )
    }
}

@Composable
private fun animationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(
            resolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) > 0f
    }
}
