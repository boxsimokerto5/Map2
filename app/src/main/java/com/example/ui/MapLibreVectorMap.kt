package com.example.ui

import android.graphics.Color as AndroidColor
import android.graphics.PointF
import android.graphics.RectF
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.HazardReportEntity
import com.example.map.ComputedRoute
import com.example.map.GeoMath
import com.example.map.HazardType
import com.example.map.LandZoneType
import com.example.map.LatLon
import com.example.map.MapCamera3D
import com.example.map.MapLibreStyles
import com.example.map.OfflineCityVectorPack
import com.example.map.OfflinePoi
import com.example.map.PoiCategory
import com.example.map.RoadClass
import com.example.map.VehicleAvatar
import com.example.map.WaypointStop
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillExtrusionLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

private const val SRC_OFFLINE_ZONES = "veloway-offline-zones-src"
private const val SRC_OFFLINE_ROADS = "veloway-offline-roads-src"
private const val SRC_OFFLINE_BUILDINGS = "veloway-offline-buildings-src"
private const val SRC_ALT_ROUTES = "veloway-alt-routes-src"
private const val SRC_ACTIVE_ROUTE = "veloway-active-route-src"
private const val SRC_WAYPOINTS = "veloway-waypoints-src"
private const val SRC_PIN = "veloway-pin-src"
private const val SRC_POIS = "veloway-pois-src"
private const val SRC_HAZARDS = "veloway-hazards-src"
private const val SRC_VEHICLE = "veloway-vehicle-src"

private const val LYR_OFFLINE_PARKS = "veloway-offline-parks-lyr"
private const val LYR_OFFLINE_WATER = "veloway-offline-water-lyr"
private const val LYR_OFFLINE_ROADS = "veloway-offline-roads-lyr"
private const val LYR_OFFLINE_ROAD_LABELS = "veloway-offline-road-labels-lyr"
private const val LYR_OFFLINE_BUILDINGS = "veloway-offline-buildings-lyr"
private const val LYR_OSM_3D_BUILDINGS = "veloway-osm-3d-buildings"
private const val LYR_ALT_ROUTES = "veloway-alt-routes-lyr"
private const val LYR_ACTIVE_ROUTE_CASING = "veloway-active-route-casing-lyr"
private const val LYR_ACTIVE_ROUTE = "veloway-active-route-lyr"
private const val LYR_WAYPOINTS = "veloway-waypoints-lyr"
private const val LYR_PIN = "veloway-pin-lyr"
private const val LYR_POIS = "veloway-pois-lyr"
private const val LYR_HAZARDS = "veloway-hazards-lyr"
private const val LYR_VEHICLE = "veloway-vehicle-lyr"

private val VELOWAY_LAYER_PREFIX = "veloway-"

internal fun toMapLibreZoom(zoomFactor: Float): Double {
    val clamped = zoomFactor.toDouble().coerceIn(0.18, 4.2)
    return (15.55 + ln(clamped) / ln(2.0)).coerceIn(4.0, 19.5)
}

internal fun fromMapLibreZoom(mlZoom: Double): Float {
    return 2.0.pow(mlZoom - 15.55).toFloat().coerceIn(0.18f, 4.2f)
}

