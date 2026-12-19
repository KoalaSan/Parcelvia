package com.koalasan.parcelvia.ui

import android.content.Context
import android.webkit.WebView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.koalasan.parcelvia.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Mapa OpenStreetMap sin claves ni rastreadores (0.2.0).
 * Solo se consulta Nominatim cuando el usuario abre el mapa, con caché local
 * y máximo 1 petición por segundo. Sin ubicación conocida no se inventa nada.
 */
private data class MapPoint(val lat: Double, val lon: Double, val label: String)

private suspend fun geocode(context: Context, place: String): MapPoint? {
    val prefs = context.getSharedPreferences("geocode_cache", Context.MODE_PRIVATE)
    prefs.getString(place.lowercase(), null)?.let { cached ->
        val parts = cached.split(",")
        if (parts.size == 2) {
            val lat = parts[0].toDoubleOrNull(); val lon = parts[1].toDoubleOrNull()
            if (lat != null && lon != null) return MapPoint(lat, lon, place)
        }
        return null
    }
    val point = withContext(Dispatchers.IO) {
        runCatching {
            val query = URLEncoder.encode(place, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&q=$query")
            val conn = url.openConnection() as HttpURLConnection
            conn.setRequestProperty("User-Agent", "Parcelvia/0.2 (Android; seguimiento de paquetes)")
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            val body = conn.inputStream.bufferedReader().readText()
            val array = JSONArray(body)
            if (array.length() == 0) null
            else {
                val obj = array.getJSONObject(0)
                MapPoint(obj.getDouble("lat"), obj.getDouble("lon"), place)
            }
        }.getOrNull()
    }
    prefs.edit().putString(place.lowercase(),
        point?.let { "${it.lat},${it.lon}" } ?: "").apply()
    return point
}

@Composable
fun MapScreen(state: AppState, id: Long) {
    val parcel by state.repo.parcel(id).collectAsState(initial = null)
    val events by state.repo.events(id).collectAsState(initial = emptyList())
    val context = LocalContext.current
    var points by remember { mutableStateOf<List<MapPoint>?>(null) }
    val places = remember(parcel, events) {
        (listOfNotNull(parcel?.lastLocation) + events.mapNotNull { it.location })
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
    LaunchedEffect(places) {
        if (places.isEmpty()) { points = emptyList(); return@LaunchedEffect }
        val found = mutableListOf<MapPoint>()
        places.forEach { place ->
            geocode(context, place)?.let { found += it }
            delay(1100) // Nominatim: máximo 1 petición por segundo
        }
        points = found
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { state.screen = Screen.Detail(id) }) {
                Icon(PIcons.Back, contentDescription = stringResource(R.string.action_back))
            }
            Icon(PIcons.Pin, contentDescription = null, Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.map_title), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold)
        }
        Text(stringResource(R.string.map_privacy), Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        val current = points
        when {
            current == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            current.isEmpty() -> EmptyState(stringResource(R.string.map_title),
                stringResource(R.string.map_empty))
            else -> {
                val markersJson = current.joinToString(",", "[", "]") {
                    "{\"lat\":${it.lat},\"lon\":${it.lon},\"label\":\"" +
                        it.label.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}"
                }
                val html = remember(markersJson) { leafletHtml(markersJson) }
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            loadDataWithBaseURL("https://tile.openstreetmap.org/", html,
                                "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

private fun leafletHtml(markersJson: String): String = """
<!DOCTYPE html><html><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<link rel="stylesheet" href="https://unpkg.com/leaflet@1.9.4/dist/leaflet.css">
<script src="https://unpkg.com/leaflet@1.9.4/dist/leaflet.js"></script>
<style>html,body,#map{height:100%;margin:0}</style></head>
<body><div id="map"></div><script>
var markers = $markersJson;
var map = L.map('map');
L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
  attribution: '&copy; OpenStreetMap contributors'
}).addTo(map);
var bounds = [];
markers.forEach(function(m) {
  L.marker([m.lat, m.lon]).addTo(map).bindPopup(m.label);
  bounds.push([m.lat, m.lon]);
});
if (bounds.length === 1) { map.setView(bounds[0], 11); }
else { map.fitBounds(bounds, {padding: [30, 30]}); }
</script></body></html>
""".trimIndent()
