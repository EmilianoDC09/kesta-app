package com.kesta.app.ui.comunidad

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.kesta.app.data.comunidad.EstadoReporte
import com.kesta.app.ui.canasta.Cargando
import com.kesta.app.ui.canasta.EncabezadoCanasta
import com.kesta.app.ui.canasta.MensajeCanasta
import com.kesta.app.ui.comparison.EtiquetaCanal
import com.kesta.app.ui.components.KestaControlShape
import com.kesta.app.ui.components.KestaPrimaryButton
import com.kesta.app.ui.components.KestaTextField
import com.kesta.app.ui.components.SystemBarsIcons
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGold
import com.kesta.app.ui.theme.KestaGoldLight
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaGreenLight
import com.kesta.app.ui.theme.KestaRed
import com.kesta.app.ui.theme.KestaTabInactive
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary

private const val INICIA_SESION = "Inicia sesión para reportar y verificar precios de la comunidad."

// ---------------------------------------------------------------------------
// Reportar un precio
// ---------------------------------------------------------------------------

/**
 * Reportar el precio que el usuario vio: producto y presentación (buscados en el catálogo), comercio
 * (de los que están a menos de [RADIO_REPORTE_KM] km, o buscado por nombre si no aparece) y precio capturado.
 */
@Composable
fun ReportarPrecioContent(
    sesionIniciada: Boolean,
    /** "Leche entera · Alpura · 1 L" si ya se eligió; null para mostrar el buscador. */
    productoElegido: String?,
    busqueda: String,
    resultados: UiState<List<ProductoBusquedaUi>>,
    /** Comercios a menos de [RADIO_REPORTE_KM] km. */
    comercios: UiState<List<ComercioUi>>,
    busquedaComercio: String,
    comerciosEncontrados: UiState<List<ComercioUi>>,
    /** El comercio elegido; null para mostrar los cercanos y el buscador. */
    comercioElegido: ComercioUi?,
    precioTexto: String,
    errorPrecio: String?,
    enviando: Boolean,
    puedeEnviar: Boolean,
    /** Qué falta para poder enviar (se muestra sobre el botón); null si el formulario está completo. */
    faltante: String?,
    onBusquedaChange: (String) -> Unit,
    onBuscar: () -> Unit,
    onElegirPresentacion: (productoId: Int, presentacionId: Int) -> Unit,
    onCambiarProducto: () -> Unit,
    onBusquedaComercioChange: (String) -> Unit,
    onBuscarComercio: () -> Unit,
    onElegirComercio: (Int) -> Unit,
    onCambiarComercio: () -> Unit,
    onPrecioChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onReintentarComercios: () -> Unit,
    onIniciarSesion: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SystemBarsIcons(lightIcons = true)
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(
                titulo = "Reportar precio",
                subtitulo = "Comparte el precio que viste en un comercio de Morelia",
                onVolver = onVolver,
            )
            if (!sesionIniciada) {
                MensajeCanasta(INICIA_SESION, boton = "Iniciar sesión", onBoton = onIniciarSesion)
            } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Paso("1", "Producto") }
                if (productoElegido != null) {
                    item { ProductoElegido(productoElegido, onCambiarProducto) }
                } else {
                    item {
                        // Busca sola mientras se escribe; la tecla de buscar del teclado busca de inmediato.
                        KestaTextField(
                            value = busqueda,
                            onValueChange = onBusquedaChange,
                            placeholder = "Escribe el producto, ej. leche",
                            imeAction = ImeAction.Search,
                            onImeAction = onBuscar,
                        )
                    }
                    when (resultados) {
                        UiState.Idle -> if (busqueda.isBlank()) {
                            item { TextoSuave("Escribe al menos 2 letras y toca la presentación que viste.") }
                        }
                        UiState.Loading -> item { CargandoPequeno() }
                        UiState.Empty -> item { TextoSuave("No encontramos productos con ese nombre.") }
                        is UiState.Error -> item { TextoSuave(resultados.message, error = true) }
                        is UiState.Success -> {
                            item { TextoSuave("Toca la presentación que viste:") }
                            // Las claves llevan prefijo: un id de producto puede coincidir con el de un comercio.
                            items(resultados.data, key = { "producto-${it.productoId}" }) { p ->
                                ProductoParaElegir(p, onElegirPresentacion)
                            }
                        }
                    }
                }

                item { Paso("2", "Comercio") }
                if (comercioElegido != null) {
                    item { ComercioElegido(comercioElegido, onCambiarComercio) }
                } else {
                    item {
                        KestaTextField(
                            value = busquedaComercio,
                            onValueChange = onBusquedaComercioChange,
                            placeholder = "¿No aparece? Búscalo por nombre o calle",
                            imeAction = ImeAction.Search,
                            onImeAction = onBuscarComercio,
                        )
                    }
                    if (busquedaComercio.trim().length < 2) {
                        when (comercios) {
                            UiState.Idle, UiState.Loading -> item { CargandoPequeno() }
                            UiState.Empty -> item {
                                TextoSuave("No hay comercios verificados a menos de $RADIO_REPORTE_KM km. Búscalo por nombre arriba.")
                            }
                            is UiState.Error -> item {
                                TextoSuave("${comercios.message} Toca para reintentar.", error = true, onClick = onReintentarComercios)
                            }
                            is UiState.Success -> {
                                item { TextoSuave("A menos de $RADIO_REPORTE_KM km de ti:") }
                                items(comercios.data, key = { "cercano-${it.ubicacionId}" }) { c ->
                                    ComercioParaElegir(c, elegido = false) { onElegirComercio(c.ubicacionId) }
                                }
                            }
                        }
                    } else {
                        when (comerciosEncontrados) {
                            UiState.Idle, UiState.Loading -> item { CargandoPequeno() }
                            UiState.Empty -> item {
                                TextoSuave("No encontramos comercios verificados con ese nombre a menos de $RADIO_BUSQUEDA_COMERCIO_KM km.")
                            }
                            is UiState.Error -> item {
                                TextoSuave("${comerciosEncontrados.message} Toca para reintentar.", error = true, onClick = onBuscarComercio)
                            }
                            is UiState.Success -> items(comerciosEncontrados.data, key = { "encontrado-${it.ubicacionId}" }) { c ->
                                ComercioParaElegir(c, elegido = false) { onElegirComercio(c.ubicacionId) }
                            }
                        }
                    }
                }

                item { Paso("3", "Precio") }
                item {
                    KestaTextField(
                        value = precioTexto,
                        onValueChange = onPrecioChange,
                        placeholder = "Ej. 24.50",
                        error = errorPrecio,
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    )
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HorizontalDivider(color = KestaBorder)
                if (faltante != null) {
                    // Dice por qué el botón está desactivado.
                    Text(faltante, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = KestaGold)
                } else {
                    Text(
                        "Tu precio no aparecerá en la comparación hasta que $VOTOS_REQUERIDOS personas lo confirmen.",
                        fontSize = 12.sp,
                        color = KestaTextMuted,
                    )
                }
                KestaPrimaryButton(text = "Enviar reporte", onClick = onEnviar, enabled = puedeEnviar, loading = enviando)
            }
            }
        }
    }
}

