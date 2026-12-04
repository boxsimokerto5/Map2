package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Train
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DistanceUnit
import com.example.data.local.SavedPlaceEntity
import com.example.map.GeoMath
import com.example.map.LatLon
import com.example.map.MapCamera3D
import com.example.map.OfflinePoi
import com.example.map.PoiCategory
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.VeloWayTheme

@Composable
fun MapScaleBar(
    camera: MapCamera3D,
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val density = LocalDensity.current
    val maxWidthPx = with(density) { 104.dp.toPx() }
    val scaleInfo = remember(camera.zoom, distanceUnit) {
        GeoMath.computeMapScaleBar(
            zoom = camera.zoom,
            maxBarWidthPx = maxWidthPx,
            useImperial = distanceUnit == DistanceUnit.MILES
        )
    }
    val barWidthDp = with(density) { scaleInfo.widthPx.toDp() }
    val lineColor = MaterialTheme.colorScheme.onSurface

    Surface(
        color = palette.hudGlass.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 4.dp,
        modifier = modifier.testTag("map_scale_bar")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = scaleInfo.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            // Bracketed metric scale rule: |________|
            Box(
                modifier = Modifier
                    .width(barWidthDp)
                    .height(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(lineColor)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .width(2.dp)
                        .height(6.dp)
                        .background(lineColor)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .width(2.dp)
                        .height(6.dp)
                        .background(lineColor)
                )
            }
        }
    }
}

@Composable
fun PoiPreviewBottomCard(
    poi: OfflinePoi,
    vehiclePosition: LatLon,
    distanceUnit: DistanceUnit = DistanceUnit.KM,
    canAddAsWaypoint: Boolean,
    savedPlaces: List<SavedPlaceEntity>,
    onStartRoute: () -> Unit,
    onAddAsWaypoint: () -> Unit,
    onToggleSave: () -> Unit,
    onSharePoi: () -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val distMeters = remember(poi.id, vehiclePosition) {
        GeoMath.haversineMeters(vehiclePosition, LatLon(poi.lat, poi.lon))
    }
    val isFavorited = remember(poi.id, savedPlaces) {
        savedPlaces.any {
            (it.id == "custom_poi_${poi.id}" || it.name.equals(poi.name, ignoreCase = true)) &&
                it.isFavorite
        }
    }
    val accent = when (poi.category) {
        PoiCategory.FUEL -> AmberAlert
        PoiCategory.HOSPITAL -> HazardRed
        PoiCategory.MALL -> Color(0xFFA855F7)
        PoiCategory.STATION -> PoliceBlue
        PoiCategory.MOSQUE -> Color(0xFF14B8A6)
        else -> NeonMint
    }
    val icon = when (poi.category) {
        PoiCategory.FUEL -> Icons.Rounded.LocalGasStation
        PoiCategory.HOSPITAL -> Icons.Rounded.LocalHospital
        PoiCategory.MALL -> Icons.Rounded.ShoppingBag
        PoiCategory.STATION -> Icons.Rounded.Train
        PoiCategory.PARKING -> Icons.Rounded.LocalParking
        PoiCategory.FOOD -> Icons.Rounded.Restaurant
        PoiCategory.MOSQUE -> Icons.Rounded.Mosque
        else -> Icons.Rounded.Place
    }

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.72f)),
        shadowElevation = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("poi_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = poi.category.label,
                        tint = accent,
                        modifier = Modifier.size(26.dp)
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
                                text = poi.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "• ${formatDistanceMeters(distMeters, distanceUnit)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = poi.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = poi.address,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("poi_preview_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup kartu lokasi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleSave,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isFavorited) AmberAlert else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("poi_preview_save")
                ) {
                    Icon(
                        imageVector = if (isFavorited) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = null,
                        tint = if (isFavorited) AmberAlert else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(if (isFavorited) "Favorit" else "Simpan")
                }

                OutlinedButton(
                    onClick = onSharePoi,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.7f)),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("poi_preview_share")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Bagikan lokasi POI",
                        tint = NeonMint,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (canAddAsWaypoint) {
                    OutlinedButton(
                        onClick = onAddAsWaypoint,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("poi_preview_waypoint")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Singgah")
                    }
                }

                Button(
                    onClick = onStartRoute,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonMint,
                        contentColor = Color(0xFF002412)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("poi_preview_route_button")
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
