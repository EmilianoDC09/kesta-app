package com.kesta.app.data.canasta

import com.kesta.app.data.comparison.Canal
import kotlinx.serialization.Serializable

/*
 * Respuestas y cuerpos de CAN-01..CAN-08, tal como los manda el servidor. Son internos a la capa
 * de datos: el resto de la app solo conoce los modelos de Canasta.kt.
 */

@Serializable
internal data class NombreCanastaDto(val nombre: String)

@Serializable
internal data class CanastaCreadaDto(val id: Int, val nombre: String)

@Serializable
internal data class CanastaResumenDto(
    val id: Int,
    val nombre: String,
    val numeroProductos: Int = 0,
)

@Serializable
internal data class CanastasRespuestaDto(val datos: List<CanastaResumenDto> = emptyList())

@Serializable
internal data class ProductoEnCanastaDto(
    val itemId: Int,
    val presentacionId: Int,
    val cantidad: Double,
    val producto: String,
    val marca: String,
    val contenido: Double,
    val unidad: String,
    val precioReferencia: Double? = null,
)

@Serializable
internal data class CanastaDetalleDto(
    val id: Int,
    val nombre: String,
    val productos: List<ProductoEnCanastaDto> = emptyList(),
)

@Serializable
internal data class AgregarProductoDto(val presentacionId: Int, val cantidad: Double)

@Serializable
internal data class CantidadDto(val cantidad: Double)

@Serializable
internal data class TiendaDto(
    val ubicacionId: Int,
    val comercio: String,
    /** "formal" o "informal". */
    val canal: String,
    val direccion: String? = null,
    val distanciaKm: Double = 0.0,
)

@Serializable
internal data class LineaDto(
    val presentacionId: Int,
    val etiqueta: String = "",
    val cantidad: Double,
    val precioUnitario: Double,
    val subtotal: Double,
    val ubicacionId: Int,
)

@Serializable
internal data class OpcionUnaTiendaDto(
    val tienda: TiendaDto,
    val total: Double,
    val completa: Boolean,
    val productosSinPrecio: List<Int> = emptyList(),
    val desglose: List<LineaDto> = emptyList(),
)

@Serializable
internal data class UnaTiendaRespuestaDto(
    val mejorOpcion: OpcionUnaTiendaDto? = null,
    val totalOpciones: Int = 0,
    val ahorroVsOpcionMasCara: Double? = null,
)

@Serializable
internal data class MultiTiendaRespuestaDto(
    val tiendas: List<TiendaDto> = emptyList(),
    val total: Double = 0.0,
    val completa: Boolean = false,
    val productosSinPrecio: List<Int> = emptyList(),
    val asignacion: List<LineaDto> = emptyList(),
    val ahorroVsMejorUnaTienda: Double? = null,
    val ahorroVsOpcionMasCara: Double? = null,
)

private fun String.aCanal(): Canal? = when (lowercase()) {
    "formal" -> Canal.FORMAL
    "informal" -> Canal.INFORMAL
    else -> null
}

internal fun CanastaResumenDto.aCanastaResumen() = CanastaResumen(id, nombre, numeroProductos)

internal fun ProductoEnCanastaDto.aProductoEnCanasta() = ProductoEnCanasta(
    itemId = itemId,
    presentacionId = presentacionId,
    producto = producto,
    marca = marca,
    contenido = contenido,
    unidad = unidad,
    cantidad = cantidad,
    precioReferencia = precioReferencia,
)

internal fun CanastaDetalleDto.aCanastaDetalle() = CanastaDetalle(id, nombre, productos.map { it.aProductoEnCanasta() })

internal fun TiendaDto.aTienda() = TiendaRecomendada(ubicacionId, comercio, canal.aCanal(), direccion?.takeIf { it.isNotBlank() }, distanciaKm)

internal fun LineaDto.aLinea() = LineaCompra(presentacionId, etiqueta, cantidad, precioUnitario, subtotal, ubicacionId)

internal fun UnaTiendaRespuestaDto.aUnaTienda(): RecomendacionUnaTienda? {
    val m = mejorOpcion ?: return null
    return RecomendacionUnaTienda(
        tienda = m.tienda.aTienda(),
        total = m.total,
        completa = m.completa,
        productosSinPrecio = m.productosSinPrecio,
        desglose = m.desglose.map { it.aLinea() },
        ahorroVsOpcionMasCara = ahorroVsOpcionMasCara,
        tiendasConsideradas = totalOpciones,
    )
}

/** Sin tiendas no hay combinación posible: el servidor manda listas vacías y la app lo trata como null. */
internal fun MultiTiendaRespuestaDto.aCombinacion(): RecomendacionCombinacion? {
    if (tiendas.isEmpty()) return null
    return RecomendacionCombinacion(
        tiendas = tiendas.map { it.aTienda() },
        total = total,
        completa = completa,
        productosSinPrecio = productosSinPrecio,
        asignacion = asignacion.map { it.aLinea() },
        ahorroVsMejorUnaTienda = ahorroVsMejorUnaTienda,
        ahorroVsOpcionMasCara = ahorroVsOpcionMasCara,
    )
}
