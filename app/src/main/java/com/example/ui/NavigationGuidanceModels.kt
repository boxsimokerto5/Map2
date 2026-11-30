package com.example.ui

import com.example.map.ManeuverType
import com.example.map.RoadClass
import com.example.map.RouteStep
import kotlin.math.roundToInt

enum class TurnUrgency {
    NORMAL,
    APPROACHING,
    IMMINENT
}

data class LaneGuidanceInfo(
    val upcomingTurnStep: RouteStep,
    val afterTurnStep: RouteStep?,
    val distanceToTurnMeters: Double,
    val laneCount: Int,
    val laneManeuvers: List<ManeuverType>,
    val recommendedLanes: Set<Int>,
    val urgency: TurnUrgency,
    val laneWarningTitle: String,
    val turnAlertSubtitle: String,
    val approachProgress: Float
)

enum class GpsSignalQuality {
    SIMULATING,
    NO_PERMISSION,
    SEARCHING,
    WEAK,
    GOOD,
    ACCURATE
}

data class GpsVisualStatus(
    val quality: GpsSignalQuality,
    val label: String,
    val shortLabel: String,
    val detailText: String,
    val signalBars: Int,
    val isPulsing: Boolean
)

fun computeLaneGuidance(state: NavUiState): LaneGuidanceInfo? {
    if (state.navPhase != NavPhase.NAVIGATING) return null
    val route = state.selectedRoute ?: return null
    val steps = route.steps
    if (steps.isEmpty()) return null

    val currentIdx = state.activeStepIndex.coerceIn(0, steps.lastIndex)
    val nextIdx = (currentIdx + 1).coerceAtMost(steps.lastIndex)

    // Look ahead past consecutive STRAIGHT nodes to find the actual upcoming turn or arrival
    var upcomingTurnIdx = nextIdx
    for (i in nextIdx..steps.lastIndex) {
        val m = steps[i].maneuver
        if (m != ManeuverType.STRAIGHT && m != ManeuverType.START) {
            upcomingTurnIdx = i
            break
        }
        upcomingTurnIdx = i
    }

    val upcomingTurnStep = steps[upcomingTurnIdx]
    var distanceToTurn = state.distanceToNextTurnMeters.coerceAtLeast(0.0)
    if (upcomingTurnIdx > nextIdx) {
        for (i in nextIdx until upcomingTurnIdx) {
            distanceToTurn += steps[i].distanceToNextMeters
        }
    }

    // Find the meaningful maneuver after the upcoming turn
    val afterTurnStep = if (upcomingTurnIdx < steps.lastIndex) {
        ((upcomingTurnIdx + 1)..steps.lastIndex)
            .map { steps[it] }
            .firstOrNull { it.maneuver != ManeuverType.STRAIGHT && it.maneuver != ManeuverType.START }
            ?: steps.getOrNull(upcomingTurnIdx + 1)
    } else {
        null
    }

    val currentRoadClass = state.activePack.edges
        .firstOrNull { it.roadName.equals(state.currentRoadName, ignoreCase = true) }
        ?.roadClass
        ?: when {
            state.speedLimitKmh >= 70 -> RoadClass.HIGHWAY
            state.speedLimitKmh >= 50 -> RoadClass.ARTERIAL
            state.speedLimitKmh >= 38 -> RoadClass.LOCAL
            else -> RoadClass.ALLEY
        }

    val laneCount = when (currentRoadClass) {
        RoadClass.HIGHWAY -> 4
        RoadClass.ARTERIAL -> 3
        RoadClass.LOCAL -> 2
        RoadClass.ALLEY -> 1
    }

    val maneuver = upcomingTurnStep.maneuver
    val (laneManeuvers, recommendedLanes, laneBaseAction) = buildLaneConfiguration(
        laneCount = laneCount,
        maneuver = maneuver
    )

    val urgency = when {
        maneuver == ManeuverType.STRAIGHT || maneuver == ManeuverType.START -> TurnUrgency.NORMAL
        distanceToTurn <= 65.0 -> TurnUrgency.IMMINENT
        distanceToTurn <= 175.0 -> TurnUrgency.APPROACHING
        else -> TurnUrgency.NORMAL
    }

    val distText = formatDistanceMeters(distanceToTurn, state.preferences.distanceUnit)
    val laneWarningTitle = when (urgency) {
        TurnUrgency.IMMINENT -> when (maneuver) {
            ManeuverType.ARRIVE -> "Tujuan di Depan • Menepi di Lajur Kanan"
            ManeuverType.ROUNDABOUT -> "Masuk Bundaran Sekarang!"
            else -> "${shortManeuverAction(maneuver)} Sekarang! • $laneBaseAction"
        }
        TurnUrgency.APPROACHING -> when (maneuver) {
            ManeuverType.ARRIVE -> "Bersiap Tiba ($distText) • $laneBaseAction"
            else -> "Siap ${shortManeuverAction(maneuver)} ($distText) • $laneBaseAction"
        }
        TurnUrgency.NORMAL -> laneBaseAction
    }

    val turnAlertSubtitle = when (maneuver) {
        ManeuverType.ARRIVE -> "${upcomingTurnStep.instruction} ($distText)"
        ManeuverType.STRAIGHT, ManeuverType.START -> "Ikuti ${upcomingTurnStep.roadName}"
        else -> "${upcomingTurnStep.instruction} • $distText"
    }

    val approachProgress = when {
        maneuver == ManeuverType.STRAIGHT || maneuver == ManeuverType.START -> 0f
        distanceToTurn > 250.0 -> 0f
        else -> (1f - (distanceToTurn / 250.0).toFloat()).coerceIn(0.08f, 1f)
    }

    return LaneGuidanceInfo(
        upcomingTurnStep = upcomingTurnStep,
        afterTurnStep = afterTurnStep,
        distanceToTurnMeters = distanceToTurn,
        laneCount = laneCount,
        laneManeuvers = laneManeuvers,
        recommendedLanes = recommendedLanes,
        urgency = urgency,
        laneWarningTitle = laneWarningTitle,
        turnAlertSubtitle = turnAlertSubtitle,
        approachProgress = approachProgress
    )
}