@Composable
private fun Paso(numero: String, titulo: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(KestaGreen), contentAlignment = Alignment.Center) {
            Text(numero, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(8.dp))
        Text(titulo, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
    }
}

@Composable
private fun ProductoElegido(texto: String, onCambiar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(KestaGreenLight)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(com.kesta.app.ui.ofertas.iconoDe(texto), fontSize = 24.sp)
        Spacer(Modifier.width(10.dp))
        Text(texto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary, modifier = Modifier.weight(1f))
        Text(
            "Cambiar",
            color = KestaGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onCambiar).padding(6.dp),
        )
    }
}

@Composable
private fun ComercioElegido(comercio: ComercioUi, onCambiar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(KestaGreenLight)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(comercio.nombre, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                if (comercio.canal.isNotBlank()) EtiquetaCanal(comercio.canal, comercio.informal)
            }
            Text(comercio.detalle, fontSize = 12.sp, color = KestaTextMuted)
        }
        Text(
            "Cambiar",
            color = KestaGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onCambiar).padding(6.dp),
        )
    }
}

@Composable
private fun ProductoParaElegir(producto: ProductoBusquedaUi, onElegir: (Int, Int) -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(producto.icono, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            Text(producto.nombre, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        }
        if (producto.presentaciones.isEmpty()) {
            TextoSuave("Este producto no tiene presentaciones para reportar.")
        }
        producto.presentaciones.forEach { (id, etiqueta) ->
            Text(
                etiqueta,
                fontSize = 14.sp,
                color = KestaGreen,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(KestaGreenLight)
                    .clickable { onElegir(producto.productoId, id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ComercioParaElegir(comercio: ComercioUi, elegido: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .border(if (elegido) 2.dp else 1.dp, if (elegido) KestaGreen else KestaBorder, forma)
            .background(if (elegido) KestaGreenLight else Color.White)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(comercio.nombre, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                if (comercio.canal.isNotBlank()) EtiquetaCanal(comercio.canal, comercio.informal)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = KestaTextMuted, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(2.dp))
                Text(comercio.detalle, fontSize = 12.sp, color = KestaTextMuted)
            }
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (elegido) KestaGreen else Color.White)
                .border(2.dp, if (elegido) KestaGreen else KestaBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (elegido) Icon(Icons.Filled.Check, contentDescription = "Elegido", tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CargandoPequeno() {
    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = KestaGreen, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun TextoSuave(texto: String, error: Boolean = false, onClick: (() -> Unit)? = null) {
    Text(
        texto,
        fontSize = 13.sp,
        color = if (error) MaterialTheme.colorScheme.error else KestaTextMuted,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick).padding(vertical = 4.dp) else Modifier,
    )
}

// ---------------------------------------------------------------------------
// Comunidad: por verificar y mis reportes
// ---------------------------------------------------------------------------

/** Pestañas de la pantalla Comunidad. */
enum class PestanaComunidad(val titulo: String) { POR_VERIFICAR("Por verificar"), MIS_REPORTES("Mis reportes") }

@Composable
fun ComunidadContent(
    sesionIniciada: Boolean,
    pestana: PestanaComunidad,
    pendientes: UiState<List<PendienteUi>>,
    misReportes: UiState<List<MiReporteUi>>,
    onPestana: (PestanaComunidad) -> Unit,
    onAbrirPendiente: (Int) -> Unit,
    onReportar: () -> Unit,
    onReintentar: () -> Unit,
    onIniciarSesion: () -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SystemBarsIcons(lightIcons = true)
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(titulo = "Comunidad", subtitulo = "Reporta y confirma precios de tu zona", onVolver = onVolver)
            if (!sesionIniciada) {
                MensajeCanasta(INICIA_SESION, boton = "Iniciar sesión", onBoton = onIniciarSesion)
            } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PestanaComunidad.entries.forEach { p ->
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
                    PestanaComunidad.POR_VERIFICAR -> ListaComunidad(
                        estado = pendientes,
                        vacio = "No hay reportes por verificar cerca de ti. ¡Vuelve más tarde!",
                        onReintentar = onReintentar,
                        encabezado = "¿Viste estos precios? Confírmalos o recházalos para que la comparación sea confiable.",
                    ) { PendienteFila(it) { onAbrirPendiente(it.reporteId) } }
                    PestanaComunidad.MIS_REPORTES -> ListaComunidad(
                        estado = misReportes,
                        vacio = "Todavía no has reportado precios.",
                        onReintentar = onReintentar,
                        encabezado = null,
                    ) { MiReporteFila(it) }
                }
            }
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                KestaPrimaryButton(text = "Reportar un precio", onClick = onReportar)
            }
            }
        }
    }
}

@Composable
private fun <T> ListaComunidad(
    estado: UiState<List<T>>,
    vacio: String,
    onReintentar: () -> Unit,
    encabezado: String?,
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
            if (encabezado != null) item { Text(encabezado, fontSize = 13.sp, color = KestaTextMuted) }
            items(estado.data) { fila(it) }
        }
    }
}

