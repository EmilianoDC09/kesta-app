package com.kesta.app.ui.alertas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.asAppError
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.alertas.Alerta
import com.kesta.app.data.alertas.AlertasRepository
import com.kesta.app.data.alertas.Aviso
import com.kesta.app.data.location.Location
import com.kesta.app.ui.ofertas.comoPesos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AlertasUiState(
    val avisos: UiState<List<Aviso>> = UiState.Idle,
    val alertas: UiState<List<Alerta>> = UiState.Idle,
    /** El número de la campana. */
    val noLeidos: Int = 0,
    val creando: Boolean = false,
    val aviso: String? = null,
)

/** La campana del Inicio: avisos recibidos, alertas del usuario y crear una alerta desde la comparación. */
class AlertasViewModel(
    private val repository: AlertasRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(AlertasUiState())
    val state: StateFlow<AlertasUiState> = _state.asStateFlow()

    /** Solo el contador. Si falla, se deja el último valor: la campana no debe mostrar errores. */
    fun cargarNoLeidos() {
        viewModelScope.launch {
            repository.noLeidos().onSuccess { n -> _state.update { it.copy(noLeidos = n) } }
        }
    }

    /**
     * Al abrir la campana: avisos y alertas. Los avisos se marcan como vistos DESPUÉS de cargarlos, para que
     * la lista todavía distinga los nuevos mientras el usuario la ve.
     */
    fun abrir() {
        cargarAlertas()
        if (_state.value.avisos !is UiState.Success) _state.update { it.copy(avisos = UiState.Loading) }
        viewModelScope.launch {
            repository.avisos().fold(
                onSuccess = { lista ->
                    _state.update { it.copy(avisos = if (lista.isEmpty()) UiState.Empty else UiState.Success(lista)) }
                    if (lista.any { !it.leido }) {
                        repository.marcarLeidos().onSuccess { n -> _state.update { it.copy(noLeidos = n) } }
                    } else {
                        _state.update { it.copy(noLeidos = 0) }
                    }
                },
                onFailure = { e -> _state.update { it.copy(avisos = UiState.Error(e.asAppError().mensajeAlertas())) } },
            )
        }
    }

    fun cargarAlertas() {
        if (_state.value.alertas !is UiState.Success) _state.update { it.copy(alertas = UiState.Loading) }
        viewModelScope.launch {
            repository.alertas().fold(
                onSuccess = { lista -> _state.update { it.copy(alertas = if (lista.isEmpty()) UiState.Empty else UiState.Success(lista)) } },
                onFailure = { e -> _state.update { it.copy(alertas = UiState.Error(e.asAppError().mensajeAlertas())) } },
            )
        }
    }

    /** [onListo] se llama solo si la alerta se guardó (para cerrar el diálogo). */
    fun crear(presentacionId: Int, precioObjetivo: Double, centro: Location, radioKm: Double, onListo: () -> Unit) {
        if (_state.value.creando) return
        _state.update { it.copy(creando = true) }
        viewModelScope.launch {
            repository.crear(presentacionId, precioObjetivo, centro, radioKm).fold(
                onSuccess = { r ->
                    val objetivo = r.alerta.precioObjetivo.comoPesos()
                    val texto = when {
                        r.notificada -> "Ya hay un precio de $objetivo o menos cerca de ti. Revisa la campana."
                        r.reemplazada -> "Actualizamos tu alerta: te avisamos cuando baje a $objetivo o menos."
                        else -> "Listo. Te avisamos cuando baje a $objetivo o menos."
                    }
                    _state.update { s ->
                        val actuales = (s.alertas as? UiState.Success)?.data.orEmpty().filterNot { it.id == r.alerta.id }
                        s.copy(creando = false, aviso = texto, alertas = UiState.Success(listOf(r.alerta) + actuales))
                    }
                    if (r.notificada) cargarNoLeidos()
                    onListo()
                },
                onFailure = { e -> _state.update { it.copy(creando = false, aviso = e.asAppError().mensajeAlertas()) } },
            )
        }
    }

    /** Pausar o reactivar. Se ve al instante; si el servidor falla, vuelve al estado anterior. */
    fun cambiarActiva(alertaId: Int, activa: Boolean) {
        reemplazar(alertaId) { it.copy(activa = activa) }
        viewModelScope.launch {
            repository.cambiarActiva(alertaId, activa).fold(
                onSuccess = { a ->
                    reemplazar(alertaId) { a }
                    // Al reactivar puede cumplirse ya: el backend manda el aviso y sube el contador.
                    if (activa) cargarNoLeidos()
                },
                onFailure = { e ->
                    reemplazar(alertaId) { it.copy(activa = !activa) }
                    _state.update { it.copy(aviso = e.asAppError().mensajeAlertas()) }
                },
            )
        }
    }

    fun eliminar(alertaId: Int) {
        val antes = _state.value.alertas
        _state.update { s ->
            val quedan = (s.alertas as? UiState.Success)?.data.orEmpty().filterNot { it.id == alertaId }
            s.copy(alertas = if (quedan.isEmpty()) UiState.Empty else UiState.Success(quedan))
        }
        viewModelScope.launch {
            repository.eliminar(alertaId).onFailure { e ->
                // 404: ya no existía; no hay nada que devolver a la lista.
                val error = e.asAppError()
                if (error != AppError.NoEncontrado) {
                    _state.update { it.copy(alertas = antes, aviso = error.mensajeAlertas()) }
                }
            }
        }
    }

    fun avisoMostrado() = _state.update { it.copy(aviso = null) }

    private fun reemplazar(alertaId: Int, cambio: (Alerta) -> Alerta) = _state.update { s ->
        val lista = (s.alertas as? UiState.Success)?.data ?: return@update s
        s.copy(alertas = UiState.Success(lista.map { if (it.id == alertaId) cambio(it) else it }))
    }
}

private fun AppError.mensajeAlertas(): String = when (this) {
    AppError.SinConexion -> "Sin conexión. Revisa tu internet e inténtalo de nuevo."
    AppError.NoAutorizado -> "Tu sesión terminó. Inicia sesión de nuevo."
    AppError.Conflicto -> "Llegaste al máximo de alertas. Borra una para crear otra."
    is AppError.Validacion -> mensajeServidor ?: "Revisa el precio e inténtalo de nuevo."
    is AppError.Servidor -> if (codigo == 429) "Demasiados intentos. Espera unos minutos." else "El servidor tuvo un problema. Inténtalo en unos minutos."
    AppError.RespuestaInvalida -> "El servidor respondió algo inesperado."
    else -> "No se pudo completar la operación."
}
