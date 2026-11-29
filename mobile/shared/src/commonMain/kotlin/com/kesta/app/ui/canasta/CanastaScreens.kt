package com.kesta.app.ui.canasta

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kesta.app.core.ui.UiState
import com.kesta.app.ui.comparison.EtiquetaCanal
import com.kesta.app.ui.components.KestaBottomBar
import com.kesta.app.ui.components.KestaControlShape
import com.kesta.app.ui.components.KestaPrimaryButton
import com.kesta.app.ui.components.KestaTab
import com.kesta.app.ui.components.SystemBarsIcons
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGold
import com.kesta.app.ui.theme.KestaGoldLight
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaGreenLight
import com.kesta.app.ui.theme.KestaTabInactive
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary

// ---------------------------------------------------------------------------
// Lista de canastas
// ---------------------------------------------------------------------------

/** "Mi canasta": las canastas del usuario y el botón para crear una. */
@Composable
fun CanastasContent(
    sesionIniciada: Boolean,
    estado: UiState<List<CanastaResumenUi>>,
    ocupado: Boolean,
    onCrear: (String) -> Unit,
    onAbrir: (Int) -> Unit,
    onIniciarSesion: () -> Unit,
    onReintentar: () -> Unit,
    onInicio: () -> Unit,
    modifier: Modifier = Modifier,
    /** Número de canastas para el indicador del carrito. */
    canastas: Int = 0,
    /** Sube al agregar un producto a una canasta: anima el carrito. */
    pulsoCanasta: Int = 0,
    onReportar: () -> Unit = {},
    onUbicacion: () -> Unit = {},
    onPerfil: () -> Unit = {},
) {
    SystemBarsIcons(lightIcons = true)
    var creando by rememberSaveable { mutableStateOf(false) }
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(
                titulo = "Mi canasta",
                subtitulo = "Arma tu lista y te decimos dónde te conviene comprarla",
                onVolver = null,
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    !sesionIniciada -> MensajeCanasta(
                        "Inicia sesión para crear canastas y guardarlas en tu cuenta.",
                        boton = "Iniciar sesión",
                        onBoton = onIniciarSesion,
                    )
                    estado is UiState.Error -> MensajeCanasta(estado.message, boton = "Reintentar", esError = true, onBoton = onReintentar)
                    estado is UiState.Success -> LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item { BotonNuevaCanasta(enabled = !ocupado) { creando = true } }
                        items(estado.data, key = { it.id }) { c -> CanastaFila(c) { onAbrir(c.id) } }
                    }
                    estado is UiState.Empty -> MensajeCanasta(
                        "Todavía no tienes canastas. Crea una y agrégale productos desde la búsqueda.",
                        boton = "Crear canasta",
                        onBoton = { creando = true },
                    )
                    else -> Cargando()
                }
                KestaBottomBar(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    selected = KestaTab.CANASTA,
                    onInicio = onInicio,
                    onUbicacion = onUbicacion,
                    onReportar = onReportar,
                    onCanasta = {},
                    onPerfil = onPerfil,
                    canastas = canastas,
                    pulsoCanasta = pulsoCanasta,
                )
            }
        }
    }
    if (creando) {
        NuevaCanastaDialog(
            ocupado = ocupado,
            onCrear = { nombre ->
                onCrear(nombre)
                creando = false
            },
            onDismiss = { creando = false },
        )
    }
}

@Composable
private fun BotonNuevaCanasta(enabled: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = KestaControlShape,
        border = BorderStroke(1.dp, KestaGreen),
        modifier = Modifier.fillMaxWidth().height(48.dp),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = KestaGreen, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Nueva canasta", color = KestaGreen, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CanastaFila(canasta: CanastaResumenUi, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .border(1.dp, KestaBorder, forma)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(KestaGreenLight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = KestaGreen, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(canasta.nombre, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            Text(canasta.productos, fontSize = 13.sp, color = KestaTextMuted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = KestaTextMuted)
    }
}

// ---------------------------------------------------------------------------
// Detalle de una canasta
// ---------------------------------------------------------------------------

