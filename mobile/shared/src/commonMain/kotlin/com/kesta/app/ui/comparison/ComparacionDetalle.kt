package com.kesta.app.ui.comparison

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kesta.app.core.ui.UiState
import com.kesta.app.ui.components.KestaControlShape
import com.kesta.app.ui.components.SystemBarsIcons
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGold
import com.kesta.app.ui.theme.KestaGoldLight
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaGreenLight
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary

/**
 * Pantalla de comparación de una presentación: mínimo, mediana y máximo de cada canal, el ahorro
 * (diferencia entre medianas) y la lista de comercios del más cercano al más lejano, cada uno con
 * su botón "Cómo llegar".
 *
 * [titulo] y [subtitulo] se muestran mientras carga; con datos se usan los de [estado].
 */
@Composable
fun ComparacionDetalleContent(
    estado: UiState<DetalleComparacionUi>,
    titulo: String,
    subtitulo: String,
    onVolver: () -> Unit,
    onComoLlegar: (lat: Double, lng: Double) -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    /** "¿Viste otro precio?": abre el reporte de precio con este producto ya elegido. */
    onReportar: (() -> Unit)? = null,
    /** "Avisarme si baja": crea una alerta de precio. Null = no se muestra (invitado). */
    onAvisarme: (() -> Unit)? = null,
) {
    SystemBarsIcons(lightIcons = true)
    val datos = (estado as? UiState.Success)?.data
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            Encabezado(
                titulo = datos?.producto ?: titulo,
                subtitulo = datos?.presentacion ?: subtitulo,
                onVolver = onVolver,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (estado) {
                    UiState.Idle, UiState.Loading -> CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = KestaGreen,
                    )

                    UiState.Empty -> Text(
                        "No hay precios de este producto en tu zona.",
                        color = KestaTextMuted,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    )

                    is UiState.Error -> Column(
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(estado.message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        Button(
                            onClick = onReintentar,
                            shape = KestaControlShape,
                            colors = ButtonDefaults.buttonColors(containerColor = KestaGreen),
                        ) { Text("Reintentar") }
                    }

                    is UiState.Success -> Detalle(estado.data, onComoLlegar, onReportar, onAvisarme)
                }
            }
        }
    }
}

@Composable
private fun Encabezado(titulo: String, subtitulo: String, onVolver: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(KestaGreen)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onVolver),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (subtitulo.isNotBlank()) {
                Text(subtitulo, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun Detalle(
    detalle: DetalleComparacionUi,
    onComoLlegar: (Double, Double) -> Unit,
    onReportar: (() -> Unit)?,
    onAvisarme: (() -> Unit)?,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Veredicto(detalle) }
        if (onAvisarme != null) {
            item {
                OutlinedButton(
                    onClick = onAvisarme,
                    shape = KestaControlShape,
                    border = BorderStroke(1.dp, KestaGreen),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Filled.Notifications, contentDescription = null, tint = KestaGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Avisarme si baja", color = KestaGreen, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResumenCanalCard(detalle.formal, Modifier.weight(1f))
                ResumenCanalCard(detalle.informal, Modifier.weight(1f))
            }
        }
        item {
            Column(Modifier.padding(top = 4.dp)) {
                Text(
                    "Comercios cercanos (${detalle.comercios.size})",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = KestaTextPrimary,
                )
                Text("Del más cercano al más lejano", fontSize = 12.sp, color = KestaTextMuted)
            }
        }
        items(detalle.comercios) { comercio ->
            ComercioFila(comercio, onComoLlegar = { onComoLlegar(comercio.lat, comercio.lng) })
        }
        if (onReportar != null) {
            item {
                OutlinedButton(
                    onClick = onReportar,
                    shape = KestaControlShape,
                    border = BorderStroke(1.dp, KestaGreen),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) { Text("¿Viste otro precio? Repórtalo", color = KestaGreen, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

/** El ahorro (o el aviso de que falta un canal) en lo alto de la pantalla. */
@Composable
private fun Veredicto(detalle: DetalleComparacionUi) {
    val forma = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .background(if (detalle.esAviso) KestaGoldLight else KestaGreenLight)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (detalle.ahorroPesos != null && detalle.ahorroPorcentaje != null) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ahorro ${detalle.ahorroPesos}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = KestaGreen)
                Text(
                    detalle.ahorroPorcentaje,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(KestaGold)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Text(detalle.veredicto, fontSize = 13.sp, color = KestaTextPrimary)
    }
}

@Composable
private fun ResumenCanalCard(resumen: ResumenCanalUi, modifier: Modifier) {
    val forma = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(forma)
            .border(1.dp, if (resumen.masBarato) KestaGreen else KestaBorder, forma)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EtiquetaCanal(resumen.canal, resumen.informal)
        if (resumen.masBarato) {
            Text("Más barato", fontSize = 11.sp, color = KestaGreen, fontWeight = FontWeight.Bold)
        }
        if (resumen.mediana == null) {
            Text(resumen.comercios, fontSize = 13.sp, color = KestaTextMuted)
        } else {
            FilaValor("Mínimo", resumen.minimo ?: "")
            FilaValor("Mediana", resumen.mediana, destacado = true)
            FilaValor("Máximo", resumen.maximo ?: "")
            Text(resumen.comercios, fontSize = 11.sp, color = KestaTextMuted)
        }
    }
}

@Composable
private fun FilaValor(etiqueta: String, valor: String, destacado: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, fontSize = 12.sp, color = KestaTextMuted)
        Text(
            valor,
            fontSize = if (destacado) 15.sp else 13.sp,
            fontWeight = if (destacado) FontWeight.Bold else FontWeight.Normal,
            color = KestaTextPrimary,
        )
    }
}

@Composable
private fun ComercioFila(comercio: ComercioUi, onComoLlegar: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .border(1.dp, KestaBorder, forma)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                EtiquetaCanal(comercio.canal, comercio.informal)
                Text(comercio.comercio, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Place, contentDescription = null, tint = KestaTextMuted, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(comercio.direccion, fontSize = 12.sp, color = KestaTextMuted)
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(comercio.precio, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Text(comercio.unidad, fontSize = 12.sp, color = KestaTextMuted)
            }
        }
        Text(
            listOf(comercio.distancia, "Fuente: ${comercio.fuente}", comercio.fecha)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            fontSize = 11.sp,
            color = KestaTextMuted,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (comercio.verificado) "✓ Verificado" else "Sin verificar",
                fontSize = 11.sp,
                color = if (comercio.verificado) KestaGreen else KestaTextMuted,
                fontWeight = FontWeight.Bold,
            )
            if (comercio.desactualizado) {
                Text("Precio desactualizado", fontSize = 11.sp, color = KestaGold)
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(
                onClick = onComoLlegar,
                shape = KestaControlShape,
                border = BorderStroke(1.dp, KestaGreen),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.height(36.dp),
            ) { Text("Cómo llegar", color = KestaGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
        }
    }
}