private val TEXT_FONT_ARRAY_REGEX = Regex(""""text-font"\s*:\s*\[([^\]]+)]""")
private val QUOTED_STRING_REGEX = Regex(""""([^"]+)"""")

internal fun resolveHostedFontStack(styleJson: String?): Array<String> {
    if (!styleJson.isNullOrBlank()) {
        val candidates = TEXT_FONT_ARRAY_REGEX.findAll(styleJson).mapNotNull { match ->
            val fonts = QUOTED_STRING_REGEX.findAll(match.groupValues[1])
                .map { it.groupValues[1].trim() }
                .filter {
                    it.isNotEmpty() &&
                        !it.contains("Open Sans", ignoreCase = true) &&
                        !it.contains("Arial Unicode", ignoreCase = true)
                }
                .toList()
            fonts.takeIf { it.isNotEmpty() }
        }.toList()

        val preferred = candidates.firstOrNull { stack ->
            stack.any { it.contains("Regular", ignoreCase = true) || it.contains("Medium", ignoreCase = true) }
        } ?: candidates.firstOrNull()

        if (preferred != null) {
            return preferred.toTypedArray()
        }
    }
    // OpenFreeMap (liberty & dark) hosts Noto Sans glyph PBFs rather than MapLibre's default Open Sans stack.
    return arrayOf("Noto Sans Regular")
}

@Composable
fun MapLibreVectorMap(
    pack: OfflineCityVectorPack,
    camera: MapCamera3D,
    nightMode: Boolean,
    vehiclePosition: LatLon,
    vehicleBearingDeg: Float,
    vehicleAvatar: VehicleAvatar,
    routeOptions: List<ComputedRoute>,
    selectedRouteIndex: Int,
    hazards: List<HazardReportEntity>,
    droppedPin: DroppedMapPin? = null,
    waypoints: List<WaypointStop> = emptyList(),
    selectedPoiId: String? = null,
    hiddenPoiCategories: Set<PoiCategory> = emptySet(),
    hiddenHazardTypes: Set<HazardType> = emptySet(),
    showStreetLabels: Boolean = true,
    show3DBuildings: Boolean = true,
    isInPipMode: Boolean = false,
    topOverlayPaddingDp: Float = 0f,
    bottomOverlayPaddingDp: Float = 0f,
    onDirectCameraGesture: (lat: Double, lon: Double, zoomFactor: Float, bearingDeg: Float, pitchDeg: Float) -> Unit,
    onPoiTapped: (OfflinePoi) -> Unit,
    onHazardTapped: (HazardReportEntity) -> Unit,
    onDroppedPinTapped: () -> Unit = {},
    onVehicleTapped: () -> Unit = {},
    onMapLongPress: (LatLon) -> Unit = {},
    onMapTapDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    remember { MapLibre.getInstance(context) }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleLoadedVersion by remember { mutableStateOf(0) }
    var loadedNightMode by remember { mutableStateOf<Boolean?>(null) }
    var usingOfflineFallback by remember { mutableStateOf(false) }

    val latestNightMode by rememberUpdatedState(nightMode)
    val latestPack by rememberUpdatedState(pack)
    val latestCamera by rememberUpdatedState(camera)
    val latestPois by rememberUpdatedState(pack.pois)
    val latestHiddenPoiCategories by rememberUpdatedState(hiddenPoiCategories)
    val latestHazards by rememberUpdatedState(hazards)
    val latestOnCameraGesture by rememberUpdatedState(onDirectCameraGesture)
    val latestOnPoiTapped by rememberUpdatedState(onPoiTapped)
    val latestOnHazardTapped by rememberUpdatedState(onHazardTapped)
    val latestOnPinTapped by rememberUpdatedState(onDroppedPinTapped)
    val latestOnVehicleTapped by rememberUpdatedState(onVehicleTapped)
    val latestOnLongPress by rememberUpdatedState(onMapLongPress)
    val latestOnTapDismiss by rememberUpdatedState(onMapTapDismiss)
    val latestIsInPipMode by rememberUpdatedState(isInPipMode)
    val latestTopOverlayDp = rememberUpdatedState(topOverlayPaddingDp)
    val latestBottomOverlayDp = rememberUpdatedState(bottomOverlayPaddingDp)

    var isUserDragging by remember { mutableStateOf(false) }
    var isProgrammaticMove by remember { mutableStateOf(false) }
    var isFlyInAnimating by remember { mutableStateOf(false) }
    var lastAppliedTopPad by remember { mutableStateOf(-1) }
    var lastAppliedBottomPad by remember { mutableStateOf(-1) }
    var viewHeightPx by remember { mutableStateOf(0) }

    val visiblePois = remember(pack.pois, hiddenPoiCategories) {
        pack.pois.filterNot { it.category in hiddenPoiCategories }
    }
    val regionalHazards = remember(hazards, pack.regionId, hiddenHazardTypes) {
        hazards.filter { hz ->
            val type = HazardType.entries.firstOrNull { it.name == hz.type }
            hz.regionId == pack.regionId && (type == null || type !in hiddenHazardTypes)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> if (!latestIsInPipMode) mapView.onPause()
                Lifecycle.Event.ON_STOP -> {
                    mapView.onPause()
                    mapView.onStop()
                }
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onStop()
            mapView.onDestroy()
        }
    }

    // Reload OpenFreeMap style when nightMode changes
    LaunchedEffect(mapRef, nightMode) {
        val map = mapRef ?: return@LaunchedEffect
        if (loadedNightMode == nightMode) return@LaunchedEffect
        loadedNightMode = nightMode
        usingOfflineFallback = false
        map.setStyle(Style.Builder().fromUri(MapLibreStyles.styleUrlFor(nightMode))) { style ->
            setupVeloWayStyle(
                context = context,
                style = style,
                nightMode = nightMode,
                isFallbackStyle = false
            )
            styleLoadedVersion++
        }
    }

    // Sync GeoJSON data & layer visibility whenever map data or filters change
    LaunchedEffect(
        mapRef,
        styleLoadedVersion,
        usingOfflineFallback,
        pack,
        routeOptions,
        selectedRouteIndex,
        visiblePois,
        regionalHazards,
        droppedPin,
        waypoints,
        selectedPoiId,
        hiddenPoiCategories,
        showStreetLabels,
        show3DBuildings
    ) {
        val map = mapRef ?: return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        if (!style.isFullyLoaded) return@LaunchedEffect

        updateGeoJsonSources(
            style = style,
            isFallbackStyle = usingOfflineFallback,
            pack = pack,
            routeOptions = routeOptions,
            selectedRouteIndex = selectedRouteIndex,
            visiblePois = visiblePois,
            regionalHazards = regionalHazards,
            droppedPin = droppedPin,
            waypoints = waypoints,
            selectedPoiId = selectedPoiId,
            vehiclePosition = vehiclePosition,
            vehicleBearingDeg = vehicleBearingDeg,
            vehicleAvatar = vehicleAvatar
        )

        applyMapLayerVisibility(
            style = style,
            showStreetLabels = showStreetLabels,
            show3DBuildings = show3DBuildings,
            hideOsmPois = hiddenPoiCategories.size == PoiCategory.entries.size
        )
    }

    // Persistent, non-canceling flow syncing camera + vehicle together to eliminate wobble/jitter
    LaunchedEffect(mapRef) {
        val map = mapRef ?: return@LaunchedEffect
        var lastAnimatedFocusNonce = latestCamera.focusNonce
        snapshotFlow {
            val rawTopPx = (latestTopOverlayDp.value * density.density).roundToInt().coerceAtLeast(0)
            val rawBottomPx = (latestBottomOverlayDp.value * density.density).roundToInt().coerceAtLeast(0)
            val maxPad = (viewHeightPx * 0.65f).toInt().coerceAtLeast(0)
            val totalPad = rawTopPx + rawBottomPx
            val pads = if (viewHeightPx > 0 && totalPad > maxPad && totalPad > 0) {
                val scale = maxPad.toFloat() / totalPad.toFloat()
                (rawTopPx * scale).toInt() to (rawBottomPx * scale).toInt()
            } else if (viewHeightPx > 0) {
                rawTopPx to rawBottomPx
            } else {
                0 to 0
            }
            Triple(
                camera,
                Triple(vehiclePosition, vehicleBearingDeg, vehicleAvatar),
                Triple(styleLoadedVersion, pads.first, pads.second)
            )
        }.collect { (cam, vehicleState, padState) ->
            val style = map.style
            if (style != null && style.isFullyLoaded) {
                val (vPos, vBearing, vAvatar) = vehicleState
                val vehicleFeature = Feature.fromGeometry(Point.fromLngLat(vPos.lon, vPos.lat)).apply {
                    addStringProperty("icon", MapLibreIconIds.vehicle(vAvatar))
                    addNumberProperty("bearing", GeoMath.normalizeAngle(vBearing))
                }
                style.getSourceAs<GeoJsonSource>(SRC_VEHICLE)
                    ?.setGeoJson(FeatureCollection.fromFeature(vehicleFeature))
            }

            val focusRequested = cam.focusNonce != lastAnimatedFocusNonce
            if (focusRequested) {
                lastAnimatedFocusNonce = cam.focusNonce
                isUserDragging = false
            } else if (isUserDragging || isFlyInAnimating) {
                return@collect
            }

            val (_, padTop, padBottom) = padState
            val prevBottomPad = lastAppliedBottomPad
            val paddingChanged = lastAppliedTopPad != padTop || lastAppliedBottomPad != padBottom
            if (paddingChanged) {
                lastAppliedTopPad = padTop
                lastAppliedBottomPad = padBottom
                @Suppress("DEPRECATION")
                map.setPadding(0, padTop, 0, padBottom)
            }

            val current = map.cameraPosition
            val targetZoom = toMapLibreZoom(cam.zoom)
            val targetBearing = GeoMath.normalizeAngle(cam.bearingDeg).toDouble()
            val targetTilt = cam.pitchDeg.coerceIn(0f, 60f).toDouble()
            val curLat = current.target?.latitude ?: 0.0
            val curLon = current.target?.longitude ?: 0.0
            val distM = GeoMath.haversineMeters(LatLon(curLat, curLon), LatLon(cam.centerLat, cam.centerLon))

            val needsUpdate = focusRequested ||
                paddingChanged ||
                distM > 0.12 ||
                abs(current.zoom - targetZoom) > 0.008 ||
                abs(GeoMath.shortestAngleDelta(current.bearing.toFloat(), targetBearing.toFloat())) > 0.35f ||
                abs(current.tilt - targetTilt) > 0.35

            if (needsUpdate) {
                val nextCam = CameraPosition.Builder()
                    .target(LatLng(cam.centerLat, cam.centerLon))
                    .zoom(targetZoom)
                    .bearing(targetBearing)
                    .tilt(targetTilt)
                    .build()
                val shouldAnimateSwoop = focusRequested ||
                    (paddingChanged && prevBottomPad >= 0 && abs(prevBottomPad - padBottom) > 24) ||
                    distM > 160.0 ||
                    abs(current.tilt - targetTilt) > 8.0 ||
                    abs(current.zoom - targetZoom) > 0.45
                isProgrammaticMove = true
                if (shouldAnimateSwoop) {
                    isFlyInAnimating = true
                    val animDurationMs = if (focusRequested) 620 else 380
                    map.animateCamera(
                        CameraUpdateFactory.newCameraPosition(nextCam),
                        animDurationMs,
                        object : MapLibreMap.CancelableCallback {
                            override fun onCancel() {
                                isFlyInAnimating = false
                                isProgrammaticMove = false
                            }
                            override fun onFinish() {
                                isFlyInAnimating = false
                                isProgrammaticMove = false
                            }
                        }
                    )
                } else {
                    map.moveCamera(CameraUpdateFactory.newCameraPosition(nextCam))
                    isProgrammaticMove = false
                }
            }
        }
    }

    AndroidView(
        factory = {
            mapView.apply {
                addOnDidFailLoadingMapListener {
                    if (!usingOfflineFallback) {
                        usingOfflineFallback = true
                        getMapAsync { map ->
                            map.setStyle(
                                Style.Builder().fromJson(buildOfflineFallbackStyleJson(latestNightMode))
                            ) { style ->
                                setupVeloWayStyle(
                                    context = context,
                                    style = style,
                                    nightMode = latestNightMode,
                                    isFallbackStyle = true
                                )
                                styleLoadedVersion++
                            }
                        }
                    }
                }

                getMapAsync { map ->
                    mapRef = map
                    map.uiSettings.apply {
                        isCompassEnabled = false
                        isLogoEnabled = false
                        isAttributionEnabled = true
                        isTiltGesturesEnabled = true
                        isRotateGesturesEnabled = true
                        isZoomGesturesEnabled = true
                        isScrollGesturesEnabled = true
                    }

                    val initialCam = CameraPosition.Builder()
                        .target(LatLng(latestCamera.centerLat, latestCamera.centerLon))
                        .zoom(toMapLibreZoom(latestCamera.zoom))
                        .bearing(GeoMath.normalizeAngle(latestCamera.bearingDeg).toDouble())
                        .tilt(latestCamera.pitchDeg.coerceIn(0f, 60f).toDouble())
                        .build()
                    map.moveCamera(CameraUpdateFactory.newCameraPosition(initialCam))

                    loadedNightMode = latestNightMode
                    map.setStyle(Style.Builder().fromUri(MapLibreStyles.styleUrlFor(latestNightMode))) { style ->
                        setupVeloWayStyle(
                            context = context,
                            style = style,
                            nightMode = latestNightMode,
                            isFallbackStyle = false
                        )
                        styleLoadedVersion++
                    }

                    map.addOnCameraMoveStartedListener { reason ->
                        if (reason == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE) {
                            isUserDragging = true
                            isFlyInAnimating = false
                            isProgrammaticMove = false
                        }
                    }
                    map.addOnCameraMoveListener {
                        if (isUserDragging && !isProgrammaticMove) {
                            val pos = map.cameraPosition
                            val target = pos.target ?: return@addOnCameraMoveListener
                            latestOnCameraGesture(
                                target.latitude,
                                target.longitude,
                                fromMapLibreZoom(pos.zoom),
                                GeoMath.normalizeAngle(pos.bearing.toFloat()),
                                pos.tilt.toFloat()
                            )
                        }
                    }
                    map.addOnCameraIdleListener {
                        isUserDragging = false
                    }

                    map.addOnMapClickListener { latLng ->
                        val screenPt: PointF = map.projection.toScreenLocation(latLng)
                        val hitRect = RectF(
                            screenPt.x - 42f,
                            screenPt.y - 42f,
                            screenPt.x + 42f,
                            screenPt.y + 42f
                        )

                        if (map.queryRenderedFeatures(hitRect, LYR_VEHICLE).isNotEmpty()) {
                            latestOnVehicleTapped()
                            return@addOnMapClickListener true
                        }
                        if (map.queryRenderedFeatures(hitRect, LYR_PIN).isNotEmpty()) {
                            latestOnPinTapped()
                            return@addOnMapClickListener true
                        }
                        val hazardHit = map.queryRenderedFeatures(hitRect, LYR_HAZARDS).firstOrNull()
                        val hazardId = hazardHit?.getStringProperty("id")
                        if (hazardId != null) {
                            val hz = latestHazards.firstOrNull { it.id == hazardId }
                            if (hz != null) {
                                latestOnHazardTapped(hz)
                                return@addOnMapClickListener true
                            }
                        }
                        val poiHit = map.queryRenderedFeatures(hitRect, LYR_POIS).firstOrNull()
                        val poiId = poiHit?.getStringProperty("id")
                        if (poiId != null) {
                            val poi = latestPois.firstOrNull { it.id == poiId }
                            if (poi != null) {
                                latestOnPoiTapped(poi)
                                return@addOnMapClickListener true
                            }
                        }

                        // Fallback: check nearest visible pack POI within 95m if user tapped near an OSM label
                        val tapLatLon = LatLon(latLng.latitude, latLng.longitude)
                        val nearestPoi = latestPack.pois
                            .filterNot { it.category in latestHiddenPoiCategories }
                            .map { it to GeoMath.haversineMeters(tapLatLon, LatLon(it.lat, it.lon)) }
                            .filter { it.second <= 95.0 }
                            .minByOrNull { it.second }
                            ?.first
                        if (nearestPoi != null) {
                            latestOnPoiTapped(nearestPoi)
                        } else {
                            latestOnTapDismiss()
                        }
                        true
                    }

                    map.addOnMapLongClickListener { latLng ->
                        latestOnLongPress(LatLon(latLng.latitude, latLng.longitude))
                        true
                    }
                }
            }
        },
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size -> viewHeightPx = size.height }
    )
}

