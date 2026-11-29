package com.kesta.app.ui.canasta

import com.kesta.app.data.canasta.CanastaDetalle
import com.kesta.app.data.canasta.CanastaResumen
import com.kesta.app.data.canasta.LineaCompra
import com.kesta.app.data.canasta.ProductoEnCanasta
import com.kesta.app.data.canasta.Recomendacion
import com.kesta.app.data.canasta.RecomendacionCombinacion
import com.kesta.app.data.canasta.RecomendacionUnaTienda
import com.kesta.app.data.canasta.TiendaRecomendada
import com.kesta.app.data.comparison.Canal
import com.kesta.app.ui.ofertas.comoCantidad
import com.kesta.app.ui.ofertas.comoKm
import com.kesta.app.ui.ofertas.comoPesos
import com.kesta.app.ui.ofertas.etiquetaPresentacion
import com.kesta.app.ui.ofertas.iconoDe

/*
 * Lo que dibujan las pantallas de canasta, con los textos ya formateados. Sin Compose para poder
 * probarlo en commonTest.
 */

data class CanastaResumenUi(
    val id: Int,
    val nombre: String,
    /** "5 productos". */
    val productos: String,
)

data class ProductoCanastaUi(
    val itemId: Int,
    val producto: String,
    val icono: String,
    /** "Alpura · 1 L". */
    val presentacion: String,
    val cantidad: Double,
    /** "2". */
    val cantidadTexto: String,
    /** "$28.50 c/u" o "Sin precio de referencia". */
    val precioUnitario: String,
    /** "$57.00"; null si no hay precio de referencia. */
    val subtotal: String?,
    /** El botón "−" se desactiva en 1: para llegar a 0 se usa "Quitar". */
    val puedeRestar: Boolean,
    val puedeSumar: Boolean,
)

data class CanastaDetalleUi(
    val id: Int,
    val nombre: String,
    val productos: List<ProductoCanastaUi>,
    /** "5 productos". */
    val resumen: String,
    /** Total con precios promedio: "$215.40". */
    val totalReferencia: String,
    /** "1 producto sin precio de referencia"; null si todos tienen. */
    val avisoReferencia: String?,
)

/** Lo que se compra en una tienda dentro de una recomendación. */
data class CompraEnTiendaUi(
    val comercio: String,
    /** "Supermercado" o "Tianguis"; vacío si el canal es desconocido. */
    val canal: String,
    val informal: Boolean,
    /** "Av. Acueducto #1000 · 1.2 km". */
    val detalle: String,
    /** "Leche entera · Alpura · 1 L  ×2" -> "$57.00". */
    val lineas: List<Pair<String, String>>,
    /** Suma de esta tienda: "$120.30". */
    val subtotal: String,
)

/** Una de las dos recomendaciones: tienda única o combinación de dos. */
data class OpcionRecomendadaUi(
    /** "Todo en una tienda" o "Combinando 2 tiendas". */
    val titulo: String,
    val compras: List<CompraEnTiendaUi>,
    /** "$215.40". */
    val total: String,
    /** Aclara qué incluye el total cuando faltan productos. */
    val notaTotal: String?,
    /** "Ahorras $34.50 frente a la opción más cara"; o el motivo por el que no se puede calcular. */
    val ahorro: String,
    /** true si [ahorro] trae una cifra (se resalta); false si es una explicación. */
    val hayAhorro: Boolean,
    /** Productos de la canasta que esta opción no incluye porque no tienen precio en esas tiendas. */
    val sinPrecio: List<String>,
    val nota: String?,
)

