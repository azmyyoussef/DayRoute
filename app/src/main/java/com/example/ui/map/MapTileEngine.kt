package com.example.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class MapLayerStyle(val label: String, val attribution: String, val hasLabelOverlay: Boolean = false) {
    HYBRID("Hybrid", "© Esri • World Imagery & Labels", hasLabelOverlay = true),
    SATELLITE("Satellite", "© Esri • World Imagery"),
    STANDARD("Standard", "© OpenStreetMap • CARTO"),
    STREET("OSM", "© OpenStreetMap"),
    DARK("Dark", "© OpenStreetMap • CARTO")
}

data class TileKey(val style: MapLayerStyle, val z: Int, val x: Int, val y: Int, val isOverlay: Boolean = false) {
    override fun toString(): String = if (isOverlay) {
        "OVERLAY_${z}_${x}_$y"
    } else {
        "${style.name}_${z}_${x}_$y"
    }
}

/**
 * Pure OkHttp multi-provider map tile engine (zero WebView / zero Chromium).
 * Defaults to Esri World Imagery Hybrid (real satellite photos + crisp road/place labels)
 * backed by a 200-tile RAM LRU cache and a 60 MB OkHttp disk cache.
 */
object MapTileEngine {
    private const val MAX_MEMORY_TILES = 200
    private const val DISK_CACHE_BYTES = 60L * 1024L * 1024L
    private const val FAILURE_COOLDOWN_MS = 10_000L

    private val memoryCache = object : LruCache<String, ImageBitmap>(MAX_MEMORY_TILES) {}
    private val failedTimestamps = ConcurrentHashMap<String, Long>()
    private val inFlight = ConcurrentHashMap.newKeySet<String>()
    private val fetchLimiter = Semaphore(permits = 10)

    @Volatile
    private var httpClient: OkHttpClient = buildDefaultClient(cacheDir = null)

    fun init(context: Context) {
        val dir = File(context.applicationContext.cacheDir, "dayroute_map_tiles")
        if (!dir.exists()) dir.mkdirs()
        httpClient = buildDefaultClient(dir)
    }

    private fun buildDefaultClient(cacheDir: File?): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .apply {
                if (cacheDir != null) {
                    cache(Cache(cacheDir, DISK_CACHE_BYTES))
                }
            }
            .build()
    }

    fun getMemoryTile(key: TileKey): ImageBitmap? {
        val id = key.toString()
        return synchronized(memoryCache) { memoryCache.get(id) }
    }

    /**
     * Looks up the closest already-cached parent tile (up to 4 zoom levels up)
     * so zooming and panning never flash blank space while sharp tiles load.
     */
    fun findParentTile(key: TileKey): Pair<TileKey, ImageBitmap>? {
        if (key.isOverlay) return null
        var pz = key.z - 1
        var px = key.x shr 1
        var py = key.y shr 1
        var depth = 0
        while (pz >= 2 && depth < 4) {
            val candidate = TileKey(key.style, pz, px, py)
            val bmp = getMemoryTile(candidate)
            if (bmp != null) return candidate to bmp
            pz -= 1
            px = px shr 1
            py = py shr 1
            depth += 1
        }
        return null
    }

    fun shouldSkipFetch(key: TileKey): Boolean {
        val id = key.toString()
        if (inFlight.contains(id)) return true
        val failedAt = failedTimestamps[id] ?: return false
        return (System.currentTimeMillis() - failedAt) < FAILURE_COOLDOWN_MS
    }

    fun clearFailures() {
        failedTimestamps.clear()
    }

    suspend fun fetchTile(key: TileKey): ImageBitmap? {
        getMemoryTile(key)?.let { return it }
        val id = key.toString()
        if (!inFlight.add(id)) return null

        return try {
            fetchLimiter.withPermit {
                withContext(Dispatchers.IO) {
                    val candidates = if (key.isOverlay) {
                        overlayUrlsFor(key)
                    } else {
                        candidateUrlsFor(key)
                    }
                    var loaded: ImageBitmap? = null
                    for (url in candidates) {
                        val bmp = requestBitmap(url)
                        if (bmp != null) {
                            loaded = bmp
                            break
                        }
                    }
                    if (loaded != null) {
                        failedTimestamps.remove(id)
                        synchronized(memoryCache) { memoryCache.put(id, loaded) }
                    } else {
                        failedTimestamps[id] = System.currentTimeMillis()
                    }
                    loaded
                }
            }
        } finally {
            inFlight.remove(id)
        }
    }

    private fun overlayUrlsFor(key: TileKey): List<String> {
        val z = key.z
        val x = key.x
        val y = key.y
        return listOf(
            "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/$z/$y/$x",
            "https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/$z/$y/$x"
        )
    }

    private fun candidateUrlsFor(key: TileKey): List<String> {
        val shard = when ((key.x + key.y) and 3) {
            0 -> "a"
            1 -> "b"
            2 -> "c"
            else -> "d"
        }
        val z = key.z
        val x = key.x
        val y = key.y
        return when (key.style) {
            MapLayerStyle.HYBRID, MapLayerStyle.SATELLITE -> listOf(
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x",
                "https://$shard.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
            )
            MapLayerStyle.STANDARD -> listOf(
                "https://$shard.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x",
                "https://tile.openstreetmap.org/$z/$x/$y.png"
            )
            MapLayerStyle.STREET -> listOf(
                "https://tile.openstreetmap.org/$z/$x/$y.png",
                "https://$shard.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x"
            )
            MapLayerStyle.DARK -> listOf(
                "https://$shard.basemaps.cartocdn.com/dark_all/$z/$x/$y.png",
                "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/$z/$y/$x",
                "https://$shard.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
            )
        }
    }

    private fun requestBitmap(url: String): ImageBitmap? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header(
                    "User-Agent",
                    "DayRoute/1.0 (Android; com.aistudio.dayroute.kpmvqr; contact:support@dayroute.app)"
                )
                .header("Accept", "image/png,image/jpeg,image/webp,*/*")
                .build()
            httpClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                val bytes = body.bytes()
                if (bytes.isEmpty()) return null
                val decoded: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: return null
                decoded.asImageBitmap()
            }
        } catch (_: Throwable) {
            null
        }
    }
}