/** Una canasta: sus productos con cantidad, quitar, eliminar la canasta y ver la recomendación. */
@Composable
fun CanastaDetalleContent(
    estado: UiState<CanastaDetalleUi>,
    titulo: String,
    onVolver: () -> Unit,
    onEliminar: () -> Unit,
    onCantidad: (itemId: Int, cantidad: Double) -> Unit,
    onQuitar: (itemId: Int) -> Unit,
    onRecomendar: () -> Unit,
    onBuscarProductos: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SystemBarsIcons(lightIcons = true)
    var confirmarEliminar by rememberSaveable { mutableStateOf(false) }
    val datos = (estado as? UiState.Success)?.data
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(
                titulo = datos?.nombre ?: titulo,
                subtitulo = datos?.resumen,
                onVolver = onVolver,
                accion = {
                    if (datos != null) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))
                                .clickable { confirmarEliminar = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Eliminar canasta", tint = Color.White)
                        }
                    }
                },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (estado) {
                    is UiState.Error -> MensajeCanasta(estado.message, boton = "Reintentar", esError = true, onBoton = onReintentar)
                    is UiState.Success -> if (estado.data.productos.isEmpty()) {
                        MensajeCanasta(
                            "Tu canasta está vacía. Busca productos y toca «Agregar a canasta».",
                            boton = "Buscar productos",
                            onBoton = onBuscarProductos,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(estado.data.productos, key = { it.itemId }) { p ->
                                ProductoFila(
                                    producto = p,
                                    onRestar = { onCantidad(p.itemId, p.cantidad - 1.0) },
                                    onSumar = { onCantidad(p.itemId, p.cantidad + 1.0) },
                                    onQuitar = { onQuitar(p.itemId) },
                                )
                            }
                            item {
                                Text(
                                    "+ Agregar más productos",
                                    color = KestaGreen,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable(onClick = onBuscarProductos).padding(vertical = 8.dp),
                                )
                            }
                        }
                    }
                    else -> Cargando()
                }
            }
            if (datos != null && datos.productos.isNotEmpty()) {
                PieDeCanasta(datos, onRecomendar)
            }
        }
    }
    if (confirmarEliminar && datos != null) {
        ConfirmarDialog(
            titulo = "Eliminar canasta",
            texto = "Se eliminará «${datos.nombre}» (${datos.resumen}). Esta acción no se puede deshacer.",
            accion = "Eliminar",
            onConfirmar = {
                confirmarEliminar = false
                onEliminar()
            },
            onDismiss = { confirmarEliminar = false },
        )
    }
}

@Composable
private fun ProductoFila(
    producto: ProductoCanastaUi,
    onRestar: () -> Unit,
    onSumar: () -> Unit,
    onQuitar: () -> Unit,
) {
    val forma = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(producto.icono, fontSize = 28.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(producto.producto, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                Text(producto.presentacion, fontSize = 12.sp, color = KestaTextMuted)
                Text(producto.precioUnitario, fontSize = 12.sp, color = KestaTextMuted)
            }
            Text(producto.subtotal ?: "—", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            BotonCantidad("−", "Restar uno", producto.puedeRestar, onRestar)
            Text(
                producto.cantidadTexto,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = KestaTextPrimary,
                modifier = Modifier.padding(horizontal = 14.dp),
            )
            BotonCantidad("+", "Sumar uno", producto.puedeSumar, onSumar)
            Spacer(Modifier.weight(1f))
            Text(
                "Quitar",
                color = KestaTextMuted,
                fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onQuitar)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun BotonCantidad(texto: String, descripcion: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (enabled) KestaGreenLight else KestaTabInactive)
            .clickable(enabled = enabled, onClickLabel = descripcion, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (enabled) KestaGreen else KestaTextMuted)
    }
}

@Composable
private fun PieDeCanasta(detalle: CanastaDetalleUi, onRecomendar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(color = KestaBorder)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Total estimado", fontSize = 13.sp, color = KestaTextMuted)
                Text("Con el precio promedio de cada producto", fontSize = 11.sp, color = KestaTextMuted)
            }
            Text(detalle.totalReferencia, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        }
        if (detalle.avisoReferencia != null) {
            Text(detalle.avisoReferencia, fontSize = 11.sp, color = KestaGold)
        }
        KestaPrimaryButton(text = "Ver dónde me conviene comprar", onClick = onRecomendar)
    }
}