data class RecomendacionUi(
    val unaTienda: OpcionRecomendadaUi?,
    val combinacion: OpcionRecomendadaUi?,
    /** Se muestra cuando combinar dos tiendas no mejora (o no hay con qué combinar). */
    val avisoCombinacion: String?,
    /** Se muestra cuando ninguna tienda de la zona tiene precios de la canasta. */
    val sinTiendas: String?,
    /**
     * true si la opción recomendada es la combinación: cubre más productos que la mejor tienda única
     * o, con los mismos productos, sale más barata. Se calcula aquí en lugar de confiar en el
     * servidor, que busca la combinación entre un subconjunto de tiendas.
     */
    val recomiendaCombinacion: Boolean = false,
)

const val SIN_TIENDAS = "Ninguna tienda de tu zona tiene precio de los productos de esta canasta."
const val NOTA_TRASLADO = "El costo no incluye el traslado entre tiendas: evalúa si el ahorro justifica ir a las dos."
const val COMBINAR_NO_MEJORA = "Combinar dos tiendas no sale más barato que comprar todo en una sola."

private const val CANTIDAD_MAXIMA = 1000.0

private fun Int.comoProductos(): String = if (this == 1) "1 producto" else "$this productos"

fun CanastaResumen.aCanastaResumenUi() = CanastaResumenUi(id, nombre, numeroProductos.comoProductos())

fun ProductoEnCanasta.aProductoCanastaUi() = ProductoCanastaUi(
    itemId = itemId,
    producto = producto,
    icono = iconoDe(producto),
    presentacion = etiquetaPresentacion(marca, contenido, unidad),
    cantidad = cantidad,
    cantidadTexto = cantidad.comoCantidad(),
    precioUnitario = precioReferencia?.let { "${it.comoPesos()} c/u" } ?: "Sin precio de referencia",
    subtotal = subtotalReferencia?.comoPesos(),
    puedeRestar = cantidad - 1.0 > 0.0,
    puedeSumar = cantidad + 1.0 <= CANTIDAD_MAXIMA,
)

fun CanastaDetalle.aCanastaDetalleUi(): CanastaDetalleUi {
    val sinRef = productosSinReferencia
    return CanastaDetalleUi(
        id = id,
        nombre = nombre,
        productos = productos.map { it.aProductoCanastaUi() },
        resumen = productos.size.comoProductos(),
        totalReferencia = totalReferencia.comoPesos(),
        avisoReferencia = when (sinRef) {
            0 -> null
            1 -> "1 producto sin precio de referencia (no cuenta en el total)"
            else -> "$sinRef productos sin precio de referencia (no cuentan en el total)"
        },
    )
}

/** Nombre legible de cada presentación de la canasta: "Leche entera · Alpura · 1 L". */
private fun CanastaDetalle.nombres(): Map<Int, String> =
    productos.associate { it.presentacionId to "${it.producto} · ${etiquetaPresentacion(it.marca, it.contenido, it.unidad)}" }

private fun TiendaRecomendada.detalle(): String =
    listOfNotNull(direccion, distanciaKm.comoKm()).joinToString(" · ")

private fun compras(
    tiendas: List<TiendaRecomendada>,
    lineas: List<LineaCompra>,
    nombres: Map<Int, String>,
): List<CompraEnTiendaUi> = tiendas.map { t ->
    val propias = lineas.filter { it.ubicacionId == t.ubicacionId }
    CompraEnTiendaUi(
        comercio = t.comercio,
        canal = t.canal?.etiqueta ?: "",
        informal = t.canal == Canal.INFORMAL,
        detalle = t.detalle(),
        lineas = propias.map { l ->
            "${nombres[l.presentacionId] ?: l.etiqueta}  ×${l.cantidad.comoCantidad()}" to l.subtotal.comoPesos()
        },
        subtotal = propias.sumOf { it.subtotal }.comoPesos(),
    )
}

private fun List<Int>.aNombres(nombres: Map<Int, String>): List<String> = map { nombres[it] ?: "Producto $it" }

private fun notaTotal(completa: Boolean): String? =
    if (completa) null else "No incluye los productos sin precio en esta opción."

