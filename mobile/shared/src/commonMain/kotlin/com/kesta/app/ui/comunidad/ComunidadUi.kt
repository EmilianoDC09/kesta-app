package com.kesta.app.ui.comunidad

import com.kesta.app.data.catalog.Producto
import com.kesta.app.data.comparison.Canal
import com.kesta.app.data.comunidad.ComercioCercano
import com.kesta.app.data.comunidad.EstadoReporte
import com.kesta.app.data.comunidad.MiReporte
import com.kesta.app.data.comunidad.ReportePendiente
import com.kesta.app.data.comunidad.ResultadoVoto
import com.kesta.app.ui.ofertas.comoKm
import com.kesta.app.ui.ofertas.comoPesos
import com.kesta.app.ui.ofertas.etiquetaPresentacion
import com.kesta.app.ui.ofertas.fechaCorta
import com.kesta.app.ui.ofertas.iconoDe

/*
 * Lo que dibujan las pantallas de comunidad, con los textos ya formateados. Sin Compose para poder
 * probarlo en commonTest.
 */

/** Confirmaciones (y rechazos) que necesita un reporte; el servidor usa el mismo valor por defecto. */
const val VOTOS_REQUERIDOS = 2

/** Radio de los comercios que se ofrecen al reportar un precio: los que el usuario tiene a la mano. */
const val RADIO_REPORTE_KM = 2

/** Hasta dónde llega el buscador de comercios del reporte (el máximo que acepta el servidor). */
const val RADIO_BUSQUEDA_COMERCIO_KM = 50

const val NO_PUEDES_VERIFICAR_EL_PROPIO =
    "Otros usuarios deben confirmarlo: no puedes verificar tu propio reporte."

/** Un producto encontrado en el buscador de "Reportar precio", con sus presentaciones para elegir. */
data class ProductoBusquedaUi(
    val productoId: Int,
    val nombre: String,
    val icono: String,
    /** (id de presentación, "Alpura · 1 L"). */
    val presentaciones: List<Pair<Int, String>>,
)

data class ComercioUi(
    val ubicacionId: Int,
    val nombre: String,
    /** "Supermercado" o "Tianguis"; vacío si el tipo es desconocido. */
    val canal: String,
    val informal: Boolean,
    /** "Av. Acueducto #1000 · 0.4 km". */
    val detalle: String,
)

data class PendienteUi(
    val reporteId: Int,
    val producto: String,
    val icono: String,
    /** "Alpura · 1 L" (o solo la marca si no llegó la presentación). */
    val presentacion: String,
    val precio: String,
    val comercio: String,
    val canal: String,
    val informal: Boolean,
    val detalle: String,
    /** "Visto el 28 nov 2026". */
    val fecha: String,
    /** "1 de 2 confirmaciones". */
    val confirmaciones: String,
    /** "1 de 2 rechazos"; null si no tiene. */
    val rechazos: String?,
)

data class MiReporteUi(
    val reporteId: Int,
    val producto: String,
    val icono: String,
    val comercio: String,
    val precio: String,
    val fecha: String,
    val estado: EstadoReporte,
    /** "Pendiente · 1 de 2 confirmaciones", "Publicado" o "Descartado". */
    val etiquetaEstado: String,
    /** Explicación del estado. */
    val nota: String,
)

fun Producto.aProductoBusquedaUi() = ProductoBusquedaUi(
    productoId = id,
    nombre = nombre,
    icono = iconoDe(nombre),
    presentaciones = presentaciones.map { it.id to etiquetaPresentacion(it.marca, it.cantidad, it.unidad) },
)

private fun Canal?.etiqueta(): String = this?.etiqueta ?: ""

private fun detalle(direccion: String?, distanciaKm: Double): String =
    listOfNotNull(direccion, distanciaKm.comoKm()).joinToString(" · ")

fun ComercioCercano.aComercioUi() = ComercioUi(
    ubicacionId = ubicacionId,
    nombre = nombre,
    canal = canal.etiqueta(),
    informal = canal == Canal.INFORMAL,
    detalle = detalle(direccion, distanciaKm),
)

private fun Int.de(total: Int, singular: String, plural: String) = "$this de $total ${if (total == 1) singular else plural}"

