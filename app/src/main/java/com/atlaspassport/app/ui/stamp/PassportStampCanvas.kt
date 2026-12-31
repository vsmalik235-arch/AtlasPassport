package com.atlaspassport.app.ui.stamp

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.domain.model.StampBorderShape

@Composable
fun PassportStampCanvas(
    stamp: PassportStampEntity,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp
) {
    val context = LocalContext.current
    Canvas(modifier = modifier.size(size)) {
        val drawSize = minOf(this.size.width, this.size.height)
        drawContext.canvas.nativeCanvas.let { nativeCanvas ->
            nativeCanvas.save()
            nativeCanvas.translate(
                (this.size.width - drawSize) / 2f,
                (this.size.height - drawSize) / 2f
            )
            StampRenderer.drawStamp(nativeCanvas, context, stamp, drawSize)
            nativeCanvas.restore()
        }
    }
}

@Composable
fun PlannedStampSilhouette(
    placeName: String,
    borderShape: StampBorderShape = StampBorderShape.CIRCLE,
    outlineColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 136.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(
            width = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
        )
        val dim = minOf(this.size.width, this.size.height)
        val r = dim * 0.42f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)

        if (borderShape == StampBorderShape.POSTMARK) {
            drawRoundRect(
                color = outlineColor.copy(alpha = 0.45f),
                topLeft = Offset(center.x - r * 1.05f, center.y - r * 0.68f),
                size = Size(r * 2.1f, r * 1.36f),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = stroke
            )
        } else {
            drawCircle(
                color = outlineColor.copy(alpha = 0.45f),
                radius = r,
                center = center,
                style = stroke
            )
            drawCircle(
                color = outlineColor.copy(alpha = 0.25f),
                radius = r * 0.85f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}
