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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.DistanceUnit
import com.example.map.LatLon
import com.example.map.ManeuverType
import com.example.map.RouteHazardSummary
import com.example.map.RouteStep
import com.example.map.RouteStopEta
import com.example.map.summarizeRouteManeuverSteps
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.NeonMint
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun RouteStepsSheetOverlay(
    state: NavUiState,
    onStepClick: (RouteStep) -> Unit,
    onFocusLocation: (LatLon, String) -> Unit = { _, _ -> },
    onShareEta: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val route = state.selectedRoute ?: return
    val summarizedSteps = remember(route.id, route.steps) {
        summarizeRouteManeuverSteps(route.steps)
    }
    val isNavigating = state.navPhase == NavPhase.NAVIGATING
    val activeSummaryIdx = if (isNavigating) {
        summarizedSteps.indexOfFirst {
            state.activeStepIndex in it.sourceStepStartIndex..it.sourceStepEndIndex
        }.coerceAtLeast(0)
    } else {
        0
    }
    val upcomingSummaryIndex = if (isNavigating) {
        (activeSummaryIdx + 1).coerceAtMost(summarizedSteps.lastIndex.coerceAtLeast(0))
    } else {
        -1
    }
    val initialScrollIndex = if (isNavigating) {
        activeSummaryIdx.coerceIn(0, summarizedSteps.lastIndex.coerceAtLeast(0))
    } else {
        0
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialScrollIndex)
    var selectedTab by remember(state.routeSheetInitialTab, state.activeOverlay) {
        mutableStateOf(state.routeSheetInitialTab)
    }
    val vehicleAccent = vehicleAvatarTint(state.preferences.vehicleAvatar)
    val distanceUnit = state.preferences.distanceUnit

    val displayDurationSec = if (isNavigating) state.remainingDurationSeconds else route.estimatedDurationSeconds
    val displayDistMeters = if (isNavigating) state.remainingDistanceMeters else route.totalDistanceMeters

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 125.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }
    val scrimAlpha = (0.45f * (1f - (dragOffsetY.value / 720f).coerceIn(0f, 1f))).coerceIn(0f, 0.45f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("route_steps_overlay")
    ) {
        // Scrim backdrop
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

        // Responsive bottom-anchored steps sheet with smooth swipe-to-dismiss header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 6.dp,
            shadowElevation = 20.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .padding(top = 18.dp)
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.90f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("route_steps_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Swipe-to-dismiss drag handle + header (isolated from LazyColumn scroll)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    val next = (dragOffsetY.value + delta).coerceAtLeast(0f)
                                    dragOffsetY.snapTo(next)
                                }
                            },
                            onDragStopped = { velocity ->
                                scope.launch {
                                    if (dragOffsetY.value > dismissThresholdPx || velocity > 950f) {
                                        dragOffsetY.animateTo(
                                            targetValue = 900f,
                                            animationSpec = tween(160)
                                        )
                                        onClose()
                                    } else {
                                        dragOffsetY.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(
                                                dampingRatio = 0.82f,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            }
                        )
                        .testTag("route_steps_drag_header")
                ) {
                    // Drag handle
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

                    // Header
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
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (selectedTab) {
                                RouteSheetTab.STEPS -> "Daftar Langkah Belokan"
                                RouteSheetTab.STOPS_ETA -> "ETA per Titik Singgah"
                                RouteSheetTab.HAZARDS -> "Daftar Hambatan Rute"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${route.destinationName} • ${summarizedSteps.size} langkah",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("route_steps_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup daftar langkah"
                        )
                    }
                }
                }

                // Route Summary Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = NeonMint.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${formatDurationSeconds(displayDurationSec)} • ${formatDistanceMeters(displayDistMeters, distanceUnit)} • Tiba ${formatEtaClock(displayDurationSec)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonMint,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        color = vehicleAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, vehicleAccent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = vehicleAvatarIcon(state.preferences.vehicleAvatar),
                                contentDescription = null,
                                tint = vehicleAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = state.preferences.vehicleAvatar.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Tab Switcher: Langkah / ETA & Singgah / Hambatan
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RouteDetailsTabPill(
                        label = "Langkah (${summarizedSteps.size})",
                        selected = selectedTab == RouteSheetTab.STEPS,
                        accent = MaterialTheme.colorScheme.primary,
                        testTag = "route_tab_steps",
                        onClick = { selectedTab = RouteSheetTab.STEPS },
                        modifier = Modifier.weight(1f)
                    )
                    RouteDetailsTabPill(
                        label = "ETA (${route.stopEtas.size})",
                        selected = selectedTab == RouteSheetTab.STOPS_ETA,
                        accent = NeonMint,
                        testTag = "route_tab_etas",
                        onClick = { selectedTab = RouteSheetTab.STOPS_ETA },
                        modifier = Modifier.weight(1f)
                    )
                    RouteDetailsTabPill(
                        label = "Hambatan (${route.routeHazards.size})",
                        selected = selectedTab == RouteSheetTab.HAZARDS,
                        accent = if (route.routeHazards.isNotEmpty()) AmberAlert else NeonMint,
                        testTag = "route_tab_hazards",
                        onClick = { selectedTab = RouteSheetTab.HAZARDS },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                when (selectedTab) {
                    RouteSheetTab.STEPS -> {
                        Text(
                            text = "Ketuk langkah mana saja untuk melihat persimpangan di peta 3D",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("route_steps_list"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(summarizedSteps) { index, summary ->
                                val step = summary.step
                                val isCompleted = isNavigating && index < activeSummaryIdx
                                val isUpcoming = isNavigating && index == upcomingSummaryIndex
                                val isCurrentSegment = isNavigating && index == activeSummaryIdx
                                val isFirst = index == 0
                                val isLast = index == summarizedSteps.lastIndex

                                val displayStepDistance = if (isCurrentSegment && state.distanceToNextTurnMeters > 0.0) {
                                    state.distanceToNextTurnMeters
                                } else {
                                    summary.aggregatedDistanceMeters
                                }

                                RouteStepTimelineRow(
                                    step = step,
                                    stepNumber = index + 1,
                                    isFirst = isFirst,
                                    isLast = isLast,
                                    isCompleted = isCompleted,
                                    isUpcoming = isUpcoming,
                                    isCurrentSegment = isCurrentSegment,
                                    distanceMeters = displayStepDistance,
                                    distanceUnit = distanceUnit,
                                    onClick = { onStepClick(step) }
                                )
                            }
                        }
                    }

                    RouteSheetTab.STOPS_ETA -> {
                        Text(
                            text = "Estimasi jam tiba & durasi per pemberhentian — ketuk untuk lihat di peta",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("route_stop_etas_list"),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(route.stopEtas) { idx, stopEta ->
                                StopEtaTimelineRow(
                                    stopEta = stopEta,
                                    isFirst = idx == 0,
                                    isLast = idx == route.stopEtas.lastIndex,
                                    distanceUnit = distanceUnit,
                                    onClick = {
                                        onFocusLocation(
                                            stopEta.latLon,
                                            "${stopEta.name} • Tiba ${formatEtaClock(stopEta.cumulativeDurationSeconds)}"
                                        )
                                    }
                                )
                            }
                        }

                        Button(
                            onClick = onShareEta,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonMint,
                                contentColor = Color(0xFF002412)
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .height(48.dp)
                                .testTag("route_sheet_share_eta_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Bagikan ETA ke WhatsApp / Keluarga",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    RouteSheetTab.HAZARDS -> {
                        if (route.routeHazards.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(24.dp)
                                    .testTag("route_hazards_empty"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .background(NeonMint.copy(alpha = 0.16f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = NeonMint,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = "Jalur Terpilih Bebas Hambatan",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (route.avoidsHazardCount > 0) {
                                            "Tidak ada kemacetan atau bahaya pada jalur ini (${route.avoidsHazardCount} laporan berhasil dilewati)."
                                        } else {
                                            "Belum ada laporan kemacetan, perbaikan jalan, atau bahaya di sepanjang jalur ini."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "${route.routeHazards.size} titik hambatan di sepanjang jalur terpilih — ketuk untuk fokus peta",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberAlert,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )

                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("route_hazards_list"),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                itemsIndexed(route.routeHazards) { idx, hz ->
                                    RouteHazardDetailCard(
                                        index = idx + 1,
                                        hazard = hz,
                                        distanceUnit = distanceUnit,
                                        onClick = {
                                            onFocusLocation(
                                                LatLon(hz.lat, hz.lon),
                                                "${hz.title} di ${hz.roadName}"
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteDetailsTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StopEtaTimelineRow(
    stopEta: RouteStopEta,
    isFirst: Boolean,
    isLast: Boolean,
    distanceUnit: DistanceUnit,
    onClick: () -> Unit
) {
    val accent = if (stopEta.isFinalDestination) NeonMint else AmberAlert
    val etaClock = formatEtaClock(stopEta.cumulativeDurationSeconds)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .width(42.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .weight(1f)
                    .background(if (isFirst) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            )
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (stopEta.isFinalDestination) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Tujuan akhir",
                        tint = Color(0xFF002412),
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = "${stopEta.stopOrder}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            )
        }

        Surface(
            onClick = onClick,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.48f)),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
                .minimumInteractiveComponentSize()
                .testTag("stop_eta_item_${stopEta.stopOrder}")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (stopEta.isFinalDestination) "Tujuan Akhir" else "Singgah ${stopEta.stopOrder}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stopEta.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Tiba $etaClock",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        }
                    }
                }

                Text(
                    text = stopEta.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Etape ini: +${formatDurationSeconds(stopEta.legDurationSeconds)} (${formatDistanceMeters(stopEta.legDistanceMeters, distanceUnit)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Total: ${formatDurationSeconds(stopEta.cumulativeDurationSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteHazardDetailCard(
    index: Int,
    hazard: RouteHazardSummary,
    distanceUnit: DistanceUnit,
    onClick: () -> Unit
) {
    val accent = hazardAccentColor(hazard.type)
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("route_hazard_item_$index")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = hazard.type.label,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = hazard.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${hazard.upvotes} konfirmasi",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = hazard.roadName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pada ${formatDistanceMeters(hazard.distanceAlongRouteMeters, distanceUnit)} perjalanan",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun RouteStepTimelineRow(
    step: RouteStep,
    stepNumber: Int,
    isFirst: Boolean,
    isLast: Boolean,
    isCompleted: Boolean,
    isUpcoming: Boolean,
    isCurrentSegment: Boolean,
    distanceMeters: Double,
    distanceUnit: DistanceUnit,
    onClick: () -> Unit
) {
    val lineColor = when {
        isCompleted -> NeonMint.copy(alpha = 0.45f)
        isUpcoming || isCurrentSegment -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    val badgeBg = when {
        step.maneuver == ManeuverType.ARRIVE -> NeonMint
        isCompleted -> NeonMint.copy(alpha = 0.18f)
        isUpcoming -> MaterialTheme.colorScheme.primary
        isCurrentSegment -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val badgeTint = when {
        step.maneuver == ManeuverType.ARRIVE -> Color(0xFF002412)
        isCompleted -> NeonMint
        isUpcoming -> MaterialTheme.colorScheme.onPrimary
        isCurrentSegment -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }

    val cardBg = when {
        isUpcoming -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
        isCurrentSegment -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }

    val cardBorder = when {
        isUpcoming -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        isCurrentSegment -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
        else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .alpha(if (isCompleted) 0.56f else 1f),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Left Timeline Connector + Maneuver Circle
        Column(
            modifier = Modifier
                .width(42.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .weight(1f)
                    .background(if (isFirst) Color.Transparent else lineColor)
            )
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(badgeBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        isCompleted -> Icons.Rounded.Check
                        step.maneuver == ManeuverType.ARRIVE -> Icons.Rounded.Flag
                        else -> maneuverIcon(step.maneuver)
                    },
                    contentDescription = step.instruction,
                    tint = badgeTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .weight(1f)
                    .background(if (isLast) Color.Transparent else lineColor)
            )
        }

        // Right Step Card
        Surface(
            onClick = onClick,
            color = cardBg,
            shape = RoundedCornerShape(16.dp),
            border = cardBorder,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
                .minimumInteractiveComponentSize()
                .testTag("route_step_item_$stepNumber")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = step.instruction,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isUpcoming) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "Berikutnya",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else if (isCompleted) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Selesai",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonMint,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = step.roadName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isLast && distanceMeters > 0.0) {
                            Text(
                                text = formatDistanceMeters(distanceMeters, distanceUnit),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isUpcoming || isCurrentSegment) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (!isLast) {
                            val displayStepLimit = formatSpeedValue(step.speedLimitKmh, distanceUnit)
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = "$displayStepLimit ${distanceUnit.speedUnitLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
