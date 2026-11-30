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

private fun createVehicleBitmap(context: Context, avatar: VehicleAvatar): Bitmap {
    val size = 160
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = size / 2f
    val cy = size / 2f + 4f

    // Ground shadow + Waze-style circular navigation puck under vehicle
    val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(46, 0, 229, 138)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + 4f, 62f, outerGlow)

    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(85, 10, 15, 28)
        style = Paint.Style.FILL
    }
    canvas.drawOval(cx - 38f, cy - 28f, cx + 38f, cy + 44f, shadowPaint)

    val ringFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 255, 255, 255)
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy + 4f, 44f, ringFill)

    val ringStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00C978")
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }
    canvas.drawCircle(cx, cy + 4f, 44f, ringStroke)

    if (avatar == VehicleAvatar.BUS) {
        val raw = BitmapFactory.decodeResource(context.resources, R.drawable.bus_marker_top)
        if (raw != null) {
            val scaled = Bitmap.createScaledBitmap(raw, 72, 92, true)
            canvas.drawBitmap(scaled, cx - 36f, cy - 42f, null)
            return bmp
        }
    }

    when (avatar) {
        VehicleAvatar.CAR, VehicleAvatar.BUS -> {
            // 3D-shaded car seen from slightly above & behind
            val carShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0) }
            canvas.drawRoundRect(RectF(cx - 24f, cy - 34f, cx + 24f, cy + 42f), 16f, 16f, carShadow)

            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#00D98A") }
            val bodyRect = RectF(cx - 22f, cy - 38f, cx + 22f, cy + 36f)
            canvas.drawRoundRect(bodyRect, 15f, 15f, bodyPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            canvas.drawRoundRect(bodyRect, 15f, 15f, borderPaint)

            // Hood & roof highlight
            val roofPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5EF5B8") }
            canvas.drawRoundRect(RectF(cx - 15f, cy - 12f, cx + 15f, cy + 16f), 9f, 9f, roofPaint)

            // Front windshield + rear angled glass
            val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
            canvas.drawRoundRect(RectF(cx - 16f, cy - 26f, cx + 16f, cy - 11f), 6f, 6f, glassPaint)
            canvas.drawRoundRect(RectF(cx - 14f, cy + 16f, cx + 14f, cy + 27f), 5f, 5f, glassPaint)

            // Glowing red taillights at rear
            val tailLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF4D4D") }
            canvas.drawRoundRect(RectF(cx - 18f, cy + 30f, cx - 8f, cy + 35f), 2.5f, 2.5f, tailLightPaint)
            canvas.drawRoundRect(RectF(cx + 8f, cy + 30f, cx + 18f, cy + 35f), 2.5f, 2.5f, tailLightPaint)
        }
        VehicleAvatar.MOTOR -> {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0EA5E9") }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
            // Handlebars
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawLine(cx - 22f, cy - 18f, cx + 22f, cy - 18f, barPaint)

            val body = RectF(cx - 12f, cy - 36f, cx + 12f, cy + 36f)
            canvas.drawRoundRect(body, 11f, 11f, framePaint)
            canvas.drawRoundRect(body, 11f, 11f, strokePaint)

            val helmetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0F172A") }
            canvas.drawCircle(cx, cy + 2f, 13f, helmetPaint)
            canvas.drawCircle(cx, cy + 2f, 13f, strokePaint)

            val visorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#38BDF8") }
            canvas.drawArc(RectF(cx - 10f, cy - 8f, cx + 10f, cy + 8f), 205f, 130f, false, visorPaint)
        }
        VehicleAvatar.ARROW -> {
            val path = Path().apply {
                moveTo(cx, cy - 38f)
                lineTo(cx + 30f, cy + 28f)
                lineTo(cx, cy + 14f)
                lineTo(cx - 30f, cy + 28f)
                close()
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF7A2F") }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, strokePaint)
        }
    }
    return bmp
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