private fun buildLaneConfiguration(
    laneCount: Int,
    maneuver: ManeuverType
): Triple<List<ManeuverType>, Set<Int>, String> {
    if (laneCount == 1) {
        return Triple(
            listOf(maneuver),
            setOf(0),
            when (maneuver) {
                ManeuverType.LEFT, ManeuverType.SHARP_LEFT, ManeuverType.SLIGHT_LEFT -> "Jalur tunggal • Siap belok kiri"
                ManeuverType.RIGHT, ManeuverType.SHARP_RIGHT, ManeuverType.SLIGHT_RIGHT -> "Jalur tunggal • Siap belok kanan"
                ManeuverType.ARRIVE -> "Jalur tunggal • Tujuan di depan"
                else -> "Tetap di jalur utama"
            }
        )
    }

    return when (maneuver) {
        ManeuverType.SHARP_LEFT, ManeuverType.LEFT -> {
            val arrows = List(laneCount) { idx ->
                when {
                    idx == 0 -> maneuver
                    idx == laneCount - 1 -> ManeuverType.RIGHT
                    else -> ManeuverType.STRAIGHT
                }
            }
            Triple(arrows, setOf(0), "Ambil lajur paling kiri")
        }
        ManeuverType.SLIGHT_LEFT -> {
            val arrows = List(laneCount) { idx ->
                when {
                    idx == 0 -> ManeuverType.SLIGHT_LEFT
                    idx == 1 && laneCount >= 3 -> ManeuverType.SLIGHT_LEFT
                    idx == laneCount - 1 -> ManeuverType.RIGHT
                    else -> ManeuverType.STRAIGHT
                }
            }
            val rec = if (laneCount >= 3) setOf(0, 1) else setOf(0)
            Triple(arrows, rec, "Gunakan lajur kiri")
        }
        ManeuverType.SHARP_RIGHT, ManeuverType.RIGHT -> {
            val arrows = List(laneCount) { idx ->
                when {
                    idx == laneCount - 1 -> maneuver
                    idx == 0 -> ManeuverType.LEFT
                    else -> ManeuverType.STRAIGHT
                }
            }
            Triple(arrows, setOf(laneCount - 1), "Ambil lajur paling kanan")
        }
        ManeuverType.SLIGHT_RIGHT -> {
            val arrows = List(laneCount) { idx ->
                when {
                    idx == laneCount - 1 -> ManeuverType.SLIGHT_RIGHT
                    idx == laneCount - 2 && laneCount >= 3 -> ManeuverType.SLIGHT_RIGHT
                    idx == 0 -> ManeuverType.LEFT
                    else -> ManeuverType.STRAIGHT
                }
            }
            val rec = if (laneCount >= 3) setOf(laneCount - 2, laneCount - 1) else setOf(laneCount - 1)
            Triple(arrows, rec, "Gunakan lajur kanan")
        }
        ManeuverType.ROUNDABOUT -> {
            val arrows = List(laneCount) { idx ->
                if (idx <= laneCount / 2) ManeuverType.ROUNDABOUT else ManeuverType.STRAIGHT
            }
            Triple(arrows, setOf(0, (laneCount - 1).coerceAtMost(1)), "Pilih lajur bundaran")
        }
        ManeuverType.ARRIVE -> {
            val arrows = List(laneCount) { idx ->
                if (idx == laneCount - 1) ManeuverType.ARRIVE else ManeuverType.STRAIGHT
            }
            Triple(arrows, setOf(laneCount - 1), "Bersiap menepi di lajur kanan")
        }
        ManeuverType.STRAIGHT, ManeuverType.START -> {
            val arrows = List(laneCount) { ManeuverType.STRAIGHT }
            val rec = when (laneCount) {
                4 -> setOf(1, 2)
                3 -> setOf(1)
                else -> setOf(0, 1)
            }
            Triple(arrows, rec, "Pertahankan lajur lurus")
        }
    }
}

