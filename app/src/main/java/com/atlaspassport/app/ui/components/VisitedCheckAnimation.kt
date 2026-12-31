package com.atlaspassport.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.atlaspassport.app.R

@Composable
fun AnimatedPlaceSeal(
    visited: Boolean,
    size: Dp = 44.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (visited) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "seal_scale"
    )
    val clickableModifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier

    AnimatedContent(
        targetState = visited,
        transitionSpec = {
            (scaleIn(
                initialScale = 0.65f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
            ) + fadeIn()) togetherWith fadeOut()
        },
        modifier = clickableModifier.scale(scale),
        label = "seal_toggle"
    ) { isVisited ->
        Image(
            painter = painterResource(
                id = if (isVisited) R.drawable.ic_place_visited_badge
                else R.drawable.ic_place_unvisited_badge
            ),
            contentDescription = if (isVisited) "Visited seal" else "Unvisited destination seal",
            modifier = Modifier.size(size)
        )
    }
}
