package com.example.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.map.GeoMath
import com.example.map.LatLon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ShareMode {
    TRIP_ETA,
    CURRENT_LOCATION,
    DROPPED_PIN,
    POI_PREVIEW
}

data class ShareTargetContext(
    val mode: ShareMode,
    val title: String,
    val address: String,
    val position: LatLon,
    val destinationPosition: LatLon? = null,
    val etaClock: String? = null,
    val remainingDurationText: String? = null,
    val remainingDistanceText: String? = null,
    val stopoverCount: Int = 0,
    val currentRoadName: String,
    val regionName: String,
    val isNavigating: Boolean = false
)

data class ShareMessagePayload(
    val subject: String,
    val body: String,
    val mapUrl: String,
    val coordinatesText: String
)

fun formatWhatsappPhone(rawPhone: String): String {
    val trimmed = rawPhone.trim()
    if (trimmed.isEmpty()) return ""
    val digitsOnly = trimmed.filter { it.isDigit() }
    if (digitsOnly.length < 8) return ""
    val normalized = when {
        digitsOnly.startsWith("00") -> digitsOnly.drop(2)
        digitsOnly.startsWith("0") -> "62" + digitsOnly.drop(1)
        digitsOnly.startsWith("8") -> "62$digitsOnly"
        else -> digitsOnly
    }
    return if (normalized.length in 9..16) normalized else ""
}

fun buildGoogleMapsUrl(latLon: LatLon): String {
    return String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latLon.lat, latLon.lon)
}

fun buildShareTargetContext(
    state: NavUiState,
    preferredMode: ShareMode? = null,
    nowMillis: Long = System.currentTimeMillis()
): ShareTargetContext {
    val route = state.selectedRoute
    val pin = state.droppedPin
    val poi = state.selectedPoiPreview
    val unit = state.preferences.distanceUnit

    val resolvedMode = when (preferredMode) {
        ShareMode.DROPPED_PIN -> if (pin != null) ShareMode.DROPPED_PIN else ShareMode.CURRENT_LOCATION
        ShareMode.POI_PREVIEW -> if (poi != null) ShareMode.POI_PREVIEW else ShareMode.CURRENT_LOCATION
        ShareMode.TRIP_ETA -> if (route != null) ShareMode.TRIP_ETA else ShareMode.CURRENT_LOCATION
        ShareMode.CURRENT_LOCATION -> ShareMode.CURRENT_LOCATION
        null -> when {
            route != null && (state.navPhase == NavPhase.NAVIGATING || state.navPhase == NavPhase.ROUTE_PREVIEW) ->
                ShareMode.TRIP_ETA
            pin != null && state.activeInfoCard is MapPointInfoCard.DroppedPinInfo ->
                ShareMode.DROPPED_PIN
            poi != null ->
                ShareMode.POI_PREVIEW
            else ->
                ShareMode.CURRENT_LOCATION
        }
    }

    return when (resolvedMode) {
        ShareMode.TRIP_ETA -> {
            val activeRoute = route!!
            val isNavigating = state.navPhase == NavPhase.NAVIGATING
            val remSec = if (isNavigating) state.remainingDurationSeconds else activeRoute.estimatedDurationSeconds
            val remDist = if (isNavigating) state.remainingDistanceMeters else activeRoute.totalDistanceMeters
            val arrivalDate = Date(nowMillis + remSec * 1000L)
            val etaClock = SimpleDateFormat("HH:mm", Locale.getDefault()).format(arrivalDate)

            ShareTargetContext(
                mode = ShareMode.TRIP_ETA,
                title = activeRoute.destinationName,
                address = activeRoute.destinationAddress,
                position = state.vehiclePosition,
                destinationPosition = activeRoute.polyline.lastOrNull(),
                etaClock = etaClock,
                remainingDurationText = formatDurationSeconds(remSec),
                remainingDistanceText = formatDistanceMeters(remDist, unit),
                stopoverCount = state.waypoints.size,
                currentRoadName = state.currentRoadName,
                regionName = state.activePack.name,
                isNavigating = isNavigating
            )
        }
        ShareMode.DROPPED_PIN -> {
            val activePin = pin!!
            ShareTargetContext(
                mode = ShareMode.DROPPED_PIN,
                title = activePin.label,
                address = activePin.address,
                position = activePin.latLon,
                currentRoadName = state.currentRoadName,
                regionName = state.activePack.name
            )
        }
        ShareMode.POI_PREVIEW -> {
            val activePoi = poi!!
            ShareTargetContext(
                mode = ShareMode.POI_PREVIEW,
                title = activePoi.name,
                address = activePoi.address,
                position = LatLon(activePoi.lat, activePoi.lon),
                currentRoadName = state.currentRoadName,
                regionName = state.activePack.name
            )
        }
        ShareMode.CURRENT_LOCATION -> {
            ShareTargetContext(
                mode = ShareMode.CURRENT_LOCATION,
                title = "Posisi Saya Saat Ini",
                address = "${state.currentRoadName}, ${state.activePack.name}",
                position = state.vehiclePosition,
                currentRoadName = state.currentRoadName,
                regionName = state.activePack.name
            )
        }
    }
}

