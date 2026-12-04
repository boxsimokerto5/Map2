package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.example.R
import com.example.map.HazardType
import com.example.map.PoiCategory
import com.example.map.VehicleAvatar
import org.maplibre.android.maps.Style

internal object MapLibreIconIds {
    fun vehicle(avatar: VehicleAvatar) = "veloway-icon-vehicle-${avatar.name.lowercase()}"
    fun poi(category: PoiCategory) = "veloway-icon-poi-${category.name.lowercase()}"
    fun hazard(type: HazardType) = "veloway-icon-hazard-${type.name.lowercase()}"
    const val DROPPED_PIN = "veloway-icon-dropped-pin"
    const val WAYPOINT = "veloway-icon-waypoint"
}

internal fun computeProportionalDrawSize(
    srcWidth: Int,
    srcHeight: Int,
    maxWidthPx: Float,
    maxHeightPx: Float
): Pair<Int, Int> {
    if (srcWidth <= 0 || srcHeight <= 0) {
        return maxWidthPx.toInt().coerceAtLeast(1) to maxHeightPx.toInt().coerceAtLeast(1)
    }
    val scale = minOf(maxWidthPx / srcWidth.toFloat(), maxHeightPx / srcHeight.toFloat())
    val outW = (srcWidth * scale).toInt().coerceAtLeast(1)
    val outH = (srcHeight * scale).toInt().coerceAtLeast(1)
    return outW to outH
}

internal fun registerVeloWayIcons(context: Context, style: Style) {
    VehicleAvatar.entries.forEach { avatar ->
        style.addImage(MapLibreIconIds.vehicle(avatar), createVehicleBitmap(context, avatar))
    }
    PoiCategory.entries.forEach { cat ->
        style.addImage(MapLibreIconIds.poi(cat), createPoiBitmap(cat))
    }
    HazardType.entries.forEach { hz ->
        style.addImage(MapLibreIconIds.hazard(hz), createHazardBitmap(hz))
    }
    style.addImage(MapLibreIconIds.DROPPED_PIN, createDroppedPinBitmap())
    style.addImage(MapLibreIconIds.WAYPOINT, createWaypointBitmap())
}

internal fun createVehicleBitmap(context: Context, avatar: VehicleAvatar): Bitmap {
    val size = 256
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply {
        // Lock logical pixel ratio (2.0x xhdpi -> 128dp base) so vehicles render at crisp, identical proportions across all screen densities.
        density = 320
    }
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    // Subtle ground beacon glow directly beneath the vehicle (does not squish or overpower silhouette)
    val locatorGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(42, 0, 229, 138)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + 4f, 64f, locatorGlow)

    when (avatar) {
        VehicleAvatar.BUS -> {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.bus_marker_top)
            if (raw != null) {
                // Strictly preserve raw bus aspect ratio (120 x 360 -> 1:3) so the coach never looks squished.
                val (drawW, drawH) = computeProportionalDrawSize(
                    srcWidth = raw.width,
                    srcHeight = raw.height,
                    maxWidthPx = 76f,
                    maxHeightPx = 216f
                )
                val halfW = drawW / 2f
                val halfH = drawH / 2f

                // Elongated soft 3D ground shadow aligned beneath the bus body
                val outerShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(65, 6, 12, 24)
                }
                canvas.drawRoundRect(
                    RectF(cx - halfW - 6f, cy - halfH + 4f, cx + halfW + 6f, cy + halfH + 12f),
                    halfW * 0.65f,
                    halfW * 0.65f,
                    outerShadow
                )
                val innerShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(85, 0, 0, 0)
                }
                canvas.drawRoundRect(
                    RectF(cx - halfW - 2f, cy - halfH + 6f, cx + halfW + 2f, cy + halfH + 8f),
                    halfW * 0.55f,
                    halfW * 0.55f,
                    innerShadow
                )

                val scaled = Bitmap.createScaledBitmap(raw, drawW, drawH, true)
                canvas.drawBitmap(scaled, cx - halfW, cy - halfH, Paint(Paint.FILTER_BITMAP_FLAG))
                return bmp
            }
            drawProportionalCar(canvas, cx, cy, isFallbackBus = true)
        }
        VehicleAvatar.CAR -> {
            drawProportionalCar(canvas, cx, cy, isFallbackBus = false)
        }
        VehicleAvatar.MOTOR -> {
            drawProportionalMotorcycle(canvas, cx, cy)
        }
        VehicleAvatar.ARROW -> {
            drawProportionalArrow(canvas, cx, cy)
        }
    }
    return bmp
}

