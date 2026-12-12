package com.example.ui.components

import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalCockpitPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.asinh
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

private object MapTileCache {
    private val cache = LruCache<String, ImageBitmap>(28)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) {
        cache.put(key, bmp)
    }
}

/**
 * Ultra-lightweight Slippy Tile Map Canvas for 2 GB RAM car head units (< 4 MB tile cache).
 * Displays dark-night or daylight vector-styled map tiles centered on live car GPS coordinates,
 * pan/zoom gestures, recenter control, and a "Go to..." search bar launching Google Maps navigation.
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
    modifier: Modifier = Modifier
) {
    val palette = LocalCockpitPalette.current
    var zoom by remember { mutableIntStateOf(15) }
    var followGps by remember { mutableStateOf(true) }
    var centerLat by remember { mutableDoubleStateOf(latitude) }
    var centerLon by remember { mutableDoubleStateOf(longitude) }
    var searchQuery by remember { mutableStateOf("") }
    var tileTick by remember { mutableIntStateOf(0) }
    val loadingKeys = remember { HashSet<String>() }

    LaunchedEffect(latitude, longitude, followGps) {
        if (followGps) {
            centerLat = latitude
            centerLon = longitude
        }
    }

    val tileStyle = if (headlightsOn) "dark" else "light"
    val tileSizePx = 256f

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (headlightsOn) Color(0xFF0E1722) else Color(0xFFDCE5EE))
            .border(1.dp, palette.border, RoundedCornerShape(22.dp))
            .testTag("live_map_pane")
    ) {
        // Interactive Pan Canvas
        val scope = androidx.compose.runtime.rememberCoroutineScope()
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
            // Reference tileTick so newly fetched tiles trigger immediate redraw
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

            // Fallback subtle street grid while loading or offline
            val gridColor = if (headlightsOn) Color(0xFF1A2838) else Color(0xFFC0CEDB)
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

            // Visible Slippy Map Tiles
            val minTileX = floor(topLeftWX / tileSizePx).toInt()
            val maxTileX = floor((topLeftWX + w) / tileSizePx).toInt()
            val minTileY = floor(topLeftWY / tileSizePx).toInt().coerceAtLeast(0)
            val maxTileY = floor((topLeftWY + h) / tileSizePx).toInt().coerceAtMost(n.toInt() - 1)
            val maxIdx = n.toInt()

            for (txRaw in minTileX..maxTileX) {
                val tx = ((txRaw % maxIdx) + maxIdx) % maxIdx
                for (ty in minTileY..maxTileY) {
                    val key = "$tileStyle/$zoom/$tx/$ty"
                    val cached = MapTileCache.get(key)
                    val screenX = (txRaw * tileSizePx - topLeftWX).roundToInt()
                    val screenY = (ty * tileSizePx - topLeftWY).roundToInt()
                    if (cached != null) {
                        drawImage(
                            image = cached,
                            dstOffset = IntOffset(screenX, screenY),
                            dstSize = IntSize(tileSizePx.roundToInt() + 1, tileSizePx.roundToInt() + 1)
                        )
                    } else if (loadingKeys.add(key)) {
                        scope.launch {
                            val bmp = fetchMapTile(tileStyle, zoom, tx, ty)
                            if (bmp != null) {
                                MapTileCache.put(key, bmp)
                                tileTick++
                            }
                            loadingKeys.remove(key)
                        }
                    }
                }
            }

            // Car GPS Location Marker Position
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
            }
        }

        // Centered/GPS Navigation Arrow Puck
        if (followGps) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(40.dp)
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

        // Top-Left "Go to..." Google Maps Destination Search Bar (matching reference screenshot)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .fillMaxWidth(0.58f)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface.copy(alpha = 0.90f))
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = "Search destination",
                tint = palette.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable {
                        if (searchQuery.isNotBlank()) onSearchDestination(searchQuery.trim())
                        else onOpenFullMaps()
                    }
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = if (hasLocationFix) "Go to..." else "Go to... (Maps)",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                    cursorBrush = SolidColor(palette.accentCyan),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            if (searchQuery.isNotBlank()) onSearchDestination(searchQuery.trim())
                            else onOpenFullMaps()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Top-Right Map Controls: Recenter GPS + Zoom In/Out + Open Google Maps (matching reference screenshot)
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
                    .background(palette.surface.copy(alpha = 0.92f))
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
                    .background(palette.surface.copy(alpha = 0.92f))
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { zoom = (zoom + 1).coerceAtMost(18) }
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
                        .clickable { zoom = (zoom - 1).coerceAtLeast(10) }
                        .testTag("map_zoom_out"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

private suspend fun fetchMapTile(style: String, z: Int, x: Int, y: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    val urlStr = if (style == "dark") {
        "https://a.basemaps.cartocdn.com/dark_all/$z/$x/$y.png"
    } else {
        "https://a.basemaps.cartocdn.com/rastertiles/voyager/$z/$x/$y.png"
    }
    runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4500
            readTimeout = 4500
            setRequestProperty("User-Agent", "DriveDashCarHeadUnit/1.0")
        }
        conn.inputStream.use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()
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
