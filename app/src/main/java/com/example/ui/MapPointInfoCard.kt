package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.map.GeoMath
import com.example.map.LatLon
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.VeloWayTheme
import kotlin.math.roundToInt

@Composable
fun MapPointInfoBottomCard(
    card: MapPointInfoCard,
    state: NavUiState,
    onToggleSave: () -> Unit,
    onStartRouteFromPin: () -> Unit,
    onAddPinAsWaypoint: () -> Unit,
    onRecenter: () -> Unit,
    onCoordinatesCopied: (String) -> Unit,
    onShareLocation: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val palette = VeloWayTheme.mapPalette
    val context = LocalContext.current
    val unit = state.preferences.distanceUnit
    val isMyLocation = card is MapPointInfoCard.MyLocation

    val targetLatLon = when (card) {
        is MapPointInfoCard.MyLocation -> state.vehiclePosition
        is MapPointInfoCard.DroppedPinInfo -> card.pin.latLon
    }
    val coordsText = remember(targetLatLon) { GeoMath.formatCoordinates(targetLatLon) }
    val hemisphereText = remember(targetLatLon) { GeoMath.formatLatLonHemisphere(targetLatLon) }

    val isSaved = remember(targetLatLon, state.savedPlaces) {
        state.savedPlaces.any {
            it.isFavorite && GeoMath.haversineMeters(LatLon(it.lat, it.lon), targetLatLon) < 45.0
        }
    }

    val compassDeg = when (card) {
        is MapPointInfoCard.MyLocation -> GeoMath.normalizeAngle(state.vehicleBearingDeg)
        is MapPointInfoCard.DroppedPinInfo -> GeoMath.bearingDegrees(state.vehiclePosition, card.pin.latLon)
    }
    val compassDirection = remember(compassDeg) { GeoMath.compassDirectionLabel(compassDeg) }
    val gpsStatus = computeGpsVisualStatus(state)
    val accuracyMeters = state.gpsAccuracyMeters.roundToInt().coerceAtLeast(1)
    val accuracyQuality = when (gpsStatus.quality) {
        GpsSignalQuality.SIMULATING -> "Simulasi Rute"
        GpsSignalQuality.NO_PERMISSION -> "GPS Nonaktif"
        GpsSignalQuality.SEARCHING -> "Mencari Sinyal..."
        GpsSignalQuality.WEAK -> "Sinyal Lemah"
        GpsSignalQuality.GOOD -> "GPS Baik"
        GpsSignalQuality.ACCURATE -> "Sangat Akurat"
    }

    val gpsAccent = when (gpsStatus.quality) {
        GpsSignalQuality.ACCURATE, GpsSignalQuality.GOOD -> NeonMint
        GpsSignalQuality.SEARCHING, GpsSignalQuality.WEAK -> AmberAlert
        GpsSignalQuality.NO_PERMISSION -> HazardRed
        GpsSignalQuality.SIMULATING -> PoliceBlue
    }

    val accent = if (isMyLocation) gpsAccent else HazardRed

    val statusLabel = if (isMyLocation) gpsStatus.label else "Pin Peta"

    val title = when (card) {
        is MapPointInfoCard.MyLocation -> "Lokasi Saya Saat Ini"
        is MapPointInfoCard.DroppedPinInfo -> card.pin.label
    }

    val subtitle = when (card) {
        is MapPointInfoCard.MyLocation -> "${state.currentRoadName} • ${state.activePack.name}"
        is MapPointInfoCard.DroppedPinInfo -> {
            val dist = GeoMath.haversineMeters(state.vehiclePosition, card.pin.latLon)
            "${formatDistanceMeters(dist, unit)} dari posisi Anda • ${state.activePack.name}"
        }
    }

    val canAddAsWaypoint = !isMyLocation &&
        state.navPhase == NavPhase.ROUTE_PREVIEW &&
        state.selectedRoute != null &&
        state.waypoints.size < 3

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.72f)),
        shadowElevation = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isMyLocation) "my_location_info_card" else "dropped_pin_info_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMyLocation) Icons.Rounded.MyLocation else Icons.Rounded.Place,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.size(25.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (!isMyLocation) {
                            Text(
                                text = "GPS ±$accuracyMeters m",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("info_card_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup kartu info lokasi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Telemetry grid: Coordinates + GPS Accuracy / Distance + Compass Bearing
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoMetricTile(
                    label = "Koordinat",
                    primaryValue = coordsText,
                    secondaryValue = hemisphereText,
                    icon = Icons.Rounded.Place,
                    accent = accent,
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("info_coordinates_tile")
                )

                InfoMetricTile(
                    label = "Akurasi GPS",
                    primaryValue = "±$accuracyMeters m",
                    secondaryValue = accuracyQuality,
                    icon = Icons.Rounded.GpsFixed,
                    accent = if (state.hasRealGpsFix) NeonMint else PoliceBlue,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("info_accuracy_tile")
                )

                InfoMetricTile(
                    label = if (isMyLocation) "Kompas" else "Arah Pin",
                    primaryValue = "${compassDeg.roundToInt()}°",
                    secondaryValue = compassDirection,
                    icon = Icons.Rounded.Explore,
                    iconRotationDeg = compassDeg,
                    accent = AmberAlert,
                    modifier = Modifier
                        .weight(0.95f)
                        .testTag("info_compass_tile")
                )
            }

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("Koordinat VeloWay", coordsText))
                        onCoordinatesCopied(coordsText)
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .then(if (isMyLocation) Modifier.weight(1f) else Modifier)
                        .testTag("info_copy_coordinates_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Salin koordinat",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Salin",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onToggleSave,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSaved) AmberAlert else MaterialTheme.colorScheme.outline
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .then(if (isMyLocation) Modifier.weight(0.95f) else Modifier)
                        .testTag("info_save_place_button")
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isSaved) AmberAlert else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (isSaved) "Tersimpan" else "Simpan",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onShareLocation,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.7f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .then(if (isMyLocation) Modifier.weight(1f) else Modifier)
                        .testTag("info_share_location_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Bagikan posisi ke WhatsApp atau kontak",
                        tint = NeonMint,
                        modifier = Modifier.size(17.dp)
                    )
                    if (isMyLocation) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Bagikan",
                            color = NeonMint,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isMyLocation && !state.isFollowingVehicle) {
                    Button(
                        onClick = onRecenter,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonMint,
                            contentColor = Color(0xFF002412)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("info_recenter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = "Pusatkan peta ke lokasi saya",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (!isMyLocation) {
                    if (canAddAsWaypoint) {
                        OutlinedButton(
                            onClick = onAddPinAsWaypoint,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("info_add_waypoint_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddLocationAlt,
                                contentDescription = "Tambah pin sebagai titik singgah",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Button(
                        onClick = onStartRouteFromPin,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonMint,
                            contentColor = Color(0xFF002412)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("info_start_route_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Rute ke Sini",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoMetricTile(
    label: String,
    primaryValue: String,
    secondaryValue: String,
    icon: ImageVector,
    accent: Color,
    iconRotationDeg: Float = 0f,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .size(13.dp)
                        .rotate(iconRotationDeg)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
