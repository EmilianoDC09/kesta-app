package com.kesta.app.ui.mapa

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kesta.app.data.location.Location

/** Un comercio marcado en el mapa. */
data class PuntoMapa(
    val id: Int,
    val lat: Double,
    val lng: Double,
    val titulo: String,
    val detalle: String,
    val informal: Boolean,
)

/**
 * Mapa con la ubicación del usuario, el círculo del radio de búsqueda y los comercios.
 * En Android es Google Maps; en iOS todavía no hay mapa.
 *
 * Al tocar un comercio se llama a [onSeleccionar]; cuando cambia [seleccionado], el mapa se centra en él.
 */
@Composable
expect fun MapaKesta(
    centro: Location,
    radioKm: Int,
    puntos: List<PuntoMapa>,
    seleccionado: Int?,
    onSeleccionar: (Int) -> Unit,
    modifier: Modifier = Modifier,
)
