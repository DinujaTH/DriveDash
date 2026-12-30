package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GaugeMonoFontFamily
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Collections
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

private object MapTileCache {
    private val cache = LruCache<String, ImageBitmap>(64)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) {
        cache.put(key, bmp)
    }
}

private val tileFetchSemaphore = Semaphore(6)

private enum class MapLayerStyle(val label: String) {
    AUTO("Auto"),
    STREET("Google"),
    DARK("Dark"),
    SATELLITE("Sat")
}

private data class MapPlaceResult(
    val title: String,
    val subtitle: String,
    val lat: Double,
    val lon: Double
)

private data class InAppRoute(
    val destination: MapPlaceResult,
    val points: List<Pair<Double, Double>>,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val nextTurnText: String? = null
)

/**
 * Interactive In-App Car Map Canvas for 9-inch head units:
 * - Supports Google Maps Street / Hybrid Satellite, Carto Dark, Esri, and OSM tiles.
 * - Multi-provider place search (Photon + Nominatim + Android Geocoder) and OSRM turn-by-turn polyline
 *   completely INSIDE DriveDash so drivers aren't kicked out to another app.
 */
@Composable
fun LiveMapPane(
    latitude: Double,
    longitude: Double,
    headingDegrees: Float,
    hasBearing: Boolean,
    hasLocationFix: Boolean,
    headlightsOn: Boolean,
    onSearchDestination: (String) -> Unit,
    onOpenFullMaps: () -> Unit,
    modifier: Modifier = Modifier,
    hasLocationPermission: Boolean = true,
    onRequestLocationPermission: () -> Unit = {}
) {
    val palette = LocalCockpitPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var zoom by remember { mutableIntStateOf(15) }
    var followGps by remember { mutableStateOf(true) }
    var centerLat by remember { mutableDoubleStateOf(latitude) }
    var centerLon by remember { mutableDoubleStateOf(longitude) }
    var layerStyle by remember { mutableStateOf(MapLayerStyle.AUTO) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var searchResults by remember { mutableStateOf<List<MapPlaceResult>>(emptyList()) }
    var activeRoute by remember { mutableStateOf<InAppRoute?>(null) }
    var isRouting by remember { mutableStateOf(false) }
    var tileTick by remember { mutableIntStateOf(0) }
    var loadedTileCount by remember { mutableIntStateOf(0) }
    var failedTileCount by remember { mutableIntStateOf(0) }
    val loadingKeys = remember { Collections.synchronizedSet(HashSet<String>()) }
    val failedKeys = remember { Collections.synchronizedSet(HashSet<String>()) }

    LaunchedEffect(latitude, longitude, followGps) {
        if (followGps) {
            centerLat = latitude
            centerLon = longitude
        }
    }

    fun triggerInAppPlaceSearch() {
        val q = searchQuery.trim()
        if (q.isEmpty()) return
        focusManager.clearFocus()
        scope.launch {
            isSearching = true
            searchError = null
            val results = searchPlacesInApp(context, q, latitude, longitude)
            isSearching = false
            if (results.isEmpty()) {
                searchResults = emptyList()
                searchError = "No places found — check internet or try city/street name"
            } else {
                searchResults = results
            }
        }
    }

    fun selectInAppDestination(place: MapPlaceResult) {
        searchResults = emptyList()
        searchError = null
        searchQuery = place.title
        followGps = false
        centerLat = (latitude + place.lat) / 2.0
        centerLon = (longitude + place.lon) / 2.0
        zoom = computeFitZoom(latitude, longitude, place.lat, place.lon)
        scope.launch {
            isRouting = true
            val route = fetchDrivingRoute(latitude, longitude, place)
            isRouting = false
            activeRoute = route
            centerLat = (latitude + place.lat) / 2.0
            centerLon = (longitude + place.lon) / 2.0
            zoom = computeFitZoom(latitude, longitude, place.lat, place.lon)
        }
    }

    val effectiveTileStyle = when (layerStyle) {
        MapLayerStyle.AUTO -> if (headlightsOn) "dark" else "street"
        MapLayerStyle.STREET -> "street"
        MapLayerStyle.DARK -> "dark"
        MapLayerStyle.SATELLITE -> "sat"
    }
    val tileSizePx = 256f

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (effectiveTileStyle == "dark" || effectiveTileStyle == "sat") Color(0xFF0A111A) else Color(0xFFD5DFEA))
            .border(1.dp, palette.border, RoundedCornerShape(22.dp))
            .testTag("live_map_pane")
    ) {
        // Interactive Map + Route + Pin Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(zoom) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        followGps = false
                        val n = 2.0.pow(zoom.toDouble())
                        val worldPx = n * tileSizePx
                        val currentWorldX = lonToWorldX(centerLon, worldPx) - dragAmount.x
                        val currentWorldY = latToWorldY(centerLat, worldPx) - dragAmount.y
                        centerLon = worldXToLon(currentWorldX, worldPx).coerceIn(-179.9, 179.9)
                        centerLat = worldYToLat(currentWorldY, worldPx).coerceIn(-85.0, 85.0)
                    }
                }
        ) {
            @Suppress("UNUSED_EXPRESSION")
            tileTick

            val w = size.width
            val h = size.height
            val n = 2.0.pow(zoom.toDouble())
            val worldPx = n * tileSizePx
            val centerWX = lonToWorldX(centerLon, worldPx)
            val centerWY = latToWorldY(centerLat, worldPx)
            val topLeftWX = centerWX - w / 2.0
            val topLeftWY = centerWY - h / 2.0

            // Subtle road grid background while tiles load
            val gridColor = if (effectiveTileStyle == "dark" || effectiveTileStyle == "sat") {
                Color(0xFF152232)
            } else {
                Color(0xFFBCCBD9)
            }
            val step = 52.dp.toPx()
            var gx = -(topLeftWX % step).toFloat()
            while (gx < w) {
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1.2f)
                gx += step
            }
            var gy = -(topLeftWY % step).toFloat()
            while (gy < h) {
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1.2f)
                gy += step
            }

            // Slippy Map Tiles
            val minTileX = floor(topLeftWX / tileSizePx).toInt()
            val maxTileX = floor((topLeftWX + w) / tileSizePx).toInt()
            val minTileY = floor(topLeftWY / tileSizePx).toInt().coerceAtLeast(0)
            val maxTileY = floor((topLeftWY + h) / tileSizePx).toInt().coerceAtMost(n.toInt() - 1)
            val maxIdx = n.toInt()

            for (txRaw in minTileX..maxTileX) {
                val tx = ((txRaw % maxIdx) + maxIdx) % maxIdx
                for (ty in minTileY..maxTileY) {
                    val key = "$effectiveTileStyle/$zoom/$tx/$ty"
                    val cached = MapTileCache.get(key)
                    val screenX = (txRaw * tileSizePx - topLeftWX).roundToInt()
                    val screenY = (ty * tileSizePx - topLeftWY).roundToInt()
                    if (cached != null) {
                        drawImage(
                            image = cached,
                            dstOffset = IntOffset(screenX, screenY),
                            dstSize = IntSize(tileSizePx.roundToInt() + 1, tileSizePx.roundToInt() + 1)
                        )
                    } else if (!failedKeys.contains(key) && loadingKeys.add(key)) {
                        scope.launch {
                            val bmp = tileFetchSemaphore.withPermit {
                                fetchMapTile(effectiveTileStyle, zoom, tx, ty)
                            }
                            if (bmp != null) {
                                MapTileCache.put(key, bmp)
                                loadedTileCount++
                                tileTick++
                            } else {
                                failedKeys.add(key)
                                failedTileCount++
                            }
                            loadingKeys.remove(key)
                        }
                    }
                }
            }

            // In-App Driving Route Polyline
            val route = activeRoute
            if (route != null && route.points.size >= 2) {
                val path = Path()
                route.points.forEachIndexed { idx, (pLat, pLon) ->
                    val px = (lonToWorldX(pLon, worldPx) - topLeftWX).toFloat()
                    val py = (latToWorldY(pLat, worldPx) - topLeftWY).toFloat()
                    if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = palette.accentCyan.copy(alpha = 0.35f),
                    style = Stroke(width = 14.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = path,
                    color = palette.accentCyan,
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Destination Pin
                val destX = (lonToWorldX(route.destination.lon, worldPx) - topLeftWX).toFloat()
                val destY = (latToWorldY(route.destination.lat, worldPx) - topLeftWY).toFloat()
                drawCircle(
                    color = Color(0xFFEF4444).copy(alpha = 0.28f),
                    radius = 20.dp.toPx(),
                    center = Offset(destX, destY)
                )
                drawCircle(
                    color = Color(0xFFEF4444),
                    radius = 9.dp.toPx(),
                    center = Offset(destX, destY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(destX, destY)
                )
            }

            // Car GPS Location Pulse + Puck
            val carWX = lonToWorldX(longitude, worldPx)
            val carWY = latToWorldY(latitude, worldPx)
            val carSX = (carWX - topLeftWX).toFloat()
            val carSY = (carWY - topLeftWY).toFloat()
            if (carSX in -40f..(w + 40f) && carSY in -40f..(h + 40f)) {
                drawCircle(
                    color = palette.accentCyan.copy(alpha = 0.28f),
                    radius = 22.dp.toPx(),
                    center = Offset(carSX, carSY)
                )
                drawCircle(
                    color = palette.accentCyan,
                    radius = 9.dp.toPx(),
                    center = Offset(carSX, carSY)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = Offset(carSX, carSY)
                )
            }
        }

        // Centered Navigation Puck when auto-following car GPS
        if (followGps) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.accentCyan)
                    .border(2.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Navigation,
                    contentDescription = "Car position",
                    tint = Color.White,
                    modifier = Modifier
                        .size(22.dp)
                        .rotate(if (hasBearing) headingDegrees else 0f)
                )
            }
        }

        // Top-Left In-App Place Search Bar + Dropdown Results + Route Summary
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 12.dp, top = 12.dp, end = 74.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { triggerInAppPlaceSearch() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search destination",
                        tint = palette.accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (hasLocationFix) "Search destination inside DriveDash..." else "Search city or place...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            searchError = null
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.accentCyan),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerInAppPlaceSearch() }),
                        modifier = Modifier.fillMaxWidth().testTag("map_search_input")
                    )
                }
                if (isSearching || isRouting) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(horizontal = 8.dp).size(20.dp),
                        strokeWidth = 2.dp,
                        color = palette.accentCyan
                    )
                } else if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                searchQuery = ""
                                searchResults = emptyList()
                                searchError = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentCyan)
                            .clickable { triggerInAppPlaceSearch() }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("map_search_go_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "GO",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                }
            }

            if (!hasLocationPermission) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface.copy(alpha = 0.94f))
                        .border(1.5.dp, palette.accentAmber, RoundedCornerShape(12.dp))
                        .clickable(onClick = onRequestLocationPermission)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("map_enable_gps_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GpsFixed,
                        contentDescription = "Enable GPS permission",
                        tint = palette.accentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "GPS permission needed — Tap to Enable GPS",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
            }

            if (failedTileCount > 2 && loadedTileCount == 0) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface.copy(alpha = 0.94f))
                        .border(1.dp, palette.accentAmber, RoundedCornerShape(12.dp))
                        .clickable {
                            failedKeys.clear()
                            failedTileCount = 0
                            tileTick++
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("map_retry_tiles_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Retry map tiles",
                        tint = palette.accentAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Map tiles offline — Tap to Retry",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textPrimary
                    )
                }
            }

            if (searchError != null) {
                Text(
                    text = searchError!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.speedAlert,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surface.copy(alpha = 0.94f))
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            if (searchResults.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface.copy(alpha = 0.97f))
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                ) {
                    items(searchResults) { place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { selectInAppDestination(place) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = place.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = place.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
                    }
                }
            } else if (activeRoute != null) {
                val r = activeRoute!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surface.copy(alpha = 0.95f))
                        .border(1.5.dp, palette.accentCyan.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Directions,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${fmtRouteDist(r.distanceMeters)} • ${fmtRouteTime(r.durationSeconds)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = GaugeMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.accentCyan
                        )
                        Text(
                            text = r.nextTurnText?.let { "${r.destination.title} • $it" } ?: r.destination.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.accentCyan)
                            .clickable { onSearchDestination(r.destination.title) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Maps App",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                activeRoute = null
                                followGps = true
                                centerLat = latitude
                                centerLon = longitude
                                zoom = 15
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear route",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // Top-Right Map Controls: Recenter GPS + Zoom In/Out + Map Style + Optional External Maps
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.5.dp, if (followGps) palette.accentCyan else palette.border, RoundedCornerShape(14.dp))
                    .clickable {
                        followGps = true
                        centerLat = latitude
                        centerLon = longitude
                    }
                    .minimumInteractiveComponentSize()
                    .testTag("map_recenter_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.NearMe,
                    contentDescription = "Recenter on car",
                    tint = if (followGps) palette.accentCyan else palette.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { zoom = (zoom + 1).coerceAtMost(19) }
                        .testTag("map_zoom_in"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                }
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 1.dp)
                        .background(palette.border)
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { zoom = (zoom - 1).coerceAtLeast(8) }
                        .testTag("map_zoom_out"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, if (layerStyle != MapLayerStyle.AUTO) palette.accentCyan else palette.border, RoundedCornerShape(14.dp))
                    .clickable {
                        val nextIdx = (layerStyle.ordinal + 1) % MapLayerStyle.entries.size
                        layerStyle = MapLayerStyle.entries[nextIdx]
                        failedKeys.clear()
                        failedTileCount = 0
                        tileTick++
                    }
                    .minimumInteractiveComponentSize()
                    .testTag("map_style_button"),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = "Cycle map style",
                        tint = palette.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = layerStyle.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface.copy(alpha = 0.94f))
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenFullMaps)
                    .minimumInteractiveComponentSize()
                    .testTag("map_open_external_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Open Google Maps App",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun computeFitZoom(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
    val span = max(abs(lat1 - lat2), abs(lon1 - lon2))
    return when {
        span > 2.5 -> 8
        span > 1.0 -> 9
        span > 0.4 -> 11
        span > 0.15 -> 12
        span > 0.05 -> 13
        span > 0.015 -> 14
        else -> 15
    }
}

private suspend fun searchPlacesInApp(
    context: Context,
    query: String,
    nearLat: Double,
    nearLon: Double
): List<MapPlaceResult> = withContext(Dispatchers.IO) {
    // 1. Try Photon (fast, no strict rate limits)
    val photon = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val urlStr = "https://photon.komoot.io/api/?q=$encoded&lat=$nearLat&lon=$nearLon&limit=6&lang=en"
        val body = httpGetText(urlStr, timeoutMs = 4500) ?: return@runCatching emptyList()
        val features = JSONObject(body).optJSONArray("features") ?: return@runCatching emptyList()
        buildList(features.length()) {
            for (i in 0 until features.length()) {
                val feat = features.getJSONObject(i)
                val props = feat.optJSONObject("properties") ?: continue
                val coords = feat.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
                val lon = coords.optDouble(0, Double.NaN)
                val lat = coords.optDouble(1, Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue
                val name = props.optString("name").ifBlank { props.optString("street") }.ifBlank { query }
                val subParts = listOfNotNull(
                    props.optString("street").takeIf { it.isNotBlank() && it != name },
                    props.optString("city").takeIf { it.isNotBlank() },
                    props.optString("state").takeIf { it.isNotBlank() },
                    props.optString("country").takeIf { it.isNotBlank() }
                )
                add(
                    MapPlaceResult(
                        title = name,
                        subtitle = subParts.joinToString(", ").ifBlank { String.format(Locale.US, "%.4f, %.4f", lat, lon) },
                        lat = lat,
                        lon = lon
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
    if (photon.isNotEmpty()) return@withContext photon

    // 2. Fallback to OpenStreetMap Nominatim
    val nominatim = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val viewbox = "${nearLon - 1.5},${nearLat + 1.5},${nearLon + 1.5},${nearLat - 1.5}"
        val urlStr = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&addressdetails=1&viewbox=$viewbox&q=$encoded"
        val body = httpGetText(urlStr, timeoutMs = 5000) ?: return@runCatching emptyList()
        val arr = JSONArray(body)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val full = obj.optString("display_name")
                val parts = full.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                val title = parts.firstOrNull() ?: query
                val sub = parts.drop(1).take(3).joinToString(", ").ifEmpty { full }
                val lat = obj.optString("lat").toDoubleOrNull()
                val lon = obj.optString("lon").toDoubleOrNull()
                if (lat != null && lon != null) {
                    add(MapPlaceResult(title = title, subtitle = sub, lat = lat, lon = lon))
                }
            }
        }
    }.getOrDefault(emptyList())
    if (nominatim.isNotEmpty()) return@withContext nominatim

    // 3. Final fallback: Android system Geocoder
    @Suppress("DEPRECATION")
    runCatching {
        if (!Geocoder.isPresent()) return@runCatching emptyList()
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            null // avoid async blocking; use legacy call below on older or fallback sync
        } else {
            geocoder.getFromLocationName(query, 5)
        }
        addresses.orEmpty().mapNotNull { addr ->
            if (!addr.hasLatitude() || !addr.hasLongitude()) return@mapNotNull null
            val title = addr.featureName ?: addr.locality ?: query
            val sub = listOfNotNull(addr.thoroughfare, addr.locality, addr.countryName)
                .distinct()
                .joinToString(", ")
                .ifBlank { addr.getAddressLine(0) ?: query }
            MapPlaceResult(title = title, subtitle = sub, lat = addr.latitude, lon = addr.longitude)
        }
    }.getOrDefault(emptyList())
}

private fun httpGetText(urlStr: String, timeoutMs: Int): String? {
    val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
        connectTimeout = timeoutMs
        readTimeout = timeoutMs
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; CarHeadUnit) DriveDash/2.0")
        setRequestProperty("Accept", "application/json")
        setRequestProperty("Accept-Language", "en-US,en;q=0.9")
    }
    return try {
        if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader().use { it.readText() }
        } else {
            null
        }
    } finally {
        conn.disconnect()
    }
}