private fun RecomendacionUnaTienda.aOpcionUi(nombres: Map<Int, String>): OpcionRecomendadaUi {
    val ahorro = ahorroVsOpcionMasCara
    val (texto, hay) = when {
        ahorro != null && ahorro > 0.0 -> "Ahorras ${ahorro.comoPesos()} frente a la tienda más cara de tu zona" to true
        ahorro != null -> "Las tiendas con todos tus productos cuestan lo mismo" to false
        completa -> "Es la única tienda de tu zona con todos los productos: no hay otra con qué comparar el ahorro" to false
        else -> "Ninguna tienda de tu zona tiene todos los productos, así que no se puede calcular el ahorro" to false
    }
    return OpcionRecomendadaUi(
        titulo = "Todo en una tienda",
        compras = compras(listOf(tienda), desglose, nombres),
        total = total.comoPesos(),
        notaTotal = notaTotal(completa),
        ahorro = texto,
        hayAhorro = hay,
        sinPrecio = productosSinPrecio.aNombres(nombres),
        nota = null,
    )
}

private fun RecomendacionCombinacion.aOpcionUi(nombres: Map<Int, String>): OpcionRecomendadaUi {
    val vsCara = ahorroVsOpcionMasCara
    val vsUna = ahorroVsMejorUnaTienda
    val (texto, hay) = when {
        vsCara != null && vsCara > 0.0 -> buildString {
            append("Ahorras ${vsCara.comoPesos()} frente a la tienda más cara de tu zona")
            if (vsUna != null && vsUna > 0.0) append(" y ${vsUna.comoPesos()} frente a la mejor tienda única")
        } to true
        vsCara != null -> "Cuesta lo mismo que la tienda más cara de tu zona" to false
        !completa -> "Ni combinando dos tiendas se consiguen todos los productos, así que no se puede calcular el ahorro" to false
        else -> "No hay una tienda con todos los productos con qué comparar el ahorro" to false
    }
    return OpcionRecomendadaUi(
        titulo = "Combinando ${tiendas.size} tiendas",
        compras = compras(tiendas, asignacion, nombres),
        total = total.comoPesos(),
        notaTotal = notaTotal(completa),
        ahorro = texto,
        hayAhorro = hay,
        sinPrecio = productosSinPrecio.aNombres(nombres),
        nota = NOTA_TRASLADO,
    )
}

private fun RecomendacionCombinacion.convieneMasQue(una: RecomendacionUnaTienda?): Boolean {
    if (una == null) return true
    val faltanCombinando = productosSinPrecio.size
    val faltanEnUna = una.productosSinPrecio.size
    return faltanCombinando < faltanEnUna || (faltanCombinando == faltanEnUna && total < una.total - 0.005)
}

/**
 * Arma la pantalla de recomendación. La combinación solo se muestra si de verdad usa dos tiendas;
 * si el servidor devuelve una sola (combinar no mejora), se avisa en su lugar.
 */
fun armarRecomendacion(recomendacion: Recomendacion, canasta: CanastaDetalle): RecomendacionUi {
    val nombres = canasta.nombres()
    val una = recomendacion.unaTienda
    val combinacion = recomendacion.combinacion
    if (una == null && combinacion == null) {
        return RecomendacionUi(unaTienda = null, combinacion = null, avisoCombinacion = null, sinTiendas = SIN_TIENDAS)
    }
    val usaDos = combinacion != null && combinacion.tiendas.size >= 2
    return RecomendacionUi(
        unaTienda = una?.aOpcionUi(nombres),
        combinacion = if (usaDos) combinacion!!.aOpcionUi(nombres) else null,
        avisoCombinacion = when {
            usaDos -> null
            (una?.tiendasConsideradas ?: 0) < 2 -> "Solo hay una tienda en tu zona con estos productos: no hay con qué combinar."
            else -> COMBINAR_NO_MEJORA
        },
        sinTiendas = null,
        recomiendaCombinacion = usaDos && combinacion!!.convieneMasQue(una),
    )
}
