package com.kesta.app.data.canasta

import com.kesta.app.data.comparison.Canal

/** Una canasta en la lista del usuario (CAN-02). */
data class CanastaResumen(
    val id: Int,
    val nombre: String,
    val numeroProductos: Int,
)

/** Un producto dentro de una canasta (CAN-03). */
data class ProductoEnCanasta(
    val itemId: Int,
    val presentacionId: Int,
    val producto: String,
    val marca: String,
    /** Contenido de la presentación: 1.0 (L), 0.5 (kg)... */
    val contenido: Double,
    val unidad: String,
    /** Cuántas piezas de esa presentación lleva la canasta. */
    val cantidad: Double,
    /** Promedio de los precios vigentes de todas las tiendas; null si no hay ninguno. */
    val precioReferencia: Double?,
) {
    val subtotalReferencia: Double? get() = precioReferencia?.let { it * cantidad }
}

/** Una canasta con sus productos (CAN-03). */
data class CanastaDetalle(
    val id: Int,
    val nombre: String,
    val productos: List<ProductoEnCanasta>,
) {
    /** Suma de los subtotales de referencia (los productos sin referencia no cuentan). */
    val totalReferencia: Double get() = productos.sumOf { it.subtotalReferencia ?: 0.0 }
    val productosSinReferencia: Int get() = productos.count { it.precioReferencia == null }
}

/** Una tienda (ubicación de un comercio) dentro de la recomendación. */
data class TiendaRecomendada(
    val ubicacionId: Int,
    val comercio: String,
    /** Null si el servidor manda un canal desconocido. */
    val canal: Canal?,
    val direccion: String?,
    val distanciaKm: Double,
)

/** Lo que conviene comprar de un producto en una tienda. */
data class LineaCompra(
    val presentacionId: Int,
    /** Etiqueta que arma el servidor; la app prefiere el nombre de la canasta. */
    val etiqueta: String,
    val cantidad: Double,
    val precioUnitario: Double,
    val subtotal: Double,
    val ubicacionId: Int,
)

/** La mejor opción comprando todo en una sola tienda (estrategia "una_tienda"). */
data class RecomendacionUnaTienda(
    val tienda: TiendaRecomendada,
    val total: Double,
    /** true si la tienda tiene precio de todos los productos. */
    val completa: Boolean,
    /** Productos que esa tienda no tiene (por id de presentación). */
    val productosSinPrecio: List<Int>,
    val desglose: List<LineaCompra>,
    /** Diferencia entre la tienda completa más cara y esta. Null si no hay dos tiendas completas. */
    val ahorroVsOpcionMasCara: Double?,
    /** Cuántas tiendas de la zona tienen al menos un producto de la canasta. */
    val tiendasConsideradas: Int,
)

/** La mejor combinación de hasta dos tiendas (estrategia "multi_tienda", maxTiendas = 2). */
data class RecomendacionCombinacion(
    /** Las tiendas que se usan: una sola si combinar no mejora. */
    val tiendas: List<TiendaRecomendada>,
    val total: Double,
    val completa: Boolean,
    val productosSinPrecio: List<Int>,
    val asignacion: List<LineaCompra>,
    /** Cuánto menos cuesta que la mejor tienda única completa. */
    val ahorroVsMejorUnaTienda: Double?,
    /** Cuánto menos cuesta que la tienda completa más cara. */
    val ahorroVsOpcionMasCara: Double?,
)

/**
 * Las dos recomendaciones de una canasta. [unaTienda] y [combinacion] son null si ninguna tienda de
 * la zona tiene precio de ningún producto.
 */
data class Recomendacion(
    val unaTienda: RecomendacionUnaTienda?,
    val combinacion: RecomendacionCombinacion?,
)
