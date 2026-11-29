package com.kesta.app.ui.mapa

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.kesta.app.data.location.Location
import kotlin.math.ln

/** Zoom para que el círculo del radio quepa en pantalla: 1 km ≈ 15, 3 km ≈ 13.4, 20 km ≈ 10.7. */
private fun zoomPara(radioKm: Int): Float = (15.0 - ln(radioKm.toDouble().coerceAtLeast(1.0)) / ln(2.0)).toFloat().coerceIn(9f, 16f)

@Composable
actual fun MapaKesta(
    centro: Location,
    radioKm: Int,
    puntos: List<PuntoMapa>,
    seleccionado: Int?,
    onSeleccionar: (Int) -> Unit,
    modifier: Modifier,
) {
    val origen = LatLng(centro.lat, centro.lng)
    val camara = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(origen, zoomPara(radioKm))
    }
    // Si cambia la ubicación o el radio, el mapa vuelve a encuadrar la zona.
    LaunchedEffect(centro, radioKm) {
        camara.animate(CameraUpdateFactory.newLatLngZoom(origen, zoomPara(radioKm)))
    }
    // Al elegir un comercio (en el mapa o en su tarjeta) el mapa se centra en él.
    LaunchedEffect(seleccionado) {
        val p = puntos.firstOrNull { it.id == seleccionado } ?: return@LaunchedEffect
        camara.animate(CameraUpdateFactory.newLatLngZoom(LatLng(p.lat, p.lng), 15f))
    }
    GoogleMap(
        modifier = modifier,
        cameraPositionState = camara,
        uiSettings = MapUiSettings(zoomControlsEnabled = false, mapToolbarEnabled = false),
    ) {
        Circle(
            center = origen,
            radius = radioKm * 1000.0,
            fillColor = Color(0x140A4033),
            strokeColor = Color(0x660A4033),
            strokeWidth = 3f,
        )
        // El usuario se dibuja con un marcador propio (azul) para que también se vea cuando se usa el
        // centro de Morelia porque no dio permiso de ubicación.
        val yo = remember(origen) { MarkerState(position = origen) }
        Marker(
            state = yo,
            title = "Tú estás aquí",
            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
            zIndex = 2f,
        )
        puntos.forEach { p ->
            key(p.id) {
                val estado = remember(p.lat, p.lng) { MarkerState(position = LatLng(p.lat, p.lng)) }
                Marker(
                    state = estado,
                    title = p.titulo,
                    snippet = p.detalle,
                    // Verde para supermercado y naranja para tianguis, como las etiquetas de la app.
                    icon = BitmapDescriptorFactory.defaultMarker(
                        if (p.informal) BitmapDescriptorFactory.HUE_ORANGE else BitmapDescriptorFactory.HUE_GREEN,
                    ),
                    alpha = if (seleccionado == null || seleccionado == p.id) 1f else 0.55f,
                    zIndex = if (seleccionado == p.id) 1f else 0f,
                    onClick = {
                        onSeleccionar(p.id)
                        false // false: además de avisar, el mapa muestra el globo con el nombre.
                    },
                )
            }
        }
    }
}
