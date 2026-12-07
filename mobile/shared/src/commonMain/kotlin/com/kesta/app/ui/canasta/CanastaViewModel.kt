package com.kesta.app.ui.canasta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.asAppError
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.canasta.CanastaDetalle
import com.kesta.app.data.canasta.CanastaRepository
import com.kesta.app.data.canasta.CanastaResumen
import com.kesta.app.data.canasta.Recomendacion
import com.kesta.app.data.location.Location
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CanastaUiState(
    val lista: UiState<List<CanastaResumen>> = UiState.Idle,
    /** Id de la canasta abierta (la de [detalle] y [recomendacion]). */
    val canastaId: Int? = null,
    val detalle: UiState<CanastaDetalle> = UiState.Idle,
    val recomendacion: UiState<Recomendacion> = UiState.Idle,
    /** true mientras se crea una canasta o se agrega un producto (para desactivar botones). */
    val ocupado: Boolean = false,
    /** Mensaje breve tras una acción ("Agregado a Despensa", o el error). Null = nada que mostrar. */
    val aviso: String? = null,
    /**
     * Cuántas canastas tiene el usuario, para el indicador del carrito en la barra inferior. Null
     * mientras no se sabe; conserva el último valor aunque la lista se esté recargando.
     */
    val numeroCanastas: Int? = null,
    /** Sube cada vez que el servidor confirma que se agregó un producto: dispara la animación del carrito. */
    val productosAgregados: Int = 0,
)

/**
 * Canastas del usuario: lista, canasta abierta y su recomendación de tienda.
 *
 * Cambiar cantidad y quitar se reflejan en pantalla al instante y luego se envían al servidor.
 * Las escrituras pasan por un Mutex para que lleguen en el mismo orden en que el usuario tocó
 * (si toca "+" tres veces rápido, el servidor termina con la última cantidad). Si una falla,
 * se avisa y se recarga la canasta para mostrar lo que de verdad quedó guardado.
 */
