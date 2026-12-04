package com.example.map

import com.example.data.local.HazardReportEntity
import com.example.data.local.OfflineRegionEntity
import com.example.data.local.SavedPlaceEntity

object OfflineCityPackCatalog {

    private val surabayaPack by lazy { buildSurabayaPack() }
    private val jakartaPack by lazy { buildJakartaPack() }
    private val bandungPack by lazy { buildBandungPack() }
    private val semarangPack by lazy { buildSemarangPack() }
    private val yogyakartaPack by lazy { buildYogyakartaPack() }
    private val malangPack by lazy { buildMalangPack() }
    private val baliPack by lazy { buildBaliPack() }
    private val medanPack by lazy { buildMedanPack() }
    private val palembangPack by lazy { buildPalembangPack() }
    private val makassarPack by lazy { buildMakassarPack() }
    private val balikpapanPack by lazy { buildBalikpapanPack() }
    private val jayapuraPack by lazy { buildJayapuraPack() }

    val allPacks: List<OfflineCityVectorPack> by lazy {
        listOf(
            surabayaPack,
            jakartaPack,
            bandungPack,
            semarangPack,
            yogyakartaPack,
            malangPack,
            baliPack,
            medanPack,
            palembangPack,
            makassarPack,
            balikpapanPack,
            jayapuraPack
        )
    }

    fun getPack(regionId: String): OfflineCityVectorPack =
        allPacks.firstOrNull { it.regionId == regionId } ?: surabayaPack

    fun findNearestPack(lat: Double, lon: Double, maxDistanceMeters: Double = 35000.0): OfflineCityVectorPack? {
        val target = LatLon(lat, lon)
        return allPacks
            .map { it to GeoMath.haversineMeters(target, it.center) }
            .filter { it.second <= maxDistanceMeters }
            .minByOrNull { it.second }
            ?.first
    }

    fun initialOfflineRegions(): List<OfflineRegionEntity> = allPacks.mapIndexed { idx, pack ->
        OfflineRegionEntity(
            regionId = pack.regionId,
            name = pack.name,
            subtitle = pack.subtitle,
            centerLat = pack.center.lat,
            centerLon = pack.center.lon,
            sizeMb = pack.sizeMb,
            roadCount = pack.edges.size,
            poiCount = pack.pois.size,
            isDownloaded = true, // Seluruh wilayah kota Indonesia langsung terpasang offline
            isActive = idx == 0
        )
    }

    fun initialSavedPlaces(): List<SavedPlaceEntity> = allPacks.flatMap { pack ->
        pack.pois.mapIndexed { idx, poi ->
            val shortcut = when {
                pack.regionId == "surabaya_center" && poi.id == "sby_tp" -> "KANTOR"
                pack.regionId == "surabaya_center" && poi.id == "sby_bungkul" -> "RUMAH"
                pack.regionId == "jakarta_cbd" && poi.id == "jkt_astra" -> "KANTOR"
                pack.regionId == "jakarta_cbd" && poi.id == "jkt_suropati" -> "RUMAH"
                else -> null
            }
            SavedPlaceEntity(
                id = poi.id,
                name = poi.name,
                category = poi.category.name,
                address = poi.address,
                lat = poi.lat,
                lon = poi.lon,
                regionId = pack.regionId,
                isFavorite = idx == 0 || shortcut != null,
                shortcutTag = shortcut
            )
        }
    }

    fun initialHazards(): List<HazardReportEntity> = listOf(
        HazardReportEntity(
            id = "hz_sby_1",
            type = HazardType.TRAFFIC.name,
            title = "Kepadatan Lalu Lintas",
            roadName = "Jl. Basuki Rahmat",
            lat = -7.2662,
            lon = 112.7412,
            regionId = "surabaya_center",
            upvotes = 14,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_sby_2",
            type = HazardType.CAMERA.name,
            title = "Kamera ETLE Aktif",
            roadName = "Jl. Tunjungan",
            lat = -7.2588,
            lon = 112.7385,
            regionId = "surabaya_center",
            upvotes = 23,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_jkt_1",
            type = HazardType.TRAFFIC.name,
            title = "Antrean Bundaran HI",
            roadName = "Jl. M.H. Thamrin",
            lat = -6.1950,
            lon = 106.8230,
            regionId = "jakarta_cbd",
            upvotes = 31,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_bdg_1",
            type = HazardType.ROADWORK.name,
            title = "Perbaikan Trotoar & Drainase",
            roadName = "Jl. Braga",
            lat = -6.9175,
            lon = 107.6095,
            regionId = "bandung_dago",
            upvotes = 9,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_smg_1",
            type = HazardType.TRAFFIC.name,
            title = "Padat Jam Pulang Kerja",
            roadName = "Jl. Pandanaran",
            lat = -6.9885,
            lon = 110.4180,
            regionId = "semarang_kota",
            upvotes = 11,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_jog_1",
            type = HazardType.CAMERA.name,
            title = "Kamera ETLE Tugu",
            roadName = "Jl. Margo Utomo",
            lat = -7.7845,
            lon = 110.3670,
            regionId = "yogyakarta_kota",
            upvotes = 18,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_dps_1",
            type = HazardType.TRAFFIC.name,
            title = "Antrean Simpang Dewa Ruci",
            roadName = "Jl. Bypass Ngurah Rai",
            lat = -8.7220,
            lon = 115.1835,
            regionId = "bali_denpasar",
            upvotes = 16,
            isUserCreated = false
        ),
        HazardReportEntity(
            id = "hz_mdn_1",
            type = HazardType.POLICE.name,
            title = "Pengaturan Lalu Lintas",
            roadName = "Jl. Balai Kota",
            lat = 3.5910,
            lon = 98.6775,
            regionId = "medan_kota",
            upvotes = 8,
            isUserCreated = false
        )
    )