private suspend fun fetchDrivingRoute(
    startLat: Double,
    startLon: Double,
    dest: MapPlaceResult
): InAppRoute = withContext(Dispatchers.IO) {
    runCatching {
        val urlStr = "https://router.project-osrm.org/route/v1/driving/$startLon,$startLat;${dest.lon},${dest.lat}?overview=full&geometries=geojson&steps=true"
        val body = httpGetText(urlStr, timeoutMs = 5500) ?: return@runCatching fallbackDirectRoute(startLat, startLon, dest)
        val root = JSONObject(body)
        val routes = root.optJSONArray("routes")
        if (routes != null && routes.length() > 0) {
            val first = routes.getJSONObject(0)
            val dist = first.optDouble("distance", 0.0)
            val dur = first.optDouble("duration", 0.0)
            val coords = first.optJSONObject("geometry")?.optJSONArray("coordinates")
            val pts = if (coords != null) {
                buildList(coords.length()) {
                    for (i in 0 until coords.length()) {
                        val pt = coords.getJSONArray(i)
                        val lon = pt.optDouble(0)
                        val lat = pt.optDouble(1)
                        add(lat to lon)
                    }
                }
            } else {
                listOf(startLat to startLon, dest.lat to dest.lon)
            }
            val nextTurn = parseNextTurnInstruction(first)
            InAppRoute(
                destination = dest,
                points = pts,
                distanceMeters = dist,
                durationSeconds = dur,
                nextTurnText = nextTurn
            )
        } else {
            fallbackDirectRoute(startLat, startLon, dest)
        }
    }.getOrElse {
        fallbackDirectRoute(startLat, startLon, dest)
    }
}

