package com.kesta.app.data.canasta

import com.kesta.app.data.location.Location

/**
 * Canastas del usuario (CAN-01..CAN-08). Todas las rutas requieren sesión: como invitado el
 * servidor responde 401. Cada función devuelve Result y nunca lanza excepciones hacia afuera.
 */
interface CanastaRepository {
    suspend fun canastas(): Result<List<CanastaResumen>>
    /** Devuelve el id de la canasta creada. */
    suspend fun crear(nombre: String): Result<Int>
    suspend fun detalle(canastaId: Int): Result<CanastaDetalle>
    /** Si la presentación ya está en la canasta, el servidor suma la cantidad. */
    suspend fun agregar(canastaId: Int, presentacionId: Int, cantidad: Double): Result<Unit>
    suspend fun cambiarCantidad(canastaId: Int, itemId: Int, cantidad: Double): Result<Unit>
    suspend fun quitar(canastaId: Int, itemId: Int): Result<Unit>
    suspend fun eliminar(canastaId: Int): Result<Unit>
    /** Mejor tienda única y mejor combinación de hasta dos tiendas dentro de [radioKm]. */
    suspend fun recomendacion(canastaId: Int, origen: Location, radioKm: Int): Result<Recomendacion>
}
