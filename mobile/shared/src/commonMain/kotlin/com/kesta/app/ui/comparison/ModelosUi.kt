package com.kesta.app.ui.comparison

/*
 * Datos que dibujan "Mayor ahorro" y la pantalla de comparación, con los textos ya formateados
 * ("$40.00", "Ahorro 37.5%"). No dependen de Compose para poder probarlos en commonTest.
 */

/** Un comercio con su precio, listo para mostrarse en una fila. */
data class PrecioOfertaUi(
    val canal: String,
    val informal: Boolean,
    val comercio: String,
    /** "1.2 km · Profeco, 14 nov 2026". */
    val detalle: String,
    val verificado: Boolean,
    val precio: String,
    /** "/kg", "/L"... */
    val unidad: String,
    /** Dónde está el comercio, para "Cómo llegar". */
    val lat: Double? = null,
    val lng: Double? = null,
)

/** Resumen de un canal dentro de la tarjeta de "Mayor ahorro". */
data class CanalOfertaUi(
    val canal: String,
    val informal: Boolean,
    /** Precio mediano del canal: "$40.00". */
    val mediana: String,
    val unidad: String,
    /** "Mín $20.00 · Máx $45.00 · 3 comercios". */
    val rango: String,
    /** true si es el canal con la mediana más baja (false para los dos si empatan). */
    val masBarato: Boolean,
    /** true si el otro canal es más barato: su mediana se muestra tachada. */
    val tachado: Boolean,
    /** El comercio más barato de este canal (el más cercano si hay empate de precio). */
    val mejorComercio: PrecioOfertaUi,
)

/** Tarjeta de "Mayor ahorro": una presentación con precios en los dos canales. */
data class OfertaAhorroUi(
    val presentacionId: Int,
    val producto: String,
    val icono: String,
    /** "Alpura · 1 L". */
    val presentacion: String,
    /** "Ahorro 37.5%" o "Mismo precio" si las medianas empatan. */
    val ahorroPorcentaje: String,
    /** "$15.00 MXN", diferencia entre las medianas. Vacío si empatan. */
    val ahorroPesos: String,
    /** Los dos canales; primero el más barato. */
    val canales: List<CanalOfertaUi>,
)

/** Una presentación que solo tiene precios en un canal: se muestra con un aviso en lugar de un ahorro. */
data class SinComparacionUi(
    val presentacionId: Int,
    val producto: String,
    val icono: String,
    val presentacion: String,
    val aviso: String,
    /** El precio más bajo del único canal que tiene precios. */
    val precio: PrecioOfertaUi,
)

/** Una presentación que la búsqueda encontró pero que no tiene precios en la zona. */
data class SinPreciosUi(
    val presentacionId: Int,
    val producto: String,
    val icono: String,
    val presentacion: String,
    val aviso: String,
)

/** Mínimo, mediana y máximo de un canal en la pantalla de comparación. */
data class ResumenCanalUi(
    val canal: String,
    val informal: Boolean,
    /** Null si el canal no tiene precios en la zona. */
    val minimo: String?,
    val mediana: String?,
    val maximo: String?,
    /** "3 comercios" o "Sin precios en tu zona". */
    val comercios: String,
    val masBarato: Boolean,
)

/** Un comercio de la lista de la pantalla de comparación. */
data class ComercioUi(
    val comercio: String,
    val canal: String,
    val informal: Boolean,
    val precio: String,
    val unidad: String,
    val direccion: String,
    /** "1.2 km". */
    val distancia: String,
    /** "Profeco", "Tienda en línea" o "Comunidad". */
    val fuente: String,
    /** "14 nov 2026". */
    val fecha: String,
    val verificado: Boolean,
    val desactualizado: Boolean,
    val lat: Double,
    val lng: Double,
)

/** Todo lo que dibuja la pantalla de comparación de una presentación. */
data class DetalleComparacionUi(
    val producto: String,
    val icono: String,
    val presentacion: String,
    val formal: ResumenCanalUi,
    val informal: ResumenCanalUi,
    /** Diferencia entre las medianas: "$15.00". Null si falta un canal o si empatan. */
    val ahorroPesos: String?,
    /** "37.5%". Null en los mismos casos que [ahorroPesos]. */
    val ahorroPorcentaje: String?,
    /** Frase que resume la comparación, o el aviso de que falta un canal. */
    val veredicto: String,
    /** true cuando [veredicto] es un aviso (falta un canal) y no un ahorro. */
    val esAviso: Boolean,
    /** Ordenados del más cercano al más lejano. */
    val comercios: List<ComercioUi>,
)
