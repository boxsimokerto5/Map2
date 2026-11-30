package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Straight
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSharpLeft
import androidx.compose.material.icons.rounded.TurnSharpRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.HazardReportEntity
import com.example.data.local.SavedPlaceEntity
import com.example.map.ComputedRoute
import com.example.map.HazardType
import com.example.map.ManeuverType
import com.example.map.VehicleAvatar
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RoadworkOrange
import com.example.ui.theme.VeloWayTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun NavigationHudOverlay(
    state: NavUiState,
    onOpenSearch: () -> Unit,
    onOpenShortcutPicker: (String) -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReportHazard: () -> Unit,
    onOpenVehiclePicker: () -> Unit,
    onToggle3D: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleVoice: () -> Unit,
    onRecenter: () -> Unit,
    onSelectQuickPlace: (SavedPlaceEntity) -> Unit,
    onSelectRouteOption: (Int) -> Unit,
    onToggleAvoidHazards: () -> Unit,
    onSaveRouteDestination: (String?) -> Unit,
    onStartNavigation: (simulate: Boolean) -> Unit,
    onStopNavigation: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onDismissPermissionCard: () -> Unit,
    onUpvoteHazard: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // TOP HUD SECTION
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.navPhase == NavPhase.NAVIGATING) {
                ActiveManeuverBanner(
                    state = state,
                    onStopNavigation = onStopNavigation
                )
            } else {
                IdleTopSearchBar(
                    regionName = state.activePack.name,
                    nightMode = state.preferences.nightMode,
                    voiceEnabled = state.preferences.voiceEnabled,
                    onSearchClick = onOpenSearch,
                    onOfflineMapsClick = onOpenOfflineMaps,
                    onToggleNightMode = onToggleNightMode,
                    onToggleVoice = onToggleVoice
                )
            }

            // Prominent Simulation Mode Pill when simulating drive
            AnimatedVisibility(
                visible = state.isSimulatingDrive,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 }
            ) {
                Surface(
                    color = AmberAlert.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(50),
                    shadowElevation = 6.dp,
                    modifier = Modifier.testTag("simulation_mode_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsCar,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${stringResource(R.string.simulation_mode_badge)} • Pratinjau Rute Aman",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }

            // Upcoming Hazard Alert Toast
            AnimatedVisibility(
                visible = state.upcomingHazardAlert != null && state.navPhase != NavPhase.ROUTE_PREVIEW,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut() + slideOutVertically { -it / 2 }
            ) {
                state.upcomingHazardAlert?.let { hazard ->
                    UpcomingHazardBanner(
                        hazard = hazard,
                        distanceMeters = state.distanceToUpcomingHazardM,
                        onUpvote = { onUpvoteHazard(hazard.id) }
                    )
                }
            }

            // Non-intrusive GPS permission prompt when not granted yet
            AnimatedVisibility(
                visible = !state.hasLocationPermission && !state.permissionDismissed && state.navPhase == NavPhase.IDLE
            ) {
                LocationPermissionCard(
                    onGrantClick = onRequestLocationPermission,
                    onDismiss = onDismissPermissionCard
                )
            }

            // Toast Feedback Pill
            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                state.toastMessage?.let { msg ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        // MIDDLE-RIGHT WAZE-STYLE FLOATING CONTROLS
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = if (state.navPhase == NavPhase.ROUTE_PREVIEW) 276.dp else 172.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!state.isFollowingVehicle) {
                Surface(
                    onClick = onRecenter,
                    color = palette.hudGlass,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("recenter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = stringResource(R.string.recenter_button),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.recenter_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 3D / 2D Toggle Button
            Surface(
                onClick = onToggle3D,
                color = palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, palette.hudBorder),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("toggle_3d_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (state.preferences.is3DMode) Icons.Rounded.ViewInAr else Icons.Rounded.Layers,
                            contentDescription = stringResource(R.string.toggle_camera_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (state.preferences.is3DMode) "3D" else "2D",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            // 3D Vehicle Avatar Switcher (Mobil / Motor / Bis / Panah)
            Surface(
                onClick = onOpenVehiclePicker,
                color = palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("vehicle_picker_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = vehicleAvatarIcon(state.preferences.vehicleAvatar),
                            contentDescription = "Pilih penanda 3D kendaraan",
                            tint = vehicleAvatarTint(state.preferences.vehicleAvatar),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = state.preferences.vehicleAvatar.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 9.5.sp
                        )
                    }
                }
            }

            // History & Offline Log Button
            Surface(
                onClick = onOpenHistory,
                color = palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, palette.hudBorder),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(50.dp)
                    .testTag("open_history_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Riwayat perjalanan dan laporan",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Signature Waze Orange/Coral Report Hazard FAB
            Surface(
                onClick = onOpenReportHazard,
                color = RoadworkOrange,
                shape = CircleShape,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(58.dp)
                    .testTag("report_hazard_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.AddAlert,
                        contentDescription = stringResource(R.string.report_hazard_desc),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // BOTTOM-LEFT SPEEDOMETER & SPEED LIMIT PILL
        if (state.navPhase != NavPhase.ROUTE_PREVIEW) {
            SpeedometerCluster(
                speedKmh = state.speedKmh,
                speedLimitKmh = state.speedLimitKmh,
                roadName = state.currentRoadName,
                hasRealGpsFix = state.hasRealGpsFix,
                isSimulating = state.isSimulatingDrive,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = if (state.navPhase == NavPhase.IDLE) 144.dp else 132.dp)
            )
        }

        // BOTTOM HUD SHEET (IDLE / PREVIEW / NAVIGATING / ARRIVED)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
        ) {
            when (state.navPhase) {
                NavPhase.IDLE -> IdleQuickBottomBar(
                    state = state,
                    onSearchClick = onOpenSearch,
                    onQuickPlaceClick = onSelectQuickPlace,
                    onOpenShortcutPicker = onOpenShortcutPicker,
                    onOfflineMapsClick = onOpenOfflineMaps
                )
                NavPhase.ROUTE_PREVIEW -> RoutePreviewBottomSheet(
                    routes = state.routeOptions,
                    selectedIndex = state.selectedRouteIndex,
                    vehicleAvatar = state.preferences.vehicleAvatar,
                    avoidHazards = state.preferences.avoidHazards,
                    savedPlaces = state.savedPlaces,
                    onSelectRoute = onSelectRouteOption,
                    onToggleAvoidHazards = onToggleAvoidHazards,
                    onSaveDestination = onSaveRouteDestination,
                    onStartDrive = { onStartNavigation(false) },
                    onStartSimulation = { onStartNavigation(true) },
                    onCancel = onStopNavigation
                )
                NavPhase.NAVIGATING -> ActiveNavigationBottomSheet(
                    state = state,
                    onStopNavigation = onStopNavigation,
                    onToggleVoice = onToggleVoice
                )
                NavPhase.ARRIVED -> ArrivedBottomCard(
                    destinationName = state.selectedRoute?.destinationName ?: "Tujuan",
                    onDone = onStopNavigation
                )
            }
        }
    }
}

@Composable
private fun IdleTopSearchBar(
    regionName: String,
    nightMode: Boolean,
    voiceEnabled: Boolean,
    onSearchClick: () -> Unit,
    onOfflineMapsClick: () -> Unit,
    onToggleNightMode: () -> Unit,
    onToggleVoice: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = palette.hudGlass,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, palette.hudBorder),
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onSearchClick)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("search_destination_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari tujuan offline",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.search_destination_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleNightMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_theme_button")
                ) {
                    Icon(
                        imageVector = if (nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = stringResource(R.string.toggle_theme_desc),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onToggleVoice,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_voice_button")
                ) {
                    Icon(
                        imageVector = if (voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = stringResource(R.string.toggle_voice_desc),
                        tint = if (voiceEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Offline Region Status Chip
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onOfflineMapsClick,
                color = palette.hudGlass,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.6f)),
                shadowElevation = 4.dp,
                modifier = Modifier.testTag("active_region_chip")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(NeonMint, CircleShape)
                    )
                    Text(
                        text = "${stringResource(R.string.offline_ready_badge)} • $regionName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.DownloadForOffline,
                        contentDescription = "Kelola peta offline",
                        tint = NeonMint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveManeuverBanner(
    state: NavUiState,
    onStopNavigation: () -> Unit
) {
    val nextStep = state.nextStep ?: state.activeStep
    val maneuver = nextStep?.maneuver ?: ManeuverType.STRAIGHT
    val instruction = nextStep?.roadName ?: state.currentRoadName
    val distText = formatDistanceMeters(state.distanceToNextTurnMeters)

    Surface(
        color = Color(0xFF331806),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
        shadowElevation = 12.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("turn_by_turn_banner")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = maneuverIcon(maneuver),
                        contentDescription = nextStep?.instruction ?: "Arah belokan",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = distText,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White
                    )
                    Text(
                        text = nextStep?.instruction ?: instruction,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFFFDCC4),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onStopNavigation,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("banner_close_nav")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Batalkan navigasi",
                        tint = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            // Secondary Lane / Next Street Bar
            state.selectedRoute?.steps?.getOrNull(state.activeStepIndex + 2)?.let { afterStep ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF210F03))
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Lanjut:",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD6B5A0)
                    )
                    Icon(
                        imageVector = maneuverIcon(afterStep.maneuver),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = afterStep.roadName,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingHazardBanner(
    hazard: HazardReportEntity,
    distanceMeters: Int,
    onUpvote: () -> Unit
) {
    val type = HazardType.entries.firstOrNull { it.name == hazard.type } ?: HazardType.TRAFFIC
    val accent = hazardAccentColor(type)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.5.dp, accent),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("upcoming_hazard_alert")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = type.label,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${type.label} dalam ${distanceMeters} m",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${hazard.roadName} • ${hazard.upvotes} konfirmasi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = onUpvote,
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Masih Ada",
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun LocationPermissionCard(
    onGrantClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette
    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("location_permission_card")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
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
                    imageVector = Icons.Rounded.GpsFixed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.permission_location_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.permission_location_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onGrantClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("grant_gps_button")
                    ) {
                        Text(stringResource(R.string.grant_location))
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Nanti")
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedometerCluster(
    speedKmh: Int,
    speedLimitKmh: Int,
    roadName: String,
    hasRealGpsFix: Boolean,
    isSimulating: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = VeloWayTheme.mapPalette
    val isOverLimit = speedKmh > speedLimitKmh && speedKmh > 0

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Speedometer Pill
            Surface(
                color = if (isOverLimit) HazardRed else palette.hudGlass,
                shape = CircleShape,
                border = BorderStroke(
                    2.dp,
                    if (isOverLimit) Color.White else palette.hudBorder
                ),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .size(72.dp)
                    .testTag("speedometer_pill")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$speedKmh",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isOverLimit) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "km/j",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverLimit) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Road Speed Limit Sign
            Surface(
                color = Color.White,
                shape = CircleShape,
                border = BorderStroke(3.dp, HazardRed),
                shadowElevation = 6.dp,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$speedLimitKmh",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.Black
                    )
                }
            }
        }

        // Current Street Pill
        Surface(
            color = palette.hudGlass,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.hudBorder),
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val statusDot = when {
                    isSimulating -> AmberAlert
                    hasRealGpsFix -> NeonMint
                    else -> MaterialTheme.colorScheme.primary
                }
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(statusDot, CircleShape)
                )
                Text(
                    text = roadName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 175.dp)
                )
            }
        }
    }
}

@Composable
private fun IdleQuickBottomBar(
    state: NavUiState,
    onSearchClick: () -> Unit,
    onQuickPlaceClick: (SavedPlaceEntity) -> Unit,
    onOpenShortcutPicker: (String) -> Unit,
    onOfflineMapsClick: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette
    val regionPlaces = state.savedPlaces.filter { it.regionId == state.activePack.regionId }
    val homePlace = regionPlaces.firstOrNull { it.shortcutTag == "RUMAH" }
        ?: state.savedPlaces.firstOrNull { it.shortcutTag == "RUMAH" }
    val workPlace = regionPlaces.firstOrNull { it.shortcutTag == "KANTOR" }
        ?: state.savedPlaces.firstOrNull { it.shortcutTag == "KANTOR" }
    val fuelPlace = regionPlaces.firstOrNull { it.category == "FUEL" }
        ?: state.savedPlaces.firstOrNull { it.category == "FUEL" }

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("idle_bottom_sheet")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Navigasi 3D Siap Offline",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.activePack.edges.size} ruas jalan • ${state.activePack.pois.size} lokasi tersimpan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onSearchClick,
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_go_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = "Pilih tujuan",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Tujuan",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (homePlace != null) {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Home,
                        label = "Rumah",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "quick_home_chip",
                        onClick = { onQuickPlaceClick(homePlace) }
                    )
                } else {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Home,
                        label = "Set Rumah",
                        accent = MaterialTheme.colorScheme.primary,
                        tag = "quick_set_home_chip",
                        onClick = { onOpenShortcutPicker("RUMAH") }
                    )
                }
                if (workPlace != null) {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Work,
                        label = "Kantor",
                        accent = NeonMint,
                        tag = "quick_work_chip",
                        onClick = { onQuickPlaceClick(workPlace) }
                    )
                } else {
                    QuickShortcutChip(
                        icon = Icons.Rounded.Work,
                        label = "Set Kantor",
                        accent = NeonMint,
                        tag = "quick_set_work_chip",
                        onClick = { onOpenShortcutPicker("KANTOR") }
                    )
                }
                fuelPlace?.let {
                    QuickShortcutChip(
                        icon = Icons.Rounded.LocalGasStation,
                        label = "SPBU",
                        accent = AmberAlert,
                        tag = "quick_fuel_chip",
                        onClick = { onQuickPlaceClick(it) }
                    )
                }
                QuickShortcutChip(
                    icon = Icons.Rounded.EditLocationAlt,
                    label = "Ubah Rumah",
                    accent = MaterialTheme.colorScheme.primary,
                    tag = "quick_edit_home_chip",
                    onClick = { onOpenShortcutPicker("RUMAH") }
                )
                QuickShortcutChip(
                    icon = Icons.Rounded.EditLocationAlt,
                    label = "Ubah Kantor",
                    accent = NeonMint,
                    tag = "quick_edit_work_chip",
                    onClick = { onOpenShortcutPicker("KANTOR") }
                )
                QuickShortcutChip(
                    icon = Icons.Rounded.DownloadForOffline,
                    label = "Peta Offline",
                    accent = PoliceBlue,
                    tag = "quick_offline_maps_chip",
                    onClick = onOfflineMapsClick
                )
            }
        }
    }
}

