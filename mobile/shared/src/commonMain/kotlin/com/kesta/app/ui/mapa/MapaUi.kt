package com.kesta.app.ui.mapa

import com.kesta.app.data.comparison.Canal
import com.kesta.app.ui.ofertas.DatosPrecio
import com.kesta.app.ui.ofertas.comoKm
import com.kesta.app.ui.ofertas.comoPesos
import com.kesta.app.ui.ofertas.comoPorcentaje
import com.kesta.app.ui.ofertas.etiquetaPresentacion

/*
 * Qué comercios marcar en el mapa: los que tienen el precio más bajo de la zona en algún producto.
 * Se calcula con las mismas comparaciones de "Mayor ahorro". Sin Compose para poder probarlo.
 */

/** Un producto en el que el comercio tiene el precio más bajo de la zona. */
data class MejorPrecio(
    val producto: String,
    val precio: Double,
    /** Cuánto menos que la mediana de la zona (%); null si no hay diferencia. */
    val ahorroPorcentaje: Double?,
)

data class ComercioDestacado(
    val ubicacionId: Int,
    val comercio: String,
    val canal: Canal,
    val direccion: String?,
    val lat: Double,
    val lng: Double,
    val distanciaKm: Double?,
    /** Ordenados de mayor a menor ahorro. */
    val mejores: List<MejorPrecio>,
)

/**
 * Para cada presentación con precio en al menos dos comercios, el comercio (o comercios, si empatan)
 * con el precio más bajo gana ese producto. Si todos cuestan lo mismo, nadie gana: no es una oferta.
 * Los comercios se ordenan por cuántos productos ganan y, a igualdad, del más cercano al más lejano.
 */
fun comerciosDestacados(datos: List<DatosPrecio>): List<ComercioDestacado> {
    val porComercio = linkedMapOf<Int, ComercioDestacado>()
    for (d in datos) {
        val comercios = d.comparacion.comercios
        if (comercios.size < 2) continue
        val precios = comercios.map { it.precio }.sorted()
        val minimo = precios.first()
        if (precios.last() - minimo < 0.005) continue
        val mitad = precios.size / 2
        val mediana = if (precios.size % 2 == 1) precios[mitad] else (precios[mitad - 1] + precios[mitad]) / 2.0
        val etiqueta = "${d.producto.nombre} · ${etiquetaPresentacion(d.presentacion.marca, d.presentacion.cantidad, d.presentacion.unidad)}"
        val ahorro = if (mediana - minimo >= 0.005) (mediana - minimo) / mediana * 100.0 else null
        comercios.filter { it.precio - minimo < 0.005 }.forEach { c ->
            val previo = porComercio[c.ubicacionId] ?: ComercioDestacado(
                ubicacionId = c.ubicacionId,
                comercio = c.comercio,
                canal = c.canal,
                direccion = c.direccion,
                lat = c.ubicacion.lat,
                lng = c.ubicacion.lng,
                distanciaKm = c.distanciaKm,
                mejores = emptyList(),
            )
            porComercio[c.ubicacionId] = previo.copy(mejores = previo.mejores + MejorPrecio(etiqueta, c.precio, ahorro))
        }
    }
    return porComercio.values
        .map { it.copy(mejores = it.mejores.sortedByDescending { m -> m.ahorroPorcentaje ?: 0.0 }) }
        .sortedWith(compareByDescending<ComercioDestacado> { it.mejores.size }.thenBy { it.distanciaKm ?: Double.MAX_VALUE })
}

/** Un comercio listo para el mapa y su tarjeta. */
data class ComercioMapaUi(
    val id: Int,
    val nombre: String,
    val canal: String,
    val informal: Boolean,
    val lat: Double,
    val lng: Double,
    /** "Av. Acueducto #1000 · 0.4 km". */
    val detalle: String,
    /** "Precio más bajo en 3 productos". */
    val resumen: String,
    /** (producto, "$24.50 · 12.0% menos que la mediana"), los de mayor ahorro primero. */
    val ejemplos: List<Pair<String, String>>,
)

fun ComercioDestacado.aComercioMapaUi(): ComercioMapaUi = ComercioMapaUi(
    id = ubicacionId,
    nombre = comercio,
    canal = canal.etiqueta,
    informal = canal == Canal.INFORMAL,
    lat = lat,
    lng = lng,
    detalle = listOfNotNull(direccion, distanciaKm?.comoKm()).joinToString(" · "),
    resumen = if (mejores.size == 1) "Precio más bajo en 1 producto" else "Precio más bajo en ${mejores.size} productos",
    ejemplos = mejores.map { m ->
        m.producto to listOfNotNull(m.precio.comoPesos(), m.ahorroPorcentaje?.let { "${it.comoPorcentaje()} menos que la mediana" })
            .joinToString(" · ")
    },
)
