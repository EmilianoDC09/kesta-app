package com.kesta.app.data.push

/**
 * Token de notificaciones push del telefono.
 * Android: Firebase Cloud Messaging. iOS: aun no (fuera del MVP), devuelve null.
 */
interface PushTokenSource {
    /** Valor que espera el backend en POST /dispositivos: "android" o "ios". */
    val plataforma: String

    /** null si este telefono no puede recibir push (Firebase sin configurar, sin Google Play Services...). */
    suspend fun obtenerToken(): String?

    /**
     * Invalida el token en FCM. Despues de esto, cualquier envio al token anterior falla con UNREGISTERED
     * y el backend borra el dispositivo, aunque el logout no haya llegado al servidor.
     */
    suspend fun eliminarToken()
}

expect fun createPushTokenSource(): PushTokenSource