private fun drawProportionalCar(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    isFallbackBus: Boolean
) {
    val halfW = if (isFallbackBus) 36f else 42f
    val halfH = if (isFallbackBus) 100f else 90f // ~1:2.14 real sedan length-to-width ratio

    // 1. Soft multi-layer ground drop shadow
    val shadowOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(58, 5, 10, 22) }
    val shadowInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(92, 0, 0, 0) }
    canvas.drawRoundRect(
        RectF(cx - halfW - 9f, cy - halfH + 5f, cx + halfW + 9f, cy + halfH + 14f),
        28f,
        28f,
        shadowOuter
    )
    canvas.drawRoundRect(
        RectF(cx - halfW - 4f, cy - halfH + 6f, cx + halfW + 4f, cy + halfH + 9f),
        24f,
        24f,
        shadowInner
    )

    // 2. Warm headlight cones slightly ahead of bumper
    val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(64, 255, 248, 195) }
    val leftBeam = Path().apply {
        moveTo(cx - halfW * 0.55f, cy - halfH + 6f)
        lineTo(cx - halfW * 0.95f, cy - halfH - 24f)
        lineTo(cx - halfW * 0.15f, cy - halfH - 24f)
        close()
    }
    val rightBeam = Path().apply {
        moveTo(cx + halfW * 0.55f, cy - halfH + 6f)
        lineTo(cx + halfW * 0.15f, cy - halfH - 24f)
        lineTo(cx + halfW * 0.95f, cy - halfH - 24f)
        close()
    }
    canvas.drawPath(leftBeam, beamPaint)
    canvas.drawPath(rightBeam, beamPaint)

    // 3. Four dark tires slightly recessed at wheel arches
    val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    val wheelR = 5f
    canvas.drawRoundRect(RectF(cx - halfW - 3.5f, cy - halfH * 0.68f, cx - halfW + 5f, cy - halfH * 0.34f), wheelR, wheelR, tirePaint)
    canvas.drawRoundRect(RectF(cx + halfW - 5f, cy - halfH * 0.68f, cx + halfW + 3.5f, cy - halfH * 0.34f), wheelR, wheelR, tirePaint)
    canvas.drawRoundRect(RectF(cx - halfW - 3.5f, cy + halfH * 0.34f, cx - halfW + 5f, cy + halfH * 0.68f), wheelR, wheelR, tirePaint)
    canvas.drawRoundRect(RectF(cx + halfW - 5f, cy + halfH * 0.34f, cx + halfW + 3.5f, cy + halfH * 0.68f), wheelR, wheelR, tirePaint)

    // 4. Sculpted outer body shell (high-contrast pearl-silver/cool-white with teal/emerald trim so it stands out from green route)
    val bodyRect = RectF(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            cx - halfW, cy - halfH, cx + halfW, cy + halfH,
            intArrayOf(
                Color.parseColor("#F8FAFC"),
                Color.parseColor("#E2E8F0"),
                Color.parseColor("#CBD5E1")
            ),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    canvas.drawRoundRect(bodyRect, 24f, 26f, bodyPaint)

    val rimStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0EA5E9")
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    canvas.drawRoundRect(bodyRect, 24f, 26f, rimStroke)

    // 5. Side mirrors
    val mirrorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2E8F0") }
    val mirrorBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    val leftMirror = RectF(cx - halfW - 8.5f, cy - 28f, cx - halfW + 1f, cy - 16f)
    val rightMirror = RectF(cx + halfW - 1f, cy - 28f, cx + halfW + 8.5f, cy - 16f)
    canvas.drawRoundRect(leftMirror, 4f, 4f, mirrorPaint)
    canvas.drawRoundRect(leftMirror, 4f, 4f, mirrorBorder)
    canvas.drawRoundRect(rightMirror, 4f, 4f, mirrorPaint)
    canvas.drawRoundRect(rightMirror, 4f, 4f, mirrorBorder)

    // 6. Subtle hood contour lines
    val hoodCrease = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(40, 15, 23, 42)
        strokeWidth = 2f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(cx - 20f, cy - halfH + 14f, cx - 15f, cy - 34f, hoodCrease)
    canvas.drawLine(cx + 20f, cy - halfH + 14f, cx + 15f, cy - 34f, hoodCrease)

    // 7. Panoramic dark glass greenhouse + crisp roof panel
    val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    val greenhouse = RectF(cx - halfW * 0.76f, cy - 36f, cx + halfW * 0.76f, cy + 56f)
    canvas.drawRoundRect(greenhouse, 14f, 16f, glassPaint)

    val roofPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            cx, cy - 14f, cx, cy + 36f,
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#DCE7F3"),
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    val roofRect = RectF(cx - halfW * 0.62f, cy - 12f, cx + halfW * 0.62f, cy + 36f)
    canvas.drawRoundRect(roofRect, 10f, 10f, roofPaint)

    // Sunroof glass accent
    val sunroofPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
    canvas.drawRoundRect(RectF(cx - halfW * 0.42f, cy - 4f, cx + halfW * 0.42f, cy + 16f), 6f, 6f, sunroofPaint)

    // 8. Front LED headlights & glowing rear LED taillights
    val headlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF08A") }
    canvas.drawRoundRect(RectF(cx - halfW + 7f, cy - halfH + 4f, cx - halfW + 21f, cy - halfH + 11f), 3f, 3f, headlightPaint)
    canvas.drawRoundRect(RectF(cx + halfW - 21f, cy - halfH + 4f, cx + halfW - 7f, cy - halfH + 11f), 3f, 3f, headlightPaint)

    val taillightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
    canvas.drawRoundRect(RectF(cx - halfW + 6f, cy + halfH - 9f, cx - halfW + 24f, cy + halfH - 3f), 3f, 3f, taillightPaint)
    canvas.drawRoundRect(RectF(cx + halfW - 24f, cy + halfH - 9f, cx + halfW - 6f, cy + halfH - 3f), 3f, 3f, taillightPaint)
}

