package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.DistanceUnit
import com.example.data.local.SavedPlaceEntity
import com.example.data.local.VoiceVerbosity
import com.example.map.GeoMath
import com.example.map.LatLon
import com.example.map.MapServiceEndpoints
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class MenuSection(val title: String) {
    MAIN("Menu VeloWay"),
    FREQUENT_PLACES("Lokasi Sering Dikunjungi"),
    SETTINGS("Pengaturan"),
    MAP_LEGEND("Gestur & Legenda Peta"),
    ABOUT("Tentang VeloWay"),
    PRIVACY_POLICY("Privacy Policy"),
    CONTACT_US("Contact Us")
}

@Composable
fun NavigationMenuOverlay(
    state: NavUiState,
    onOpenTripHistory: () -> Unit,
    onSelectSavedPlace: (SavedPlaceEntity) -> Unit,
    onToggleFavoritePlace: (SavedPlaceEntity) -> Unit,
    onSelectDistanceUnit: (DistanceUnit) -> Unit,
    onSelectSpeedTolerance: (Int) -> Unit,
    onToggleKeepScreenOn: (Boolean) -> Unit,
    onToggleAutoPip: (Boolean) -> Unit,
    onToggleNightMode: () -> Unit,
    onToggle3DMode: () -> Unit,
    onToggleAvoidHazards: () -> Unit,
    onToggleAvoidTolls: () -> Unit = {},
    onSelectVoiceVerbosity: (VoiceVerbosity) -> Unit,
    onSelectVoiceRate: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onOpenMapLayers: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember { mutableStateOf(MenuSection.MAIN) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 125.dp.toPx() }
    val dragOffsetY = remember { Animatable(0f) }

    BackHandler {
        if (activeSection != MenuSection.MAIN) {
            activeSection = MenuSection.MAIN
        } else {
            onClose()
        }
    }

    val frequentPlaces = remember(state.savedPlaces) {
        state.savedPlaces.sortedWith(
            compareByDescending<SavedPlaceEntity> { it.shortcutTag != null }
                .thenByDescending { it.isFavorite }
                .thenByDescending { it.lastVisitedAt }
        )
    }

    val scrimAlpha = (0.45f * (1f - (dragOffsetY.value / 720f).coerceIn(0f, 1f))).coerceIn(0f, 0.45f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("navigation_menu_overlay")
    ) {
        // Dimmed backdrop scrim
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

        // Google Maps-style responsive bottom sheet with smooth swipe-to-dismiss header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            tonalElevation = 6.dp,
            shadowElevation = 20.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
                .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .fillMaxHeight(0.94f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .testTag("navigation_menu_sheet")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                // Swipe-to-dismiss handle + header zone (isolated from inner scroll)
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
                        .testTag("menu_drag_header")
                ) {
                    // Sheet drag handle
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

                    // Header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (activeSection != MenuSection.MAIN) {
                            IconButton(
                                onClick = { activeSection = MenuSection.MAIN },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("menu_subpage_back")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Kembali ke menu utama"
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp)
                                    .size(38.dp)
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer,
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Navigation,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column {
                            Text(
                                text = activeSection.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (activeSection == MenuSection.MAIN) {
                                Text(
                                    text = "${state.activePack.name} • OSM 3D & Offline",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonMint
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("menu_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Tutup menu"
                        )
                    }
                }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                // Smooth animated sub-page transition inside the bottom sheet
                AnimatedContent(
                    targetState = activeSection,
                    transitionSpec = {
                        if (targetState == MenuSection.MAIN) {
                            (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { -it / 5 })
                                .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { it / 5 })
                        } else {
                            (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 5 })
                                .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(200)) { -it / 5 })
                        }
                    },
                    label = "menu_section_transition",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { section ->
                    when (section) {
                        MenuSection.MAIN -> {
                            val unitSummary = "${state.preferences.distanceUnit.shortLabel}/${state.preferences.distanceUnit.speedUnitLabel}"
                            val voiceSummary = state.preferences.voiceVerbosity.label
                            val screenSummary = if (state.preferences.keepScreenOn) "Layar Aktif" else "Layar Otomatis"
                            MainMenuContent(
                                tripCount = state.tripHistory.size,
                                hazardCount = state.hazards.size,
                                frequentCount = frequentPlaces.size,
                                settingsSummary = "$unitSummary • Suara $voiceSummary • $screenSummary",
                                onOpenTripHistory = onOpenTripHistory,
                                onOpenFrequentPlaces = { activeSection = MenuSection.FREQUENT_PLACES },
                                onOpenSettings = { activeSection = MenuSection.SETTINGS },
                                onOpenMapLegend = { activeSection = MenuSection.MAP_LEGEND },
                                onOpenAbout = { activeSection = MenuSection.ABOUT },
                                onOpenPrivacy = { activeSection = MenuSection.PRIVACY_POLICY },
                                onOpenContact = { activeSection = MenuSection.CONTACT_US }
                            )
                        }
                        MenuSection.FREQUENT_PLACES -> FrequentPlacesContent(
                            places = frequentPlaces,
                            vehiclePosition = state.vehiclePosition,
                            distanceUnit = state.preferences.distanceUnit,
                            onSelectPlace = { place ->
                                onClose()
                                onSelectSavedPlace(place)
                            },
                            onToggleFavorite = onToggleFavoritePlace
                        )
                        MenuSection.SETTINGS -> SettingsMenuContent(
                            preferences = state.preferences,
                            onSelectDistanceUnit = onSelectDistanceUnit,
                            onSelectSpeedTolerance = onSelectSpeedTolerance,
                            onToggleKeepScreenOn = onToggleKeepScreenOn,
                            onToggleAutoPip = onToggleAutoPip,
                            onToggleNightMode = onToggleNightMode,
                            onToggle3DMode = onToggle3DMode,
                            onToggleAvoidHazards = onToggleAvoidHazards,
                            onToggleAvoidTolls = onToggleAvoidTolls,
                            onSelectVoiceVerbosity = onSelectVoiceVerbosity,
                            onSelectVoiceRate = onSelectVoiceRate,
                            onTestVoice = onTestVoice,
                            onOpenMapLayers = onOpenMapLayers
                        )
                        MenuSection.MAP_LEGEND -> LegendAndGesturesContent(
                            distanceUnit = state.preferences.distanceUnit
                        )
                        MenuSection.ABOUT -> AboutVeloWayContent(
                            activeRegionName = state.activePack.name
                        )
                        MenuSection.PRIVACY_POLICY -> PrivacyPolicyContent()
                        MenuSection.CONTACT_US -> ContactUsContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun MainMenuContent(
    tripCount: Int,
    hazardCount: Int,
    frequentCount: Int,
    settingsSummary: String,
    onOpenTripHistory: () -> Unit,
    onOpenFrequentPlaces: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMapLegend: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenContact: () -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val minSheetHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minSheetHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Histori Perjalanan
                MenuNavigationItem(
                    icon = Icons.Rounded.History,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    title = "Histori Perjalanan",
                    subtitle = "$tripCount perjalanan tercatat • $hazardCount laporan jalan",
                    onClick = onOpenTripHistory,
                    testTag = "menu_item_trip_history"
                )

                // 2. Lokasi Sering Dikunjungi
                MenuNavigationItem(
                    icon = Icons.Rounded.Star,
                    iconTint = Color(0xFFF59E0B),
                    iconBg = Color(0xFFF59E0B).copy(alpha = 0.16f),
                    title = "Lokasi Sering Dikunjungi",
                    subtitle = "$frequentCount tempat favorit, rumah, & kantor",
                    onClick = onOpenFrequentPlaces,
                    testTag = "menu_item_frequent_places"
                )

                // 3. Pengaturan Terpusat
                MenuNavigationItem(
                    icon = Icons.Rounded.Settings,
                    iconTint = NeonMint,
                    iconBg = NeonMint.copy(alpha = 0.15f),
                    title = "Pengaturan",
                    subtitle = settingsSummary,
                    onClick = onOpenSettings,
                    testTag = "menu_item_settings"
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "INFORMASI & BANTUAN",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // 4. Panduan Gestur & Legenda Peta
                MenuNavigationItem(
                    icon = Icons.Rounded.Map,
                    iconTint = Color(0xFF06B6D4),
                    iconBg = Color(0xFF06B6D4).copy(alpha = 0.16f),
                    title = "Gestur & Legenda Peta",
                    subtitle = "Arti warna jalan, ikon hambatan, & kontrol 2 jari",
                    onClick = onOpenMapLegend,
                    testTag = "menu_item_map_legend"
                )

                // 5. Tentang
                MenuNavigationItem(
                    icon = Icons.Rounded.Info,
                    iconTint = NeonMint,
                    iconBg = NeonMint.copy(alpha = 0.15f),
                    title = "Tentang",
                    subtitle = "VeloWay v1.0 • Navigasi 3D Offline",
                    onClick = onOpenAbout,
                    testTag = "menu_item_about"
                )

                // 4. Privacy Policy
                MenuNavigationItem(
                    icon = Icons.Rounded.Shield,
                    iconTint = PoliceBlue,
                    iconBg = PoliceBlue.copy(alpha = 0.16f),
                    title = "Privacy Policy",
                    subtitle = "Kebijakan privasi lokasi & data perangkat",
                    onClick = onOpenPrivacy,
                    testTag = "menu_item_privacy"
                )

                // 5. Contact Us
                MenuNavigationItem(
                    icon = Icons.Rounded.MailOutline,
                    iconTint = Color(0xFFEC4899),
                    iconBg = Color(0xFFEC4899).copy(alpha = 0.15f),
                    title = "Contact Us",
                    subtitle = "Kirim masukan atau hubungi tim kami",
                    onClick = onOpenContact,
                    testTag = "menu_item_contact"
                )
            }

            // Bottom Footer: City skyline silhouette + cheerful road-trip car illustration
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(196.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_menu_city_roadtrip),
                    contentDescription = "Ilustrasi siluet gedung kota dengan perjalanan mobil dan penumpang ceria",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Soft top fade so the skyline blends seamlessly into the sheet background
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(surfaceColor, Color.Transparent)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun MenuNavigationItem(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(iconBg, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FrequentPlacesContent(
    places: List<SavedPlaceEntity>,
    vehiclePosition: LatLon,
    distanceUnit: DistanceUnit,
    onSelectPlace: (SavedPlaceEntity) -> Unit,
    onToggleFavorite: (SavedPlaceEntity) -> Unit
) {
    if (places.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Belum ada lokasi tersimpan",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Cari tujuan atau tandai tempat favorit agar muncul cepat di sini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(places, key = { it.id }) { place ->
            val distM = GeoMath.haversineMeters(vehiclePosition, LatLon(place.lat, place.lon))
            val placeIcon = when (place.shortcutTag) {
                "RUMAH" -> Icons.Rounded.Home
                "KANTOR" -> Icons.Rounded.Work
                else -> if (place.isFavorite) Icons.Rounded.Star else Icons.Rounded.Place
            }
            val badgeLabel = when {
                place.shortcutTag == "RUMAH" -> "RUMAH"
                place.shortcutTag == "KANTOR" -> "KANTOR"
                place.isFavorite -> "FAVORIT"
                else -> null
            }

            Surface(
                onClick = { onSelectPlace(place) },
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                            imageVector = placeIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = place.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (badgeLabel != null) {
                                Surface(
                                    color = NeonMint.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonMint,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "${place.address} • ${formatDistanceMeters(distM, distanceUnit)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(place) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = if (place.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (place.isFavorite) "Hapus dari favorit" else "Simpan ke favorit",
                            tint = if (place.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AboutVeloWayContent(activeRegionName: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InfoDetailCard(
            icon = Icons.Rounded.Map,
            title = "VeloWay GPS Offline 3D",
            body = "Versi ${BuildConfig.VERSION_NAME} • Aplikasi navigasi vektor 3D yang dirancang untuk perjalanan kota maupun antarwilayah dengan dukungan peta offline, kompas interaktif, dan panduan suara."
        )
        InfoDetailCard(
            icon = Icons.Rounded.DirectionsCar,
            title = "Rute Pintar per Jenis Kendaraan",
            body = "Perhitungan rute otomatis menyesuaikan akses jalan untuk Mobil, Motor (termasuk jalur pintas gang aman), maupun Bus di wilayah aktif ($activeRegionName)."
        )
        InfoDetailCard(
            icon = Icons.Rounded.History,
            title = "Laporan & Catatan Komunitas",
            body = "Laporkan kondisi lalu lintas, pekerjaan jalan, atau hambatan secara cepat dan simpan riwayat perjalanan Anda langsung di perangkat."
        )
        InfoDetailCard(
            icon = Icons.Rounded.Shield,
            title = "Atribusi Data & Layanan Peta",
            body = "Data peta dan alamat © Kontributor OpenStreetMap (lisensi ODbL). Render peta vektor menggunakan MapLibre Native & OpenFreeMap, dengan dukungan layanan rute OSRM dan pencarian alamat Nominatim."
        )
    }
}

@Composable
private fun PrivacyPolicyContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InfoDetailCard(
            icon = Icons.Rounded.Lock,
            title = "Pemrosesan Lokasi di Perangkat",
            body = "Data lokasi GPS dan arah kompas Anda diproses langsung di perangkat untuk menampilkan posisi kendaraan secara real-time dan menghitung panduan belokan tanpa memerlukan akun."
        )
        InfoDetailCard(
            icon = Icons.Rounded.Shield,
            title = "Penyimpanan Lokal Aman",
            body = "Riwayat perjalanan, lokasi sering dikunjungi, preferensi tampilan, dan laporan jalan disimpan secara lokal di database perangkat Anda dan dapat dihapus kapan saja."
        )
        InfoDetailCard(
            icon = Icons.Rounded.Map,
            title = "Pencarian Alamat Hybrid",
            body = "Pencarian jalan offline berjalan sepenuhnya tanpa internet. Pencarian alamat online hanya dilakukan saat Anda mengetik alamat lengkap ketika koneksi tersedia."
        )
    }
}

@Composable
private fun ContactUsContent() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val supportEmail = MapServiceEndpoints.CONTACT_EMAIL
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        InfoDetailCard(
            icon = Icons.Rounded.SupportAgent,
            title = "Tim Dukungan VeloWay",
            body = "Punya saran rute offline, koreksi nama jalan, atau masukan fitur baru? Kami siap membantu setiap hari pukul 08.00 – 20.00 WIB."
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Email Resmi",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = supportEmail,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:$supportEmail")
                                putExtra(Intent.EXTRA_SUBJECT, "Masukan Aplikasi VeloWay")
                            }
                            try {
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                clipboard.setText(AnnotatedString(supportEmail))
                                statusMessage = "Aplikasi email tidak ditemukan — alamat disalin ke clipboard."
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Email,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Kirim Email")
                    }

                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(supportEmail))
                            statusMessage = "Alamat email disalin: $supportEmail"
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Salin email",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Salin")
                    }
                }

                if (statusMessage != null) {
                    Text(
                        text = statusMessage!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonMint
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoDetailCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
