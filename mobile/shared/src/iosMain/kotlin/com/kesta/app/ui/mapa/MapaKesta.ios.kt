package com.kesta.app.ui.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kesta.app.data.location.Location
import com.kesta.app.ui.theme.KestaTabInactive
import com.kesta.app.ui.theme.KestaTextMuted

@Composable
actual fun MapaKesta(
    centro: Location,
    radioKm: Int,
    puntos: List<PuntoMapa>,
    seleccionado: Int?,
    onSeleccionar: (Int) -> Unit,
    modifier: Modifier,
) {
    // Pendiente: MapKit. Mientras tanto, las tarjetas de comercios siguen funcionando debajo.
    Box(modifier.background(KestaTabInactive), contentAlignment = Alignment.Center) {
        Text(
            "El mapa por ahora solo está disponible en Android.",
            color = KestaTextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(24.dp),
        )
    }
}
