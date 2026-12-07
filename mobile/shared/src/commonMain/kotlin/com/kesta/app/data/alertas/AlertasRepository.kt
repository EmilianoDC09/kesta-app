package com.kesta.app.data.alertas

import com.kesta.app.data.location.Location

/**
 * Alertas de precio y avisos de la cuenta (tarea 5). Requiere sesión. Nunca lanza excepciones hacia afuera.
 */
interface AlertasRepository {
    suspend fun alertas(): Result<List<Alerta>>

    /**
     * Crea la alerta, o reemplaza la que ya había de esa presentación. Si un precio vigente ya cumple
     * el objetivo, el backend manda el aviso en ese momento ([AlertaCreada.notificada]).
     */
    suspend fun crear(presentacionId: Int, precioObjetivo: Double, centro: Location, radioKm: Double): Result<AlertaCreada>

    /** Pausa o reactiva. Al reactivar, si ya se cumple, el aviso sale en ese momento. */
    suspend fun cambiarActiva(alertaId: Int, activa: Boolean): Result<Alerta>

    suspend fun eliminar(alertaId: Int): Result<Unit>

    /** Los avisos más recientes de la cuenta. */
    suspend fun avisos(): Result<List<Aviso>>

    /** Cuántos avisos no ha visto el usuario (el número de la campana). */
    suspend fun noLeidos(): Result<Int>

    /** Marca todos los avisos como vistos. Devuelve cuántos quedan sin leer (0 salvo que llegue uno a la vez). */
    suspend fun marcarLeidos(): Result<Int>
}
