package com.kesta.app.push

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.kesta.app.data.alertas.EventosAvisos
import com.kesta.app.di.AppContainer
import kotlinx.coroutines.runBlocking

/**
 * Recibe los avisos de bajada de precio (tarea 5), con la app abierta, en segundo plano o cerrada.
 *
 * El backend manda mensajes solo de datos (sin bloque "notification"), asi que SIEMPRE pasan por
 * onMessageReceived y aqui se decide si se muestran: solo si en este telefono hay una sesion abierta
 * y es del mismo usuario dueno de la alerta. Con eso, despues de cerrar sesion no aparece ningun aviso
 * aunque el servidor no haya alcanzado a borrar el dispositivo.
 *
 * Limite de Android: si el usuario usa "Forzar detencion" en Ajustes, el sistema no entrega mensajes
 * hasta que la app se vuelva a abrir. Cerrarla desde Recientes si permite recibirlos.
 */
class KestaMessagingService : FirebaseMessagingService() {

    /** FCM genero o roto el token: si hay sesion, el backend debe conocer el nuevo. */
    override fun onNewToken(token: String) {
        AppContainer.dispositivoRepository.registrarEnSegundoPlano(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val datos = message.data
        if (datos["tipo"] != TIPO_ALERTA) return
        val titulo = datos["titulo"] ?: return
        val cuerpo = datos["cuerpo"] ?: return
        val destinatario = datos["usuarioId"]?.toIntOrNull() ?: return

        // onMessageReceived corre en un hilo de trabajo y tiene ~20 s: leer la sesion cifrada aqui es seguro.
        val usuarioEnSesion = runBlocking { AppContainer.dispositivoRepository.usuarioEnSesion() }
        if (usuarioEnSesion != destinatario) {
            Log.i(TAG, "Aviso descartado: no hay sesion del usuario $destinatario en este telefono")
            return
        }
        // Si la app esta abierta, la campana actualiza su contador (aunque el usuario haya negado el permiso
        // de notificaciones, el aviso queda en la campana).
        EventosAvisos.avisoRecibido()
        AvisosDePrecio.mostrar(this, datos["alertaId"]?.toIntOrNull() ?: 0, titulo, cuerpo)
    }

    private companion object {
        const val TAG = "KestaPush"
        const val TIPO_ALERTA = "alerta_precio"
    }
}