class CanastaViewModel(
    private val repository: CanastaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(CanastaUiState())
    val state: StateFlow<CanastaUiState> = _state.asStateFlow()

    private val escrituras = Mutex()
    private var cargaDetalle: Job? = null
    private var cargaRecomendacion: Job? = null
    private var ultimaRecomendacion: Triple<Int, Location, Int>? = null

    fun cargarLista() {
        if (_state.value.lista !is UiState.Success) _state.update { it.copy(lista = UiState.Loading) }
        viewModelScope.launch {
            // Si hay una eliminación en curso, espera a que termine para no mostrar la canasta borrada.
            escrituras.withLock { }
            repository.canastas().fold(
                onSuccess = { l ->
                    _state.update {
                        it.copy(lista = if (l.isEmpty()) UiState.Empty else UiState.Success(l), numeroCanastas = l.size)
                    }
                },
                onFailure = { e -> _state.update { it.copy(lista = UiState.Error(e.asAppError().mensajeCanasta())) } },
            )
        }
    }

    /** Crea una canasta; si se da [presentacionId], le agrega ese producto (flujo "Agregar a canasta"). */
    fun crear(nombre: String, presentacionId: Int? = null) {
        val limpio = nombre.trim()
        if (limpio.isEmpty() || _state.value.ocupado) return
        _state.update { it.copy(ocupado = true) }
        viewModelScope.launch {
            val creada = repository.crear(limpio)
            val id = creada.getOrNull()
            if (id == null) {
                _state.update { it.copy(ocupado = false, aviso = creada.exceptionOrNull()!!.asAppError().mensajeCrear()) }
                return@launch
            }
            var agregado = false
            val aviso = if (presentacionId == null) {
                "Canasta «$limpio» creada"
            } else {
                repository.agregar(id, presentacionId, 1.0).fold(
                    onSuccess = {
                        agregado = true
                        "Agregado a «$limpio»"
                    },
                    onFailure = { e -> "Se creó «$limpio», pero no se pudo agregar el producto. ${e.asAppError().mensajeCanasta()}" },
                )
            }
            _state.update {
                it.copy(
                    ocupado = false,
                    aviso = aviso,
                    // Se cuenta ya la canasta nueva para que el indicador cambie junto con la animación.
                    numeroCanastas = (it.numeroCanastas ?: 0) + 1,
                    productosAgregados = if (agregado) it.productosAgregados + 1 else it.productosAgregados,
                )
            }
            cargarLista()
        }
    }

    /** Agrega 1 pieza de la presentación a una canasta existente. */
    fun agregar(canastaId: Int, nombreCanasta: String, presentacionId: Int) {
        if (_state.value.ocupado) return
        _state.update { it.copy(ocupado = true) }
        // La canasta va a cambiar: la recomendación guardada ya no le corresponde.
        invalidarRecomendacion(canastaId)
        viewModelScope.launch {
            // Pasa por el Mutex para que una recomendación pedida mientras tanto espere al producto nuevo.
            val resultado = escrituras.withLock { repository.agregar(canastaId, presentacionId, 1.0) }
            val aviso = resultado.fold(
                onSuccess = { "Agregado a «$nombreCanasta»" },
                onFailure = { e -> e.asAppError().mensajeCanasta() },
            )
            _state.update {
                it.copy(
                    ocupado = false,
                    aviso = aviso,
                    productosAgregados = if (resultado.isSuccess) it.productosAgregados + 1 else it.productosAgregados,
                )
            }
            // La lista muestra cuántos productos tiene cada canasta, y la abierta pudo cambiar.
            cargarLista()
            if (_state.value.canastaId == canastaId) recargarDetalle()
        }
    }

    /** Abre una canasta. Si ya estaba abierta y cargada, no se vuelve a pedir. */
    fun abrir(canastaId: Int) {
        val actual = _state.value
        if (actual.canastaId == canastaId && actual.detalle is UiState.Success) return
        _state.update {
            it.copy(canastaId = canastaId, detalle = UiState.Loading, recomendacion = UiState.Idle)
        }
        ultimaRecomendacion = null
        recargarDetalle()
    }

    fun recargarDetalle() {
        val id = _state.value.canastaId ?: return
        cargaDetalle?.cancel()
        cargaDetalle = viewModelScope.launch {
            repository.detalle(id).fold(
                onSuccess = { d -> _state.update { if (it.canastaId == id) it.copy(detalle = UiState.Success(d)) else it } },
                onFailure = { e ->
                    _state.update { if (it.canastaId == id) it.copy(detalle = UiState.Error(e.asAppError().mensajeCanasta())) else it }
                },
            )
        }
    }

    fun cambiarCantidad(itemId: Int, cantidad: Double) {
        if (cantidad <= 0.0 || cantidad > 1000.0) return
        val id = _state.value.canastaId ?: return
        if (!modificarDetalle { d -> d.copy(productos = d.productos.map { if (it.itemId == itemId) it.copy(cantidad = cantidad) else it }) }) return
        escribir { repository.cambiarCantidad(id, itemId, cantidad) }
    }

    fun quitar(itemId: Int) {
        val id = _state.value.canastaId ?: return
        if (!modificarDetalle { d -> d.copy(productos = d.productos.filterNot { it.itemId == itemId }) }) return
        escribir { repository.quitar(id, itemId) }
    }

    /** Elimina la canasta. La pantalla regresa a la lista de inmediato; si falla, se avisa y la lista se recarga. */
    fun eliminar(canastaId: Int) {
        _state.update { s ->
            val lista = s.lista
            val nueva = if (lista is UiState.Success) {
                lista.data.filterNot { it.id == canastaId }.let { if (it.isEmpty()) UiState.Empty else UiState.Success(it) }
            } else lista
            s.copy(
                lista = nueva,
                numeroCanastas = s.numeroCanastas?.let { (it - 1).coerceAtLeast(0) },
                canastaId = if (s.canastaId == canastaId) null else s.canastaId,
                detalle = if (s.canastaId == canastaId) UiState.Idle else s.detalle,
                recomendacion = if (s.canastaId == canastaId) UiState.Idle else s.recomendacion,
            )
        }
        viewModelScope.launch {
            val r = escrituras.withLock { repository.eliminar(canastaId) }
            r.onSuccess { _state.update { it.copy(aviso = "Canasta eliminada") } }
            r.onFailure { e ->
                _state.update { it.copy(aviso = "No se pudo eliminar la canasta. ${e.asAppError().mensajeCanasta()}") }
                cargarLista()
            }
        }
    }

    /**
     * Pide la recomendación de la canasta abierta para [origen] y [radioKm]. Si ya se pidió lo mismo
     * y la canasta no ha cambiado, no se repite.
     */
    fun recomendar(origen: Location, radioKm: Int) {
        val id = _state.value.canastaId ?: return
        val consulta = Triple(id, origen, radioKm)
        val r = _state.value.recomendacion
        if (consulta == ultimaRecomendacion && (r is UiState.Success || r is UiState.Loading)) return
        ultimaRecomendacion = consulta
        cargaRecomendacion?.cancel()
        _state.update { it.copy(recomendacion = UiState.Loading) }
        cargaRecomendacion = viewModelScope.launch {
            // Espera a que terminen los cambios pendientes para recomendar sobre la canasta real.
            escrituras.withLock { }
            repository.recomendacion(id, origen, radioKm).fold(
                onSuccess = { rec -> _state.update { if (it.canastaId == id) it.copy(recomendacion = UiState.Success(rec)) else it } },
                onFailure = { e ->
                    _state.update { if (it.canastaId == id) it.copy(recomendacion = UiState.Error(e.asAppError().mensajeRecomendacion())) else it }
                },
            )
        }
    }

    /** Vuelve a pedir la recomendación (botón "Reintentar"). */
    fun reintentarRecomendacion() {
        val (_, origen, radio) = ultimaRecomendacion ?: return
        ultimaRecomendacion = null
        recomendar(origen, radio)
    }

    fun avisoMostrado() = _state.update { it.copy(aviso = null) }

    /** Aplica [cambio] a la canasta cargada. Invalida la recomendación, que ya no corresponde. */
    private fun modificarDetalle(cambio: (CanastaDetalle) -> CanastaDetalle): Boolean {
        val d = (_state.value.detalle as? UiState.Success)?.data ?: return false
        _state.update { it.copy(detalle = UiState.Success(cambio(d))) }
        invalidarRecomendacion(_state.value.canastaId)
        return true
    }

    /** Descarta la recomendación de la canasta abierta si es [canastaId], para que se vuelva a pedir. */
    private fun invalidarRecomendacion(canastaId: Int?) {
        if (canastaId == null || _state.value.canastaId != canastaId) return
        cargaRecomendacion?.cancel()
        ultimaRecomendacion = null
        _state.update { it.copy(recomendacion = UiState.Idle) }
    }

    private fun escribir(operacion: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val r = escrituras.withLock { operacion() }
            r.onFailure { e ->
                _state.update { it.copy(aviso = "No se guardó el cambio. ${e.asAppError().mensajeCanasta()}") }
                recargarDetalle()
            }
        }
    }
}

private fun AppError.mensajeCanasta(): String = when (this) {
    AppError.SinConexion -> "Sin conexión. Revisa tu internet e inténtalo de nuevo."
    AppError.NoAutorizado -> "Tu sesión terminó. Inicia sesión de nuevo."
    AppError.NoEncontrado -> "Esa canasta o producto ya no existe."
    AppError.Conflicto -> "Llegaste al máximo de productos de una canasta."
    is AppError.Validacion -> "El servidor rechazó el cambio."
    is AppError.Servidor -> "El servidor tuvo un problema. Inténtalo en unos minutos."
    AppError.RespuestaInvalida -> "El servidor respondió algo inesperado."
    else -> "No se pudo completar la operación."
}

private fun AppError.mensajeCrear(): String = when (this) {
    AppError.Conflicto -> "Llegaste al máximo de 20 canastas. Elimina una para crear otra."
    is AppError.Validacion -> "El nombre debe tener entre 1 y 100 caracteres."
    else -> mensajeCanasta()
}

private fun AppError.mensajeRecomendacion(): String = when (this) {
    is AppError.Validacion -> "Agrega productos a la canasta para ver la recomendación."
    else -> mensajeCanasta()
}
