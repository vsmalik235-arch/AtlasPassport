package com.atlaspassport.app.ui.stamp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.atlaspassport.app.data.local.entity.PassportStampEntity
import com.atlaspassport.app.domain.model.StampBorderShape
import com.atlaspassport.app.ui.components.VectorBitmapHelper
import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-contrast procedural Passport Stamp renderer.
 * Always draws on warm ivory passport paper so every stamp ink is vivid in both Light and Dark Mode.
 * Displays the destination's unique landmark/user photo when available, or a custom vector emblem fallback.
 */
object StampRenderer {

    private val paperCream = Color.parseColor("#FAF3E3")
    private val paperEdge = Color.parseColor("#E3D5B8")
    private val antiqueGold = Color.parseColor("#C89B3C")

    fun drawStamp(
        canvas: Canvas,
        context: Context,
        stamp: PassportStampEntity,
        sizePx: Float
    ) {
        val inkColor = ensureReadableInk(stamp.inkColorHex)
        val center = sizePx / 2f
        val baseRadius = sizePx * 0.42f

        canvas.save()
        canvas.rotate(stamp.rotationDeg, center, center)

        // 1. Crisp warm ivory passport-paper backing with subtle shadow (fixes Dark Mode invisibility!)
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#38000000")
            style = Paint.Style.FILL
        }
        canvas.save()
        canvas.translate(0f, sizePx * 0.015f)
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius * 1.035f, shadowPaint)
        canvas.restore()

        val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paperCream
            style = Paint.Style.FILL
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius * 1.03f, paperPaint)

        val paperEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paperEdge
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.008f
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius * 1.03f, paperEdgePaint)

        // Subtle tinted ink wash inside border
        val washPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 16
            style = Paint.Style.FILL
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius * 0.98f, washPaint)

        // 2. Strong, vivid outer ink border
        val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 248
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.024f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius, outerPaint)

        // Inner dashed guide ring
        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 215
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.0085f
            pathEffect = DashPathEffect(floatArrayOf(sizePx * 0.025f, sizePx * 0.015f), 0f)
        }
        drawBorderPath(canvas, stamp.borderShape, center, baseRadius * 0.88f, innerPaint)

        // 3. Unique stamp content (photo vignette or custom vector emblem)
        val landmarkBitmap = loadStampPhotoBitmap(stamp.photoPath, (sizePx * 0.56f).toInt().coerceAtLeast(64))
        try {
            if (stamp.borderShape == StampBorderShape.POSTMARK) {
                drawPostmarkContent(canvas, context, stamp, inkColor, center, baseRadius, sizePx, landmarkBitmap)
            } else {
                drawEmblemStampContent(canvas, context, stamp, inkColor, center, baseRadius, sizePx, landmarkBitmap)
            }
        } finally {
            landmarkBitmap?.recycle()
        }

        // 4. Organic subtle ink speckles around the rim
        drawDistressedSpeckles(canvas, stamp.id, inkColor, center, baseRadius, sizePx)

        canvas.restore()
    }

    private fun ensureReadableInk(hex: String): Int {
        val raw = runCatching { Color.parseColor(hex) }.getOrDefault(Color.parseColor("#B83B1D"))
        val r = Color.red(raw)
        val g = Color.green(raw)
        val b = Color.blue(raw)
        // Brighten excessively dark navies/blacks slightly so ink stays unmistakably vivid on cream paper
        val lum = (0.299 * r + 0.587 * g + 0.114 * b)
        return if (lum < 45.0) {
            Color.rgb((r + 38).coerceAtMost(255), (g + 46).coerceAtMost(255), (b + 62).coerceAtMost(255))
        } else {
            raw
        }
    }

    private fun loadStampPhotoBitmap(path: String?, maxSize: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || file.length() < 100) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > maxSize * 2 || bounds.outHeight / sample > maxSize * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            val side = minOf(decoded.width, decoded.height)
            val cropped = Bitmap.createBitmap(
                decoded,
                (decoded.width - side) / 2,
                (decoded.height - side) / 2,
                side,
                side
            )
            if (cropped !== decoded) decoded.recycle()
            val scaled = Bitmap.createScaledBitmap(cropped, maxSize, maxSize, true)
            if (scaled !== cropped) cropped.recycle()
            scaled
        }.getOrNull()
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
                    center - radius * 0.74f,
                    center + radius * 1.06f,
                    center + radius * 0.74f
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
        sizePx: Float,
        landmarkBitmap: Bitmap?
    ) {
        // Arched top text: PLACE NAME
        val topText = stamp.placeName.uppercase(Locale.US).take(22)
        val topArcRadius = radius * 0.70f
        val topOval = RectF(
            center - topArcRadius,
            center - topArcRadius,
            center + topArcRadius,
            center + topArcRadius
        )
        val topPath = Path().apply { addArc(topOval, 194f, 152f) }
        val topTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 250
            textSize = if (topText.length > 15) sizePx * 0.050f else sizePx * 0.058f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        canvas.drawTextOnPath(topText, topPath, 0f, 0f, topTextPaint)

        // Arched bottom text: UNIQUE SPECIALTY LABEL
        val bottomText = stamp.specialtyLabel.uppercase(Locale.US).take(24)
        val bottomArcRadius = radius * 0.74f
        val bottomOval = RectF(
            center - bottomArcRadius,
            center - bottomArcRadius,
            center + bottomArcRadius,
            center + bottomArcRadius
        )
        val bottomPath = Path().apply { addArc(bottomOval, 166f, -152f) }
        val bottomTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 245
            textSize = if (bottomText.length > 18) sizePx * 0.042f else sizePx * 0.048f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.07f
        }
        canvas.drawTextOnPath(bottomText, bottomPath, 0f, 0f, bottomTextPaint)

        // Center vignette: real destination landmark photo OR high-contrast custom vector emblem
        val medallionCenterY = center - radius * 0.06f
        val medallionRadius = radius * 0.42f

        if (landmarkBitmap != null) {
            drawPhotoMedallion(canvas, landmarkBitmap, center, medallionCenterY, medallionRadius, inkColor, sizePx)
        } else {
            val emblemSize = (sizePx * 0.31f).toInt().coerceAtLeast(24)
            val emblemRes = VectorBitmapHelper.stampEmblemResByName(stamp.emblemResName)
            val emblemBitmap = VectorBitmapHelper.renderBitmap(
                context = context,
                drawableRes = emblemRes,
                sizePx = emblemSize,
                tintColor = inkColor
            )
            // Crisp soft medallion ring behind emblem
            val ringBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = inkColor
                alpha = 20
                style = Paint.Style.FILL
            }
            canvas.drawCircle(center, medallionCenterY, medallionRadius * 0.90f, ringBg)
            canvas.drawBitmap(
                emblemBitmap,
                center - emblemSize / 2f,
                medallionCenterY - emblemSize / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 250 }
            )
            emblemBitmap.recycle()
        }

        // Crisp pill banner for arrival date (always readable!)
        val bannerW = radius * 0.96f
        val bannerH = radius * 0.23f
        val bannerTop = center + radius * 0.23f
        val bannerRect = RectF(center - bannerW / 2f, bannerTop, center + bannerW / 2f, bannerTop + bannerH)
        val bannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = paperCream
            style = Paint.Style.FILL
        }
        val bannerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 240
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.008f
        }
        canvas.drawRoundRect(bannerRect, bannerH * 0.25f, bannerH * 0.25f, bannerBg)
        canvas.drawRoundRect(bannerRect, bannerH * 0.25f, bannerH * 0.25f, bannerStroke)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 255
            textSize = sizePx * 0.042f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        canvas.drawText(
            stamp.arrivalDateText,
            center,
            bannerRect.centerY() + datePaint.textSize * 0.35f,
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
        sizePx: Float,
        landmarkBitmap: Bitmap?
    ) {
        val left = center - radius * 0.92f
        val right = center + radius * 0.92f

        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 215
            strokeWidth = sizePx * 0.008f
        }
        canvas.drawLine(left, center - radius * 0.28f, right, center - radius * 0.28f, dividerPaint)
        canvas.drawLine(left, center + radius * 0.30f, right, center + radius * 0.30f, dividerPaint)

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 250
            textSize = sizePx * 0.052f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            letterSpacing = 0.06f
        }
        canvas.drawText(
            "${stamp.placeName.uppercase(Locale.US)} · ${stamp.country.uppercase(Locale.US)}".take(25),
            center,
            center - radius * 0.38f,
            headerPaint
        )

        if (landmarkBitmap != null) {
            drawPhotoMedallion(canvas, landmarkBitmap, left + radius * 0.30f, center + radius * 0.01f, radius * 0.25f, inkColor, sizePx)
        } else {
            val emblemSize = (sizePx * 0.22f).toInt().coerceAtLeast(24)
            val emblemRes = VectorBitmapHelper.stampEmblemResByName(stamp.emblemResName)
            val emblemBitmap = VectorBitmapHelper.renderBitmap(context, emblemRes, emblemSize, inkColor)
            canvas.drawBitmap(
                emblemBitmap,
                left + sizePx * 0.015f,
                center - emblemSize / 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 250 }
            )
            emblemBitmap.recycle()
        }

        val specialtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 250
            textSize = sizePx * 0.044f
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            stamp.specialtyLabel.uppercase(Locale.US).take(18),
            left + radius * 0.62f,
            center + sizePx * 0.015f,
            specialtyPaint
        )

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 250
            textSize = sizePx * 0.044f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            letterSpacing = 0.09f
        }
        canvas.drawText("ARRIVED  ${stamp.arrivalDateText}", center, center + radius * 0.50f, datePaint)
    }

    private fun drawPhotoMedallion(
        canvas: Canvas,
        photo: Bitmap,
        cx: Float,
        cy: Float,
        medallionRadius: Float,
        inkColor: Int,
        sizePx: Float
    ) {
        val clipPath = Path().apply {
            addCircle(cx, cy, medallionRadius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        // Subtle warm vintage contrast boost so landmark photo looks rich & authentic
        val cm = ColorMatrix().apply { setSaturation(0.92f) }
        val photoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        val destRect = RectF(cx - medallionRadius, cy - medallionRadius, cx + medallionRadius, cy + medallionRadius)
        canvas.drawBitmap(photo, null, destRect, photoPaint)

        // Very gentle ink vignette wash for cohesive rubber-stamp framing
        val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 22
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, medallionRadius, tintPaint)
        canvas.restore()

        // Crisp double ring around photo (gold inner + ink outer)
        val goldRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = antiqueGold
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.008f
        }
        val outerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            alpha = 240
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.011f
        }
        canvas.drawCircle(cx, cy, medallionRadius, outerRing)
        canvas.drawCircle(cx, cy, medallionRadius + sizePx * 0.012f, goldRing)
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
        repeat(28) {
            val angle = random.nextDouble() * 2.0 * PI
            val r = radius * (0.72 + random.nextDouble() * 0.25)
            val x = center + (r * cos(angle)).toFloat()
            val y = center + (r * sin(angle)).toFloat()
            dotPaint.alpha = random.nextInt(18, 48)
            canvas.drawCircle(x, y, sizePx * (0.002f + random.nextFloat() * 0.003f), dotPaint)
        }
    }
}