fun buildShareMessagePayload(
    context: ShareTargetContext,
    statusNote: String = ""
): ShareMessagePayload {
    val mapUrl = buildGoogleMapsUrl(context.position)
    val coords = GeoMath.formatCoordinates(context.position)
    val cleanNote = statusNote.trim()

    val lines = mutableListOf<String>()
    val subject: String

    when (context.mode) {
        ShareMode.TRIP_ETA -> {
            subject = "Estimasi Tiba ke ${context.title} (${context.etaClock ?: "-"})"
            lines += if (context.isNavigating) {
                "🚗 Perjalanan VeloWay (Aktif)"
            } else {
                "🧭 Rencana Perjalanan VeloWay"
            }
            lines += "Tujuan: ${context.title}"
            if (context.etaClock != null && context.remainingDurationText != null && context.remainingDistanceText != null) {
                lines += "Estimasi tiba: pukul ${context.etaClock} (${context.remainingDurationText} lagi • ${context.remainingDistanceText})"
            }
            if (context.stopoverCount > 0) {
                lines += "Titik singgah: ${context.stopoverCount} lokasi"
            }
            lines += "Posisi saat ini: ${context.currentRoadName}, ${context.regionName}"
            if (cleanNote.isNotEmpty()) {
                lines += "Catatan: $cleanNote"
            }
            lines += "📍 Posisi saya di peta: $mapUrl"
            context.destinationPosition?.let { dest ->
                lines += "🏁 Titik tujuan: ${buildGoogleMapsUrl(dest)}"
            }
        }
        ShareMode.CURRENT_LOCATION -> {
            subject = "Lokasi Saya Saat Ini — VeloWay"
            lines += "📍 Lokasi Saya (VeloWay)"
            lines += "Jalan: ${context.currentRoadName}, ${context.regionName}"
            lines += "Koordinat: $coords"
            if (cleanNote.isNotEmpty()) {
                lines += "Catatan: $cleanNote"
            }
            lines += "🗺️ Buka di peta: $mapUrl"
        }
        ShareMode.DROPPED_PIN, ShareMode.POI_PREVIEW -> {
            subject = "Lokasi ${context.title} — VeloWay"
            lines += "📌 Lokasi dari VeloWay"
            lines += "Tempat: ${context.title}"
            if (context.address.isNotBlank()) {
                lines += "Alamat: ${context.address}"
            }
            lines += "Koordinat: $coords"
            if (cleanNote.isNotEmpty()) {
                lines += "Catatan: $cleanNote"
            }
            lines += "🗺️ Buka di peta: $mapUrl"
        }
    }

    return ShareMessagePayload(
        subject = subject,
        body = lines.joinToString("\n"),
        mapUrl = mapUrl,
        coordinatesText = coords
    )
}

fun buildWhatsAppShareUrl(message: String, rawPhone: String = ""): String {
    val normalizedPhone = formatWhatsappPhone(rawPhone)
    val encodedText = Uri.encode(message)
    return if (normalizedPhone.isNotEmpty()) {
        "https://wa.me/$normalizedPhone?text=$encodedText"
    } else {
        "https://wa.me/?text=$encodedText"
    }
}

fun launchWhatsAppShare(
    context: Context,
    message: String,
    rawPhone: String = ""
): Boolean {
    val normalizedPhone = formatWhatsappPhone(rawPhone)
    if (normalizedPhone.isNotEmpty()) {
        val directUri = Uri.parse(buildWhatsAppShareUrl(message, normalizedPhone))
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b", null)
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_VIEW, directUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (pkg != null) setPackage(pkg)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try next target
            }
        }
    } else {
        val sendPackages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in sendPackages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try next target
            }
        }
        // Fallback to wa.me deep link if WhatsApp package is not matched
        val fallbackWaIntent = Intent(Intent.ACTION_VIEW, Uri.parse(buildWhatsAppShareUrl(message))).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(fallbackWaIntent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Fall through to system share chooser
        }
    }
    return launchSystemShareChooser(context, "Bagikan Lokasi & ETA", message)
}

fun launchSystemShareChooser(
    context: Context,
    subject: String,
    message: String
): Boolean {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, message)
    }
    val chooser = Intent.createChooser(sendIntent, "Bagikan Lokasi & Estimasi Tiba").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(chooser)
        true
    } catch (_: Exception) {
        false
    }
}

fun copyShareMessageToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
