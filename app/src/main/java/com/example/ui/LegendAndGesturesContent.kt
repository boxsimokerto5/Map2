package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Pinch
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DistanceUnit
import com.example.map.HazardType
import com.example.map.RoadClass
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.HazardRed
import com.example.ui.theme.NeonMint
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.RoadworkOrange
import com.example.ui.theme.VeloWayTheme

private enum class LegendFilter(val label: String, val testTag: String) {
    ALL("Semua", "legend_tab_all"),
    GESTURES("Gestur", "legend_tab_gestures"),
    ROADS("Jalan & Rute", "legend_tab_roads"),
    SYMBOLS("Hambatan & Pin", "legend_tab_symbols")
}

@Composable
fun LegendAndGesturesContent(
    distanceUnit: DistanceUnit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf(LegendFilter.ALL) }
    val palette = VeloWayTheme.mapPalette

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("legend_gestures_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Category Filter Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LegendFilter.entries.forEach { tab ->
                val selected = activeFilter == tab
                Surface(
                    onClick = { activeFilter = tab },
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(tab.testTag)
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // SECTION 1: PANDUAN GESTUR PETA
        if (activeFilter == LegendFilter.ALL || activeFilter == LegendFilter.GESTURES) {
            LegendSectionTitle(title = "PANDUAN GESTUR PETA 3D")

            GestureGuideCard(
                icon = Icons.Rounded.RotateRight,
                accent = MaterialTheme.colorScheme.primary,
                title = "Putar 2 Jari",
                badge = "Rotasi 360°",
                description = "Letakkan dua jari lalu putar searah atau berlawanan jarum jam untuk melihat arah jalan dari sudut mana pun."
            )

            GestureGuideCard(
                icon = Icons.Rounded.Explore,
                accent = HazardRed,
                title = "Ketuk Ikon Kompas",
                badge = "Reset Utara",
                description = "Ketuk kompas di pojok kanan atas untuk mengembalikan peta lurus ke Utara (0°). Jarum merah selalu menunjuk Utara."
            )

            GestureGuideCard(
                icon = Icons.Rounded.PushPin,
                accent = HazardRed,
                title = "Tekan-Tahan di Peta",
                badge = "Jatuhkan Pin",
                description = "Tekan-tahan titik jalan mana saja untuk menjatuhkan pin tujuan langsung tanpa harus mengetik pencarian."
            )

            GestureGuideCard(
                icon = Icons.Rounded.Pinch,
                accent = NeonMint,
                title = "Cubit 2 Jari & Geser 1 Jari",
                badge = "Zoom & Jelajah",
                description = "Geser satu jari untuk menjelajahi peta atau cubit untuk zoom. Saat navigasi aktif, ketuk tombol Fokus atau pill Auto-Zoom untuk kembali mengikuti kendaraan."
            )

            GestureGuideCard(
                icon = Icons.Rounded.TouchApp,
                accent = AmberAlert,
                title = "Ketuk Pin POI atau Hambatan",
                badge = "Info Cepat",
                description = "Ketuk titik POI untuk pratinjau lokasi (Simpan / Singgah / Rute), atau ketuk pin hambatan untuk mengonfirmasi laporan warga."
            )

            GestureGuideCard(
                icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                accent = PoliceBlue,
                title = "Ketuk Banner Belokan Atas",
                badge = "Daftar Langkah",
                description = "Saat pratinjau rute atau navigasi berjalan, ketuk banner instruksi atas untuk membuka daftar lengkap seluruh belokan."
            )
        }

        // SECTION 2: WARNA JALAN, RUTE & AREA PETA
        if (activeFilter == LegendFilter.ALL || activeFilter == LegendFilter.ROADS) {
            LegendSectionTitle(title = "WARNA JALAN, RUTE & AREA")

            val highwayLimit = formatSpeedValue(RoadClass.HIGHWAY.defaultSpeedLimitKmh, distanceUnit)
            val arterialLimit = formatSpeedValue(RoadClass.ARTERIAL.defaultSpeedLimitKmh, distanceUnit)
            val localLimit = formatSpeedValue(RoadClass.LOCAL.defaultSpeedLimitKmh, distanceUnit)
            val alleyLimit = formatSpeedValue(RoadClass.ALLEY.defaultSpeedLimitKmh, distanceUnit)
            val speedUnit = distanceUnit.speedUnitLabel

            RoadLegendCard(
                title = "Jalan Tol / Bebas Hambatan",
                subtitle = "Batas umum $highwayLimit $speedUnit • Bus, Mobil, & Motor",
                casingColor = palette.roadHighwayCasing,
                fillColor = palette.roadHighwayFill,
                stripeColor = palette.roadLaneStripe,
                showDashedStripe = true,
                strokeHeightRatio = 0.62f
            )

            RoadLegendCard(
                title = "Jalan Arteri / Protokol",
                subtitle = "Batas umum $arterialLimit $speedUnit • Bus, Mobil, & Motor",
                casingColor = palette.roadArterialCasing,
                fillColor = palette.roadArterialFill,
                stripeColor = palette.roadLaneStripe,
                showDashedStripe = true,
                strokeHeightRatio = 0.48f
            )

            RoadLegendCard(
                title = "Jalan Lokal / Kota",
                subtitle = "Batas umum $localLimit $speedUnit • Mobil & Motor (Bus dihindari)",
                casingColor = palette.roadLocalCasing,
                fillColor = palette.roadLocalFill,
                stripeColor = Color.Transparent,
                showDashedStripe = false,
                strokeHeightRatio = 0.36f
            )

            RoadLegendCard(
                title = "Gang Sempit Khusus Motor",
                subtitle = "Batas umum $alleyLimit $speedUnit • Hanya 2-roda (Motor)",
                casingColor = palette.roadAlleyCasing,
                fillColor = palette.roadAlleyFill,
                stripeColor = Color.Transparent,
                showDashedStripe = false,
                strokeHeightRatio = 0.24f
            )

            RouteAndLandLegendCard(
                title = "Rute Utama Aktif",
                subtitle = "Garis oranye bercahaya dengan panah penunjuk arah perjalanan",
                swatchType = LegendSwatchType.ACTIVE_ROUTE
            )

            RouteAndLandLegendCard(
                title = "Rute Alternatif",
                subtitle = "Garis redup di samping rute utama — ketuk kartu opsi untuk beralih",
                swatchType = LegendSwatchType.ALT_ROUTE
            )

            RouteAndLandLegendCard(
                title = "Taman Hijau & Perairan",
                subtitle = "Ruang terbuka hijau kota serta sungai / kanal penanda orientasi",
                swatchType = LegendSwatchType.PARK_WATER
            )
        }

        // SECTION 3: HAMBATAN JALAN & SIMBOL PIN
        if (activeFilter == LegendFilter.ALL || activeFilter == LegendFilter.SYMBOLS) {
            LegendSectionTitle(title = "SIMBOL HAMBATAN KOMUNITAS")

            HazardLegendRow(
                type = HazardType.TRAFFIC,
                glyph = "!",
                accent = AmberAlert,
                description = "Kepadatan atau antrean lalu lintas di ruas jalan"
            )
            HazardLegendRow(
                type = HazardType.POLICE,
                glyph = "P",
                accent = PoliceBlue,
                description = "Patroli, pengaturan lalu lintas, atau pos polisi"
            )
            HazardLegendRow(
                type = HazardType.ACCIDENT,
                glyph = "X",
                accent = HazardRed,
                description = "Insiden kecelakaan yang berpotensi menghambat laju"
            )
            HazardLegendRow(
                type = HazardType.ROADWORK,
                glyph = "!",
                accent = RoadworkOrange,
                description = "Perbaikan aspal, galian, atau penyempitan lajur"
            )
            HazardLegendRow(
                type = HazardType.POTHOLE,
                glyph = "!",
                accent = Color(0xFFFB7185),
                description = "Permukaan jalan rusak atau berlubang"
            )
            HazardLegendRow(
                type = HazardType.CAMERA,
                glyph = "C",
                accent = Color(0xFF06B6D4),
                description = "Zona pengawasan kamera tilang elektronik (ETLE)"
            )

            LegendSectionTitle(title = "PENANDA TUJUAN, SINGGAH & POI")

            PinLegendRow(
                pinColor = NeonMint,
                badgeText = null,
                title = "Pin Tujuan Utama",
                subtitle = "Titik akhir rute navigasi Anda"
            )
            PinLegendRow(
                pinColor = AmberAlert,
                badgeText = "1",
                title = "Pin Titik Singgah (Multi-Stop)",
                subtitle = "Pemberhentian bernomor urut (1–3) sebelum tujuan akhir"
            )
            PinLegendRow(
                pinColor = HazardRed,
                badgeText = null,
                title = "Pin Jatuhkan (Long-Press)",
                subtitle = "Koordinat pilihan manual hasil tekan-tahan di peta"
            )

            PoiDotsLegendCard()
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LegendSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun GestureGuideCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    badge: String,
    description: String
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
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = CircleShape,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        color = accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoadLegendCard(
    title: String,
    subtitle: String,
    casingColor: Color,
    fillColor: Color,
    stripeColor: Color,
    showDashedStripe: Boolean,
    strokeHeightRatio: Float
) {
    Surface(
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
            Surface(
                color = VeloWayTheme.mapPalette.ground,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.size(width = 62.dp, height = 38.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val casingW = (size.height * strokeHeightRatio).coerceAtLeast(8f)
                    val fillW = (casingW - 4.5f).coerceAtLeast(5f)
                    drawLine(
                        color = casingColor,
                        start = Offset(8f, cy),
                        end = Offset(size.width - 8f, cy),
                        strokeWidth = casingW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = fillColor,
                        start = Offset(8f, cy),
                        end = Offset(size.width - 8f, cy),
                        strokeWidth = fillW,
                        cap = StrokeCap.Round
                    )
                    if (showDashedStripe) {
                        var x = 12f
                        while (x + 10f < size.width - 10f) {
                            drawLine(
                                color = stripeColor.copy(alpha = 0.75f),
                                start = Offset(x, cy),
                                end = Offset(x + 10f, cy),
                                strokeWidth = 2f,
                                cap = StrokeCap.Round
                            )
                            x += 18f
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private enum class LegendSwatchType {
    ACTIVE_ROUTE,
    ALT_ROUTE,
    PARK_WATER
}

@Composable
private fun RouteAndLandLegendCard(
    title: String,
    subtitle: String,
    swatchType: LegendSwatchType
) {
    val palette = VeloWayTheme.mapPalette
    Surface(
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
            Surface(
                color = palette.ground,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.size(width = 62.dp, height = 38.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    when (swatchType) {
                        LegendSwatchType.ACTIVE_ROUTE -> {
                            drawLine(
                                color = palette.routeGlow,
                                start = Offset(8f, cy),
                                end = Offset(size.width - 8f, cy),
                                strokeWidth = 20f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = palette.routePrimary,
                                start = Offset(8f, cy),
                                end = Offset(size.width - 8f, cy),
                                strokeWidth = 11f,
                                cap = StrokeCap.Round
                            )
                            val cx = size.width / 2f
                            val chevron = Path().apply {
                                moveTo(cx - 4f, cy - 4f)
                                lineTo(cx + 4f, cy)
                                lineTo(cx - 4f, cy + 4f)
                            }
                            drawPath(
                                path = chevron,
                                color = palette.routeChevron,
                                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                            )
                        }
                        LegendSwatchType.ALT_ROUTE -> {
                            drawLine(
                                color = palette.routeAlternate.copy(alpha = 0.78f),
                                start = Offset(8f, cy),
                                end = Offset(size.width - 8f, cy),
                                strokeWidth = 9f,
                                cap = StrokeCap.Round
                            )
                        }
                        LegendSwatchType.PARK_WATER -> {
                            drawCircle(
                                color = palette.parkFill,
                                radius = 12f,
                                center = Offset(size.width * 0.34f, cy)
                            )
                            drawCircle(
                                color = palette.parkBorder,
                                radius = 12f,
                                center = Offset(size.width * 0.34f, cy),
                                style = Stroke(width = 2f)
                            )
                            drawCircle(
                                color = palette.waterFill,
                                radius = 12f,
                                center = Offset(size.width * 0.66f, cy)
                            )
                            drawCircle(
                                color = palette.waterHighlight,
                                radius = 12f,
                                center = Offset(size.width * 0.66f, cy),
                                style = Stroke(width = 2f)
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HazardLegendRow(
    type: HazardType,
    glyph: String,
    accent: Color,
    description: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Exact pin badge look from MapCanvas3D
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color.White,
                    shape = CircleShape,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            color = accent,
                            shape = CircleShape,
                            modifier = Modifier.size(27.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = glyph,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = type.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PinLegendRow(
    pinColor: Color,
    badgeText: String?,
    title: String,
    subtitle: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = Color.White,
                    shape = CircleShape,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Surface(
                            color = pinColor,
                            shape = CircleShape,
                            modifier = Modifier.size(25.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (badgeText != null) {
                                    Text(
                                        text = badgeText,
                                        color = Color.Black,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(Color.White, CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PoiDotsLegendCard() {
    val poiEntries = listOf(
        "SPBU" to AmberAlert,
        "Rumah Sakit" to HazardRed,
        "Belanja / Mall" to Color(0xFFA855F7),
        "Stasiun" to PoliceBlue,
        "Landmark / Parkir / Kuliner" to NeonMint
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Warna Titik Lokasi (POI)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            poiEntries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (label, color) ->
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = Color.White,
                                shape = CircleShape,
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(20.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .background(color, CircleShape)
                                    )
                                }
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
