package com.example.map

import android.content.Context
import com.example.data.local.OfflineRegionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

object MapLibreStyles {
    const val DAY_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    const val NIGHT_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"

    fun styleUrlFor(nightMode: Boolean): String =
        if (nightMode) NIGHT_STYLE_URL else DAY_STYLE_URL
}

class MapLibreOfflineManager(context: Context) {

    private val appContext = context.applicationContext

    suspend fun getCompletedOsmRegionIds(): Set<String> = withContext(Dispatchers.Main) {
        runCatching {
            MapLibre.getInstance(appContext)
            val manager = OfflineManager.getInstance(appContext)
            suspendCoroutine { cont ->
                manager.listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
                    override fun onList(offlineRegions: Array<OfflineRegion>?) {
                        val ids = offlineRegions
                            .orEmpty()
                            .mapNotNull { region ->
                                val raw = String(region.metadata, Charsets.UTF_8)
                                runCatching { JSONObject(raw).optString("regionId") }
                                    .getOrNull()
                                    ?.takeIf { it.isNotBlank() }
                            }
                            .toSet()
                        cont.resume(ids)
                    }

                    override fun onError(error: String) {
                        cont.resume(emptySet())
                    }
                })
            }
        }.getOrDefault(emptySet())
    }

    suspend fun downloadCityOsmTiles(
        region: OfflineRegionEntity,
        nightMode: Boolean,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.Main) {
        runCatching {
            MapLibre.getInstance(appContext)
            val manager = OfflineManager.getInstance(appContext)
            val styleUrl = MapLibreStyles.styleUrlFor(nightMode)

            // ~18 km x 18 km bounding box around the city center, zoom 10..15 for fast offline cache
            val latDelta = 0.08
            val lonDelta = 0.08
            val bounds = LatLngBounds.Builder()
                .include(LatLng(region.centerLat + latDelta, region.centerLon + lonDelta))
                .include(LatLng(region.centerLat - latDelta, region.centerLon - lonDelta))
                .build()

            val definition = OfflineTilePyramidRegionDefinition(
                styleUrl,
                bounds,
                10.0,
                15.0,
                appContext.resources.displayMetrics.density
            )

            val metadataJson = JSONObject().apply {
                put("regionId", region.regionId)
                put("name", region.name)
            }.toString()

            suspendCoroutine<Unit> { cont ->
                var finished = false
                manager.createOfflineRegion(
                    definition,
                    metadataJson.toByteArray(Charsets.UTF_8),
                    object : OfflineManager.CreateOfflineRegionCallback {
                        override fun onCreate(offlineRegion: OfflineRegion) {
                            offlineRegion.setObserver(object : OfflineRegion.OfflineRegionObserver {
                                override fun onStatusChanged(status: OfflineRegionStatus) {
                                    val required = status.requiredResourceCount
                                    val pct = if (required > 0L) {
                                        (status.completedResourceCount.toFloat() / required.toFloat()).coerceIn(0.02f, 1f)
                                    } else {
                                        0.05f
                                    }
                                    onProgress(pct)
                                    if (status.isComplete && !finished) {
                                        finished = true
                                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                        offlineRegion.setObserver(null)
                                        cont.resume(Unit)
                                    }
                                }

                                override fun onError(error: OfflineRegionError) {
                                    if (!finished) {
                                        finished = true
                                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                        offlineRegion.setObserver(null)
                                        cont.resumeWith(Result.failure(IllegalStateException(error.message)))
                                    }
                                }

                                override fun mapboxTileCountLimitExceeded(limit: Long) {
                                    if (!finished) {
                                        finished = true
                                        offlineRegion.setDownloadState(OfflineRegion.STATE_INACTIVE)
                                        offlineRegion.setObserver(null)
                                        cont.resumeWith(Result.failure(IllegalStateException("Batas jumlah tile tercapai ($limit)")))
                                    }
                                }
                            })
                            offlineRegion.setDownloadState(OfflineRegion.STATE_ACTIVE)
                        }

                        override fun onError(error: String) {
                            if (!finished) {
                                finished = true
                                cont.resumeWith(Result.failure(IllegalStateException(error)))
                            }
                        }
                    }
                )
            }
        }
    }
}
