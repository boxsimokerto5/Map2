package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Signpost
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.HazardReportEntity
import com.example.data.local.UserPreferences
import com.example.map.HazardType
import com.example.map.OfflineCityVectorPack
import com.example.map.PoiCategory
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MapLayerFilterSheetOverlay(
    preferences: UserPreferences,
    activePack: OfflineCityVectorPack,
    hazards: List<HazardReportEntity>,
    onTogglePoiCategory: (PoiCategory) -> Unit,
    onSetAllPoiVisible: (Boolean) -> Unit,
    onToggleHazardType: (HazardType) -> Unit,
    onSetAllHazardsVisible: (Boolean) -> Unit,
    onToggleStreetLabels: () -> Unit,
    onToggle3DBuildings: () -> Unit,
    onResetLayers: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 125.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    val scrimAlpha = (0.45f * (1f - (dragOffsetY.value / 720f).coerceIn(0f, 1f))).coerceIn(0f, 0.45f)

    val regionalHazards = remember(hazards, activePack.regionId) {
        hazards.filter { it.regionId == activePack.regionId }
    }
    val poiCounts = remember(activePack.pois) {
        activePack.pois.groupingBy { it.category }.eachCount()
    }
    val hazardCounts = remember(regionalHazards) {
        regionalHazards.groupingBy { it.type }.eachCount()
    }

    val allPoiVisible = preferences.hiddenPoiCategories.isEmpty()
    val allHazardsVisible = preferences.hiddenHazardTypes.isEmpty()
    val filterCount = preferences.activeLayerFilterCount

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("map_layer_filter_overlay")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose
                )
        )

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 6.dp,
            shadowElevation = 20.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .padding(top = 24.dp)
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("map_layer_filter_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Drag handle & header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                                }
                            },
                            onDragStopped = { velocity ->
                                scope.launch {
                                    if (dragOffsetY.value > dismissThresholdPx || velocity > 950f) {
                                        dragOffsetY.animateTo(900f, tween(160))
                                        onClose()
                                    } else {
                                        dragOffsetY.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium)
                                        )
                                    }
                                }
                            }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(40.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Filter Lapisan Peta",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (filterCount == 0) {
                                    "Semua kategori POI & laporan jalan ditampilkan"
                                } else {
                                    "$filterCount lapisan sedang disembunyikan"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (filterCount == 0) NeonMint else AmberAlert,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (filterCount > 0) {
                            OutlinedButton(
                                onClick = onResetLayers,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, NeonMint),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("layers_reset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset filter lapisan",
                                    tint = NeonMint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Reset", color = NeonMint)
                            }
                        }

                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("layers_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Tutup filter lapisan peta"
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // SECTION 1: KATEGORI POI
                    LayerSectionHeader(
                        title = "KATEGORI TEMPAT (POI)",
                        actionLabel = if (allPoiVisible) "Sembunyikan Semua" else "Tampilkan Semua",
                        actionAccent = if (allPoiVisible) MaterialTheme.colorScheme.primary else NeonMint,
                        testTag = "layers_toggle_all_poi",
                        onAction = { onSetAllPoiVisible(!allPoiVisible) }
                    )

                    PoiCategory.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { category ->
                                val isVisible = category !in preferences.hiddenPoiCategories
                                val count = poiCounts[category] ?: 0
                                LayerToggleGridCard(
                                    icon = poiCategoryLayerIcon(category),
                                    accent = poiCategoryLayerColor(category),
                                    title = category.label,
                                    subtitle = "$count titik di peta",
                                    isVisible = isVisible,
                                    testTag = "layer_poi_${category.name.lowercase()}",
                                    onClick = { onTogglePoiCategory(category) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // SECTION 2: LAPORAN JALAN & HAMBATAN
                    LayerSectionHeader(
                        title = "LAPORAN JALAN & HAMBATAN",
                        actionLabel = if (allHazardsVisible) "Sembunyikan Semua" else "Tampilkan Semua",
                        actionAccent = if (allHazardsVisible) MaterialTheme.colorScheme.primary else NeonMint,
                        testTag = "layers_toggle_all_hazards",
                        onAction = { onSetAllHazardsVisible(!allHazardsVisible) }
                    )

                    HazardType.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { type ->
                                val isVisible = type !in preferences.hiddenHazardTypes
                                val count = hazardCounts[type.name] ?: 0
                                LayerToggleGridCard(
                                    icon = hazardLayerIcon(type),
                                    accent = hazardAccentColor(type),
                                    title = type.label,
                                    subtitle = if (count > 0) "$count laporan aktif" else "Belum ada laporan",
                                    isVisible = isVisible,
                                    testTag = "layer_hazard_${type.name.lowercase()}",
                                    onClick = { onToggleHazardType(type) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    // SECTION 3: ELEMEN PETA 3D
                    Text(
                        text = "ELEMEN PETA 3D",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    LayerElementSwitchRow(
                        icon = Icons.Rounded.Apartment,
                        accent = PoliceBlue,
                        title = "Bangunan 3D",
                        subtitle = "Tampilkan ekstrusi gedung & landmark 3D di peta",
                        checked = preferences.show3DBuildings,
                        testTag = "layer_toggle_3d_buildings",
                        onToggle = onToggle3DBuildings
                    )

                    LayerElementSwitchRow(
                        icon = Icons.Rounded.Signpost,
                        accent = NeonMint,
                        title = "Label Nama Jalan",
                        subtitle = "Tampilkan papan nama jalan protokol & tol",
                        checked = preferences.showStreetLabels,
                        testTag = "layer_toggle_street_labels",
                        onToggle = onToggleStreetLabels
                    )

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun LayerSectionHeader(
    title: String,
    actionLabel: String,
    actionAccent: Color,
    testTag: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        Surface(
            onClick = onAction,
            color = actionAccent.copy(alpha = 0.14f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, actionAccent.copy(alpha = 0.5f)),
            modifier = Modifier.testTag(testTag)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = actionAccent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun LayerToggleGridCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    isVisible: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isVisible) {
        accent.copy(alpha = 0.13f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
    }
    val borderColor = if (isVisible) {
        accent.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
    }

    Surface(
        onClick = onClick,
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isVisible) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        if (isVisible) accent else MaterialTheme.colorScheme.surfaceVariant,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isVisible) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                contentDescription = if (isVisible) "$title tampil" else "$title disembunyikan",
                tint = if (isVisible) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun LayerElementSwitchRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF002412),
                    checkedTrackColor = NeonMint
                )
            )
        }
    }
}

private fun poiCategoryLayerColor(category: PoiCategory): Color = when (category) {
    PoiCategory.FUEL -> AmberAlert
    PoiCategory.HOSPITAL -> HazardRed
    PoiCategory.MALL -> Color(0xFFA855F7)
    PoiCategory.STATION -> PoliceBlue
    PoiCategory.MOSQUE -> Color(0xFF14B8A6)
    else -> NeonMint
}

private fun poiCategoryLayerIcon(category: PoiCategory): ImageVector = when (category) {
    PoiCategory.FUEL -> Icons.Rounded.LocalGasStation
    PoiCategory.HOSPITAL -> Icons.Rounded.LocalHospital
    PoiCategory.MALL -> Icons.Rounded.ShoppingBag
    PoiCategory.STATION -> Icons.Rounded.Train
    PoiCategory.PARKING -> Icons.Rounded.LocalParking
    PoiCategory.FOOD -> Icons.Rounded.Restaurant
    PoiCategory.MOSQUE -> Icons.Rounded.Mosque
    PoiCategory.HOME_WORK -> Icons.Rounded.Bookmark
    PoiCategory.LANDMARK -> Icons.Rounded.Place
}

private fun hazardLayerIcon(type: HazardType): ImageVector = when (type) {
    HazardType.TRAFFIC -> Icons.Rounded.Traffic
    HazardType.POLICE -> Icons.Rounded.LocalPolice
    HazardType.ACCIDENT -> Icons.Rounded.ReportProblem
    HazardType.ROADWORK -> Icons.Rounded.Construction
    HazardType.POTHOLE -> Icons.Rounded.Warning
    HazardType.CAMERA -> Icons.Rounded.CameraAlt
}
