package com.kesta.app.data.comunidad

import com.kesta.app.data.comparison.Canal
import kotlinx.serialization.Serializable

/* Respuestas y cuerpos de CAT-05 y COM-02..COM-05 tal como los manda el servidor. */

@Serializable
internal data class ComercioCercanoDto(
    val ubicacionId: Int,
    val nombre: String,
    /** "formal" o "informal". */
    val tipo: String,
    val direccion: String? = null,
    val distanciaKm: Double = 0.0,
)

@Serializable
internal data class ComerciosCercanosDto(val datos: List<ComercioCercanoDto> = emptyList())

@Serializable
internal data class NuevoReporteDto(val presentacionId: Int, val ubicacionId: Int, val precio: Double)

@Serializable
internal data class ReporteEnviadoDto(
    val reporteId: Int,
    val enModeracion: Boolean = false,
    val confirmacionesRequeridas: Int = 2,
)

@Serializable
internal data class ReportePendienteDto(
    val reporteId: Int,
    val precio: Double,
    val observadoEn: String = "",
    val presentacionId: Int,
    val producto: String,
    val marca: String,
    val contenido: Double? = null,
    val unidad: String? = null,
    val canal: String? = null,
    val comercio: String,
    val direccion: String? = null,
    val distanciaKm: Double = 0.0,
    val confirmaciones: Int = 0,
    val refutaciones: Int = 0,
)

@Serializable
internal data class PendientesDto(val datos: List<ReportePendienteDto> = emptyList())

@Serializable
internal data class MiReporteDto(
    val reporteId: Int,
    val precio: Double,
    val observadoEn: String = "",
    val producto: String,
    val marca: String,
    val comercio: String,
    val estado: String,
    val confirmaciones: Int = 0,
    val refutaciones: Int = 0,
)

@Serializable
internal data class MisReportesDto(val datos: List<MiReporteDto> = emptyList())

@Serializable
internal data class VotoDto(val voto: String, val precioObservado: Double? = null)

@Serializable
internal data class ResultadoVotoDto(
    val estado: String,
    val confirmaciones: Int = 0,
    val refutaciones: Int = 0,
)

internal fun String?.aCanal(): Canal? = when (this?.lowercase()) {
    "formal" -> Canal.FORMAL
    "informal" -> Canal.INFORMAL
    else -> null
}

internal fun String.aEstado(): EstadoReporte = when (lowercase()) {
    "aprobado" -> EstadoReporte.APROBADO
    "rechazado" -> EstadoReporte.RECHAZADO
    else -> EstadoReporte.PENDIENTE
}

internal fun ComercioCercanoDto.aComercio() =
    ComercioCercano(ubicacionId, nombre, tipo.aCanal(), direccion?.takeIf { it.isNotBlank() }, distanciaKm)

internal fun ReportePendienteDto.aPendiente() = ReportePendiente(
    reporteId = reporteId,
    precio = precio,
    observadoEn = observadoEn,
    presentacionId = presentacionId,
    producto = producto,
    marca = marca,
    contenido = contenido,
    unidad = unidad,
    canal = canal.aCanal(),
    comercio = comercio,
    direccion = direccion?.takeIf { it.isNotBlank() },
    distanciaKm = distanciaKm,
    confirmaciones = confirmaciones,
    refutaciones = refutaciones,
)

internal fun MiReporteDto.aMiReporte() =
    MiReporte(reporteId, precio, observadoEn, producto, marca, comercio, estado.aEstado(), confirmaciones, refutaciones)
