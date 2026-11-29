package com.kesta.app.data.comunidad

import com.kesta.app.data.comparison.Canal

/** Un comercio cercano donde se puede reportar un precio (CAT-05). */
data class ComercioCercano(
    val ubicacionId: Int,
    val nombre: String,
    /** Null si el servidor manda un tipo desconocido. */
    val canal: Canal?,
    val direccion: String?,
    val distanciaKm: Double,
)

/** Respuesta al enviar un reporte (COM-02). */
data class ReporteEnviado(
    val reporteId: Int,
    /** Cuántas confirmaciones necesita para publicarse. */
    val confirmacionesRequeridas: Int,
    /** true si el precio es atípico y además lo revisará un moderador. */
    val enModeracion: Boolean,
)

/** Un reporte de otro usuario que espera confirmaciones, cerca del usuario (COM-04). */
data class ReportePendiente(
    val reporteId: Int,
    val precio: Double,
    /** Fecha ISO en que se vio el precio. */
    val observadoEn: String,
    val presentacionId: Int,
    val producto: String,
    val marca: String,
    val contenido: Double?,
    val unidad: String?,
    val canal: Canal?,
    val comercio: String,
    val direccion: String?,
    val distanciaKm: Double,
    val confirmaciones: Int,
    val refutaciones: Int,
)

enum class EstadoReporte { PENDIENTE, APROBADO, RECHAZADO }

/** Un reporte del propio usuario (COM-03). */
data class MiReporte(
    val reporteId: Int,
    val precio: Double,
    val observadoEn: String,
    val producto: String,
    val marca: String,
    val comercio: String,
    val estado: EstadoReporte,
    val confirmaciones: Int,
    val refutaciones: Int,
)

/** Resultado de confirmar o rechazar (COM-05). */
data class ResultadoVoto(
    val estado: EstadoReporte,
    val confirmaciones: Int,
    val refutaciones: Int,
)