private fun parseNextTurnInstruction(routeObj: JSONObject): String? {
    return runCatching {
        val steps = routeObj.optJSONArray("legs")?.optJSONObject(0)?.optJSONArray("steps") ?: return null
        val step = if (steps.length() > 1) steps.getJSONObject(1) else steps.optJSONObject(0) ?: return null
        val maneuver = step.optJSONObject("maneuver")
        val type = maneuver?.optString("type").orEmpty().replace('_', ' ').trim()
        val mod = maneuver?.optString("modifier").orEmpty().replace('_', ' ').trim()
        val road = step.optString("name").trim()
        val dist = step.optDouble("distance", 0.0)
        val dir = listOf(type, mod).filter { it.isNotEmpty() }.joinToString(" ")
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
        val street = if (road.isNotEmpty()) " on $road" else ""
        val distTxt = if (dist > 5.0) " (${fmtRouteDist(dist)})" else ""
        (dir + street + distTxt).trim().takeIf { it.isNotEmpty() }
    }.getOrNull()
}

private fun fallbackDirectRoute(startLat: Double, startLon: Double, dest: MapPlaceResult): InAppRoute {
    val dLat = Math.toRadians(dest.lat - startLat)
    val dLon = Math.toRadians(dest.lon - startLon)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(startLat)) * cos(Math.toRadians(dest.lat)) * sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    val distMeters = 6_371_000.0 * c
    val estSec = (distMeters / 11.0).coerceAtLeast(60.0)
    return InAppRoute(
        destination = dest,
        points = listOf(startLat to startLon, dest.lat to dest.lon),
        distanceMeters = distMeters,
        durationSeconds = estSec,
        nextTurnText = "Direct heading"
    )
}

