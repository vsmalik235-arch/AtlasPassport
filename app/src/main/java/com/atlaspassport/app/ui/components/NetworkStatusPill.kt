package com.atlaspassport.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.atlaspassport.app.R
import com.atlaspassport.app.core.ui.theme.BotanicalSage
import com.atlaspassport.app.core.ui.theme.CompassTerracotta

@Composable
fun NetworkStatusPill(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    pendingCount: Int = 0
) {
    val dotColor by animateColorAsState(
        targetValue = if (isOnline) BotanicalSage else CompassTerracotta,
        label = "net_dot"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isOnline) BotanicalSage.copy(alpha = 0.14f) else CompassTerracotta.copy(alpha = 0.16f),
        label = "net_bg"
    )
    val onlineText = stringResource(R.string.status_online)
    val offlineText = stringResource(R.string.status_offline)
    val label = when {
        !isOnline && pendingCount > 0 -> "$offlineText · $pendingCount queued"
        !isOnline -> offlineText
        pendingCount > 0 -> "Syncing ($pendingCount)"
        else -> onlineText
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .background(bgColor, RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isOnline) BotanicalSage else CompassTerracotta
            )
        }
    }
}