// ---------------------------------------------------------------------------
// Recomendación de tienda
// ---------------------------------------------------------------------------

/** Dónde conviene comprar la canasta: la mejor tienda única y la mejor combinación de dos. */
@Composable
fun RecomendacionContent(
    estado: UiState<RecomendacionUi>,
    titulo: String,
    onVolver: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SystemBarsIcons(lightIcons = true)
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Column(Modifier.fillMaxSize()) {
            EncabezadoCanasta(titulo = "Dónde comprar", subtitulo = titulo, onVolver = onVolver)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (estado) {
                    is UiState.Error -> MensajeCanasta(estado.message, boton = "Reintentar", esError = true, onBoton = onReintentar)
                    UiState.Empty -> MensajeCanasta(SIN_TIENDAS)
                    is UiState.Success -> {
                        val r = estado.data
                        if (r.sinTiendas != null) {
                            MensajeCanasta(r.sinTiendas)
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (r.unaTienda != null) {
                                    item { OpcionCard(r.unaTienda, recomendada = !r.recomiendaCombinacion) }
                                }
                                if (r.combinacion != null) {
                                    item { OpcionCard(r.combinacion, recomendada = r.recomiendaCombinacion) }
                                }
                                if (r.avisoCombinacion != null) {
                                    item { Aviso(r.avisoCombinacion) }
                                }
                            }
                        }
                    }
                    else -> Cargando()
                }
            }
        }
    }
}

@Composable
private fun Aviso(texto: String) {
    Text(
        texto,
        fontSize = 13.sp,
        color = KestaTextPrimary,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(KestaGoldLight).padding(12.dp),
    )
}

@Composable
private fun OpcionCard(opcion: OpcionRecomendadaUi, recomendada: Boolean) {
    val forma = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .border(if (recomendada) 2.dp else 1.dp, if (recomendada) KestaGreen else KestaBorder, forma)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(opcion.titulo, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary, modifier = Modifier.weight(1f))
            if (recomendada) {
                Text(
                    "Recomendada",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(KestaGreen)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text("Costo total", fontSize = 13.sp, color = KestaTextMuted, modifier = Modifier.weight(1f))
            Text(opcion.total, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
        }
        if (opcion.notaTotal != null) {
            Text(opcion.notaTotal, fontSize = 11.sp, color = KestaTextMuted)
        }
        Text(
            opcion.ahorro,
            fontSize = 13.sp,
            fontWeight = if (opcion.hayAhorro) FontWeight.Bold else FontWeight.Normal,
            color = if (opcion.hayAhorro) KestaGreen else KestaTextMuted,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (opcion.hayAhorro) KestaGreenLight else KestaTabInactive)
                .padding(10.dp),
        )
        opcion.compras.forEach { compra ->
            CompraEnTienda(compra, mostrarSubtotal = opcion.compras.size > 1)
        }
        if (opcion.sinPrecio.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(KestaGoldLight).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text("Productos sin precio en esta opción", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                opcion.sinPrecio.forEach { Text("• $it", fontSize = 12.sp, color = KestaTextPrimary) }
            }
        }
        if (opcion.nota != null) {
            Text(opcion.nota, fontSize = 11.sp, color = KestaTextMuted)
        }
    }
}

@Composable
private fun CompraEnTienda(compra: CompraEnTiendaUi, mostrarSubtotal: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(color = KestaBorder)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(compra.comercio, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            if (compra.canal.isNotBlank()) EtiquetaCanal(compra.canal, compra.informal)
        }
        if (compra.detalle.isNotBlank()) {
            Text(compra.detalle, fontSize = 12.sp, color = KestaTextMuted)
        }
        compra.lineas.forEach { (producto, subtotal) ->
            Row {
                Text(producto, fontSize = 13.sp, color = KestaTextPrimary, modifier = Modifier.weight(1f))
                Text(subtotal, fontSize = 13.sp, color = KestaTextPrimary)
            }
        }
        if (mostrarSubtotal) {
            Row {
                Text("Subtotal en ${compra.comercio}", fontSize = 12.sp, color = KestaTextMuted, modifier = Modifier.weight(1f))
                Text(compra.subtotal, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            }
        }
    }
}