private fun fmtRouteDist(meters: Double): String {
    return if (meters >= 1000.0) String.format(Locale.US, "%.1f km", meters / 1000.0)
    else "${meters.roundToInt()} m"
}

private fun fmtRouteTime(seconds: Double): String {
    val mins = (seconds / 60.0).roundToInt().coerceAtLeast(1)
    return if (mins >= 60) "${mins / 60}h ${mins % 60}m" else "$mins min"
}

private suspend fun fetchMapTile(style: String, z: Int, x: Int, y: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    val candidates = when (style) {
        "sat" -> listOf(
            "https://mt1.google.com/vt/lyrs=y&hl=en&x=$x&y=$y&z=$z",
            "https://mt0.google.com/vt/lyrs=y&hl=en&x=$x&y=$y&z=$z",
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
        )
        "dark" -> listOf(
            "https://a.basemaps.cartocdn.com/dark_all/$z/$x/$y.png",
            "https://b.basemaps.cartocdn.com/dark_all/$z/$x/$y.png",
            "https://mt1.google.com/vt/lyrs=m&hl=en&x=$x&y=$y&z=$z",
            "https://tile.openstreetmap.org/$z/$x/$y.png"
        )
        else -> listOf(
            "https://mt1.google.com/vt/lyrs=m&hl=en&x=$x&y=$y&z=$z",
            "https://mt0.google.com/vt/lyrs=m&hl=en&x=$x&y=$y&z=$z",
            "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png",
            "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x",
            "https://tile.openstreetmap.org/$z/$x/$y.png"
        )
    }
    for (urlStr in candidates) {
        val bmp = runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 4500
                readTimeout = 4500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; CarHeadUnit) AppleWebKit/537.36 Chrome/120.0.0.0 Mobile Safari/537.36")
                setRequestProperty("Accept", "image/png,image/webp,image/*,*/*")
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return@runCatching null
                }
                conn.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
        if (bmp != null) return@withContext bmp
    }
    null
}

private fun lonToWorldX(lon: Double, worldPx: Double): Double {
    return ((lon + 180.0) / 360.0) * worldPx
}

private fun latToWorldY(lat: Double, worldPx: Double): Double {
    val latRad = lat.coerceIn(-85.05, 85.05) * PI / 180.0
    val mercN = ln(tan(PI / 4.0 + latRad / 2.0))
    return (worldPx / 2.0) - (worldPx * mercN / (2.0 * PI))
}

private fun worldXToLon(wx: Double, worldPx: Double): Double {
    return (wx / worldPx) * 360.0 - 180.0
}

private fun worldYToLat(wy: Double, worldPx: Double): Double {
    val mercN = ((worldPx / 2.0) - wy) * (2.0 * PI) / worldPx
    return (2.0 * atan(sinh(mercN)) - PI / 2.0) * 180.0 / PI
}
