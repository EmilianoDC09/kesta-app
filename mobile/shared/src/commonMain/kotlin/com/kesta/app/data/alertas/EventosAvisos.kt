package com.kesta.app.data.alertas

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Puente entre lo que pasa fuera de Compose (el servicio de push y la notificación del sistema, en Android)
 * y las pantallas:
 * - [llegadas] sube cada vez que llega un aviso para la sesión actual: la campana vuelve a pedir su contador.
 * - [abrirAvisos] queda en true cuando el usuario toca la notificación: la app abre la pantalla de avisos.
 */
object EventosAvisos {
    private val _llegadas = MutableStateFlow(0)
    val llegadas: StateFlow<Int> = _llegadas.asStateFlow()

    private val _abrirAvisos = MutableStateFlow(false)
    val abrirAvisos: StateFlow<Boolean> = _abrirAvisos.asStateFlow()

    fun avisoRecibido() = _llegadas.update { it + 1 }

    fun pedirAbrirAvisos() {
        _abrirAvisos.value = true
    }

    fun aperturaAtendida() {
        _abrirAvisos.value = false
    }
}