@Composable
private fun PendienteFila(p: PendienteUi, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.icono, fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.producto, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Text(p.presentacion, fontSize = 12.sp, color = KestaTextMuted)
            }
            Text(p.precio, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.comercio, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            if (p.canal.isNotBlank()) EtiquetaCanal(p.canal, p.informal)
        }
        Text("${p.detalle} · ${p.fecha}", fontSize = 11.sp, color = KestaTextMuted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.confirmaciones, fontSize = 12.sp, color = KestaGreen, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Verificar →", fontSize = 13.sp, color = KestaGreen, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MiReporteFila(r: MiReporteUi) {
    val forma = RoundedCornerShape(14.dp)
    val (fondo, color) = when (r.estado) {
        EstadoReporte.PENDIENTE -> KestaGoldLight to KestaGold
        EstadoReporte.APROBADO -> KestaGreenLight to KestaGreen
        EstadoReporte.RECHAZADO -> KestaTabInactive to KestaRed
    }
    Column(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(r.icono, fontSize = 24.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.producto, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Text("${r.comercio} · ${r.fecha}", fontSize = 12.sp, color = KestaTextMuted)
            }
            Text(r.precio, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        }
        Text(
            r.etiquetaEstado,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(fondo).padding(horizontal = 8.dp, vertical = 3.dp),
        )
        Text(r.nota, fontSize = 12.sp, color = KestaTextMuted)
    }
}

