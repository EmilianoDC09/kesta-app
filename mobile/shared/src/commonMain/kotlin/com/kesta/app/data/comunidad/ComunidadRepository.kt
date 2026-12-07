package com.kesta.app.data.comunidad

import com.kesta.app.data.location.Location

/**
 * Reportes de precios de la comunidad. Todo salvo [comerciosCercanos] requiere sesión.
 * Cada función devuelve Result y nunca lanza excepciones hacia afuera.
 */
interface ComunidadRepository {
    /** Comercios verificados cerca del usuario, del más cercano al más lejano (CAT-05). */
    suspend fun comerciosCercanos(origen: Location, radioKm: Int): Result<List<ComercioCercano>>
    /**
     * Comercios verificados cuyo nombre, dirección o mercado contiene [texto] (mínimo 2 letras),
     * hasta [radioKm] y del más cercano al más lejano. Para cuando el comercio no aparece entre los cercanos.
     */
    suspend fun buscarComercios(origen: Location, texto: String, radioKm: Int): Result<List<ComercioCercano>>
    /** El reporte entra como pendiente: no se ve en la comparación hasta que lo confirmen (COM-02). */
    suspend fun reportar(presentacionId: Int, ubicacionId: Int, precio: Double): Result<ReporteEnviado>
    /** Reportes de otros usuarios cerca, sin los propios ni los ya votados (COM-04). */
    suspend fun pendientes(origen: Location, radioKm: Int): Result<List<ReportePendiente>>
    /** Los reportes del usuario con su estado (COM-03). */
    suspend fun misReportes(): Result<List<MiReporte>>
    /** Confirma o rechaza un reporte de otro usuario (COM-05). */
    suspend fun votar(reporteId: Int, confirma: Boolean, precioObservado: Double? = null): Result<ResultadoVoto>
}