fun ReportePendiente.aPendienteUi() = PendienteUi(
    reporteId = reporteId,
    producto = producto,
    icono = iconoDe(producto),
    presentacion = if (contenido != null && unidad != null) etiquetaPresentacion(marca, contenido, unidad) else marca,
    precio = precio.comoPesos(),
    comercio = comercio,
    canal = canal.etiqueta(),
    informal = canal == Canal.INFORMAL,
    detalle = detalle(direccion, distanciaKm),
    fecha = "Visto el ${fechaCorta(observadoEn)}",
    confirmaciones = confirmaciones.de(VOTOS_REQUERIDOS, "confirmación", "confirmaciones"),
    rechazos = if (refutaciones > 0) refutaciones.de(VOTOS_REQUERIDOS, "rechazo", "rechazos") else null,
)

fun MiReporte.aMiReporteUi() = MiReporteUi(
    reporteId = reporteId,
    producto = "$producto · $marca",
    icono = iconoDe(producto),
    comercio = comercio,
    precio = precio.comoPesos(),
    fecha = "Visto el ${fechaCorta(observadoEn)}",
    estado = estado,
    etiquetaEstado = when (estado) {
        EstadoReporte.PENDIENTE -> "Pendiente · ${confirmaciones.de(VOTOS_REQUERIDOS, "confirmación", "confirmaciones")}"
        EstadoReporte.APROBADO -> "Publicado"
        EstadoReporte.RECHAZADO -> "Descartado"
    },
    nota = when (estado) {
        EstadoReporte.PENDIENTE -> NO_PUEDES_VERIFICAR_EL_PROPIO
        EstadoReporte.APROBADO -> "Ya aparece en la comparación como precio de la comunidad verificado."
        EstadoReporte.RECHAZADO -> "Otros usuarios lo rechazaron y no aparece en la comparación."
    },
)

/**
 * Lee el precio que escribe el usuario: acepta "24.5", "24,50" o "$24.50". Devuelve el precio o el
 * mensaje de error para mostrar debajo del campo.
 */
fun leerPrecio(texto: String): Result<Double> {
    val limpio = texto.trim().removePrefix("$").trim().replace(',', '.')
    if (limpio.isEmpty()) return Result.failure(IllegalArgumentException("Escribe el precio que viste."))
    val valor = limpio.toDoubleOrNull()
        ?: return Result.failure(IllegalArgumentException("Escribe solo números, por ejemplo 24.50."))
    val decimales = limpio.substringAfter('.', "").length
    return when {
        valor <= 0.0 -> Result.failure(IllegalArgumentException("El precio debe ser mayor a cero."))
        valor > 100_000.0 -> Result.failure(IllegalArgumentException("El precio no puede pasar de $100,000."))
        decimales > 2 -> Result.failure(IllegalArgumentException("Usa máximo dos decimales (centavos)."))
        else -> Result.success(valor)
    }
}

/**
 * Qué le falta al formulario de "Reportar precio" para poder enviarse, en el orden de los pasos.
 * Null = está completo. Se muestra encima del botón para que el usuario sepa por qué está desactivado.
 */
fun faltaParaReportar(productoElegido: Boolean, comercioElegido: Boolean, precioTexto: String): String? = when {
    !productoElegido -> "Falta el producto: búscalo y toca su presentación (por ejemplo «Alpura · 1 L»)."
    !comercioElegido -> "Falta elegir el comercio donde viste el precio."
    else -> leerPrecio(precioTexto).exceptionOrNull()?.message
}

/** Mensaje después de votar. */
fun mensajeVoto(resultado: ResultadoVoto, confirmo: Boolean): String = when (resultado.estado) {
    EstadoReporte.APROBADO -> "¡Gracias! Con tu confirmación el precio ya se publicó en la comparación."
    EstadoReporte.RECHAZADO -> "Gracias. Con tu rechazo el reporte se descartó."
    EstadoReporte.PENDIENTE -> if (confirmo) {
        "Gracias por confirmar. Lleva ${resultado.confirmaciones.de(VOTOS_REQUERIDOS, "confirmación", "confirmaciones")}."
    } else {
        "Gracias por avisar. Lleva ${resultado.refutaciones.de(VOTOS_REQUERIDOS, "rechazo", "rechazos")}."
    }
}