@Composable
private fun QuickShortcutChip(
    icon: ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RoutePreviewBottomSheet(
    routes: List<ComputedRoute>,
    selectedIndex: Int,
    vehicleAvatar: VehicleAvatar,
    avoidHazards: Boolean,
    savedPlaces: List<SavedPlaceEntity>,
    onSelectRoute: (Int) -> Unit,
    onToggleAvoidHazards: () -> Unit,
    onSaveDestination: (String?) -> Unit,
    onStartDrive: () -> Unit,
    onStartSimulation: () -> Unit,
    onCancel: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette
    val selected = routes.getOrNull(selectedIndex) ?: return
    val vehicleAccent = vehicleAvatarTint(vehicleAvatar)
    val dest = selected.polyline.lastOrNull()
    val matchingSaved = dest?.let { target ->
        savedPlaces.firstOrNull {
            it.name.equals(selected.destinationName, ignoreCase = true) &&
                com.example.map.GeoMath.haversineMeters(
                    com.example.map.LatLon(it.lat, it.lon),
                    target
                ) < 80.0
        }
    }
    val isSaved = matchingSaved != null
    val isHome = matchingSaved?.shortcutTag == "RUMAH"
    val isWork = matchingSaved?.shortcutTag == "KANTOR"

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("route_preview_sheet")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected.destinationName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selected.destinationAddress,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup pratinjau rute",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Vehicle Route Access Profile Pill
            Surface(
                color = vehicleAccent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, vehicleAccent.copy(alpha = 0.55f)),
                modifier = Modifier.testTag("route_access_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = vehicleAvatarIcon(vehicleAvatar),
                        contentDescription = vehicleAvatar.title,
                        tint = vehicleAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = selected.accessSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Save Destination & Set Rumah / Kantor Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RouteSaveActionPill(
                    icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    label = if (isSaved) "Tersimpan" else "Simpan Alamat",
                    active = isSaved,
                    accent = AmberAlert,
                    tag = "route_save_place_button",
                    onClick = { onSaveDestination(null) }
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.Home,
                    label = if (isHome) "Rumah ✓" else "Set Rumah",
                    active = isHome,
                    accent = MaterialTheme.colorScheme.primary,
                    tag = "route_set_home_button",
                    onClick = { onSaveDestination("RUMAH") }
                )
                RouteSaveActionPill(
                    icon = Icons.Rounded.Work,
                    label = if (isWork) "Kantor ✓" else "Set Kantor",
                    active = isWork,
                    accent = NeonMint,
                    tag = "route_set_work_button",
                    onClick = { onSaveDestination("KANTOR") }
                )
            }

            // Route Options Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                routes.forEachIndexed { idx, route ->
                    val isSelected = idx == selectedIndex
                    Surface(
                        onClick = { onSelectRoute(idx) },
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("route_option_$idx")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = route.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${formatDurationSeconds(route.estimatedDurationSeconds)} • ${formatDistanceMeters(route.totalDistanceMeters)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Avoid Hazards Toggle Chip
            Surface(
                onClick = onToggleAvoidHazards,
                color = if (avoidHazards) NeonMint.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, if (avoidHazards) NeonMint else MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("avoid_hazards_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (avoidHazards) NeonMint else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (avoidHazards) {
                            "Menghindari titik macet & bahaya (${selected.avoidsHazardCount} dilewati)"
                        } else {
                            "Jalur terpendek langsung (abaikan hambatan)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Start Navigation & Simulation CTA Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onStartSimulation,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(52.dp)
                        .testTag("start_simulation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.simulate_route))
                }

                Button(
                    onClick = onStartDrive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonMint,
                        contentColor = Color(0xFF002412)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(52.dp)
                        .testTag("start_navigation_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.start_navigation),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun RouteSaveActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (active) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) accent else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) accent else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ActiveNavigationBottomSheet(
    state: NavUiState,
    onStopNavigation: () -> Unit,
    onToggleVoice: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, palette.hudBorder),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_nav_bottom_sheet")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LinearProgressIndicator(
                progress = { state.routeProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(50)),
                color = NeonMint,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatDurationSeconds(state.remainingDurationSeconds),
                            style = MaterialTheme.typography.headlineMedium,
                            color = NeonMint
                        )
                        Text(
                            text = "• ${formatDistanceMeters(state.remainingDistanceMeters)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Tiba ${formatEtaClock(state.remainingDurationSeconds)} • ${state.selectedRoute?.destinationName.orEmpty()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onToggleVoice,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (state.preferences.voiceEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = stringResource(R.string.toggle_voice_desc),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = onStopNavigation,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HazardRed,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stop_navigation_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.stop_navigation))
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrivedBottomCard(
    destinationName: String,
    onDone: () -> Unit
) {
    val palette = VeloWayTheme.mapPalette

    Surface(
        color = palette.hudGlass,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.5.dp, NeonMint),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("arrived_bottom_card")
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .background(NeonMint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = "Tiba di tujuan",
                    tint = Color(0xFF002412),
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Anda Telah Tiba!",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonMint
                )
                Text(
                    text = destinationName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onDone,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp)
            ) {
                Text("Selesai")
            }
        }
    }
}

fun maneuverIcon(maneuver: ManeuverType): ImageVector = when (maneuver) {
    ManeuverType.START -> Icons.Rounded.Navigation
    ManeuverType.STRAIGHT -> Icons.Rounded.Straight
    ManeuverType.SLIGHT_LEFT -> Icons.Rounded.TurnSlightLeft
    ManeuverType.LEFT -> Icons.Rounded.TurnLeft
    ManeuverType.SHARP_LEFT -> Icons.Rounded.TurnSharpLeft
    ManeuverType.SLIGHT_RIGHT -> Icons.Rounded.TurnSlightRight
    ManeuverType.RIGHT -> Icons.Rounded.TurnRight
    ManeuverType.SHARP_RIGHT -> Icons.Rounded.TurnSharpRight
    ManeuverType.ROUNDABOUT -> Icons.Rounded.Route
    ManeuverType.ARRIVE -> Icons.Rounded.Flag
}

fun hazardAccentColor(type: HazardType): Color = when (type) {
    HazardType.TRAFFIC -> AmberAlert
    HazardType.POLICE -> PoliceBlue
    HazardType.ACCIDENT -> HazardRed
    HazardType.ROADWORK -> RoadworkOrange
    HazardType.POTHOLE -> Color(0xFFFB7185)
    HazardType.CAMERA -> Color(0xFF06B6D4)
}

fun vehicleAvatarIcon(avatar: VehicleAvatar): ImageVector = when (avatar) {
    VehicleAvatar.CAR -> Icons.Rounded.DirectionsCar
    VehicleAvatar.MOTOR -> Icons.Rounded.TwoWheeler
    VehicleAvatar.BUS -> Icons.Rounded.DirectionsBus
    VehicleAvatar.ARROW -> Icons.Rounded.Navigation
}

@Composable
fun vehicleAvatarTint(avatar: VehicleAvatar): Color = when (avatar) {
    VehicleAvatar.CAR -> MaterialTheme.colorScheme.primary
    VehicleAvatar.MOTOR -> NeonMint
    VehicleAvatar.BUS -> MaterialTheme.colorScheme.primary
    VehicleAvatar.ARROW -> MaterialTheme.colorScheme.primary
}

fun formatDistanceMeters(meters: Double): String {
    val m = meters.roundToInt().coerceAtLeast(0)
    return if (m >= 1000) {
        String.format(Locale.US, "%.1f km", m / 1000.0)
    } else {
        "$m m"
    }
}

fun formatDurationSeconds(seconds: Int): String {
    val mins = (seconds / 60).coerceAtLeast(1)
    val hrs = mins / 60
    val remMins = mins % 60
    return if (hrs > 0) "${hrs} j ${remMins} mnt" else "$mins mnt"
}

fun formatEtaClock(remainingSeconds: Int): String {
    val arrival = Date(System.currentTimeMillis() + remainingSeconds * 1000L)
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(arrival)
}
