package com.kesta.app.ui.alertas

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.alertas.Alerta
import com.kesta.app.data.alertas.Aviso
import com.kesta.app.ui.canasta.Cargando
import com.kesta.app.ui.canasta.ConfirmarDialog
import com.kesta.app.ui.canasta.EncabezadoCanasta
import com.kesta.app.ui.canasta.MensajeCanasta
import com.kesta.app.ui.components.KestaTextField
import com.kesta.app.ui.components.SystemBarsIcons
import com.kesta.app.ui.ofertas.comoKm
import com.kesta.app.ui.ofertas.comoPesos
import com.kesta.app.ui.ofertas.fechaCorta
import com.kesta.app.ui.ofertas.iconoDe
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaGreenLight
import com.kesta.app.ui.theme.KestaRed
import com.kesta.app.ui.theme.KestaTabInactive
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary

enum class PestanaAvisos(val titulo: String) {
    AVISOS("Avisos"),
    MIS_ALERTAS("Mis alertas"),
}

private const val INICIA_SESION = "Inicia sesión para crear alertas y recibir un aviso cuando baje el precio de un producto."
private const val COMO_CREAR = "Abre la comparación de un producto y toca «Avisarme si baja»."

/**
 * La campana del Inicio: los avisos que llegaron (el más reciente arriba; los nuevos con un punto) y las
 * alertas del usuario, que se pueden pausar o borrar. Tocar un aviso abre la comparación del producto.
 */
@Composable
fun AvisosContent(
    sesionIniciada: Boolean,
    pestana: PestanaAvisos,
    avisos: UiState<List<Aviso>>,
    alertas: UiState<List<Alerta>>,
    onPestana: (PestanaAvisos) -> Unit,
    onAbrirAviso: (presentacionId: Int) -> Unit,
    onAbrirAlerta: (presentacionId: Int) -> Unit,
    onActiva: (alertaId: Int, activa: Boolean) -> Unit,
    onEliminar: (alertaId: Int) -> Unit,
    onReintentar: () -> Unit,
    onIniciarSesion: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SystemBarsIcons(lightIcons = true)
    var borrando by rememberSaveable { mutableIntStateOf(-1) }
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(titulo = "Avisos de precio", subtitulo = "Te avisamos cuando baje lo que buscas", onVolver = onVolver)
            if (!sesionIniciada) {
                MensajeCanasta(INICIA_SESION, boton = "Iniciar sesión", onBoton = onIniciarSesion)
            } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PestanaAvisos.entries.forEach { p ->
                    val elegida = p == pestana
                    Text(
                        p.titulo,
                        textAlign = TextAlign.Center,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (elegida) Color.White else KestaTextPrimary,
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                            .background(if (elegida) KestaGreen else KestaTabInactive)
                            .clickable { onPestana(p) }
                            .padding(vertical = 10.dp),
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (pestana) {
                    PestanaAvisos.AVISOS -> Lista(
                        estado = avisos,
                        vacio = "Aún no tienes avisos.\n$COMO_CREAR",
                        onReintentar = onReintentar,
                    ) { a -> AvisoFila(a, onClick = a.presentacionId?.let { id -> { onAbrirAviso(id) } }) }
                    PestanaAvisos.MIS_ALERTAS -> Lista(
                        estado = alertas,
                        vacio = "No tienes alertas.\n$COMO_CREAR",
                        onReintentar = onReintentar,
                    ) { a ->
                        AlertaFila(
                            alerta = a,
                            onClick = { onAbrirAlerta(a.presentacionId) },
                            onActiva = { activa -> onActiva(a.id, activa) },
                            onEliminar = { borrando = a.id },
                        )
                    }
                }
            }
            }
        }
    }
    if (borrando >= 0) {
        val id = borrando
        ConfirmarDialog(
            titulo = "Borrar alerta",
            texto = "Ya no te avisaremos cuando baje el precio de este producto. Los avisos que ya recibiste se conservan.",
            accion = "Borrar",
            onConfirmar = {
                borrando = -1
                onEliminar(id)
            },
            onDismiss = { borrando = -1 },
        )
    }
}

@Composable
private fun <T> Lista(
    estado: UiState<List<T>>,
    vacio: String,
    onReintentar: () -> Unit,
    fila: @Composable (T) -> Unit,
) {
    when (estado) {
        UiState.Idle, UiState.Loading -> Cargando()
        UiState.Empty -> MensajeCanasta(vacio)
        is UiState.Error -> MensajeCanasta(estado.message, boton = "Reintentar", esError = true, onBoton = onReintentar)
        is UiState.Success -> LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(estado.data) { fila(it) }
        }
    }
}