private fun shortManeuverAction(maneuver: ManeuverType): String = when (maneuver) {
    ManeuverType.LEFT -> "Belok Kiri"
    ManeuverType.SHARP_LEFT -> "Belok Tajam Kiri"
    ManeuverType.SLIGHT_LEFT -> "Ambil Kiri"
    ManeuverType.RIGHT -> "Belok Kanan"
    ManeuverType.SHARP_RIGHT -> "Belok Tajam Kanan"
    ManeuverType.SLIGHT_RIGHT -> "Ambil Kanan"
    ManeuverType.ROUNDABOUT -> "Masuk Bundaran"
    ManeuverType.ARRIVE -> "Tiba di Tujuan"
    ManeuverType.STRAIGHT, ManeuverType.START -> "Lurus Terus"
}

fun computeGpsVisualStatus(state: NavUiState): GpsVisualStatus {
    if (state.isSimulatingDrive) {
        return GpsVisualStatus(
            quality = GpsSignalQuality.SIMULATING,
            label = "Simulasi Rute",
            shortLabel = "Simulasi",
            detailText = "Mode simulasi perjalanan aktif",
            signalBars = 3,
            isPulsing = true
        )
    }
    if (!state.hasLocationPermission) {
        return GpsVisualStatus(
            quality = GpsSignalQuality.NO_PERMISSION,
            label = "GPS Nonaktif",
            shortLabel = "Izin GPS",
            detailText = "Izin lokasi dibutuhkan untuk sinyal GPS",
            signalBars = 0,
            isPulsing = false
        )
    }
    if (!state.hasRealGpsFix) {
        return GpsVisualStatus(
            quality = GpsSignalQuality.SEARCHING,
            label = "Mencari Sinyal...",
            shortLabel = "Mencari",
            detailText = "Menunggu kunci satelit GPS perangkat",
            signalBars = 1,
            isPulsing = true
        )
    }
    val accuracy = state.gpsAccuracyMeters.roundToInt().coerceAtLeast(1)
    return when {
        accuracy <= 10 -> GpsVisualStatus(
            quality = GpsSignalQuality.ACCURATE,
            label = "Akurat ±$accuracy m",
            shortLabel = "±$accuracy m",
            detailText = "Sinyal GPS sangat akurat (±$accuracy meter)",
            signalBars = 3,
            isPulsing = false
        )
        accuracy <= 25 -> GpsVisualStatus(
            quality = GpsSignalQuality.GOOD,
            label = "GPS Baik ±$accuracy m",
            shortLabel = "±$accuracy m",
            detailText = "Sinyal GPS stabil (±$accuracy meter)",
            signalBars = 2,
            isPulsing = false
        )
        else -> GpsVisualStatus(
            quality = GpsSignalQuality.WEAK,
            label = "Sinyal Lemah ±$accuracy m",
            shortLabel = "±$accuracy m",
            detailText = "Sinyal GPS lemah — perkiraan posisi ±$accuracy m",
            signalBars = 1,
            isPulsing = true
        )
    }
}
