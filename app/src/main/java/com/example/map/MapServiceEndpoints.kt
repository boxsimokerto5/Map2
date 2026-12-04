package com.example.map

import com.example.BuildConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Konfigurasi terpusat seluruh endpoint peta vektor, rute, dan pencarian alamat.
 * Untuk rilis produksi skala besar / server mandiri (VPS), cukup perbarui URL di file ini.
 */
object MapServiceEndpoints {
    const val MAP_DAY_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    const val MAP_NIGHT_STYLE_URL = "https://tiles.openfreemap.org/styles/dark"

    const val ROUTING_PRIMARY_BASE_URL = "https://router.project-osrm.org/"
    const val ROUTING_BACKUP_BASE_URL = "https://routing.openstreetmap.de/routed-car/"

    const val GEOCODER_BASE_URL = "https://nominatim.openstreetmap.org/"

    const val CONTACT_EMAIL = "eccko.w4@gmail.com"

    // Sesuai kebijakan Nominatim & OSRM: sertakan nama aplikasi, versi, package ID, dan kontak resmi
    val USER_AGENT: String =
        "VeloWay/${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID}; contact: $CONTACT_EMAIL)"

    const val NOMINATIM_MIN_INTERVAL_MS = 1050L
    const val OSRM_MIN_INTERVAL_MS = 850L
}

/**
 * Pembatas jeda request per layanan agar trafik dari aplikasi tetap sopan
 * dan tidak memicu rate-limit (HTTP 429) pada server publik.
 */
internal class RequestRateLimiter(
    private val minIntervalMs: Long,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val mutex = Mutex()
    private var lastRequestAtMs = 0L

    suspend fun awaitTurn() {
        mutex.withLock {
            val now = clockMs()
            val elapsed = now - lastRequestAtMs
            if (lastRequestAtMs > 0L && elapsed < minIntervalMs) {
                delay(minIntervalMs - elapsed)
            }
            lastRequestAtMs = clockMs()
        }
    }
}
