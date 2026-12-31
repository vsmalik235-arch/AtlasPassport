package com.atlaspassport.app.ui.stamp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.ui.components.VectorBitmapHelper
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Shared procedural Canvas renderer used identically by both Compose previews and offscreen PNG export.
 */
object StampRenderer {

    fun drawStamp(
        canvas: Canvas,
        context: Context,
        stamp: PassportStampEntity,
        sizePx: Float
    ) {
        val inkColor = runCatching { Color.parseColor(stamp.inkColorHex) }
            .getOrDefault(Color.parseColor("#1B2A41"))
        val center = sizePx / 2f
        val baseRadius = sizePx * 0.42f

        canvas.save()
        canvas.rotate(stamp.rotationDeg, center, center)

        // Subtle ink wash behind stamp
        val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 18
            style = Paint.Style.FILL
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius, washPaint)

        // Outer thick distressed border
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 230
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.022f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius, outerPaint)

        // Inner dashed guide ring
        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 195
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.008f
            pathEffect = DashPathEffect(floatArrayOf(sizePx * 0.025f, sizePx * 0.015f), 0f)
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius * 0.87f, innerPaint)

        if (stamp.borderShape == StampBorderShape.POSTMARK) {
            drawPostmarkContent(canvas, context, stamp, inkColor, center, baseRadius, sizePx)
        } else {
            drawEmblemStampContent(canvas, context, stamp, inkColor, center, baseRadius, sizePx)
        }

        // Weathered ink grain speckles for authentic rubber-stamp feel
        drawDistressedSpeckles(canvas, stamp.id, inkColor, center, baseRadius, sizePx)

        canvas.restore()
    }

    private fun drawBorderPath(
        canvas: Canvas,
        shape: StampBorderShape,
        center: Float,
        radius: Float,
        paint: Paint
    ) {
        when (shape) {
            StampBorderShape.CIRCLE -> canvas.drawCircle(center, center, radius, paint)

            StampBorderShape.OCTAGON -> {
                val path = Path()
                val sides = 8
                for (i in 0 until sides) {
                    val angle = (2.0 * PI * i / sides) - PI / 8.0
                    val x = center + (radius * cos(angle)).toFloat()
                    val y = center + (radius * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }

            StampBorderShape.SCALLOP -> {
                val path = Path()
                val teeth = 24
                val steps = teeth * 6
                for (i in 0..steps) {
                    val angle = 2.0 * PI * i / steps
                    val wave = sin(teeth * angle) * radius * 0.045
                    val r = radius * 0.96 + wave
                    val x = center + (r * cos(angle)).toFloat()
                    val y = center + (r * sin(angle)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                canvas.drawPath(path, paint)
            }

            StampBorderShape.POSTMARK -> {
                val rect = RectF(
                    center - radius * 1.06f,
                    center - radius * 0.72f,
                    center + radius * 1.06f,
                    center + radius * 0.72f
                )
                canvas.drawRoundRect(rect, radius * 0.12f, radius * 0.12f, paint)
            }

            StampBorderShape.SHIELD -> {
                val path = Path().apply {
                    moveTo(center, center - radius * 0.96f)
                    lineTo(center + radius * 0.86f, center - radius * 0.65f)
                    lineTo(center + radius * 0.82f, center + radius * 0.12f)
                    quadTo(center + radius * 0.74f, center + radius * 0.68f, center, center + radius * 0.98f)
                    quadTo(center - radius * 0.74f, center + radius * 0.68f, center - radius * 0.82f, center + radius * 0.12f)
                    lineTo(center - radius * 0.86f, center - radius * 0.65f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun drawEmblemStampContent(
        canvas: Canvas,
        context: Context,
        stamp: PassportStampEntity,
        inkColor: Int,
        center: Float,
        radius: Float,
        sizePx: Float
    ) {
        // Arched top text: PLACE NAME • COUNTRY
        val topText = "${stamp.placeName.uppercase(Locale.US)}  ★  ${stamp.country.uppercase(Locale.US)}"
            .take(28)
        val topArcRadius = radius * 0.69f
        val topOval = RectF(
            center - topArcRadius,
            center - topArcRadius,
            center + topArcRadius,
            center + topArcRadius
        )
        val topPath = Path().apply { addArc(topOval, 195f, 150f) }
        val topTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 235
            textSize = sizePx * 0.056f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawTextOnPath(topText, topPath, 0f, 0f, topTextPaint)

        // Arched bottom text: LOCAL SPECIALTY
        val bottomText = stamp.specialtyLabel.uppercase(Locale.US).take(24)
        val bottomArcRadius = radius * 0.72f
        val bottomOval = RectF(
            center - bottomArcRadius,
            center - bottomArcRadius,
            center + bottomArcRadius,
            center + bottomArcRadius
        )
        val bottomPath = Path().apply { addArc(bottomOval, 165f, -150f) }
        val bottomTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 225
            textSize = sizePx * 0.050f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.09f
        }
        canvas.drawTextOnPath(bottomText, bottomPath, 0f, 0f, bottomTextPaint)

        // Central tinted specialty vector emblem
        val emblemSize = (sizePx * 0.30f).toInt().coerceAtLeast(24)
        val emblemRes = VectorBitmapHelper.stampEmblemResByName(stamp.emblemResName)
        val emblemBitmap = VectorBitmapHelper.renderBitmap(
            context = context,
            drawableRes = emblemRes,
            sizePx = emblemSize,
            tintColor = inkColor
        )
        val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 228 }
        canvas.drawBitmap(
            emblemBitmap,
            center - emblemSize / 2f,
            center - emblemSize * 0.56f,
            emblemPaint
        )
        emblemBitmap.recycle()

        // Arrival date banner
        val dateBannerTop = center + radius * 0.16f
        val dateBannerBottom = center + radius * 0.37f
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 215
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.0065f
        }
        canvas.drawLine(center - radius * 0.52f, dateBannerTop, center + radius * 0.52f, dateBannerTop, bannerPaint)
        canvas.drawLine(center - radius * 0.52f, dateBannerBottom, center + radius * 0.52f, dateBannerBottom, bannerPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 240
            textSize = sizePx * 0.044f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        canvas.drawText(
            stamp.arrivalDateText,
            center,
            (dateBannerTop + dateBannerBottom) / 2f + datePaint.textSize * 0.36f,
            datePaint
        )
    }

    private fun drawPostmarkContent(
        canvas: Canvas,
        context: Context,
        stamp: PassportStampEntity,
        inkColor: Int,
        center: Float,
        radius: Float,
        sizePx: Float
    ) {
        val left = center - radius * 0.90f
        val right = center + radius * 0.90f

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 180
            strokeWidth = sizePx * 0.007f
        }
        canvas.drawLine(left, center - radius * 0.25f, right, center - radius * 0.25f, dividerPaint)
        canvas.drawLine(left, center + radius * 0.28f, right, center + radius * 0.28f, dividerPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 235
            textSize = sizePx * 0.060f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText(
            "${stamp.placeName.uppercase(Locale.US)} · ${stamp.country.uppercase(Locale.US)}".take(24),
            center,
            center - radius * 0.36f,
            headerPaint
        )

        val emblemSize = (sizePx * 0.22f).toInt().coerceAtLeast(24)
        val emblemRes = VectorBitmapHelper.stampEmblemResByName(stamp.emblemResName)
        val emblemBitmap = VectorBitmapHelper.renderBitmap(context, emblemRes, emblemSize, inkColor)
        canvas.drawBitmap(emblemBitmap, left + sizePx * 0.02f, center - emblemSize / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 225 })
        emblemBitmap.recycle()

        val specialtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 230
            textSize = sizePx * 0.050f
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            stamp.specialtyLabel.uppercase(Locale.US).take(18),
            left + emblemSize + sizePx * 0.05f,
            center + sizePx * 0.015f,
            specialtyPaint
        )

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 235
            textSize = sizePx * 0.046f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.1f
        }
        canvas.drawText("ARRIVED  ${stamp.arrivalDateText}", center, center + radius * 0.49f, datePaint)
    }

    private fun drawDistressedSpeckles(
        canvas: Canvas,
        seedKey: String,
        inkColor: Int,
        center: Float,
        radius: Float,
        sizePx: Float
    ) {
        val random = Random(abs(seedKey.hashCode()))
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            style = Paint.Style.FILL
        }
        val count = 42
        repeat(count) {
            val angle = random.nextDouble() * 2.0 * PI
            val r = radius * (0.25 + random.nextDouble() * 0.80)
            val x = center + (r * cos(angle)).toFloat()
            val y = center + (r * sin(angle)).toFloat()
            dotPaint.alpha = random.nextInt(18, 62)
            canvas.drawCircle(x, y, sizePx * (0.002f + random.nextFloat() * 0.004f), dotPaint)
        }
    }
}