private fun drawProportionalMotorcycle(canvas: Canvas, cx: Float, cy: Float) {
    // Ground drop shadow elongated along bike length
    val shadowOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(62, 5, 10, 22) }
    val shadowInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
    canvas.drawRoundRect(RectF(cx - 26f, cy - 88f, cx + 26f, cy + 94f), 24f, 24f, shadowOuter)
    canvas.drawOval(RectF(cx - 42f, cy - 42f, cx + 42f, cy - 10f), shadowOuter)
    canvas.drawRoundRect(RectF(cx - 18f, cy - 84f, cx + 18f, cy + 88f), 16f, 16f, shadowInner)

    // Warm forward headlight cone
    val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(68, 255, 248, 195) }
    val beam = Path().apply {
        moveTo(cx, cy - 78f)
        lineTo(cx - 26f, cy - 114f)
        lineTo(cx + 26f, cy - 114f)
        close()
    }
    canvas.drawPath(beam, beamPaint)

    // Front & rear rubber tires (true elongated motorcycle stance: ~176px long vs 76px handlebar span)
    val tirePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    canvas.drawRoundRect(RectF(cx - 10f, cy - 88f, cx + 10f, cy - 42f), 9f, 9f, tirePaint)
    canvas.drawRoundRect(RectF(cx - 12f, cy + 40f, cx + 12f, cy + 88f), 10f, 10f, tirePaint)

    // Metallic exhaust pipe on right side
    val exhaustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#94A3B8") }
    canvas.drawRoundRect(RectF(cx + 11f, cy + 20f, cx + 19f, cy + 68f), 4f, 4f, exhaustPaint)

    // Front mudguard + fairing nose (Electric Cyan / Sky Blue to stand out cleanly on road & green route)
    val fairingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            cx - 20f, cy - 66f, cx + 20f, cy + 64f,
            Color.parseColor("#38BDF8"),
            Color.parseColor("#0284C7"),
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    val fairingPath = Path().apply {
        moveTo(cx, cy - 72f)
        cubicTo(cx + 20f, cy - 58f, cx + 22f, cy - 22f, cx + 16f, cy + 56f)
        lineTo(cx, cy + 66f)
        lineTo(cx - 16f, cy + 56f)
        cubicTo(cx - 22f, cy - 22f, cx - 20f, cy - 58f, cx, cy - 72f)
        close()
    }
    canvas.drawPath(fairingPath, fairingPaint)

    val fairingStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
    }
    canvas.drawPath(fairingPath, fairingStroke)

    // Bright front headlight lens
    val headlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FEF08A") }
    canvas.drawOval(RectF(cx - 7f, cy - 73f, cx + 7f, cy - 63f), headlightPaint)

    // Wide sculpted handlebars + dark grips + side mirrors
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        strokeWidth = 7f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(cx - 32f, cy - 30f, cx - 10f, cy - 36f, barPaint)
    canvas.drawLine(cx + 10f, cy - 36f, cx + 32f, cy - 30f, barPaint)

    val gripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        strokeWidth = 9f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(cx - 38f, cy - 28f, cx - 27f, cy - 31f, gripPaint)
    canvas.drawLine(cx + 27f, cy - 31f, cx + 38f, cy - 28f, gripPaint)

    val mirrorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#334155") }
    canvas.drawOval(RectF(cx - 42f, cy - 44f, cx - 28f, cy - 35f), mirrorPaint)
    canvas.drawOval(RectF(cx + 28f, cy - 44f, cx + 42f, cy - 35f), mirrorPaint)

    // Rider jacket shoulders + arms holding grips
    val jacketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B") }
    val armPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#334155")
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(cx - 18f, cy - 2f, cx - 30f, cy - 28f, armPaint)
    canvas.drawLine(cx + 18f, cy - 2f, cx + 30f, cy - 28f, armPaint)
    canvas.drawRoundRect(RectF(cx - 22f, cy - 10f, cx + 22f, cy + 28f), 14f, 14f, jacketPaint)

    // Rear seat & bright red LED tail light
    val seatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
    canvas.drawRoundRect(RectF(cx - 12f, cy + 26f, cx + 12f, cy + 56f), 8f, 8f, seatPaint)
    val tailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
    canvas.drawRoundRect(RectF(cx - 8f, cy + 62f, cx + 8f, cy + 69f), 3f, 3f, tailPaint)

    // Glossy 3D rider helmet with crisp curved dark visor
    val helmetShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
    canvas.drawCircle(cx, cy + 3f, 20f, helmetShadow)

    val helmetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.RadialGradient(
            cx - 5f, cy - 6f, 22f,
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#CBD5E1"),
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    canvas.drawCircle(cx, cy - 1f, 18.5f, helmetPaint)

    val helmetStripe = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0284C7")
        strokeWidth = 4.5f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawLine(cx, cy - 12f, cx, cy + 14f, helmetStripe)

    val visorStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
    }
    canvas.drawArc(RectF(cx - 13f, cy - 15f, cx + 13f, cy + 9f), 215f, 110f, false, visorStroke)
}

