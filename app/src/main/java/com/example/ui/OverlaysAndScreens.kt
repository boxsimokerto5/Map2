package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.HazardReportEntity
import com.example.data.local.RecentSearchEntity
import com.example.data.local.SavedPlaceEntity
import com.example.data.local.TripHistoryEntity
import com.example.map.AlongRouteCandidate
import com.example.map.AlongRouteCategory
import com.example.map.GeoMath
import com.example.map.HazardType
import com.example.map.HybridSearchResult
import com.example.map.LatLon
import com.example.map.PoiCategory
import com.example.map.SearchResultSource
import com.example.map.VehicleAvatar
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SearchDestinationOverlay(
    state: NavUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: () -> Unit,
    onCategorySelect: (String) -> Unit,
    onSelectHybridResult: (HybridSearchResult) -> Unit,
    onSelectSavedPlace: (SavedPlaceEntity) -> Unit,
    onToggleFavorite: (SavedPlaceEntity) -> Unit,
    onSaveHybridResult: (HybridSearchResult, String?) -> Unit,
    onAssignPlaceShortcut: (SavedPlaceEntity, String?) -> Unit,
    onDeleteCustomPlace: (String) -> Unit,
    onStartShortcutPicker: (String) -> Unit,
    onCancelShortcutPicker: () -> Unit,
    onCancelWaypointPicker: () -> Unit = {},
    onSelectRecentSearch: (RecentSearchEntity) -> Unit = {},
    onDeleteRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onToggleAlongRouteMode: (Boolean) -> Unit = {},
    onSelectAlongRouteCategory: (AlongRouteCategory) -> Unit = {},
    onSelectAlongRouteCandidate: (AlongRouteCandidate) -> Unit = {},
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val categories = listOf(
        "ALL" to "Semua",
        PoiCategory.HOME_WORK.name to "Rumah/Kantor",
        PoiCategory.FUEL.name to "SPBU",
        PoiCategory.MOSQUE.name to "Masjid",
        PoiCategory.FOOD.name to "Kuliner",
        PoiCategory.MALL.name to "Belanja",
        PoiCategory.STATION.name to "Stasiun",
        PoiCategory.LANDMARK.name to "Landmark",
        PoiCategory.HOSPITAL.name to "Rumah Sakit"
    )

    val currentHome = remember(state.savedPlaces, state.activePack.regionId) {
        state.savedPlaces.firstOrNull { it.shortcutTag == "RUMAH" && it.regionId == state.activePack.regionId }
            ?: state.savedPlaces.firstOrNull { it.shortcutTag == "RUMAH" }
    }
    val currentWork = remember(state.savedPlaces, state.activePack.regionId) {
        state.savedPlaces.firstOrNull { it.shortcutTag == "KANTOR" && it.regionId == state.activePack.regionId }
            ?: state.savedPlaces.firstOrNull { it.shortcutTag == "KANTOR" }
    }

    val filteredPlaces = remember(state.savedPlaces, state.searchQuery, state.selectedSearchCategory, state.activePack.regionId) {
        val q = state.searchQuery.trim().lowercase()
        state.savedPlaces
            .filter { place ->
                val matchesCat = when (state.selectedSearchCategory) {
                    "ALL" -> true
                    PoiCategory.HOME_WORK.name -> place.shortcutTag != null || place.category == PoiCategory.HOME_WORK.name
                    else -> place.category == state.selectedSearchCategory
                }
                val matchesQuery = q.isEmpty() ||
                    place.name.lowercase().contains(q) ||
                    place.address.lowercase().contains(q)
                matchesCat && matchesQuery
            }
            .sortedWith(
                compareByDescending<SavedPlaceEntity> { it.shortcutTag != null }
                    .thenByDescending { it.id.startsWith("custom_") }
                    .thenByDescending { it.regionId == state.activePack.regionId }
                    .thenByDescending { it.isFavorite }
                    .thenBy { it.name }
            )
    }

    val hybridResults = state.hybridSearchResults

    val filteredRecentSearches = remember(
        state.recentSearches,
        state.searchQuery,
        state.selectedSearchCategory,
        hybridResults
    ) {
        if (state.selectedSearchCategory != "ALL") {
            emptyList()
        } else {
            val q = state.searchQuery.trim().lowercase()
            state.recentSearches.filter { recent ->
                val matchesQuery = q.isEmpty() ||
                    recent.title.lowercase().contains(q) ||
                    recent.subtitle.lowercase().contains(q) ||
                    recent.queryText.lowercase().contains(q)
                val alreadyInHybrid = q.isNotEmpty() && hybridResults.any {
                    it.title.equals(recent.title, ignoreCase = true)
                }
                matchesQuery && !alreadyInHybrid
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("search_overlay_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 640.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("search_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali ke peta"
                    )
                }
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = "Cari Jl. Kenjeran No. 85, SPBU...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Hapus teks")
                                }
                            }
                            IconButton(
                                onClick = onVoiceSearchClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("search_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Pencarian suara",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_text_field")
                )
            }

            Spacer(Modifier.height(6.dp))

            // Hybrid Status Strip (Online Geocoding + Offline Index)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            if (state.isOnlineSearchAvailable) NeonMint else MaterialTheme.colorScheme.primary,
                            CircleShape
                        )
                )
                Text(
                    text = when {
                        state.isSearchingOnline -> "Mencari jalan & nomor alamat online..."
                        state.isOnlineSearchAvailable -> "Mode Hybrid: Pencarian Online + Peta Offline"
                        else -> "Mode Offline: Indeks jalan & POI tersimpan"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (state.isSearchingOnline) {
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(8.dp))

            // Active Shortcut Picker Banner OR Rumah/Kantor Quick Header Cards
            val pickingTag = state.pickingShortcutTag
            if (pickingTag != null) {
                val isHomePick = pickingTag == "RUMAH"
                val pickAccent = if (isHomePick) MaterialTheme.colorScheme.primary else NeonMint
                Surface(
                    color = pickAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, pickAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_picker_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isHomePick) Icons.Rounded.Home else Icons.Rounded.Work,
                            contentDescription = null,
                            tint = pickAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pilih Alamat ${if (isHomePick) "Rumah" else "Kantor"} Baru",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cari jalan/nomor di atas atau ketuk alamat tersimpan di bawah",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelShortcutPicker,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("cancel_shortcut_picker_button")
                        ) {
                            Text("Batal")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            } else if (state.isPickingWaypoint) {
                Surface(
                    color = AmberAlert.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, AmberAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("waypoint_picker_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddLocationAlt,
                            contentDescription = null,
                            tint = AmberAlert,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tambah Pemberhentian (Singgah ke-${state.waypoints.size + 1})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Cari alamat atau pilih tempat tersimpan untuk disinggahi sebelum tujuan akhir",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelWaypointPicker,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("cancel_waypoint_picker_button")
                        ) {
                            Text("Batal")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShortcutAddressHeaderCard(
                        icon = Icons.Rounded.Home,
                        title = "Rumah",
                        subtitle = currentHome?.name ?: "Belum diatur",
                        accent = MaterialTheme.colorScheme.primary,
                        cardTag = "search_home_card",
                        editTag = "edit_home_shortcut",
                        onCardClick = {
                            if (currentHome != null) onSelectSavedPlace(currentHome)
                            else onStartShortcutPicker("RUMAH")
                        },
                        onEditClick = { onStartShortcutPicker("RUMAH") },
                        modifier = Modifier.weight(1f)
                    )
                    ShortcutAddressHeaderCard(
                        icon = Icons.Rounded.Work,
                        title = "Kantor",
                        subtitle = currentWork?.name ?: "Belum diatur",
                        accent = NeonMint,
                        cardTag = "search_work_card",
                        editTag = "edit_work_shortcut",
                        onCardClick = {
                            if (currentWork != null) onSelectSavedPlace(currentWork)
                            else onStartShortcutPicker("KANTOR")
                        },
                        onEditClick = { onStartShortcutPicker("KANTOR") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(6.dp))
            }

            if (state.selectedRoute != null && state.pickingShortcutTag == null && !state.isPickingWaypoint) {
                Surface(
                    onClick = { onToggleAlongRouteMode(!state.isAlongRouteSearch) },
                    color = if (state.isAlongRouteSearch) {
                        NeonMint.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.isAlongRouteSearch) NeonMint else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("along_route_mode_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Route,
                            contentDescription = null,
                            tint = if (state.isAlongRouteSearch) NeonMint else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cari di Sepanjang Rute Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "SPBU, masjid, atau tempat makan terdekat searah ke ${state.selectedRoute?.destinationName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (state.isAlongRouteSearch) "Aktif" else "Buka",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (state.isAlongRouteSearch) NeonMint else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            if (state.isAlongRouteSearch && state.selectedRoute != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AlongRouteCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.alongRouteCategory == cat,
                            onClick = { onSelectAlongRouteCategory(cat) },
                            modifier = Modifier.testTag("along_route_cat_${cat.name.lowercase()}"),
                            label = {
                                Text(
                                    text = cat.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }

                if (state.isSearchingAlongRoute) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50)),
                        color = NeonMint
                    )
                }

                Spacer(Modifier.height(6.dp))

                if (state.alongRouteResults.isEmpty() && !state.isSearchingAlongRoute) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Route,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Belum ada tempat searah di koridor rute",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Coba pilih kategori Semua atau cari alamat lain di atas.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    val unit = state.preferences.distanceUnit
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(top = 2.dp, bottom = 14.dp)
                    ) {
                        items(state.alongRouteResults, key = { it.id }) { candidate ->
                            val catAccent = when (candidate.category) {
                                PoiCategory.FUEL -> AmberAlert
                                PoiCategory.MOSQUE -> Color(0xFF14B8A6)
                                PoiCategory.FOOD -> Color(0xFFFB7185)
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                onClick = { onSelectAlongRouteCandidate(candidate) },
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, catAccent.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("along_route_item_${candidate.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(catAccent.copy(alpha = 0.16f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = categoryIcon(candidate.category.name),
                                            contentDescription = candidate.category.label,
                                            tint = catAccent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = candidate.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = (if (candidate.isOnline) NeonMint else catAccent).copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = if (candidate.isOnline) "ONLINE" else candidate.category.label.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    color = if (candidate.isOnline) NeonMint else catAccent,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = candidate.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val aheadText = if (candidate.aheadDistanceMeters <= 80.0) {
                                            "Tepat di jalur"
                                        } else {
                                            "${formatDistanceMeters(candidate.aheadDistanceMeters, unit)} di depan"
                                        }
                                        val detourText = if (candidate.detourMeters <= 60.0) {
                                            "searah langsung"
                                        } else {
                                            "belok +${formatDistanceMeters(candidate.detourMeters, unit)}"
                                        }
                                        Text(
                                            text = "$aheadText • $detourText",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = catAccent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Surface(
                                        color = NeonMint.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, NeonMint.copy(alpha = 0.65f))
                                    ) {
                                        Text(
                                            text = "Singgah",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = NeonMint,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { (key, label) ->
                    FilterChip(
                        selected = state.selectedSearchCategory == key,
                        onClick = { onCategorySelect(key) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            if (filteredPlaces.isEmpty() &&
                hybridResults.isEmpty() &&
                filteredRecentSearches.isEmpty() &&
                !state.isSearchingOnline
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Alamat atau lokasi tidak ditemukan",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Coba format jalan & kota, misal: Jl. Kenjeran No. 85 Surabaya.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(top = 2.dp, bottom = 12.dp)
                ) {
                    if (filteredRecentSearches.isNotEmpty()) {
                        item(key = "header_recent_searches") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = PoliceBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Pencarian Terakhir",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PoliceBlue
                                    )
                                }
                                if (state.searchQuery.isBlank()) {
                                    Surface(
                                        onClick = onClearRecentSearches,
                                        color = Color.Transparent,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.testTag("clear_recent_searches_button")
                                    ) {
                                        Text(
                                            text = "Hapus Semua",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        items(filteredRecentSearches, key = { "recent_${it.id}" }) { recent ->
                            val distM = GeoMath.haversineMeters(
                                state.vehiclePosition,
                                LatLon(recent.lat, recent.lon)
                            )
                            val unit = state.preferences.distanceUnit
                            val subInfo = when {
                                state.pickingShortcutTag != null -> {
                                    val tagLabel = if (state.pickingShortcutTag == "RUMAH") "Rumah" else "Kantor"
                                    "${formatDistanceMeters(distM, unit)} • Jadikan alamat $tagLabel"
                                }
                                state.isPickingWaypoint -> "${formatDistanceMeters(distM, unit)} • Tambah singgah"
                                else -> "${formatDistanceMeters(distM, unit)} • Ketuk untuk pilih ulang"
                            }

                            Surface(
                                onClick = { onSelectRecentSearch(recent) },
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, PoliceBlue.copy(alpha = 0.34f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recent_search_${recent.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        start = 10.dp,
                                        end = 2.dp,
                                        top = 7.dp,
                                        bottom = 7.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(PoliceBlue.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = "Pencarian terakhir ${recent.title}",
                                            tint = PoliceBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Text(
                                            text = recent.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = recent.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = subInfo,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PoliceBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteRecentSearch(recent.id) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("delete_recent_${recent.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus ${recent.title} dari riwayat",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hybridResults.isNotEmpty()) {
                        item(key = "header_hybrid") {
                            Text(
                                text = "Hasil Nama Jalan & Alamat",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        items(hybridResults, key = { it.id }) { hit ->
                            val distM = GeoMath.haversineMeters(
                                state.vehiclePosition,
                                LatLon(hit.lat, hit.lon)
                            )
                            val isOnline = hit.source == SearchResultSource.ONLINE_ADDRESS
                            val badgeColor = if (isOnline) NeonMint else MaterialTheme.colorScheme.primary

                            val customPlaceId = "custom_${hit.id}"
                            val existingSaved = state.savedPlaces.firstOrNull { it.id == customPlaceId }
                            val isSaved = existingSaved != null
                            val isHome = existingSaved?.shortcutTag == "RUMAH"
                            val isWork = existingSaved?.shortcutTag == "KANTOR"
                            val unit = state.preferences.distanceUnit
                            val actionLine = when {
                                state.pickingShortcutTag != null -> {
                                    val tagLabel = if (state.pickingShortcutTag == "RUMAH") "Rumah" else "Kantor"
                                    "${formatDistanceMeters(distM, unit)} • Jadikan alamat $tagLabel"
                                }
                                state.isPickingWaypoint -> "${formatDistanceMeters(distM, unit)} • Tambah singgah"
                                isOnline -> "${formatDistanceMeters(distM, unit)} • Rute OpenStreetMap"
                                else -> "${formatDistanceMeters(distM, unit)} • Rute peta lokal"
                            }

                            var menuExpanded by remember(hit.id) { mutableStateOf(false) }

                            Surface(
                                onClick = { onSelectHybridResult(hit) },
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hybrid_result_${hit.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        start = 10.dp,
                                        end = if (state.pickingShortcutTag == null && !state.isPickingWaypoint) 2.dp else 10.dp,
                                        top = 8.dp,
                                        bottom = 8.dp
                                    ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(badgeColor.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Place,
                                            contentDescription = hit.title,
                                            tint = badgeColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = hit.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = badgeColor.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = if (isOnline) "ONLINE" else "OFFLINE",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.5.sp,
                                                    color = badgeColor,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                            if (isSaved) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Bookmark,
                                                    contentDescription = "Tersimpan",
                                                    tint = AmberAlert,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = hit.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = actionLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (state.pickingShortcutTag == null && !state.isPickingWaypoint) {
                                        Box {
                                            IconButton(
                                                onClick = { menuExpanded = true },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("hybrid_more_${hit.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.MoreVert,
                                                    contentDescription = "Opsi alamat ${hit.title}",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuExpanded,
                                                onDismissRequest = { menuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text(if (isSaved) "Tersimpan di Favorit" else "Simpan ke Favorit") },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                            contentDescription = null,
                                                            tint = AmberAlert
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("save_hybrid_${hit.id}"),
                                                    onClick = {
                                                        menuExpanded = false
                                                        onSaveHybridResult(hit, null)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(if (isHome) "Alamat Rumah ✓" else "Set Alamat Rumah") },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Home,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("set_home_hybrid_${hit.id}"),
                                                    onClick = {
                                                        menuExpanded = false
                                                        onSaveHybridResult(hit, "RUMAH")
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(if (isWork) "Alamat Kantor ✓" else "Set Alamat Kantor") },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Work,
                                                            contentDescription = null,
                                                            tint = NeonMint
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("set_work_hybrid_${hit.id}"),
                                                    onClick = {
                                                        menuExpanded = false
                                                        onSaveHybridResult(hit, "KANTOR")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredPlaces.isNotEmpty() && (hybridResults.isNotEmpty() || filteredRecentSearches.isNotEmpty())) {
                        item(key = "header_saved") {
                            Text(
                                text = "Alamat Tersimpan & POI Offline",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                            )
                        }
                    }

                    items(filteredPlaces, key = { it.id }) { place ->
                        val distM = GeoMath.haversineMeters(
                            state.vehiclePosition,
                            LatLon(place.lat, place.lon)
                        )
                        val isSameRegion = place.regionId == state.activePack.regionId
                        val isCustom = place.id.startsWith("custom_")
                        val isHome = place.shortcutTag == "RUMAH"
                        val isWork = place.shortcutTag == "KANTOR"
                        val unit = state.preferences.distanceUnit
                        val accentColor = when {
                            isHome -> MaterialTheme.colorScheme.primary
                            isWork -> NeonMint
                            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        }
                        val statusText = when {
                            state.pickingShortcutTag != null -> {
                                val tagLabel = if (state.pickingShortcutTag == "RUMAH") "Rumah" else "Kantor"
                                "${formatDistanceMeters(distM, unit)} • Jadikan alamat $tagLabel"
                            }
                            state.isPickingWaypoint -> "${formatDistanceMeters(distM, unit)} • Tambah singgah"
                            isSameRegion -> "${formatDistanceMeters(distM, unit)} • Offline Siap"
                            else -> "${formatDistanceMeters(distM, unit)} • Luar Kota"
                        }

                        var placeMenuExpanded by remember(place.id) { mutableStateOf(false) }

                        Surface(
                            onClick = { onSelectSavedPlace(place) },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isHome || isWork) accentColor.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_result_${place.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 10.dp,
                                    end = if (state.pickingShortcutTag == null && !state.isPickingWaypoint) 2.dp else 10.dp,
                                    top = 8.dp,
                                    bottom = 8.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(
                                            (if (isWork) NeonMint else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isHome -> Icons.Rounded.Home
                                            isWork -> Icons.Rounded.Work
                                            else -> categoryIcon(place.category)
                                        },
                                        contentDescription = place.category,
                                        tint = if (isWork) NeonMint else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = place.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        place.shortcutTag?.let { tag ->
                                            val tagColor = if (tag == "RUMAH") MaterialTheme.colorScheme.primary else NeonMint
                                            Surface(
                                                color = tagColor.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.5.sp,
                                                    color = tagColor,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        if (isCustom && place.shortcutTag == null) {
                                            Surface(
                                                color = AmberAlert.copy(alpha = 0.18f),
                                                shape = RoundedCornerShape(5.dp)
                                            ) {
                                                Text(
                                                    text = "TERSIMPAN",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.5.sp,
                                                    color = AmberAlert,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = place.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (state.pickingShortcutTag == null && !state.isPickingWaypoint) {
                                    Box {
                                        IconButton(
                                            onClick = { placeMenuExpanded = true },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("saved_more_${place.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.MoreVert,
                                                contentDescription = "Opsi tempat ${place.name}",
                                                tint = if (place.isFavorite) AmberAlert else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = placeMenuExpanded,
                                            onDismissRequest = { placeMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(if (place.isFavorite) "Hapus dari Favorit" else "Simpan ke Favorit") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = if (place.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                                        contentDescription = null,
                                                        tint = AmberAlert
                                                    )
                                                },
                                                onClick = {
                                                    placeMenuExpanded = false
                                                    onToggleFavorite(place)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (isHome) "Hapus Pintasan Rumah" else "Set Alamat Rumah") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Home,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                },
                                                modifier = Modifier.testTag("assign_home_${place.id}"),
                                                onClick = {
                                                    placeMenuExpanded = false
                                                    onAssignPlaceShortcut(place, if (isHome) null else "RUMAH")
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (isWork) "Hapus Pintasan Kantor" else "Set Alamat Kantor") },
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Work,
                                                        contentDescription = null,
                                                        tint = NeonMint
                                                    )
                                                },
                                                modifier = Modifier.testTag("assign_work_${place.id}"),
                                                onClick = {
                                                    placeMenuExpanded = false
                                                    onAssignPlaceShortcut(place, if (isWork) null else "KANTOR")
                                                }
                                            )
                                            if (isCustom) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "Hapus Alamat",
                                                            color = HazardRed
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = HazardRed
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("delete_custom_${place.id}"),
                                                    onClick = {
                                                        placeMenuExpanded = false
                                                        onDeleteCustomPlace(place.id)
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
            }
        }
    }
}

@Composable
private fun ShortcutAddressHeaderCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    cardTag: String,
    editTag: String,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onCardClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(cardTag)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(accent.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onEditClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(editTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Ubah $title",
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
fun ReportHazardSheetOverlay(
    currentRoadName: String,
    onSelectHazard: (HazardType) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .testTag("report_hazard_sheet")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Laporkan Kondisi Jalan",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Lokasi: $currentRoadName (disimpan offline)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup laporan")
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(225.dp)
                ) {
                    items(HazardType.entries) { type ->
                        val color = hazardAccentColor(type)
                        Surface(
                            onClick = { onSelectHazard(type) },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .height(104.dp)
                                .testTag("hazard_option_${type.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(color, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = hazardIcon(type),
                                        contentDescription = type.label,
                                        tint = Color.White,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TripAndHazardHistoryScreen(
    trips: List<TripHistoryEntity>,
    hazards: List<HazardReportEntity>,
    distanceUnit: com.example.data.local.DistanceUnit = com.example.data.local.DistanceUnit.KM,
    onClearTrips: () -> Unit,
    onUpvoteHazard: (String) -> Unit,
    onDeleteHazard: (String) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var selectedTab by remember { mutableIntStateOf(0) }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("history_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_back")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                    Text("Catatan & Laporan Offline", style = MaterialTheme.typography.titleLarge)
                }
                if (selectedTab == 0 && trips.isNotEmpty()) {
                    IconButton(onClick = onClearTrips, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Bersihkan riwayat")
                    }
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Perjalanan (${trips.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Laporan Jalan (${hazards.size})") }
                )
            }

            Spacer(Modifier.height(12.dp))

            if (selectedTab == 0) {
                if (trips.isEmpty()) {
                    EmptyTabState(
                        icon = Icons.Rounded.History,
                        title = "Belum ada riwayat perjalanan",
                        subtitle = "Selesaikan navigasi atau mode simulasi untuk mencatat statistik perjalanan secara offline."
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(trips, key = { it.id }) { trip ->
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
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
                                            imageVector = Icons.Rounded.Navigation,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(trip.destinationName, style = MaterialTheme.typography.titleMedium)
                                        val displayAvgSpeed = formatSpeedValue(trip.avgSpeedKmh, distanceUnit)
                                        Text(
                                            text = "${formatDistanceMeters(trip.distanceMeters, distanceUnit)} • ${formatDurationSeconds(trip.durationSeconds)} • Rata-rata $displayAvgSpeed ${distanceUnit.speedUnitLabel}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formatTimestamp(trip.completedAt) + if (trip.wasSimulated) " • Simulasi" else " • GPS",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (hazards.isEmpty()) {
                    EmptyTabState(
                        icon = Icons.Rounded.Warning,
                        title = "Belum ada laporan jalan",
                        subtitle = "Gunakan tombol lapor berwarna oranye di peta untuk menandai kemacetan atau hambatan."
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(hazards, key = { it.id }) { hazard ->
                            val type = HazardType.entries.firstOrNull { it.name == hazard.type } ?: HazardType.TRAFFIC
                            val color = hazardAccentColor(type)
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .background(color, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = hazardIcon(type),
                                            contentDescription = type.label,
                                            tint = Color.White
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(hazard.title, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${hazard.roadName} • ${hazard.upvotes} konfirmasi",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { onUpvoteHazard(hazard.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ThumbUp,
                                            contentDescription = "Konfirmasi laporan",
                                            tint = color
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteHazard(hazard.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Hapus laporan",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
}

@Composable
private fun EmptyTabState(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun hazardIcon(type: HazardType): ImageVector = when (type) {
    HazardType.TRAFFIC -> Icons.Rounded.Traffic
    HazardType.POLICE -> Icons.Rounded.LocalPolice
    HazardType.ACCIDENT -> Icons.Rounded.ReportProblem
    HazardType.ROADWORK -> Icons.Rounded.Construction
    HazardType.POTHOLE -> Icons.Rounded.Warning
    HazardType.CAMERA -> Icons.Rounded.CameraAlt
}

private fun categoryIcon(category: String): ImageVector = when (category) {
    PoiCategory.FUEL.name -> Icons.Rounded.LocalGasStation
    PoiCategory.MALL.name -> Icons.Rounded.ShoppingBag
    PoiCategory.STATION.name -> Icons.Rounded.Train
    PoiCategory.HOSPITAL.name -> Icons.Rounded.LocalHospital
    PoiCategory.PARKING.name -> Icons.Rounded.LocalParking
    PoiCategory.FOOD.name -> Icons.Rounded.Restaurant
    PoiCategory.MOSQUE.name -> Icons.Rounded.Mosque
    else -> Icons.Rounded.Place
}

private fun formatTimestamp(ms: Long): String {
    return SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(ms))
}

@Composable
fun VehiclePickerSheetOverlay(
    selectedAvatar: VehicleAvatar,
    onSelectAvatar: (VehicleAvatar) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .clickable(enabled = false) {}
                .navigationBarsPadding()
                .testTag("vehicle_picker_sheet")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Pilih Penanda 3D di Peta",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Tampilan 3D otomatis menyesuaikan profil rute",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup pilihan kendaraan")
                    }
                }

                VehicleAvatar.entries.forEach { avatar ->
                    val isSelected = avatar == selectedAvatar
                    val accent = vehicleAvatarTint(avatar)
                    Surface(
                        onClick = { onSelectAvatar(avatar) },
                        color = if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.5.dp,
                            if (isSelected) accent else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vehicle_option_${avatar.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.copy(alpha = 0.16f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val context = LocalContext.current
                                val previewBitmap = remember(avatar) {
                                    createVehicleBitmap(context, avatar).asImageBitmap()
                                }
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = avatar.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(44.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = avatar.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = avatar.routeNote,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Aktif",
                                    tint = accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
