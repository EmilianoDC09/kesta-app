package com.kesta.app.data.push

import androidx.compose.runtime.Composable

/**
 * Permiso para mostrar notificaciones (tarea 5). Solo existe como permiso en tiempo de ejecucion
 * en Android 13+; en versiones anteriores y en iOS (fuera del MVP) se considera concedido.
 */
interface PermisoNotificaciones {
    fun concedido(): Boolean
    fun yaSePregunto(): Boolean
    fun solicitar()
}

@Composable
expect fun rememberPermisoNotificaciones(): PermisoNotificaciones
