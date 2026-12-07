package com.kesta.app.data.push

actual fun createPushTokenSource(): PushTokenSource = SinPushIos

/** iOS esta fuera del alcance del MVP: sin APNs no hay token y el telefono no se registra. */
private object SinPushIos : PushTokenSource {
    override val plataforma = "ios"
    override suspend fun obtenerToken(): String? = null
    override suspend fun eliminarToken() = Unit
}
