package com.github.korurg.ui.widgets

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import com.github.korurg.ui.theme.SkeletonBaseColor
import com.github.korurg.ui.theme.SkeletonHighlightColor

private const val SHIMMER_DURATION_MILLIS = 1_200

/** A loading placeholder: a rectangle of the caller's shape with an animated shimmer gradient. */
@Composable
fun SkeletonBox(modifier: Modifier = Modifier, shape: Shape = RectangleShape) {
    val transition = rememberInfiniteTransition(label = "skeletonShimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = SHIMMER_DURATION_MILLIS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "skeletonShimmerProgress",
    )
    Box(
        modifier
            .clip(shape)
            .drawBehind {
                val band = size.width.coerceAtLeast(1f)
                val startX = -band + (size.width + band) * progress
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(SkeletonBaseColor, SkeletonHighlightColor, SkeletonBaseColor),
                        start = Offset(startX, 0f),
                        end = Offset(startX + band, size.height),
                    ),
                )
            },
    )
}
