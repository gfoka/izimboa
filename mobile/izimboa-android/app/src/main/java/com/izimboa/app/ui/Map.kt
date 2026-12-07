package com.izimboa.app.ui

import android.graphics.drawable.GradientDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.izimboa.app.data.LatLng
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/** Douala, centre par défaut des cartes. */
val DOUALA = LatLng(4.0511, 9.7679)

/** Un point affiché sur la carte : couleur au format 0xAARRGGBB. */
data class MapPin(val at: LatLng, val color: Int, val title: String)

private fun pinIcon(color: Int) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
    setStroke(6, android.graphics.Color.WHITE)
    setSize(46, 46)
}

/** Carte OpenStreetMap qui suit le cycle de vie de l'écran (pause = pas de téléchargement de tuiles). */
@Composable
private fun rememberMapView(): MapView? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current
    val map = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 5.0
            maxZoomLevel = 19.0
            isTilesScaledToDpi = true
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); map.onDetach() }
    }
    return map
}

/**
 * Carte pour choisir un lieu : l'épingle reste au centre, on déplace la carte dessous.
 * [center] recentre la carte (résultat de recherche, « Ma position ») ; [onMove] donne le nouveau centre.
 */
@Composable
fun PickerMap(center: LatLng, zoom: Double, onMove: (LatLng) -> Unit, modifier: Modifier = Modifier) {
    val map = rememberMapView() ?: return
    LaunchedEffect(center, zoom) {
        map.controller.setZoom(zoom)
        map.controller.setCenter(GeoPoint(center.lat, center.lng))
    }
    DisposableEffect(map) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                val c = map.mapCenter
                onMove(LatLng(c.latitude, c.longitude))
                return false
            }
            override fun onZoom(event: ZoomEvent?): Boolean = false
        }
        map.addMapListener(listener)
        onDispose { map.removeMapListener(listener) }
    }
    AndroidView(factory = { map }, modifier = modifier)
}

/** Carte de suivi : ramassage, livraison et livreur ; cadrée pour tout montrer. */
@Composable
fun TrackingMap(pins: List<MapPin>, modifier: Modifier = Modifier) {
    val map = rememberMapView() ?: return
    LaunchedEffect(pins) {
        map.overlays.removeAll { it is Marker }
        pins.forEach { p ->
            map.overlays.add(Marker(map).apply {
                position = GeoPoint(p.at.lat, p.at.lng)
                icon = pinIcon(p.color)
                title = p.title
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            })
        }
        if (pins.size >= 2) {
            val box = BoundingBox.fromGeoPoints(pins.map { GeoPoint(it.at.lat, it.at.lng) })
            map.post { map.zoomToBoundingBox(box.increaseByScale(1.5f), false, 60) }
        } else if (pins.size == 1) {
            map.controller.setZoom(15.0)
            map.controller.setCenter(GeoPoint(pins[0].at.lat, pins[0].at.lng))
        }
        map.invalidate()
    }
    AndroidView(factory = { map }, modifier = modifier)
}
