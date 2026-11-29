package com.kesta.app.ui.cuenta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.asAppError
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.cuenta.CuentaRepository
import com.kesta.app.data.cuenta.Perfil
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CuentaUiState(
    val perfil: UiState<Perfil> = UiState.Idle,
    val guardandoRadio: Boolean = false,
    val cambiandoContrasena: Boolean = false,
    /** Error del servidor para el campo "contraseña actual". */
    val errorContrasenaActual: String? = null,
    val aviso: String? = null,
)

/** Perfil, radio de búsqueda y cambio de contraseña. */
class CuentaViewModel(
    private val repository: CuentaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CuentaUiState())
    val state: StateFlow<CuentaUiState> = _state.asStateFlow()

    private var guardadoRadio: Job? = null

    fun cargarPerfil() {
        if (_state.value.perfil !is UiState.Success) _state.update { it.copy(perfil = UiState.Loading) }
        viewModelScope.launch {
            repository.perfil().fold(
                onSuccess = { p -> _state.update { it.copy(perfil = UiState.Success(p)) } },
                onFailure = { e -> _state.update { it.copy(perfil = UiState.Error(e.asAppError().mensajeCuenta())) } },
            )
        }
    }

    /**
     * Cambia el radio de búsqueda. Se aplica al instante (la app lo usa en cuanto cambia el perfil) y
     * se guarda en la cuenta; si el servidor falla, se regresa al valor anterior y se avisa.
     */
    fun cambiarRadio(km: Int) {
        val actual = (_state.value.perfil as? UiState.Success)?.data ?: return
        if (actual.radioBusquedaKm == km) return
        val anterior = actual.radioBusquedaKm
        _state.update { it.copy(perfil = UiState.Success(actual.copy(radioBusquedaKm = km)), guardandoRadio = true) }
        guardadoRadio?.cancel()
        guardadoRadio = viewModelScope.launch {
            repository.cambiarRadio(km).fold(
                onSuccess = { p -> _state.update { it.copy(perfil = UiState.Success(p), guardandoRadio = false) } },
                onFailure = { e ->
                    _state.update { s ->
                        val p = (s.perfil as? UiState.Success)?.data
                        s.copy(
                            perfil = if (p != null) UiState.Success(p.copy(radioBusquedaKm = anterior)) else s.perfil,
                            guardandoRadio = false,
                            aviso = "No se guardó el radio. ${e.asAppError().mensajeCuenta()}",
                        )
                    }
                },
            )
        }
    }

    /** [onListo] se llama solo si el cambio se guardó (para cerrar el diálogo). */
    fun cambiarContrasena(actual: String, nueva: String, onListo: () -> Unit) {
        if (_state.value.cambiandoContrasena) return
        _state.update { it.copy(cambiandoContrasena = true, errorContrasenaActual = null) }
        viewModelScope.launch {
            repository.cambiarContrasena(actual, nueva).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            cambiandoContrasena = false,
                            aviso = "Contraseña actualizada. Cerramos tus sesiones en otros dispositivos.",
                        )
                    }
                    onListo()
                },
                onFailure = { e ->
                    val error = e.asAppError()
                    _state.update {
                        if (error is AppError.Validacion) {
                            // La app ya valida largo y que sea distinta; un 422 del servidor es la contraseña actual.
                            it.copy(cambiandoContrasena = false, errorContrasenaActual = "La contraseña actual no es correcta.")
                        } else {
                            it.copy(cambiandoContrasena = false, aviso = error.mensajeCuenta())
                        }
                    }
                },
            )
        }
    }

    fun limpiarErrorContrasena() = _state.update { it.copy(errorContrasenaActual = null) }

    fun avisoMostrado() = _state.update { it.copy(aviso = null) }
}

private fun AppError.mensajeCuenta(): String = when (this) {
    AppError.SinConexion -> "Sin conexión. Revisa tu internet e inténtalo de nuevo."
    AppError.NoAutorizado -> "Tu sesión terminó. Inicia sesión de nuevo."
    is AppError.Servidor -> if (codigo == 429) "Demasiados intentos. Espera unos minutos." else "El servidor tuvo un problema. Inténtalo en unos minutos."
    AppError.RespuestaInvalida -> "El servidor respondió algo inesperado."
    else -> "No se pudo completar la operación."
}
