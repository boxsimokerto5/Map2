package com.example

import androidx.room.Room
import com.example.data.local.SavedPlaceEntity
import com.example.data.local.VeloWayDatabase
import com.example.map.GeoMath
import com.example.map.HybridAddressSearchRepository
import com.example.map.IndonesianAddressParser
import com.example.map.LatLon
import com.example.map.ManeuverType
import com.example.map.MapCamera3D
import com.example.map.OfflineCityPackCatalog
import com.example.map.OfflineRouter
import com.example.map.PoiCategory
import com.example.map.Projection3D
import com.example.map.RoadClass
import com.example.map.VehicleAvatar
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.robolectric.RuntimeEnvironment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OfflineRouterTest {

    @Test
    fun surabayaOfflineRouter_computesPrimaryAndAlternateRoutes() {
        val pack = OfflineCityPackCatalog.getPack("surabaya_center")
        val origin = LatLon(-7.2674, 112.7410)
        val gubengPoi = pack.pois.first { it.id == "sby_gubeng" }

        val routes = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = LatLon(gubengPoi.lat, gubengPoi.lon),
            destinationName = gubengPoi.name,
            destinationAddress = gubengPoi.address,
            hazards = OfflineCityPackCatalog.initialHazards().filter { it.regionId == "surabaya_center" },
            avoidHazards = true
        )

        assertTrue("Expected at least one computed route", routes.isNotEmpty())
        val primary = routes.first()
        assertTrue(primary.totalDistanceMeters > 300.0)
        assertTrue(primary.steps.size >= 3)
        assertEquals(ManeuverType.START, primary.steps.first().maneuver)
        assertEquals(ManeuverType.ARRIVE, primary.steps.last().maneuver)
    }

    @Test
    fun vehicleSpecificRouting_enforcesStrictRoadAccessPerVehicle() {
        val pack = OfflineCityPackCatalog.getPack("surabaya_center")
        val originNode = pack.nodeMap["n_1_1"]!!
        val destNode = pack.nodeMap["n_2_2"]!!
        val origin = LatLon(originNode.lat, originNode.lon)
        val destination = LatLon(destNode.lat, destNode.lon)

        val busRoutes = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Tunjungan",
            destinationAddress = "Jl. Tunjungan",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.BUS
        )
        val carRoutes = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Tunjungan",
            destinationAddress = "Jl. Tunjungan",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.CAR
        )
        val motorRoutes = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Tunjungan",
            destinationAddress = "Jl. Tunjungan",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.MOTOR
        )

        assertTrue(busRoutes.isNotEmpty())
        assertTrue(carRoutes.isNotEmpty())
        assertTrue(motorRoutes.isNotEmpty())

        val busPrimary = busRoutes.first()
        val carPrimary = carRoutes.first()
        val motorPrimary = motorRoutes.first()

        val alleyNames = pack.edges.filter { it.roadClass == RoadClass.ALLEY }.map { it.roadName }.toSet()
        val localOnlyNames = pack.edges.filter { it.roadClass == RoadClass.LOCAL }.map { it.roadName }.toSet()

        assertTrue(
            "Bus route must never enter alleys",
            busPrimary.steps.none { it.roadName in alleyNames }
        )
        assertTrue(
            "Bus route must never enter local-only streets",
            busPrimary.steps.none { it.roadName in localOnlyNames }
        )
        assertTrue(
            "Car route must never enter motorcycle alleys",
            carPrimary.steps.none { it.roadName in alleyNames }
        )
        assertTrue(
            "Motor route should use motorcycle gang shortcut across block",
            motorPrimary.usesAlleyShortcut && motorPrimary.totalDistanceMeters < carPrimary.totalDistanceMeters
        )
    }

    @Test
    fun allIndonesianRegions_areRoutableForBusCarAndMotor() {
        val regions = OfflineCityPackCatalog.initialOfflineRegions()
        assertEquals(12, regions.size)
        assertTrue(regions.all { it.isDownloaded })
        OfflineCityPackCatalog.allPacks.forEach { pack ->
            val start = pack.nodeMap[pack.defaultStartNodeId]!!
            val poi = pack.pois.first()
            VehicleAvatar.entries.forEach { avatar ->
                val routes = OfflineRouter.findRoutes(
                    pack = pack,
                    origin = LatLon(start.lat, start.lon),
                    destination = LatLon(poi.lat, poi.lon),
                    destinationName = poi.name,
                    destinationAddress = poi.address,
                    hazards = emptyList(),
                    avoidHazards = false,
                    vehicleAvatar = avatar
                )
                assertTrue("Expected routable offline graph for ${pack.name} with $avatar", routes.isNotEmpty())
            }
        }
    }

    @Test
    fun projection3D_elevatedBuildingProjectsHigherThanGroundBase() {
        val camera = MapCamera3D(
            centerLat = -7.2620,
            centerLon = 112.7410,
            bearingDeg = 0f,
            pitchDeg = 58f,
            zoom = 1.0f
        )
        val proj = Projection3D(camera, 1080f, 2200f)
        val base = proj.project(-7.2600, 112.7410, elevationMeters = 0f)
        val roof = proj.project(-7.2600, 112.7410, elevationMeters = 60f)

        assertNotNull(base)
        assertNotNull(roof)
        assertTrue("3D roof must project higher (smaller Y) than ground base", roof!!.y < base!!.y)
    }

    @Test
    fun proceduralFallbackPack_generatesNavigableGrid() {
        val pack = OfflineCityPackCatalog.buildProceduralPackAround(-8.6500, 115.2167)
        val poi = pack.pois.first()
        val routes = OfflineRouter.findRoutes(
            pack = pack,
            origin = pack.center,
            destination = LatLon(poi.lat, poi.lon),
            destinationName = poi.name,
            destinationAddress = poi.address,
            hazards = emptyList(),
            avoidHazards = false
        )
        assertTrue(routes.isNotEmpty())
        assertTrue(GeoMath.haversineMeters(pack.center, LatLon(poi.lat, poi.lon)) > 100.0)
    }

    @Test
    fun indonesianAddressParser_parsesStreetNumberAndCity() {
        val parsed = IndonesianAddressParser.parse("jl kenjeran no 85 surabaya")
        assertEquals("jalan kenjeran", parsed.streetQuery)
        assertEquals("85", parsed.houseNumber)
        assertEquals("surabaya_center", parsed.cityHint)

        val bare = IndonesianAddressParser.parse("Jl. Basuki Rahmat 12")
        assertEquals("jalan basuki rahmat", bare.streetQuery)
        assertEquals("12", bare.houseNumber)
    }

    @Test
    fun hybridSearch_findsOfflineStreetWithHouseNumberInterpolation() {
        val repo = HybridAddressSearchRepository(RuntimeEnvironment.getApplication())
        val surabaya = OfflineCityPackCatalog.getPack("surabaya_center")
        val hits = repo.searchOfflineStreets("Jl. Basuki Rahmat No. 45 Surabaya", surabaya)
        assertTrue("Expected offline street match for Basuki Rahmat", hits.isNotEmpty())
        assertTrue(hits.first().title.contains("45"))
    }

    @Test
    fun savedPlaceDao_savesCustomAddressAndSwitchesHomeWorkShortcuts() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            VeloWayDatabase::class.java
        ).allowMainThreadQueries().build()

        try {
            val dao = db.savedPlaceDao()
            dao.insertMissing(OfflineCityPackCatalog.initialSavedPlaces())

            dao.clearShortcutTag("RUMAH")
            val customHome = SavedPlaceEntity(
                id = "custom_kenjeran_85",
                name = "Jl. Kenjeran No. 85",
                category = PoiCategory.HOME_WORK.name,
                address = "Simokerto, Surabaya, Jawa Timur",
                lat = -7.2458,
                lon = 112.7579,
                regionId = "surabaya_center",
                isFavorite = true,
                shortcutTag = "RUMAH",
                lastVisitedAt = System.currentTimeMillis()
            )
            dao.upsert(customHome)

            dao.clearShortcutTag("KANTOR")
            dao.assignShortcutTag("sby_gubeng", "KANTOR")

            val allAfterUpdate = dao.observeAll().first()
            val homes = allAfterUpdate.filter { it.shortcutTag == "RUMAH" }
            val works = allAfterUpdate.filter { it.shortcutTag == "KANTOR" }

            assertEquals(1, homes.size)
            assertEquals("custom_kenjeran_85", homes.first().id)
            assertEquals(1, works.size)
            assertEquals("sby_gubeng", works.first().id)

            dao.deleteById("custom_kenjeran_85")
            val afterDelete = dao.observeAll().first()
            assertFalse(afterDelete.any { it.id == "custom_kenjeran_85" })
        } finally {
            db.close()
        }
    }

    @Test
    fun motorAndAvoidTollsRouting_excludesTollAndFlyoverEdgesWhileCarUsesTollsWhenAllowed() {
        val pack = OfflineCityPackCatalog.getPack("surabaya_center")
        val start = pack.nodeMap["n_0_0"]!!
        val end = pack.nodeMap["n_4_4"]!!
        val origin = LatLon(start.lat, start.lon)
        val destination = LatLon(end.lat, end.lon)

        val carWithTolls = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Sudut Timur",
            destinationAddress = "Surabaya",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.CAR,
            avoidTolls = false
        ).first()

        val carAvoidTolls = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Sudut Timur",
            destinationAddress = "Surabaya",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.CAR,
            avoidTolls = true
        ).first()

        val busAvoidTolls = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Sudut Timur",
            destinationAddress = "Surabaya",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.BUS,
            avoidTolls = true
        ).first()

        val motorAutoNoTolls = OfflineRouter.findRoutes(
            pack = pack,
            origin = origin,
            destination = destination,
            destinationName = "Sudut Timur",
            destinationAddress = "Surabaya",
            hazards = emptyList(),
            avoidHazards = false,
            vehicleAvatar = VehicleAvatar.MOTOR,
            avoidTolls = false
        ).first()

        assertTrue("Car with tolls enabled should take expressway toll edge", carWithTolls.usesTollRoad)
        assertTrue(carWithTolls.tollRoadNames.any { it.contains("Tol", ignoreCase = true) })

        assertFalse("Car with avoidTolls=true must avoid toll edges", carAvoidTolls.usesTollRoad)
        assertTrue(carAvoidTolls.steps.none { it.roadName.contains("Tol", ignoreCase = true) })

        assertFalse("Bus with avoidTolls=true must avoid toll edges", busAvoidTolls.usesTollRoad)
        assertTrue(busAvoidTolls.steps.none { it.roadName.contains("Tol", ignoreCase = true) })

        assertFalse("Motor must automatically avoid toll edges even when avoidTolls=false", motorAutoNoTolls.usesTollRoad)
        assertTrue(motorAutoNoTolls.steps.none { it.roadName.contains("Tol", ignoreCase = true) })
        assertTrue(motorAutoNoTolls.accessSummary.contains("Bebas Tol", ignoreCase = true))
    }

    @Test
    fun allCityPacks_includeMosqueAndFoodPoisForAlongRouteSearch() {
        OfflineCityPackCatalog.allPacks.forEach { pack ->
            assertTrue(
                "Expected at least one MOSQUE POI in ${pack.name}",
                pack.pois.any { it.category == PoiCategory.MOSQUE }
            )
            assertTrue(
                "Expected at least one FUEL POI in ${pack.name}",
                pack.pois.any { it.category == PoiCategory.FUEL }
            )
            assertTrue(
                "Expected at least one FOOD POI in ${pack.name}",
                pack.pois.any { it.category == PoiCategory.FOOD }
            )
        }
    }
}

