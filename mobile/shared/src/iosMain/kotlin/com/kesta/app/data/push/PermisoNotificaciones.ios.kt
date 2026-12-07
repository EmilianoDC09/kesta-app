package com.kesta.app.data.push

import androidx.compose.runtime.Composable

private object PermisoNotificacionesIos : PermisoNotificaciones {
    override fun concedido() = true
    override fun yaSePregunto() = true
    override fun solicitar() = Unit
}

@Composable
actual fun rememberPermisoNotificaciones(): PermisoNotificaciones = PermisoNotificacionesIos
