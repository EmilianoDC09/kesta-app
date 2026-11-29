package com.kesta.app.ui.mapa

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.location.Location
import com.kesta.app.ui.comparison.BotonComoLlegar
import com.kesta.app.ui.comparison.EtiquetaCanal
import com.kesta.app.ui.components.KestaBottomBar
import com.kesta.app.ui.components.KestaTab
import com.kesta.app.ui.components.SystemBarsIcons
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary

/**
 * "Ubicación": mapa con la ubicación del usuario, su radio de búsqueda y los comercios con los precios
 * más bajos de la zona. Debajo, una tarjeta por comercio; tocar una tarjeta centra el mapa en él y
 * tocar un marcador lleva a su tarjeta.
 */
@Composable
fun MapaContent(
    centro: Location,
    radioKm: Int,
    /** "Mi ubicación actual" o "Centro de Morelia". */
    origen: String,
    estado: UiState<List<ComercioMapaUi>>,
    /** "Según 20 productos de tu zona"; null mientras carga. */
    basadoEn: String?,
    onComoLlegar: (lat: Double, lng: Double) -> Unit,
    onReintentar: () -> Unit,
    onInicio: () -> Unit,
    onReportar: () -> Unit,
    onCanasta: () -> Unit,
    onPerfil: () -> Unit,
    modifier: Modifier = Modifier,
    canastas: Int = 0,
    pulsoCanasta: Int = 0,
) {
    // El mapa es claro: iconos oscuros en la barra de estado.
    SystemBarsIcons(lightIcons = false)
    var seleccionado by rememberSaveable { mutableStateOf<Int?>(null) }
    val comercios = (estado as? UiState.Success)?.data.orEmpty()
    val lista = rememberLazyListState()

    // Al tocar un marcador, la lista de tarjetas se desplaza hasta su comercio.
    LaunchedEffect(seleccionado, comercios) {
        val i = comercios.indexOfFirst { it.id == seleccionado }
        if (i >= 0) lista.animateScrollToItem(i)
    }

    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Box(Modifier.fillMaxSize()) {
            MapaKesta(
                centro = centro,
                radioKm = radioKm,
                puntos = comercios.map { PuntoMapa(it.id, it.lat, it.lng, it.nombre, it.resumen, it.informal) },
                seleccionado = seleccionado,
                onSeleccionar = { seleccionado = it },
                modifier = Modifier.fillMaxSize(),
            )

            // Encabezado flotante
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .fillMaxWidth()
                    .shadow(6.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Mejores precios cerca de ti", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Text(
                    listOfNotNull("$origen · radio de $radioKm km", basadoEn).joinToString(" · "),
                    fontSize = 12.sp,
                    color = KestaTextMuted,
                )
            }

            // Tarjetas de comercios (o el estado) sobre la barra inferior
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 96.dp)) {
                when (estado) {
                    UiState.Idle, UiState.Loading -> Aviso { CircularProgressIndicator(color = KestaGreen, modifier = Modifier.size(24.dp)) }
                    UiState.Empty -> Aviso {
                        Text(
                            "No encontramos ofertas en tu radio. Prueba con un radio mayor en Cuenta.",
                            fontSize = 13.sp,
                            color = KestaTextMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                    is UiState.Error -> Aviso {
                        Text(
                            "${estado.message} Toca para reintentar.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clickable(onClick = onReintentar),
                        )
                    }
                    is UiState.Success -> LazyRow(
                        state = lista,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(estado.data, key = { _, c -> c.id }) { _, c ->
                            TarjetaComercio(
                                comercio = c,
                                elegido = c.id == seleccionado,
                                onClick = { seleccionado = c.id },
                                onComoLlegar = { onComoLlegar(c.lat, c.lng) },
                            )
                        }
                    }
                }
            }

            KestaBottomBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                selected = KestaTab.UBICACION,
                onInicio = onInicio,
                onUbicacion = {},
                onReportar = onReportar,
                onCanasta = onCanasta,
                onPerfil = onPerfil,
                canastas = canastas,
                pulsoCanasta = pulsoCanasta,
            )
        }
    }
}

@Composable
private fun Aviso(contenido: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) { contenido() }
}

@Composable
private fun TarjetaComercio(
    comercio: ComercioMapaUi,
    elegido: Boolean,
    onClick: () -> Unit,
    onComoLlegar: () -> Unit,
) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(290.dp)
            .shadow(6.dp, forma)
            .clip(forma)
            .background(Color.White)
            .border(if (elegido) 2.dp else 1.dp, if (elegido) KestaGreen else KestaBorder, forma)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                comercio.nombre,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = KestaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            EtiquetaCanal(comercio.canal, comercio.informal)
        }
        Text(comercio.detalle, fontSize = 11.sp, color = KestaTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(comercio.resumen, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaGreen)
        comercio.ejemplos.take(2).forEach { (producto, precio) ->
            Column {
                Text(producto, fontSize = 12.sp, color = KestaTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(precio, fontSize = 11.sp, color = KestaTextMuted)
            }
        }
        if (comercio.ejemplos.size > 2) {
            Text("y ${comercio.ejemplos.size - 2} más", fontSize = 11.sp, color = KestaTextMuted)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            BotonComoLlegar(onComoLlegar)
        }
    }
}
