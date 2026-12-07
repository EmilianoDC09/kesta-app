package com.kesta.app.data.push

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.kesta.app.platform.KestaAndroid
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

actual fun createPushTokenSource(): PushTokenSource = FirebasePushTokenSource()

/**
 * Firebase se inicializa en KestaApplication solo si local.properties trae la configuracion (FIREBASE_*).
 * Sin ella, este origen devuelve null y la app funciona sin avisos (igual que el mapa sin MAPS_API_KEY).
 */
private class FirebasePushTokenSource : PushTokenSource {
    override val plataforma = "android"

    private fun disponible(): Boolean = FirebaseApp.getApps(KestaAndroid.context).isNotEmpty()

    override suspend fun obtenerToken(): String? =
        if (disponible()) FirebaseMessaging.getInstance().token.esperar() else null

    override suspend fun eliminarToken() {
        if (disponible()) FirebaseMessaging.getInstance().deleteToken().esperar()
    }
}

/** Convierte una Task de Google Play Services en una funcion suspend, sin agregar otra dependencia. */
private suspend fun <T> Task<T>.esperar(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { tarea ->
        if (tarea.isSuccessful) {
            cont.resume(tarea.result)
        } else {
            cont.resumeWithException(tarea.exception ?: IllegalStateException("Tarea de Firebase fallida"))
        }
    }
}
