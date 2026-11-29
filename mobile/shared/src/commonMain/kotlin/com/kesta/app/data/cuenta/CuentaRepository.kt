package com.kesta.app.data.cuenta

/** La cuenta del usuario con sesión (AUT-05..07). Nunca lanza excepciones hacia afuera. */
interface CuentaRepository {
    suspend fun perfil(): Result<Perfil>
    /** Guarda el radio de búsqueda por defecto (1 a 50 km) y devuelve el perfil actualizado. */
    suspend fun cambiarRadio(km: Int): Result<Perfil>
    /**
     * Cambia la contraseña. El servidor cierra las demás sesiones y entrega tokens nuevos para esta,
     * que se guardan aquí mismo para que la app siga con la sesión abierta.
     */
    suspend fun cambiarContrasena(actual: String, nueva: String): Result<Unit>
}