private val FormaFila = RoundedCornerShape(14.dp)

@Composable
private fun AvisoFila(aviso: Aviso, onClick: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FormaFila)
            .background(if (aviso.leido) Color.White else KestaGreenLight)
            .border(1.dp, KestaBorder, FormaFila)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(if (aviso.leido) Color.Transparent else KestaRed))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(aviso.titulo, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            Text(aviso.cuerpo, fontSize = 13.sp, color = KestaTextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(fechaCorta(aviso.fechaEnvio), fontSize = 11.sp, color = KestaTextMuted, modifier = Modifier.weight(1f))
                if (onClick != null) Text("Ver precios →", fontSize = 13.sp, color = KestaGreen, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AlertaFila(alerta: Alerta, onClick: () -> Unit, onActiva: (Boolean) -> Unit, onEliminar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(FormaFila).border(1.dp, KestaBorder, FormaFila).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(iconoDe(alerta.producto), fontSize = 24.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(alerta.producto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            Text(
                "A ${alerta.precioObjetivo.comoPesos()} o menos · ${alerta.radioKm.comoKm()}",
                fontSize = 12.sp,
                color = KestaTextMuted,
            )
            Text(
                if (alerta.activa) "Activa" else "En pausa",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (alerta.activa) KestaGreen else KestaTextMuted,
            )
        }
        Switch(
            checked = alerta.activa,
            onCheckedChange = onActiva,
            colors = SwitchDefaults.colors(checkedTrackColor = KestaGreen, checkedThumbColor = Color.White),
        )
        Box(
            modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onEliminar),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Delete, contentDescription = "Borrar alerta de ${alerta.producto}", tint = KestaTextMuted)
        }
    }
}

/** Texto del precio objetivo -> número, o null si no es un precio válido. Acepta coma o punto decimal. */
internal fun precioObjetivoDe(texto: String): Double? {
    val n = texto.trim().replace(',', '.').toDoubleOrNull() ?: return null
    if (n <= 0.0 || n > 100_000.0) return null
    return kotlin.math.round(n * 100.0) / 100.0
}

/**
 * "Avisarme si baja" desde la comparación. El usuario escribe el precio al que quiere comprar; la alerta
 * usa su ubicación y radio de búsqueda actuales.
 */
@Composable
fun CrearAlertaDialog(
    producto: String,
    /** El precio vigente más bajo en la zona, para orientar. Null si no hay. */
    precioMasBajo: Double?,
    radioKm: Int,
    creando: Boolean,
    onCrear: (Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var texto by rememberSaveable { mutableStateOf("") }
    val objetivo = precioObjetivoDe(texto)
    val error = if (texto.isNotBlank() && objetivo == null) "Escribe un precio válido, por ejemplo 25.50" else null
    val puede = objetivo != null && !creando
    AlertDialog(
        onDismissRequest = { if (!creando) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Avisarme si baja") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(producto, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                if (precioMasBajo != null) {
                    Text("Hoy el más barato cerca de ti está en ${precioMasBajo.comoPesos()}.", fontSize = 13.sp, color = KestaTextMuted)
                }
                KestaTextField(
                    value = texto,
                    onValueChange = { nuevo -> texto = nuevo.filter { it.isDigit() || it == '.' || it == ',' }.take(9) },
                    placeholder = "Precio objetivo, ej. 25.50",
                    error = error,
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                    onImeAction = { if (puede) onCrear(objetivo!!) },
                )
                val nota = if (objetivo != null && precioMasBajo != null && objetivo >= precioMasBajo) {
                    "Ya hay un precio así cerca de ti: te llegará el aviso en cuanto la guardes."
                } else {
                    "Te avisamos cuando se publique este producto a ese precio o menos, a $radioKm km de tu ubicación."
                }
                Text(nota, fontSize = 12.sp, color = KestaTextMuted)
            }
        },
        confirmButton = {
            TextButton(onClick = { objetivo?.let(onCrear) }, enabled = puede) {
                Text(if (creando) "Guardando…" else "Guardar alerta", color = if (puede) KestaGreen else KestaTextMuted, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creando) { Text("Cancelar", color = KestaTextMuted) }
        },
    )
}