private fun drawProportionalArrow(canvas: Canvas, cx: Float, cy: Float) {
    val tipY = cy - 72f
    val wingY = cy + 56f
    val notchY = cy + 28f
    val wingHalf = 58f

    // Soft ground shadow
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(88, 5, 10, 22) }
    val shadowPath = Path().apply {
        moveTo(cx, tipY + 10f)
        lineTo(cx + wingHalf + 3f, wingY + 11f)
        lineTo(cx, notchY + 11f)
        lineTo(cx - wingHalf - 3f, wingY + 11f)
        close()
    }
    canvas.drawPath(shadowPath, shadowPaint)

    val mainPath = Path().apply {
        moveTo(cx, tipY)
        lineTo(cx + wingHalf, wingY)
        lineTo(cx, notchY)
        lineTo(cx - wingHalf, wingY)
        close()
    }
    val leftFacet = Path().apply {
        moveTo(cx, tipY)
        lineTo(cx, notchY)
        lineTo(cx - wingHalf, wingY)
        close()
    }
    val rightFacet = Path().apply {
        moveTo(cx, tipY)
        lineTo(cx + wingHalf, wingY)
        lineTo(cx, notchY)
        close()
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = android.graphics.LinearGradient(
            cx, tipY, cx, wingY,
            Color.parseColor("#FFB04D"),
            Color.parseColor("#EA580C"),
            android.graphics.Shader.TileMode.CLAMP
        )
    }
    canvas.drawPath(mainPath, fillPaint)
    canvas.drawPath(leftFacet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(44, 255, 255, 255) })
    canvas.drawPath(rightFacet, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(48, 124, 39, 0) })

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeJoin = Paint.Join.ROUND
    }
    canvas.drawPath(mainPath, borderPaint)
}