// ---------------------------------------------------------------------------
// Confirmar o rechazar un reporte
// ---------------------------------------------------------------------------

@Composable
fun VerificarReporteContent(
    reporte: PendienteUi?,
    votando: Boolean,
    onConfirmar: () -> Unit,
    onRechazar: (precioObservado: Double?) -> Unit,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SystemBarsIcons(lightIcons = true)
    var rechazando by rememberSaveable { mutableStateOf(false) }
    var precioVisto by rememberSaveable { mutableStateOf("") }
    var errorPrecio by rememberSaveable { mutableStateOf<String?>(null) }
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(titulo = "Verificar precio", subtitulo = "Reporte de otro usuario", onVolver = onVolver)
            if (reporte == null) {
                MensajeCanasta("Este reporte ya no está disponible.", boton = "Volver", onBoton = onVolver)
            } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item { TarjetaReporte(reporte) }
                item {
                    Text(
                        "¿Viste este precio en este comercio?",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = KestaTextPrimary,
                    )
                }
                item {
                    Text(
                        "Con $VOTOS_REQUERIDOS confirmaciones el precio se publica en la comparación; con $VOTOS_REQUERIDOS rechazos se descarta.",
                        fontSize = 12.sp,
                        color = KestaTextMuted,
                    )
                }
                if (rechazando) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("¿Qué precio viste? (opcional)", fontSize = 14.sp, color = KestaTextPrimary)
                            KestaTextField(
                                value = precioVisto,
                                onValueChange = {
                                    precioVisto = it.take(12)
                                    errorPrecio = null
                                },
                                placeholder = "Ej. 28.00",
                                error = errorPrecio,
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!rechazando) {
                    KestaPrimaryButton(text = "Sí, confirmar precio", onClick = onConfirmar, loading = votando)
                    OutlinedButton(
                        onClick = { rechazando = true },
                        enabled = !votando,
                        shape = KestaControlShape,
                        border = BorderStroke(1.dp, KestaRed),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { Text("No, el precio es otro", color = KestaRed, fontWeight = FontWeight.Bold) }
                } else {
                    OutlinedButton(
                        onClick = {
                            if (precioVisto.isBlank()) {
                                onRechazar(null)
                            } else {
                                leerPrecio(precioVisto).fold(
                                    onSuccess = { onRechazar(it) },
                                    onFailure = { errorPrecio = it.message },
                                )
                            }
                        },
                        enabled = !votando,
                        shape = KestaControlShape,
                        border = BorderStroke(1.dp, KestaRed),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) { Text("Enviar rechazo", color = KestaRed, fontWeight = FontWeight.Bold) }
                    Text(
                        "Cancelar",
                        color = KestaTextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clickable { rechazando = false }.padding(8.dp),
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun TarjetaReporte(p: PendienteUi) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(p.icono, fontSize = 32.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.producto, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Text(p.presentacion, fontSize = 13.sp, color = KestaTextMuted)
            }
        }
        Text(p.precio, fontSize = 34.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        HorizontalDivider(color = KestaBorder)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(p.comercio, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            if (p.canal.isNotBlank()) EtiquetaCanal(p.canal, p.informal)
        }
        Text(p.detalle, fontSize = 13.sp, color = KestaTextMuted)
        Text(p.fecha, fontSize = 13.sp, color = KestaTextMuted)
        Text(p.confirmaciones, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaGreen)
        if (p.rechazos != null) Text(p.rechazos, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaRed)
    }
}