    fun buildProceduralPackAround(lat: Double, lon: Double): OfflineCityVectorPack {
        val nodes = mutableListOf<MapNode>()
        val edges = mutableListOf<MapEdge>()
        val buildings = mutableListOf<BuildingFootprint3D>()
        val parks = mutableListOf<LandZone>()
        val pois = mutableListOf<OfflinePoi>()

        val cols = 5
        val rows = 5
        val spacingM = 280.0
        val nsNames = listOf("Jl. Merdeka Barat", "Jl. Sudirman Utama", "Jl. Ahmad Yani", "Jl. Diponegoro", "Jl. Lingkar Timur")
        val ewNames = listOf("Jl. Pemuda Selatan", "Jl. Gatot Subroto", "Jl. Proklamasi", "Jl. Veteran", "Jl. Boulevard Utara")

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val east = (c - 2) * spacingM
                val north = (r - 2) * spacingM
                val pt = GeoMath.offsetByMeters(lat, lon, east, north)
                nodes += MapNode("p_${r}_${c}", pt.lat, pt.lon)
            }
        }

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val curr = "p_${r}_${c}"
                if (c < cols - 1) {
                    val right = "p_${r}_${c + 1}"
                    val rc = if (r == 2) RoadClass.HIGHWAY else if (r == 1 || r == 3) RoadClass.ARTERIAL else RoadClass.LOCAL
                    edges += MapEdge("eh_${r}_${c}", curr, right, ewNames[r], rc)
                }
                if (r < rows - 1) {
                    val up = "p_${r + 1}_${c}"
                    val rc = if (c == 2) RoadClass.HIGHWAY else if (c == 1 || c == 3) RoadClass.ARTERIAL else RoadClass.LOCAL
                    edges += MapEdge("ev_${r}_${c}", curr, up, nsNames[c], rc)
                }
            }
        }
        // Jalan Tol lingkar luar khusus mobil/bus (dihindari otomatis oleh motor / opsi bebas tol)
        edges += MapEdge(
            id = "et_p_1",
            fromId = "p_0_0",
            toId = "p_0_4",
            roadName = "Jl. Tol Lingkar Kota",
            roadClass = RoadClass.HIGHWAY,
            speedLimitKmh = 95,
            isTollRoad = true
        )
        // Gang sempit khusus motor (jalan pintas antar-blok)
        edges += MapEdge("ea_p_1", "p_1_1", "p_2_2", "Gg. Pintas Melati", RoadClass.ALLEY)
        edges += MapEdge("ea_p_2", "p_2_1", "p_3_2", "Gg. Mawar Dalam", RoadClass.ALLEY)
        edges += MapEdge("ea_p_3", "p_2_3", "p_3_4", "Gg. Kancil Pintas", RoadClass.ALLEY)
        edges += MapEdge("ea_p_4", "p_0_1", "p_1_2", "Gg. Kampung Baru", RoadClass.ALLEY)

        for (r in 0 until rows - 1) {
            for (c in 0 until cols - 1) {
                val baseEast = (c - 2) * spacingM + 60.0
                val baseNorth = (r - 2) * spacingM + 60.0
                if (r == 1 && c == 1) {
                    parks += LandZone(
                        id = "proc_park",
                        name = "Alun-Alun Kota",
                        type = LandZoneType.PARK,
                        polygon = rectAround(lat, lon, baseEast + 80.0, baseNorth + 80.0, 140.0, 140.0)
                    )
                } else {
                    val h = 18f + ((r * 7 + c * 11) % 36).toFloat()
                    buildings += BuildingFootprint3D(
                        id = "proc_b_${r}_${c}_a",
                        name = null,
                        polygon = rectAround(lat, lon, baseEast + 45.0, baseNorth + 45.0, 72.0, 68.0),
                        heightMeters = h,
                        isLandmark = r == 2 && c == 2
                    )
                    buildings += BuildingFootprint3D(
                        id = "proc_b_${r}_${c}_b",
                        name = null,
                        polygon = rectAround(lat, lon, baseEast + 135.0, baseNorth + 115.0, 60.0, 74.0),
                        heightMeters = h * 0.75f
                    )
                }
            }
        }

        val p1 = GeoMath.offsetByMeters(lat, lon, 280.0, 280.0)
        val p2 = GeoMath.offsetByMeters(lat, lon, -280.0, 560.0)
        val p3 = GeoMath.offsetByMeters(lat, lon, 560.0, -280.0)
        val p4 = GeoMath.offsetByMeters(lat, lon, 0.0, 280.0)
        val p5 = GeoMath.offsetByMeters(lat, lon, 280.0, 0.0)
        pois += listOf(
            OfflinePoi("proc_poi_1", "SPBU Terdekat", PoiCategory.FUEL, ewNames[3], p1.lat, p1.lon, "local_grid"),
            OfflinePoi("proc_poi_2", "Pusat Kota", PoiCategory.LANDMARK, nsNames[1], p2.lat, p2.lon, "local_grid"),
            OfflinePoi("proc_poi_3", "Area Parkir Sentral", PoiCategory.PARKING, ewNames[1], p3.lat, p3.lon, "local_grid"),
            OfflinePoi("proc_poi_4", "Masjid Agung Kota", PoiCategory.MOSQUE, nsNames[2], p4.lat, p4.lon, "local_grid"),
            OfflinePoi("proc_poi_5", "Warung Nusantara", PoiCategory.FOOD, ewNames[2], p5.lat, p5.lon, "local_grid")
        )

        return OfflineCityVectorPack(
            regionId = "local_grid",
            name = "Area GPS Indonesia (Grid Lokal)",
            subtitle = "Peta vektor lokal otomatis sekitar posisi GPS",
            center = LatLon(lat, lon),
            sizeMb = 12,
            nodes = nodes,
            edges = edges,
            buildings = buildings,
            landZones = parks,
            pois = pois,
            defaultStartNodeId = "p_2_2",
            isProceduralFallback = true
        )
    }

    private fun rectAround(
        originLat: Double,
        originLon: Double,
        centerEastM: Double,
        centerNorthM: Double,
        widthM: Double,
        depthM: Double
    ): List<LatLon> {
        val hw = widthM / 2.0
        val hd = depthM / 2.0
        return listOf(
            GeoMath.offsetByMeters(originLat, originLon, centerEastM - hw, centerNorthM - hd),
            GeoMath.offsetByMeters(originLat, originLon, centerEastM + hw, centerNorthM - hd),
            GeoMath.offsetByMeters(originLat, originLon, centerEastM + hw, centerNorthM + hd),
            GeoMath.offsetByMeters(originLat, originLon, centerEastM - hw, centerNorthM + hd)
        )
    }

    private fun buildSurabayaPack(): OfflineCityVectorPack {
        val originLat = -7.2620
        val originLon = 112.7410
        val builder = CityGraphBuilder("surabaya_center", originLat, originLon)

        val colOffsets = listOf(-1150.0, -520.0, 0.0, 560.0, 1180.0)
        val rowOffsets = listOf(-1200.0, -600.0, 0.0, 580.0, 1180.0)

        val nsNames = listOf(
            "Jl. Diponegoro",
            "Jl. Raya Darmo",
            "Jl. Tunjungan",
            "Jl. Panglima Sudirman",
            "Jl. Sumatra"
        )
        val ewNames = listOf(
            "Jl. Pandegiling",
            "Jl. Urip Sumoharjo",
            "Jl. Gubernur Suryo",
            "Jl. Embong Malang",
            "Jl. Kusuma Bangsa"
        )

        val gridIds = Array(5) { r ->
            Array(5) { c ->
                val jitterE = if (c == 2 && r >= 3) -110.0 else if (c == 3 && r == 2) 60.0 else 0.0
                val pt = GeoMath.offsetByMeters(originLat, originLon, colOffsets[c] + jitterE, rowOffsets[r])
                builder.addNode("n_${r}_${c}", pt.lat, pt.lon)
            }
        }

        for (r in 0 until 5) {
            for (c in 0 until 4) {
                val rc = when (r) {
                    2 -> RoadClass.HIGHWAY
                    1, 3 -> RoadClass.ARTERIAL
                    else -> RoadClass.LOCAL
                }
                val roadName = when {
                    r == 2 && c >= 2 -> "Jl. Pemuda"
                    r == 2 && c < 2 -> "Jl. Embong Kenongo"
                    else -> ewNames[r]
                }
                builder.addEdge(gridIds[r][c], gridIds[r][c + 1], roadName, rc)
            }
        }

        for (r in 0 until 4) {
            for (c in 0 until 5) {
                val rc = when (c) {
                    2, 3 -> RoadClass.HIGHWAY
                    1, 4 -> RoadClass.ARTERIAL
                    else -> RoadClass.LOCAL
                }
                val roadName = when {
                    c == 2 && r <= 1 -> "Jl. Basuki Rahmat"
                    c == 2 && r >= 2 -> "Jl. Tunjungan"
                    c == 3 && r == 2 -> "Jl. Yos Sudarso"
                    else -> nsNames[c]
                }
                builder.addEdge(gridIds[r][c], gridIds[r + 1][c], roadName, rc)
            }
        }

        val kayoonMid = builder.addOffsetNode("kayoon_mid", 860.0, -280.0)
        builder.addEdge(gridIds[1][3], kayoonMid, "Jl. Kayoon", RoadClass.ARTERIAL)
        builder.addEdge(kayoonMid, gridIds[2][4], "Jl. Kayoon", RoadClass.ARTERIAL)

        // Jalur tol ekspres Surabaya (mobil/bus, otomatis dihindari motor & mode bebas tol)
        builder.addEdge(gridIds[0][0], gridIds[0][4], "Jl. Tol Waru – Perak", RoadClass.HIGHWAY, speedLimitKmh = 95, isTollRoad = true)
        builder.addEdge(gridIds[0][4], gridIds[4][4], "Jl. Tol Surabaya – Gempol", RoadClass.HIGHWAY, speedLimitKmh = 95, isTollRoad = true)

        // Gang khusus motor (pintasan antar-blok Surabaya)
        builder.addEdge(gridIds[1][1], gridIds[2][2], "Gg. Kaliasin Pintas", RoadClass.ALLEY)
        builder.addEdge(gridIds[2][1], gridIds[3][2], "Gg. Genteng Sidomulyo", RoadClass.ALLEY)
        builder.addEdge(gridIds[1][2], kayoonMid, "Gg. Kayoon Dalam", RoadClass.ALLEY)
        builder.addEdge(gridIds[0][1], gridIds[1][2], "Gg. Pandegiling Tengah", RoadClass.ALLEY)

        builder.addZone(
            id = "sby_kalimas",
            name = "Sungai Kali Mas",
            type = LandZoneType.WATER,
            polygon = listOf(
                GeoMath.offsetByMeters(originLat, originLon, 780.0, -1450.0),
                GeoMath.offsetByMeters(originLat, originLon, 880.0, -1450.0),
                GeoMath.offsetByMeters(originLat, originLon, 920.0, -200.0),
                GeoMath.offsetByMeters(originLat, originLon, 760.0, 500.0),
                GeoMath.offsetByMeters(originLat, originLon, 680.0, 1450.0),
                GeoMath.offsetByMeters(originLat, originLon, 580.0, 1450.0),
                GeoMath.offsetByMeters(originLat, originLon, 660.0, 500.0),
                GeoMath.offsetByMeters(originLat, originLon, 820.0, -200.0)
            )
        )

        builder.addRectZone("sby_taman_apsari", "Taman Apsari", LandZoneType.PARK, 240.0, 140.0, 190.0, 130.0)
        builder.addRectZone("sby_taman_prestasi", "Taman Prestasi", LandZoneType.PARK, 660.0, 260.0, 150.0, 220.0)
        builder.addRectZone("sby_taman_bungkul", "Taman Bungkul", LandZoneType.PARK, -520.0, -920.0, 220.0, 240.0)

        builder.addBuildingRect("b_tp", "Tunjungan Plaza", -170.0, 260.0, 190.0, 170.0, 74f, isLandmark = true)
        builder.addBuildingRect("b_grahadi", "Gedung Negara Grahadi", 240.0, 320.0, 170.0, 110.0, 26f, isLandmark = true)
        builder.addBuildingRect("b_balkot", "Balai Kota Surabaya", 430.0, 760.0, 180.0, 130.0, 32f, isLandmark = true)
        builder.addBuildingRect("b_delta", "Plaza Surabaya", 450.0, -140.0, 180.0, 150.0, 48f, isLandmark = true)
        builder.addBuildingRect("b_gubeng", "Stasiun Gubeng", 1220.0, -160.0, 210.0, 160.0, 28f, isLandmark = true)
        builder.addBuildingRect("b_majapahit", "Hotel Majapahit", -230.0, 680.0, 140.0, 110.0, 24f, isLandmark = true)

        val blockCoords = listOf(
            Triple(-820.0, -900.0, 28f), Triple(-840.0, -320.0, 34f), Triple(-820.0, 280.0, 26f), Triple(-800.0, 880.0, 30f),
            Triple(-260.0, -880.0, 42f), Triple(-240.0, -280.0, 56f), Triple(240.0, -880.0, 38f), Triple(240.0, -300.0, 62f),
            Triple(220.0, 880.0, 44f), Triple(940.0, 320.0, 36f), Triple(980.0, 860.0, 28f), Triple(980.0, -860.0, 32f)
        )
        blockCoords.forEachIndexed { idx, (e, n, h) ->
            builder.addBuildingRect("sby_blk_${idx}_1", null, e - 55.0, n - 40.0, 95.0, 85.0, h)
            builder.addBuildingRect("sby_blk_${idx}_2", null, e + 65.0, n + 50.0, 85.0, 90.0, h * 0.72f)
        }

        val pois = listOf(
            OfflinePoi("sby_tp", "Tunjungan Plaza 6", PoiCategory.MALL, "Jl. Basuki Rahmat No. 8–12, Surabaya", -7.2624, 112.7393, "surabaya_center"),
            OfflinePoi("sby_gubeng", "Stasiun Surabaya Gubeng", PoiCategory.STATION, "Jl. Gubeng Masjid No. 1, Surabaya", -7.2654, 112.7520, "surabaya_center"),
            OfflinePoi("sby_balkot", "Balai Kota Surabaya", PoiCategory.LANDMARK, "Jl. Taman Surya No. 1, Surabaya", -7.2591, 112.7478, "surabaya_center"),
            OfflinePoi("sby_monkasel", "Monumen Kapal Selam", PoiCategory.LANDMARK, "Jl. Pemuda No. 39, Surabaya", -7.2654, 112.7503, "surabaya_center"),
            OfflinePoi("sby_bungkul", "Taman Bungkul", PoiCategory.LANDMARK, "Jl. Raya Darmo, Surabaya", -7.2704, 112.7363, "surabaya_center"),
            OfflinePoi("sby_spbu", "SPBU Pertamina Kayoon", PoiCategory.FUEL, "Jl. Kayoon No. 48, Surabaya", -7.2688, 112.7485, "surabaya_center"),
            OfflinePoi("sby_rs", "RSUD Dr. Soetomo", PoiCategory.HOSPITAL, "Jl. Mayjen Prof. Dr. Moestopo, Surabaya", -7.2683, 112.7580, "surabaya_center"),
            OfflinePoi("sby_parkir", "Gedung Parkir Tunjungan", PoiCategory.PARKING, "Jl. Tunjungan No. 55, Surabaya", -7.2573, 112.7385, "surabaya_center"),
            OfflinePoi("sby_kuliner", "Sentra Kuliner Genteng", PoiCategory.FOOD, "Jl. Genteng Kali No. 22, Surabaya", -7.2546, 112.7418, "surabaya_center"),
            OfflinePoi("sby_rawon", "Rawon Embong Malang", PoiCategory.FOOD, "Jl. Embong Malang No. 78, Surabaya", -7.2580, 112.7355, "surabaya_center"),
            OfflinePoi("sby_masjid_rahmat", "Masjid Rahmat Kembang Kuning", PoiCategory.MOSQUE, "Jl. Kembang Kuning No. 79, Surabaya", -7.2712, 112.7330, "surabaya_center"),
            OfflinePoi("sby_masjid_muhajirin", "Masjid Al-Muhajirin Pemuda", PoiCategory.MOSQUE, "Jl. Pemuda No. 17, Surabaya", -7.2636, 112.7460, "surabaya_center")
        )

        return builder.build(
            name = "Surabaya • Jawa Timur",
            subtitle = "Tunjungan, Darmo, Pemuda, Gubeng",
            sizeMb = 48,
            pois = pois,
            defaultStartNodeId = "n_1_2"
        )
    }

    private fun buildJakartaPack(): OfflineCityVectorPack {
        val originLat = -6.2088
        val originLon = 106.8229
        val builder = CityGraphBuilder("jakarta_cbd", originLat, originLon)

        val colOffsets = listOf(-1200.0, -560.0, 0.0, 580.0, 1220.0)
        val rowOffsets = listOf(-1250.0, -600.0, 0.0, 650.0, 1300.0)
        val nsNames = listOf("Jl. K.H. Mas Mansyur", "Jl. Tanah Abang II", "Jl. Jenderal Sudirman", "Jl. H.R. Rasuna Said", "Jl. Menteng Raya")
        val ewNames = listOf("Jl. Jend. Gatot Subroto", "Jl. Prof. Dr. Satrio", "Jl. Imam Bonjol", "Jl. Kebon Sirih", "Jl. Medan Merdeka Selatan")

        val gridIds = Array(5) { r ->
            Array(5) { c ->
                val pt = GeoMath.offsetByMeters(originLat, originLon, colOffsets[c], rowOffsets[r])
                builder.addNode("j_${r}_${c}", pt.lat, pt.lon)
            }
        }

        for (r in 0 until 5) {
            for (c in 0 until 4) {
                val rc = if (r == 0 || r == 2) RoadClass.HIGHWAY else if (r == 1 || r == 4) RoadClass.ARTERIAL else RoadClass.LOCAL
                builder.addEdge(gridIds[r][c], gridIds[r][c + 1], ewNames[r], rc)
            }
        }
        for (r in 0 until 4) {
            for (c in 0 until 5) {
                val rc = if (c == 2 || c == 3) RoadClass.HIGHWAY else RoadClass.ARTERIAL
                val name = if (c == 2 && r >= 2) "Jl. M.H. Thamrin" else nsNames[c]
                builder.addEdge(gridIds[r][c], gridIds[r + 1][c], name, rc)
            }
        }
        builder.addEdge(gridIds[0][0], gridIds[0][4], "Jl. Tol Dalam Kota", RoadClass.HIGHWAY, speedLimitKmh = 95, isTollRoad = true)
        builder.addEdge(gridIds[1][0], gridIds[1][3], "JLNT Casablanca", RoadClass.HIGHWAY, speedLimitKmh = 85, isTollRoad = true)
        builder.addEdge(gridIds[1][1], gridIds[2][2], "Gg. Karet Pintas", RoadClass.ALLEY)
        builder.addEdge(gridIds[2][3], gridIds[3][4], "Gg. Menteng Dalam", RoadClass.ALLEY)
        builder.addEdge(gridIds[2][1], gridIds[3][2], "Gg. Kebon Kacang", RoadClass.ALLEY)

        builder.addRectZone("jkt_waduk", "Waduk Setiabudi", LandZoneType.WATER, 320.0, -240.0, 240.0, 170.0)
        builder.addRectZone("jkt_suropati", "Taman Suropati", LandZoneType.PARK, 640.0, 320.0, 210.0, 180.0)
        builder.addRectZone("jkt_monas_park", "Medan Merdeka", LandZoneType.PARK, 40.0, 1180.0, 420.0, 260.0)

        builder.addBuildingRect("jkt_b_astra", "Menara Astra", -140.0, -160.0, 140.0, 140.0, 96f, isLandmark = true)
        builder.addBuildingRect("jkt_b_gi", "Grand Indonesia", -190.0, 740.0, 220.0, 180.0, 68f, isLandmark = true)
        builder.addBuildingRect("jkt_b_monas", "Monas", 0.0, 1220.0, 110.0, 110.0, 115f, isLandmark = true)
        builder.addBuildingRect("jkt_b_scbd", "Pacific Place SCBD", -220.0, -880.0, 210.0, 160.0, 82f, isLandmark = true)

        val blocks = listOf(
            Triple(-860.0, -880.0, 48f), Triple(-860.0, 260.0, 42f), Triple(320.0, -860.0, 64f),
            Triple(320.0, 340.0, 52f), Triple(920.0, -280.0, 44f), Triple(920.0, 860.0, 38f)
        )
        blocks.forEachIndexed { idx, (e, n, h) ->
            builder.addBuildingRect("jkt_blk_${idx}", null, e, n, 130.0, 120.0, h)
        }

        val pois = listOf(
            OfflinePoi("jkt_hi", "Bundaran HI", PoiCategory.LANDMARK, "Jl. M.H. Thamrin, Jakarta", -6.1950, 106.8230, "jakarta_cbd"),
            OfflinePoi("jkt_astra", "Menara Astra", PoiCategory.LANDMARK, "Jl. Jend. Sudirman Kav. 5, Jakarta", -6.2072, 106.8216, "jakarta_cbd"),
            OfflinePoi("jkt_gi", "Grand Indonesia Mall", PoiCategory.MALL, "Jl. M.H. Thamrin No. 1, Jakarta", -6.1952, 106.8199, "jakarta_cbd"),
            OfflinePoi("jkt_suropati", "Taman Suropati", PoiCategory.LANDMARK, "Jl. Taman Suropati, Menteng", -6.1994, 106.8326, "jakarta_cbd"),
            OfflinePoi("jkt_gambir", "Stasiun Gambir", PoiCategory.STATION, "Jl. Medan Merdeka Timur, Jakarta", -6.1767, 106.8306, "jakarta_cbd"),
            OfflinePoi("jkt_spbu_cbd", "SPBU Sudirman", PoiCategory.FUEL, "Jl. Jend. Gatot Subroto, Jakarta", -6.2195, 106.8210, "jakarta_cbd"),
            OfflinePoi("jkt_masjid", "Masjid Agung Sunda Kelapa", PoiCategory.MOSQUE, "Jl. Taman Sunda Kelapa, Menteng", -6.2007, 106.8323, "jakarta_cbd"),
            OfflinePoi("jkt_sabang", "Kuliner Jalan Sabang", PoiCategory.FOOD, "Jl. H. Agus Salim, Menteng", -6.1868, 106.8249, "jakarta_cbd")
        )

        return builder.build(
            name = "Jakarta • DKI Jakarta",
            subtitle = "Sudirman, Thamrin, SCBD, Menteng",
            sizeMb = 64,
            pois = pois,
            defaultStartNodeId = "j_1_2"
        )
    }

    private fun buildBandungPack(): OfflineCityVectorPack {
        val originLat = -6.9120
        val originLon = 107.6130
        val builder = CityGraphBuilder("bandung_dago", originLat, originLon)

        val colOffsets = listOf(-1050.0, -480.0, 0.0, 540.0, 1080.0)
        val rowOffsets = listOf(-1050.0, -520.0, 0.0, 560.0, 1120.0)
        val nsNames = listOf("Jl. Pasir Kaliki", "Jl. Wastukencana", "Jl. Ir. H. Juanda (Dago)", "Jl. Diponegoro", "Jl. Supratman")
        val ewNames = listOf("Jl. Asia Afrika", "Jl. Braga", "Jl. R.E. Martadinata", "Jl. Sulanjana", "Jl. Ganesha")

        val gridIds = Array(5) { r ->
            Array(5) { c ->
                val pt = GeoMath.offsetByMeters(originLat, originLon, colOffsets[c], rowOffsets[r])
                builder.addNode("b_${r}_${c}", pt.lat, pt.lon)
            }
        }
        for (r in 0 until 5) {
            for (c in 0 until 4) {
                val rc = if (r == 0 || r == 2) RoadClass.ARTERIAL else RoadClass.LOCAL
                builder.addEdge(gridIds[r][c], gridIds[r][c + 1], ewNames[r], rc)
            }
        }
        for (r in 0 until 4) {
            for (c in 0 until 5) {
                val rc = if (c == 2) RoadClass.HIGHWAY else RoadClass.ARTERIAL
                builder.addEdge(gridIds[r][c], gridIds[r + 1][c], nsNames[c], rc)
            }
        }
        builder.addEdge(gridIds[3][0], gridIds[3][4], "Jl. Layang Pasupati", RoadClass.HIGHWAY, speedLimitKmh = 90, isTollRoad = true)
        builder.addEdge(gridIds[1][1], gridIds[2][2], "Gg. Braga Selatan", RoadClass.ALLEY)
        builder.addEdge(gridIds[2][2], gridIds[3][3], "Gg. Dago Pojok", RoadClass.ALLEY)
        builder.addEdge(gridIds[1][2], gridIds[2][3], "Gg. Cihampelas Dalam", RoadClass.ALLEY)

        builder.addRectZone("bdg_gasibu", "Lapangan Gasibu", LandZoneType.PARK, 280.0, 680.0, 260.0, 150.0)
        builder.addRectZone("bdg_balkot_park", "Taman Balai Kota", LandZoneType.PARK, -240.0, -240.0, 190.0, 190.0)
        builder.addBuildingRect("bdg_sate", "Gedung Sate", 560.0, 740.0, 190.0, 130.0, 42f, isLandmark = true)
        builder.addBuildingRect("bdg_braga", "Braga CityWalk", -220.0, -780.0, 160.0, 130.0, 34f, isLandmark = true)

        val pois = listOf(
            OfflinePoi("bdg_sate", "Gedung Sate", PoiCategory.LANDMARK, "Jl. Diponegoro No. 22, Bandung", -6.9025, 107.6188, "bandung_dago"),
            OfflinePoi("bdg_braga", "Jalan Braga", PoiCategory.FOOD, "Jl. Braga, Sumur Bandung", -6.9178, 107.6094, "bandung_dago"),
            OfflinePoi("bdg_asia", "Alun-Alun Bandung", PoiCategory.LANDMARK, "Jl. Asia Afrika, Bandung", -6.9218, 107.6070, "bandung_dago"),
            OfflinePoi("bdg_itb", "Kampus ITB Ganesha", PoiCategory.LANDMARK, "Jl. Ganesha No. 10, Bandung", -6.8915, 107.6107, "bandung_dago"),
            OfflinePoi("bdg_spbu", "SPBU Dago", PoiCategory.FUEL, "Jl. Ir. H. Juanda No. 120, Bandung", -6.8980, 107.6131, "bandung_dago"),
            OfflinePoi("bdg_masjid", "Masjid Raya Bandung", PoiCategory.MOSQUE, "Jl. Dalem Kaum, Bandung", -6.9218, 107.6061, "bandung_dago")
        )

        return builder.build(
            name = "Bandung • Jawa Barat",
            subtitle = "Dago, Gedung Sate, Riau, Braga",
            sizeMb = 36,
            pois = pois,
            defaultStartNodeId = "b_2_2"
        )
    }

    private fun buildSemarangPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "semarang_kota",
        name = "Semarang • Jawa Tengah",
        subtitle = "Simpang Lima, Pandanaran, Kota Lama",
        originLat = -6.9890,
        originLon = 110.4220,
        sizeMb = 34,
        nsNames = listOf("Jl. Dr. Sutomo", "Jl. Thamrin", "Jl. Pahlawan", "Jl. Ahmad Yani", "Jl. Mt. Haryono"),
        ewNames = listOf("Jl. Sriwijaya", "Jl. Pandanaran", "Jl. Pemuda", "Jl. Gajahmada", "Jl. Letjen Suprapto"),
        waterName = "Banjir Kanal Barat",
        parkName = "Lapangan Simpang Lima",
        landmarks = listOf("Lawang Sewu", "Simpang Lima", "Kota Lama Blenduk"),
        pois = listOf(
            OfflinePoi("smg_sl", "Simpang Lima Semarang", PoiCategory.LANDMARK, "Jl. Pahlawan, Semarang", -6.9904, 110.4229, "semarang_kota"),
            OfflinePoi("smg_ls", "Lawang Sewu", PoiCategory.LANDMARK, "Jl. Pemuda No. 160, Semarang", -6.9839, 110.4105, "semarang_kota"),
            OfflinePoi("smg_tawang", "Stasiun Semarang Tawang", PoiCategory.STATION, "Jl. Taman Tawang No. 1, Semarang", -6.9647, 110.4280, "semarang_kota"),
            OfflinePoi("smg_spbu", "SPBU Pandanaran", PoiCategory.FUEL, "Jl. Pandanaran No. 82, Semarang", -6.9875, 110.4150, "semarang_kota"),
            OfflinePoi("smg_masjid", "Masjid Agung Jawa Tengah", PoiCategory.MOSQUE, "Jl. Gajah Raya, Semarang", -6.9834, 110.4452, "semarang_kota"),
            OfflinePoi("smg_kuliner", "Kuliner Simpang Lima", PoiCategory.FOOD, "Jl. Pahlawan, Semarang", -6.9912, 110.4235, "semarang_kota")
        )
    )

    private fun buildYogyakartaPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "yogyakarta_kota",
        name = "Yogyakarta • DIY",
        subtitle = "Malioboro, Tugu Jogja, Keraton",
        originLat = -7.7926,
        originLon = 110.3658,
        sizeMb = 38,
        nsNames = listOf("Jl. Bhayangkara", "Jl. Malioboro", "Jl. Margo Utomo", "Jl. Cik Di Tiro", "Jl. Dr. Sutomo"),
        ewNames = listOf("Jl. K.H. Ahmad Dahlan", "Jl. Panembahan Senopati", "Jl. Pasar Kembang", "Jl. Jend. Sudirman", "Jl. Laksda Adisucipto"),
        waterName = "Sungai Code",
        parkName = "Alun-Alun Utara",
        landmarks = listOf("Tugu Yogyakarta", "Keraton Yogyakarta", "Benteng Vredeburg"),
        pois = listOf(
            OfflinePoi("jog_malioboro", "Teras Malioboro", PoiCategory.MALL, "Jl. Malioboro, Yogyakarta", -7.7926, 110.3658, "yogyakarta_kota"),
            OfflinePoi("jog_tugu", "Tugu Yogyakarta", PoiCategory.LANDMARK, "Jl. Jend. Sudirman, Yogyakarta", -7.7829, 110.3670, "yogyakarta_kota"),
            OfflinePoi("jog_stasiun", "Stasiun Tugu Yogyakarta", PoiCategory.STATION, "Jl. Pasar Kembang, Yogyakarta", -7.7892, 110.3635, "yogyakarta_kota"),
            OfflinePoi("jog_spbu", "SPBU Lempuyangan", PoiCategory.FUEL, "Jl. Kompol Bambang Suprapto", -7.7905, 110.3752, "yogyakarta_kota"),
            OfflinePoi("jog_masjid", "Masjid Gedhe Kauman", PoiCategory.MOSQUE, "Alun-Alun Barat, Yogyakarta", -7.8038, 110.3623, "yogyakarta_kota"),
            OfflinePoi("jog_gudeg", "Sentra Gudeg Wijilan", PoiCategory.FOOD, "Jl. Wijilan, Yogyakarta", -7.8045, 110.3669, "yogyakarta_kota")
        )
    )

    private fun buildMalangPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "malang_kota",
        name = "Malang • Jawa Timur",
        subtitle = "Kayutangan, Ijen Boulevard, Tugu",
        originLat = -7.9778,
        originLon = 112.6340,
        sizeMb = 30,
        nsNames = listOf("Jl. Ijen Boulevard", "Jl. Kawi", "Jl. Basuki Rahmat (Kayutangan)", "Jl. Trunojoyo", "Jl. Panglima Sudirman"),
        ewNames = listOf("Jl. Merdeka Selatan", "Jl. Semeru", "Jl. Tugu", "Jl. Jaksa Agung Suprapto", "Jl. Soekarno Hatta"),
        waterName = "Sungai Brantas",
        parkName = "Alun-Alun Tugu Malang",
        landmarks = listOf("Balai Kota Malang", "Kayutangan Heritage", "Stasiun Kotabaru"),
        pois = listOf(
            OfflinePoi("mlg_tugu", "Alun-Alun Tugu Malang", PoiCategory.LANDMARK, "Jl. Tugu No. 1, Malang", -7.9778, 112.6339, "malang_kota"),
            OfflinePoi("mlg_kayu", "Kayutangan Heritage", PoiCategory.FOOD, "Jl. Basuki Rahmat, Malang", -7.9795, 112.6305, "malang_kota"),
            OfflinePoi("mlg_stasiun", "Stasiun Malang Kota", PoiCategory.STATION, "Jl. Trunojoyo No. 10, Malang", -7.9774, 112.6371, "malang_kota"),
            OfflinePoi("mlg_spbu", "SPBU Rampal", PoiCategory.FUEL, "Jl. Panglima Sudirman, Malang", -7.9750, 112.6410, "malang_kota"),
            OfflinePoi("mlg_masjid", "Masjid Agung Jami' Malang", PoiCategory.MOSQUE, "Jl. Merdeka Barat No. 3, Malang", -7.9825, 112.6300, "malang_kota")
        )
    )

    private fun buildBaliPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "bali_denpasar",
        name = "Denpasar & Kuta • Bali",
        subtitle = "Renon, Sunset Road, Bypass Ngurah Rai",
        originLat = -8.6705,
        originLon = 115.2126,
        sizeMb = 44,
        nsNames = listOf("Jl. Sunset Road", "Jl. Imam Bonjol", "Jl. Thamrin", "Jl. Sudirman", "Jl. Bypass Ngurah Rai"),
        ewNames = listOf("Jl. Raya Kuta", "Jl. Teuku Umar", "Jl. Puputan Renon", "Jl. Hayam Wuruk", "Jl. Gatot Subroto"),
        waterName = "Pantai Kuta & Sanur",
        parkName = "Lapangan Puputan Renon",
        landmarks = listOf("Monumen Bajra Sandhi", "Mall Bali Galeria", "RSUP Prof. Ngoerah"),
        pois = listOf(
            OfflinePoi("dps_renon", "Monumen Bajra Sandhi", PoiCategory.LANDMARK, "Jl. Raya Puputan Renon, Denpasar", -8.6717, 115.2339, "bali_denpasar"),
            OfflinePoi("dps_kuta", "Beachwalk Kuta Bali", PoiCategory.MALL, "Jl. Pantai Kuta, Badung", -8.7155, 115.1695, "bali_denpasar"),
            OfflinePoi("dps_sunset", "Simpang Sunset Road", PoiCategory.LANDMARK, "Jl. Sunset Road, Kuta", -8.7045, 115.1820, "bali_denpasar"),
            OfflinePoi("dps_spbu", "SPBU Bypass Ngurah Rai", PoiCategory.FUEL, "Jl. Bypass Ngurah Rai, Denpasar", -8.6980, 115.2410, "bali_denpasar"),
            OfflinePoi("dps_masjid", "Masjid Agung Sudirman", PoiCategory.MOSQUE, "Jl. PB Sudirman, Denpasar", -8.6682, 115.2190, "bali_denpasar"),
            OfflinePoi("dps_food", "Kuliner Renon Denpasar", PoiCategory.FOOD, "Jl. Puputan Renon, Denpasar", -8.6730, 115.2280, "bali_denpasar")
        )
    )

    private fun buildMedanPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "medan_kota",
        name = "Medan • Sumatera Utara",
        subtitle = "Kesawan, Merdeka Walk, Istana Maimun",
        originLat = 3.5912,
        originLon = 98.6775,
        sizeMb = 36,
        nsNames = listOf("Jl. Gatot Subroto", "Jl. S. Parman", "Jl. Balai Kota", "Jl. Pemuda", "Jl. Sisingamangaraja"),
        ewNames = listOf("Jl. Brigjen Katamso", "Jl. Jend. Ahmad Yani", "Jl. Bukit Barisan", "Jl. Putri Hijau", "Jl. Prof. H.M. Yamin"),
        waterName = "Sungai Deli",
        parkName = "Lapangan Merdeka Medan",
        landmarks = listOf("Istana Maimun", "Masjid Raya Al-Mashun", "Merdeka Walk"),
        pois = listOf(
            OfflinePoi("mdn_merdeka", "Lapangan Merdeka", PoiCategory.LANDMARK, "Jl. Balai Kota, Medan", 3.5912, 98.6775, "medan_kota"),
            OfflinePoi("mdn_maimun", "Istana Maimun", PoiCategory.LANDMARK, "Jl. Brigjen Katamso No. 66, Medan", 3.5752, 98.6838, "medan_kota"),
            OfflinePoi("mdn_stasiun", "Stasiun Besar Medan", PoiCategory.STATION, "Jl. Stasiun Kereta Api, Medan", 3.5905, 98.6805, "medan_kota"),
            OfflinePoi("mdn_spbu", "SPBU Putri Hijau", PoiCategory.FUEL, "Jl. Putri Hijau, Medan", 3.5955, 98.6762, "medan_kota"),
            OfflinePoi("mdn_masjid", "Masjid Raya Al-Mashun", PoiCategory.MOSQUE, "Jl. Sisingamangaraja, Medan", 3.5754, 98.6865, "medan_kota"),
            OfflinePoi("mdn_food", "Merdeka Walk Kuliner", PoiCategory.FOOD, "Jl. Balai Kota, Medan", 3.5918, 98.6780, "medan_kota")
        )
    )

    private fun buildPalembangPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "palembang_kota",
        name = "Palembang • Sumsel",
        subtitle = "Ampera, Sungai Musi, Sudirman",
        originLat = -2.9909,
        originLon = 104.7565,
        sizeMb = 32,
        nsNames = listOf("Jl. Kapten A. Rivai", "Jl. POM IX", "Jl. Jenderal Sudirman", "Jl. Merdeka", "Jl. KH Azhari"),
        ewNames = listOf("Jl. Gub. H. Bastari", "Jl. Ryacudu", "Jl. Veteran", "Jl. R. Sukamto", "Jl. Kol. Atmo"),
        waterName = "Sungai Musi",
        parkName = "Benteng Kuto Besak",
        landmarks = listOf("Jembatan Ampera", "Benteng Kuto Besak", "Palembang Icon"),
        pois = listOf(
            OfflinePoi("plm_ampera", "Jembatan Ampera", PoiCategory.LANDMARK, "Jl. Lintas Sumatera, Palembang", -2.9917, 104.7634, "palembang_kota"),
            OfflinePoi("plm_bkb", "Benteng Kuto Besak", PoiCategory.LANDMARK, "Jl. Sultan Mahmud Badaruddin II", -2.9910, 104.7595, "palembang_kota"),
            OfflinePoi("plm_mall", "Palembang Icon Mall", PoiCategory.MALL, "Jl. POM IX, Palembang", -2.9768, 104.7425, "palembang_kota"),
            OfflinePoi("plm_spbu", "SPBU Sudirman Palembang", PoiCategory.FUEL, "Jl. Jend. Sudirman, Palembang", -2.9740, 104.7540, "palembang_kota"),
            OfflinePoi("plm_masjid", "Masjid Agung Palembang", PoiCategory.MOSQUE, "Jl. Jend. Sudirman, Palembang", -2.9879, 104.7600, "palembang_kota"),
            OfflinePoi("plm_food", "Pempek Vico Sudirman", PoiCategory.FOOD, "Jl. Letkol Iskandar, Palembang", -2.9835, 104.7555, "palembang_kota")
        )
    )

    private fun buildMakassarPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "makassar_kota",
        name = "Makassar • Sulsel",
        subtitle = "Pantai Losari, Sudirman, Pettarani",
        originLat = -5.1438,
        originLon = 119.4075,
        sizeMb = 34,
        nsNames = listOf("Jl. Penghibur (Losari)", "Jl. Slamet Riyadi", "Jl. Jenderal Sudirman", "Jl. Veteran Utara", "Jl. A.P. Pettarani"),
        ewNames = listOf("Jl. Metro Tanjung Bunga", "Jl. Haji Bau", "Jl. Sam Ratulangi", "Jl. Ahmad Yani", "Jl. Urip Sumoharjo"),
        waterName = "Pantai Losari",
        parkName = "Lapangan Karebosi",
        landmarks = listOf("Anjungan Pantai Losari", "Fort Rotterdam", "Menara Bosowa"),
        pois = listOf(
            OfflinePoi("mks_losari", "Anjungan Pantai Losari", PoiCategory.LANDMARK, "Jl. Penghibur, Makassar", -5.1438, 119.4075, "makassar_kota"),
            OfflinePoi("mks_fort", "Benteng Fort Rotterdam", PoiCategory.LANDMARK, "Jl. Ujung Pandang, Makassar", -5.1342, 119.4055, "makassar_kota"),
            OfflinePoi("mks_mall", "Trans Studio Mall", PoiCategory.MALL, "Jl. Metro Tanjung Bunga, Makassar", -5.1590, 119.3945, "makassar_kota"),
            OfflinePoi("mks_spbu", "SPBU Pettarani", PoiCategory.FUEL, "Jl. A.P. Pettarani, Makassar", -5.1510, 119.4360, "makassar_kota"),
            OfflinePoi("mks_masjid", "Masjid Amirul Mukminin", PoiCategory.MOSQUE, "Jl. Penghibur Pantai Losari", -5.1415, 119.4072, "makassar_kota"),
            OfflinePoi("mks_food", "Coto Nusantara Makassar", PoiCategory.FOOD, "Jl. Nusantara, Makassar", -5.1310, 119.4070, "makassar_kota")
        )
    )

    private fun buildBalikpapanPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "balikpapan_kota",
        name = "Balikpapan • Kaltim",
        subtitle = "Sudirman, MT Haryono, Gerbang IKN",
        originLat = -1.2692,
        originLon = 116.8253,
        sizeMb = 29,
        nsNames = listOf("Jl. Jenderal Sudirman", "Jl. Ahmad Yani", "Jl. MT Haryono", "Jl. Syarifuddin Yoes", "Jl. Soekarno Hatta"),
        ewNames = listOf("Jl. Pangeran Antasari", "Jl. Marsma R. Iswahyudi", "Jl. Mulawarman", "Jl. Ruhui Rahayu", "Jl. Pupuk Raya"),
        waterName = "Teluk Balikpapan",
        parkName = "Taman Bekapai",
        landmarks = listOf("Taman Bekapai", "e-Walk BSB", "Pelabuhan Semayang"),
        pois = listOf(
            OfflinePoi("bpn_bekapai", "Taman Bekapai", PoiCategory.LANDMARK, "Jl. Jend. Sudirman, Balikpapan", -1.2750, 116.8358, "balikpapan_kota"),
            OfflinePoi("bpn_bsb", "e-Walk Balikpapan Superblock", PoiCategory.MALL, "Jl. Jend. Sudirman No. 47, Balikpapan", -1.2738, 116.8548, "balikpapan_kota"),
            OfflinePoi("bpn_spbu", "SPBU MT Haryono", PoiCategory.FUEL, "Jl. MT Haryono, Balikpapan", -1.2490, 116.8610, "balikpapan_kota"),
            OfflinePoi("bpn_masjid", "Masjid Agung At-Taqwa", PoiCategory.MOSQUE, "Jl. Jend. Sudirman, Balikpapan", -1.2768, 116.8425, "balikpapan_kota"),
            OfflinePoi("bpn_food", "Kepiting Dandito", PoiCategory.FOOD, "Jl. Marsma R. Iswahyudi, Balikpapan", -1.2705, 116.8650, "balikpapan_kota")
        )
    )

    private fun buildJayapuraPack(): OfflineCityVectorPack = buildIndonesianCityGridPack(
        regionId = "jayapura_kota",
        name = "Jayapura • Papua",
        subtitle = "Ahmad Yani, Abepura, Jembatan Youtefa",
        originLat = -2.5415,
        originLon = 140.7060,
        sizeMb = 26,
        nsNames = listOf("Jl. Sam Ratulangi", "Jl. Ahmad Yani", "Jl. Percetakan Negara", "Jl. Koti", "Jl. Raya Abepura"),
        ewNames = listOf("Jl. Pantai Base-G", "Jl. Soa Siu Dok II", "Jl. Ardipura", "Jl. Holtekamp", "Jl. Sentani"),
        waterName = "Teluk Yos Sudarso",
        parkName = "Taman Imbi Jayapura",
        landmarks = listOf("Jembatan Youtefa", "Taman Imbi", "Kantor Gubernur Papua"),
        pois = listOf(
            OfflinePoi("djj_imbi", "Taman Imbi Jayapura", PoiCategory.LANDMARK, "Jl. Ahmad Yani, Jayapura", -2.5385, 140.7055, "jayapura_kota"),
            OfflinePoi("djj_youtefa", "Jembatan Youtefa", PoiCategory.LANDMARK, "Teluk Youtefa, Jayapura", -2.5960, 140.7135, "jayapura_kota"),
            OfflinePoi("djj_spbu", "SPBU Dok V Jayapura", PoiCategory.FUEL, "Jl. Sam Ratulangi, Jayapura", -2.5320, 140.7120, "jayapura_kota"),
            OfflinePoi("djj_masjid", "Masjid Raya Baiturrahim", PoiCategory.MOSQUE, "Jl. Koti, Jayapura", -2.5440, 140.7090, "jayapura_kota"),
            OfflinePoi("djj_food", "Kuliner Pantai Hamadi", PoiCategory.FOOD, "Jl. Pantai Hamadi, Jayapura", -2.5590, 140.7105, "jayapura_kota")
        )
    )

    private fun buildIndonesianCityGridPack(
        regionId: String,
        name: String,
        subtitle: String,
        originLat: Double,
        originLon: Double,
        sizeMb: Int,
        nsNames: List<String>,
        ewNames: List<String>,
        waterName: String,
        parkName: String,
        landmarks: List<String>,
        pois: List<OfflinePoi>
    ): OfflineCityVectorPack {
        val builder = CityGraphBuilder(regionId, originLat, originLon)
        val colOffsets = listOf(-1080.0, -510.0, 0.0, 520.0, 1080.0)
        val rowOffsets = listOf(-1080.0, -520.0, 0.0, 540.0, 1100.0)

        val gridIds = Array(5) { r ->
            Array(5) { c ->
                val pt = GeoMath.offsetByMeters(originLat, originLon, colOffsets[c], rowOffsets[r])
                builder.addNode("${regionId}_n_${r}_${c}", pt.lat, pt.lon)
            }
        }
        for (r in 0 until 5) {
            for (c in 0 until 4) {
                val rc = if (r == 2) RoadClass.HIGHWAY else if (r == 1 || r == 3) RoadClass.ARTERIAL else RoadClass.LOCAL
                builder.addEdge(gridIds[r][c], gridIds[r][c + 1], ewNames[r], rc)
            }
        }
        for (r in 0 until 4) {
            for (c in 0 until 5) {
                val rc = if (c == 2) RoadClass.HIGHWAY else if (c == 1 || c == 3) RoadClass.ARTERIAL else RoadClass.LOCAL
                builder.addEdge(gridIds[r][c], gridIds[r + 1][c], nsNames[c], rc)
            }
        }
        // Jalan Tol lingkar luar khusus mobil/bus
        builder.addEdge(gridIds[0][0], gridIds[0][4], "Jl. Tol Lingkar Kota", RoadClass.HIGHWAY, speedLimitKmh = 95, isTollRoad = true)
        // Gang khusus motor (pintasan antar-blok)
        builder.addEdge(gridIds[1][1], gridIds[2][2], "Gg. Pintas Tengah", RoadClass.ALLEY)
        builder.addEdge(gridIds[2][1], gridIds[3][2], "Gg. Melati Pintas", RoadClass.ALLEY)
        builder.addEdge(gridIds[1][2], gridIds[2][3], "Gg. Kampung Baru", RoadClass.ALLEY)
        builder.addEdge(gridIds[2][3], gridIds[3][4], "Gg. Kancil Dalam", RoadClass.ALLEY)

        builder.addRectZone("${regionId}_water", waterName, LandZoneType.WATER, 780.0, -240.0, 220.0, 950.0)
        builder.addRectZone("${regionId}_park", parkName, LandZoneType.PARK, -240.0, 260.0, 240.0, 200.0)

        landmarks.forEachIndexed { idx, lm ->
            val east = when (idx) {
                0 -> 260.0
                1 -> -260.0
                else -> 280.0
            }
            val north = when (idx) {
                0 -> 280.0
                1 -> -260.0
                else -> 820.0
            }
            builder.addBuildingRect("${regionId}_lm_$idx", lm, east, north, 175.0, 130.0, 46f + idx * 14f, isLandmark = true)
        }

        val blocks = listOf(
            Triple(-780.0, -780.0, 32f), Triple(-780.0, 780.0, 28f),
            Triple(260.0, -780.0, 40f), Triple(780.0, 780.0, 34f)
        )
        blocks.forEachIndexed { idx, (e, n, h) ->
            builder.addBuildingRect("${regionId}_blk_$idx", null, e, n, 115.0, 105.0, h)
        }

        return builder.build(
            name = name,
            subtitle = subtitle,
            sizeMb = sizeMb,
            pois = pois,
            defaultStartNodeId = "${regionId}_n_1_2"
        )
    }

    private class CityGraphBuilder(
        private val regionId: String,
        private val originLat: Double,
        private val originLon: Double
    ) {
        private val nodes = mutableListOf<MapNode>()
        private val edges = mutableListOf<MapEdge>()
        private val buildings = mutableListOf<BuildingFootprint3D>()
        private val zones = mutableListOf<LandZone>()
        private var edgeCounter = 0

        fun addNode(id: String, lat: Double, lon: Double): String {
            nodes += MapNode(id, lat, lon)
            return id
        }

        fun addOffsetNode(id: String, eastM: Double, northM: Double): String {
            val pt = GeoMath.offsetByMeters(originLat, originLon, eastM, northM)
            nodes += MapNode(id, pt.lat, pt.lon)
            return id
        }

        fun addEdge(
            fromId: String,
            toId: String,
            roadName: String,
            roadClass: RoadClass,
            speedLimitKmh: Int = roadClass.defaultSpeedLimitKmh,
            isTollRoad: Boolean = false
        ) {
            edgeCounter++
            edges += MapEdge(
                id = "${regionId}_e_$edgeCounter",
                fromId = fromId,
                toId = toId,
                roadName = roadName,
                roadClass = roadClass,
                speedLimitKmh = speedLimitKmh,
                isTollRoad = isTollRoad
            )
        }

        fun addZone(id: String, name: String, type: LandZoneType, polygon: List<LatLon>) {
            zones += LandZone(id, name, type, polygon)
        }

        fun addRectZone(
            id: String,
            name: String,
            type: LandZoneType,
            eastM: Double,
            northM: Double,
            widthM: Double,
            depthM: Double
        ) {
            zones += LandZone(
                id = id,
                name = name,
                type = type,
                polygon = rectAround(originLat, originLon, eastM, northM, widthM, depthM)
            )
        }

        fun addBuildingRect(
            id: String,
            name: String?,
            eastM: Double,
            northM: Double,
            widthM: Double,
            depthM: Double,
            heightMeters: Float,
            isLandmark: Boolean = false
        ) {
            buildings += BuildingFootprint3D(
                id = id,
                name = name,
                polygon = rectAround(originLat, originLon, eastM, northM, widthM, depthM),
                heightMeters = heightMeters,
                isLandmark = isLandmark
            )
        }

        fun build(
            name: String,
            subtitle: String,
            sizeMb: Int,
            pois: List<OfflinePoi>,
            defaultStartNodeId: String
        ): OfflineCityVectorPack = OfflineCityVectorPack(
            regionId = regionId,
            name = name,
            subtitle = subtitle,
            center = LatLon(originLat, originLon),
            sizeMb = sizeMb,
            nodes = nodes,
            edges = edges,
            buildings = buildings,
            landZones = zones,
            pois = pois,
            defaultStartNodeId = defaultStartNodeId
        )
    }
}