private fun createPoiBitmap(category: PoiCategory): Bitmap {
    val size = 76
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    val bgColor = when (category) {
        PoiCategory.FUEL -> Color.parseColor("#F59E0B")
        PoiCategory.HOSPITAL -> Color.parseColor("#EF4444")
        PoiCategory.MALL -> Color.parseColor("#A855F7")
        PoiCategory.STATION -> Color.parseColor("#3B82F6")
        PoiCategory.PARKING -> Color.parseColor("#0EA5E9")
        PoiCategory.FOOD -> Color.parseColor("#F97316")
        PoiCategory.MOSQUE -> Color.parseColor("#14B8A6")
        PoiCategory.HOME_WORK -> Color.parseColor("#10B981")
        PoiCategory.LANDMARK -> Color.parseColor("#FF7A2F")
    }
    val glyph = when (category) {
        PoiCategory.FUEL -> "BBM"
        PoiCategory.HOSPITAL -> "+"
        PoiCategory.MALL -> "M"
        PoiCategory.STATION -> "ST"
        PoiCategory.PARKING -> "P"
        PoiCategory.FOOD -> "K"
        PoiCategory.MOSQUE -> "MSJ"
        PoiCategory.HOME_WORK -> "★"
        PoiCategory.LANDMARK -> "●"
    }

    drawCircleBadge(canvas, cx, cy, 26f, bgColor, glyph, if (glyph.length >= 2) 15f else 22f)
    return bmp
}

private fun createHazardBitmap(type: HazardType): Bitmap {
    val size = 80
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f

    val bgColor = when (type) {
        HazardType.TRAFFIC -> Color.parseColor("#EF4444")
        HazardType.POLICE -> Color.parseColor("#2563EB")
        HazardType.ACCIDENT -> Color.parseColor("#DC2626")
        HazardType.ROADWORK -> Color.parseColor("#F97316")
        HazardType.POTHOLE -> Color.parseColor("#D97706")
        HazardType.CAMERA -> Color.parseColor("#38BDF8")
    }
    val glyph = when (type) {
        HazardType.TRAFFIC -> "!"
        HazardType.POLICE -> "POL"
        HazardType.ACCIDENT -> "⚠"
        HazardType.ROADWORK -> "⚒"
        HazardType.POTHOLE -> "▲"
        HazardType.CAMERA -> "CAM"
    }

    drawCircleBadge(canvas, cx, cy, 28f, bgColor, glyph, if (glyph.length >= 2) 14f else 22f)
    return bmp
}

private fun createDroppedPinBitmap(): Bitmap {
    val size = 96
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = 36f

    val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(80, 0, 0, 0) }
    canvas.drawOval(cx - 16f, 74f, cx + 16f, 84f, shadow)

    val pinPath = Path().apply {
        moveTo(cx, 78f)
        cubicTo(cx - 26f, 54f, cx - 26f, 16f, cx, 14f)
        cubicTo(cx + 26f, 16f, cx + 26f, 54f, cx, 78f)
        close()
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EF4444") }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    canvas.drawPath(pinPath, fill)
    canvas.drawPath(pinPath, stroke)

    val innerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    canvas.drawCircle(cx, cy, 9f, innerDot)
    return bmp
}

private fun createWaypointBitmap(): Bitmap {
    val size = 76
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawCircleBadge(canvas, size / 2f, size / 2f, 25f, Color.parseColor("#F59E0B"), "●", 18f)
    return bmp
}

private fun drawCircleBadge(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    bgColor: Int,
    text: String,
    textSizePx: Float
) {
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
    canvas.drawCircle(cx, cy + 3f, radius + 2f, shadowPaint)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    canvas.drawCircle(cx, cy, radius, fillPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
    }
    canvas.drawCircle(cx, cy, radius, borderPaint)

    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = textSizePx
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val fm = textPaint.fontMetrics
    val baseline = cy - (fm.ascent + fm.descent) / 2f
    canvas.drawText(text, cx, baseline, textPaint)
}