private fun setupVeloWayStyle(
    context: android.content.Context,
    style: Style,
    nightMode: Boolean,
    isFallbackStyle: Boolean
) {
    registerVeloWayIcons(context, style)

    val hostedFontStack = if (isFallbackStyle) {
        null
    } else {
        resolveHostedFontStack(runCatching { style.json }.getOrNull())
    }

    if (isFallbackStyle) {
        style.addSource(GeoJsonSource(SRC_OFFLINE_ZONES))
        style.addSource(GeoJsonSource(SRC_OFFLINE_ROADS))
        style.addSource(GeoJsonSource(SRC_OFFLINE_BUILDINGS))

        style.addLayer(
            FillLayer(LYR_OFFLINE_PARKS, SRC_OFFLINE_ZONES).apply {
                setFilter(Expression.eq(Expression.get("zoneType"), Expression.literal("PARK")))
                setProperties(
                    PropertyFactory.fillColor(if (nightMode) "#152B24" else "#CFEAD6"),
                    PropertyFactory.fillOpacity(0.88f)
                )
            }
        )
        style.addLayer(
            FillLayer(LYR_OFFLINE_WATER, SRC_OFFLINE_ZONES).apply {
                setFilter(Expression.eq(Expression.get("zoneType"), Expression.literal("WATER")))
                setProperties(
                    PropertyFactory.fillColor(if (nightMode) "#0E233A" else "#B4D8F8"),
                    PropertyFactory.fillOpacity(0.92f)
                )
            }
        )
        style.addLayer(
            LineLayer(LYR_OFFLINE_ROADS, SRC_OFFLINE_ROADS).apply {
                setProperties(
                    PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                    PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                    PropertyFactory.lineColor(Expression.get("color")),
                    PropertyFactory.lineWidth(Expression.get("width"))
                )
            }
        )
        style.addLayer(
            FillExtrusionLayer(LYR_OFFLINE_BUILDINGS, SRC_OFFLINE_BUILDINGS).apply {
                setProperties(
                    PropertyFactory.fillExtrusionColor(
                        Expression.switchCase(
                            Expression.eq(Expression.get("landmark"), Expression.literal(true)),
                            Expression.literal(if (nightMode) "#334E68" else "#B8C7D9"),
                            Expression.literal(if (nightMode) "#1D283A" else "#D5DEE8")
                        )
                    ),
                    PropertyFactory.fillExtrusionHeight(Expression.get("height")),
                    PropertyFactory.fillExtrusionBase(0f),
                    PropertyFactory.fillExtrusionOpacity(0.86f)
                )
            }
        )
    } else if (style.getSource("openmaptiles") != null && style.getLayer(LYR_OSM_3D_BUILDINGS) == null) {
        val hasExtrusion = style.layers.any { it is FillExtrusionLayer }
        if (!hasExtrusion) {
            val buildingExtrusion = FillExtrusionLayer(LYR_OSM_3D_BUILDINGS, "openmaptiles").apply {
                sourceLayer = "building"
                minZoom = 13.5f
                setProperties(
                    PropertyFactory.fillExtrusionColor(if (nightMode) "#243247" else "#CBD5E1"),
                    PropertyFactory.fillExtrusionHeight(
                        Expression.coalesce(Expression.get("render_height"), Expression.literal(16))
                    ),
                    PropertyFactory.fillExtrusionBase(
                        Expression.coalesce(Expression.get("render_min_height"), Expression.literal(0))
                    ),
                    PropertyFactory.fillExtrusionOpacity(0.84f)
                )
            }
            val firstSymbolLayer = style.layers.firstOrNull { it is SymbolLayer }?.id
            if (firstSymbolLayer != null) {
                style.addLayerBelow(buildingExtrusion, firstSymbolLayer)
            } else {
                style.addLayer(buildingExtrusion)
            }
        }
    }

    // Core VeloWay dynamic sources & overlay layers
    style.addSource(GeoJsonSource(SRC_ALT_ROUTES))
    style.addSource(GeoJsonSource(SRC_ACTIVE_ROUTE))
    style.addSource(GeoJsonSource(SRC_WAYPOINTS))
    style.addSource(GeoJsonSource(SRC_PIN))
    style.addSource(GeoJsonSource(SRC_POIS))
    style.addSource(GeoJsonSource(SRC_HAZARDS))
    style.addSource(GeoJsonSource(SRC_VEHICLE))

    style.addLayer(
        LineLayer(LYR_ALT_ROUTES, SRC_ALT_ROUTES).apply {
            setProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineColor("#64748B"),
                PropertyFactory.lineOpacity(0.68f),
                PropertyFactory.lineWidth(6f)
            )
        }
    )

    style.addLayer(
        LineLayer(LYR_ACTIVE_ROUTE_CASING, SRC_ACTIVE_ROUTE).apply {
            setProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineColor("#064E3B"),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(13.0, 9f),
                        Expression.stop(16.0, 14f),
                        Expression.stop(18.0, 20f)
                    )
                )
            )
        }
    )

    style.addLayer(
        LineLayer(LYR_ACTIVE_ROUTE, SRC_ACTIVE_ROUTE).apply {
            setProperties(
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
                PropertyFactory.lineColor("#00E58A"),
                PropertyFactory.lineWidth(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(13.0, 5.5f),
                        Expression.stop(16.0, 9f),
                        Expression.stop(18.0, 13.5f)
                    )
                )
            )
        }
    )

    style.addLayer(
        SymbolLayer(LYR_POIS, SRC_POIS).apply {
            setProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(
                    Expression.switchCase(
                        Expression.eq(Expression.get("selected"), Expression.literal(true)),
                        Expression.literal(1.05f),
                        Expression.literal(0.78f)
                    )
                ),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
            if (hostedFontStack != null) {
                setProperties(
                    PropertyFactory.textField(Expression.get("name")),
                    PropertyFactory.textFont(hostedFontStack),
                    PropertyFactory.textSize(11f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.55f)),
                    PropertyFactory.textColor(if (nightMode) "#F8FAFC" else "#0F172A"),
                    PropertyFactory.textHaloColor(if (nightMode) "#090D16" else "#FFFFFF"),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textOptional(true)
                )
            }
        }
    )

    style.addLayer(
        SymbolLayer(LYR_HAZARDS, SRC_HAZARDS).apply {
            setProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(0.84f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
            if (hostedFontStack != null) {
                setProperties(
                    PropertyFactory.textField(Expression.get("title")),
                    PropertyFactory.textFont(hostedFontStack),
                    PropertyFactory.textSize(10.5f),
                    PropertyFactory.textOffset(arrayOf(0f, 1.55f)),
                    PropertyFactory.textColor("#FCA5A5"),
                    PropertyFactory.textHaloColor("#090D16"),
                    PropertyFactory.textHaloWidth(1.5f),
                    PropertyFactory.textOptional(true)
                )
            }
        }
    )

    style.addLayer(
        SymbolLayer(LYR_WAYPOINTS, SRC_WAYPOINTS).apply {
            setProperties(
                PropertyFactory.iconImage(MapLibreIconIds.WAYPOINT),
                PropertyFactory.iconSize(0.85f),
                PropertyFactory.iconAllowOverlap(true)
            )
            if (hostedFontStack != null) {
                setProperties(
                    PropertyFactory.textField(Expression.get("order")),
                    PropertyFactory.textFont(hostedFontStack),
                    PropertyFactory.textSize(12f),
                    PropertyFactory.textColor("#FFFFFF"),
                    PropertyFactory.textAllowOverlap(true)
                )
            }
        }
    )

    style.addLayer(
        SymbolLayer(LYR_PIN, SRC_PIN).apply {
            setProperties(
                PropertyFactory.iconImage(MapLibreIconIds.DROPPED_PIN),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconSize(0.95f),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        }
    )

    style.addLayer(
        SymbolLayer(LYR_VEHICLE, SRC_VEHICLE).apply {
            setProperties(
                PropertyFactory.iconImage(Expression.get("icon")),
                PropertyFactory.iconSize(
                    Expression.interpolate(
                        Expression.linear(),
                        Expression.zoom(),
                        Expression.stop(13.5, 0.56f),
                        Expression.stop(16.0, 0.68f),
                        Expression.stop(18.0, 0.78f)
                    )
                ),
                PropertyFactory.iconRotate(Expression.get("bearing")),
                PropertyFactory.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
                PropertyFactory.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        }
    )
}

private fun updateGeoJsonSources(
    style: Style,
    isFallbackStyle: Boolean,
    pack: OfflineCityVectorPack,
    routeOptions: List<ComputedRoute>,
    selectedRouteIndex: Int,
    visiblePois: List<OfflinePoi>,
    regionalHazards: List<HazardReportEntity>,
    droppedPin: DroppedMapPin?,
    waypoints: List<WaypointStop>,
    selectedPoiId: String?,
    vehiclePosition: LatLon,
    vehicleBearingDeg: Float,
    vehicleAvatar: VehicleAvatar
) {
    if (isFallbackStyle) {
        val zoneFeatures = pack.landZones.mapNotNull { zone ->
            if (zone.polygon.size < 3) return@mapNotNull null
            val ring = (zone.polygon + zone.polygon.first()).map { Point.fromLngLat(it.lon, it.lat) }
            Feature.fromGeometry(Polygon.fromLngLats(listOf(ring))).apply {
                addStringProperty("zoneType", zone.type.name)
            }
        }
        style.getSourceAs<GeoJsonSource>(SRC_OFFLINE_ZONES)
            ?.setGeoJson(FeatureCollection.fromFeatures(zoneFeatures))

        val roadFeatures = pack.edges.mapNotNull { edge ->
            val from = pack.nodeMap[edge.fromId] ?: return@mapNotNull null
            val to = pack.nodeMap[edge.toId] ?: return@mapNotNull null
            val (color, width) = when (edge.roadClass) {
                RoadClass.HIGHWAY -> "#FB923C" to 6.5f
                RoadClass.ARTERIAL -> "#60A5FA" to 4.5f
                RoadClass.LOCAL -> "#94A3B8" to 2.8f
                RoadClass.ALLEY -> "#64748B" to 1.6f
            }
            Feature.fromGeometry(
                LineString.fromLngLats(listOf(Point.fromLngLat(from.lon, from.lat), Point.fromLngLat(to.lon, to.lat)))
            ).apply {
                addStringProperty("name", edge.roadName)
                addStringProperty("color", color)
                addNumberProperty("width", width)
            }
        }
        style.getSourceAs<GeoJsonSource>(SRC_OFFLINE_ROADS)
            ?.setGeoJson(FeatureCollection.fromFeatures(roadFeatures))

        val bldgFeatures = pack.buildings.mapNotNull { b ->
            if (b.polygon.size < 3) return@mapNotNull null
            val ring = (b.polygon + b.polygon.first()).map { Point.fromLngLat(it.lon, it.lat) }
            Feature.fromGeometry(Polygon.fromLngLats(listOf(ring))).apply {
                addNumberProperty("height", b.heightMeters)
                addBooleanProperty("landmark", b.isLandmark)
            }
        }
        style.getSourceAs<GeoJsonSource>(SRC_OFFLINE_BUILDINGS)
            ?.setGeoJson(FeatureCollection.fromFeatures(bldgFeatures))
    }

    val altFeatures = routeOptions.mapIndexedNotNull { idx, route ->
        if (idx == selectedRouteIndex || route.polyline.size < 2) return@mapIndexedNotNull null
        Feature.fromGeometry(LineString.fromLngLats(route.polyline.map { Point.fromLngLat(it.lon, it.lat) }))
    }
    style.getSourceAs<GeoJsonSource>(SRC_ALT_ROUTES)
        ?.setGeoJson(FeatureCollection.fromFeatures(altFeatures))

    val activeRoute = routeOptions.getOrNull(selectedRouteIndex)
    val activeFeatures = if (activeRoute != null && activeRoute.polyline.size >= 2) {
        listOf(Feature.fromGeometry(LineString.fromLngLats(activeRoute.polyline.map { Point.fromLngLat(it.lon, it.lat) })))
    } else emptyList()
    style.getSourceAs<GeoJsonSource>(SRC_ACTIVE_ROUTE)
        ?.setGeoJson(FeatureCollection.fromFeatures(activeFeatures))

    val waypointFeatures = waypoints.mapIndexed { idx, wp ->
        Feature.fromGeometry(Point.fromLngLat(wp.latLon.lon, wp.latLon.lat)).apply {
            addStringProperty("order", "${idx + 1}")
        }
    }
    style.getSourceAs<GeoJsonSource>(SRC_WAYPOINTS)
        ?.setGeoJson(FeatureCollection.fromFeatures(waypointFeatures))

    val pinFeatures = droppedPin?.let { pin ->
        listOf(Feature.fromGeometry(Point.fromLngLat(pin.latLon.lon, pin.latLon.lat)))
    } ?: emptyList()
    style.getSourceAs<GeoJsonSource>(SRC_PIN)
        ?.setGeoJson(FeatureCollection.fromFeatures(pinFeatures))

    val poiFeatures = visiblePois.map { poi ->
        Feature.fromGeometry(Point.fromLngLat(poi.lon, poi.lat)).apply {
            addStringProperty("id", poi.id)
            addStringProperty("name", poi.name)
            addStringProperty("icon", MapLibreIconIds.poi(poi.category))
            addBooleanProperty("selected", poi.id == selectedPoiId)
        }
    }
    style.getSourceAs<GeoJsonSource>(SRC_POIS)
        ?.setGeoJson(FeatureCollection.fromFeatures(poiFeatures))

    val hazardFeatures = regionalHazards.map { hz ->
        val hzType = HazardType.entries.firstOrNull { it.name == hz.type } ?: HazardType.TRAFFIC
        Feature.fromGeometry(Point.fromLngLat(hz.lon, hz.lat)).apply {
            addStringProperty("id", hz.id)
            addStringProperty("title", hz.title)
            addStringProperty("icon", MapLibreIconIds.hazard(hzType))
        }
    }
    style.getSourceAs<GeoJsonSource>(SRC_HAZARDS)
        ?.setGeoJson(FeatureCollection.fromFeatures(hazardFeatures))

    val vehicleFeature = Feature.fromGeometry(Point.fromLngLat(vehiclePosition.lon, vehiclePosition.lat)).apply {
        addStringProperty("icon", MapLibreIconIds.vehicle(vehicleAvatar))
        addNumberProperty("bearing", GeoMath.normalizeAngle(vehicleBearingDeg))
    }
    style.getSourceAs<GeoJsonSource>(SRC_VEHICLE)
        ?.setGeoJson(FeatureCollection.fromFeature(vehicleFeature))
}

private fun applyMapLayerVisibility(
    style: Style,
    showStreetLabels: Boolean,
    show3DBuildings: Boolean,
    hideOsmPois: Boolean
) {
    val labelVis = if (showStreetLabels) Property.VISIBLE else Property.NONE
    val bldgVis = if (show3DBuildings) Property.VISIBLE else Property.NONE
    val osmPoiVis = if (hideOsmPois) Property.NONE else Property.VISIBLE

    style.layers.forEach { layer ->
        val id = layer.id.lowercase()
        when {
            layer is FillExtrusionLayer || id == LYR_OFFLINE_BUILDINGS || id == LYR_OSM_3D_BUILDINGS || id.contains("building-3d") -> {
                layer.setProperties(PropertyFactory.visibility(bldgVis))
            }
            id == LYR_OFFLINE_ROAD_LABELS -> {
                layer.setProperties(PropertyFactory.visibility(labelVis))
            }
            !id.startsWith(VELOWAY_LAYER_PREFIX) && layer is SymbolLayer -> {
                when {
                    id.contains("road") || id.contains("highway") || id.contains("street") || id.contains("label_other") -> {
                        layer.setProperties(PropertyFactory.visibility(labelVis))
                    }
                    id.contains("poi") -> {
                        layer.setProperties(PropertyFactory.visibility(osmPoiVis))
                    }
                }
            }
        }
    }
}

private fun buildOfflineFallbackStyleJson(nightMode: Boolean): String {
    val bgHex = if (nightMode) "#0A101B" else "#EAF0F6"
    return """
        {
          "version": 8,
          "name": "VeloWay Offline Fallback",
          "sources": {},
          "layers": [
            {
              "id": "background",
              "type": "background",
              "paint": {
                "background-color": "$bgHex"
              }
            }
          ]
        }
    """.trimIndent()
}
