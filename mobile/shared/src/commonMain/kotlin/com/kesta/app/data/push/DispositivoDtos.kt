package com.kesta.app.data.push

import kotlinx.serialization.Serializable

/** Cuerpo de POST /dispositivos (ALE-01). */
@Serializable
data class RegistrarDispositivoRequest(val plataforma: String, val fcmToken: String)

/** Respuesta de POST /dispositivos. El id se manda en el logout para que el servidor lo borre. */
@Serializable
data class DispositivoResponse(val dispositivoId: Int, val plataforma: String? = null)
