package com.kesta.app.ui.comunidad

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.asAppError
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.catalog.CatalogRepository
import com.kesta.app.data.catalog.Presentacion
import com.kesta.app.data.catalog.Producto
import com.kesta.app.data.comunidad.ComercioCercano
import com.kesta.app.data.comunidad.ComunidadRepository
import com.kesta.app.data.comunidad.MiReporte
import com.kesta.app.data.comunidad.ReportePendiente
import com.kesta.app.data.location.Location
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ComunidadUiState(
    // --- Reportar un precio ---
    val busqueda: String = "",
    val productos: UiState<List<Producto>> = UiState.Idle,
    val producto: Producto? = null,
    val presentacion: Presentacion? = null,
    /** Comercios a menos de [RADIO_REPORTE_KM] km, los primeros que se ofrecen. */
    val comercios: UiState<List<ComercioCercano>> = UiState.Idle,
    /** Texto del buscador de comercios, para cuando el comercio no está entre los cercanos. */
    val busquedaComercio: String = "",
    val comerciosEncontrados: UiState<List<ComercioCercano>> = UiState.Idle,
    val comercioElegido: ComercioCercano? = null,
    val precioTexto: String = "",
    val errorPrecio: String? = null,
    val enviando: Boolean = false,
    // --- Verificar ---
    val pendientes: UiState<List<ReportePendiente>> = UiState.Idle,
    val misReportes: UiState<List<MiReporte>> = UiState.Idle,
    val votando: Boolean = false,
    /** Mensaje breve tras una acción. Null = nada que mostrar. */
    val aviso: String? = null,
) {
    /** Lo que falta para poder enviar; null si el formulario está completo. */
    val faltante: String?
        get() = faltaParaReportar(presentacion != null, comercioElegido != null, precioTexto)

    val puedeEnviar: Boolean
        get() = faltante == null && !enviando
}

/** Reportar precios y verificar los de otros usuarios. */
class ComunidadViewModel(
    private val repository: ComunidadRepository,
    private val catalogo: CatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(ComunidadUiState())
    val state: StateFlow<ComunidadUiState> = _state.asStateFlow()

    private var busquedaJob: Job? = null
    private var busquedaComercioJob: Job? = null
    /** Desde dónde se miden las distancias de los comercios del reporte. */
    private var origenReporte: Location? = null

    /** Empieza un reporte nuevo; [producto] y [presentacion] vienen elegidos si se abrió desde una comparación. */
    fun iniciarReporte(producto: Producto?, presentacion: Presentacion?, origen: Location) {
        busquedaComercioJob?.cancel()
        _state.update {
            it.copy(
                busqueda = "",
                productos = UiState.Idle,
                producto = producto,
                presentacion = presentacion,
                busquedaComercio = "",
                comerciosEncontrados = UiState.Idle,
                comercioElegido = null,
                precioTexto = "",
                errorPrecio = null,
                enviando = false,
            )
        }
        cargarComercios(origen)
    }

    /**
     * Busca mientras el usuario escribe: espera a que deje de teclear un momento para no mandar una
     * petición por letra. Con menos de 2 letras no busca.
     */
    fun onBusquedaChange(texto: String) {
        _state.update { it.copy(busqueda = texto) }
        busquedaJob?.cancel()
        if (texto.trim().length < 2) {
            _state.update { it.copy(productos = UiState.Idle) }
            return
        }
        busquedaJob = viewModelScope.launch {
            delay(350)
            buscar(texto.trim())
        }
    }

    /** Busca ya (tecla "buscar" del teclado). */
    fun buscarProductos() {
        val texto = _state.value.busqueda.trim()
        if (texto.isEmpty()) return
        busquedaJob?.cancel()
        busquedaJob = viewModelScope.launch { buscar(texto) }
    }

    private suspend fun buscar(texto: String) {
        _state.update { it.copy(productos = UiState.Loading) }
        catalogo.buscarProductos(texto.take(100), null, 1).fold(
            onSuccess = { l -> _state.update { it.copy(productos = if (l.isEmpty()) UiState.Empty else UiState.Success(l)) } },
            onFailure = { e -> _state.update { it.copy(productos = UiState.Error(e.asAppError().mensajeComunidad())) } },
        )
    }

    fun elegirPresentacion(productoId: Int, presentacionId: Int) {
        val producto = (_state.value.productos as? UiState.Success)?.data?.firstOrNull { it.id == productoId } ?: return
        val presentacion = producto.presentaciones.firstOrNull { it.id == presentacionId } ?: return
        _state.update { it.copy(producto = producto, presentacion = presentacion) }
    }

    fun cambiarProducto() = _state.update { it.copy(producto = null, presentacion = null) }

    /**
     * Carga los comercios a menos de [RADIO_REPORTE_KM] km de [origen]. El comercio ya elegido se
     * conserva aunque quede fuera: pudo venir del buscador, que llega más lejos.
     */
    fun cargarComercios(origen: Location) {
        origenReporte = origen
        if (_state.value.comercios !is UiState.Success) _state.update { it.copy(comercios = UiState.Loading) }
        viewModelScope.launch {
            repository.comerciosCercanos(origen, RADIO_REPORTE_KM).fold(
                onSuccess = { l -> _state.update { it.copy(comercios = if (l.isEmpty()) UiState.Empty else UiState.Success(l)) } },
                onFailure = { e -> _state.update { it.copy(comercios = UiState.Error(e.asAppError().mensajeComunidad())) } },
            )
        }
        // Si había una búsqueda escrita, se repite para que las distancias correspondan a la nueva ubicación.
        val texto = _state.value.busquedaComercio.trim()
        if (texto.length >= 2) {
            busquedaComercioJob?.cancel()
            busquedaComercioJob = viewModelScope.launch { buscarComercio(texto) }
        }
    }

    /** Busca comercios por nombre, calle o mercado mientras se escribe (mismo retraso que el de productos). */
    fun onBusquedaComercioChange(texto: String) {
        _state.update { it.copy(busquedaComercio = texto) }
        busquedaComercioJob?.cancel()
        if (texto.trim().length < 2) {
            _state.update { it.copy(comerciosEncontrados = UiState.Idle) }
            return
        }
        busquedaComercioJob = viewModelScope.launch {
            delay(350)
            buscarComercio(texto.trim())
        }
    }

    /** Busca ya (tecla "buscar" del teclado). */
    fun buscarComercios() {
        val texto = _state.value.busquedaComercio.trim()
        if (texto.length < 2) return
        busquedaComercioJob?.cancel()
        busquedaComercioJob = viewModelScope.launch { buscarComercio(texto) }
    }

    private suspend fun buscarComercio(texto: String) {
        val origen = origenReporte ?: return
        _state.update { it.copy(comerciosEncontrados = UiState.Loading) }
        repository.buscarComercios(origen, texto, RADIO_BUSQUEDA_COMERCIO_KM).fold(
            onSuccess = { l -> _state.update { it.copy(comerciosEncontrados = if (l.isEmpty()) UiState.Empty else UiState.Success(l)) } },
            onFailure = { e -> _state.update { it.copy(comerciosEncontrados = UiState.Error(e.asAppError().mensajeComunidad())) } },
        )
    }

    /** Elige un comercio de los cercanos o de los encontrados con el buscador. */
    fun elegirComercio(ubicacionId: Int) {
        val s = _state.value
        val comercio = (s.comercios as? UiState.Success)?.data?.firstOrNull { it.ubicacionId == ubicacionId }
            ?: (s.comerciosEncontrados as? UiState.Success)?.data?.firstOrNull { it.ubicacionId == ubicacionId }
            ?: return
        _state.update { it.copy(comercioElegido = comercio) }
    }

    fun cambiarComercio() = _state.update { it.copy(comercioElegido = null) }

    fun onPrecioChange(texto: String) = _state.update { it.copy(precioTexto = texto.take(12), errorPrecio = null) }

    /** Envía el reporte. [onEnviado] se llama solo si el servidor lo aceptó. */
    fun enviar(onEnviado: () -> Unit) {
        val s = _state.value
        val presentacion = s.presentacion ?: return
        val ubicacion = s.comercioElegido?.ubicacionId ?: return
        val precio = leerPrecio(s.precioTexto).getOrElse { e ->
            _state.update { it.copy(errorPrecio = e.message) }
            return
        }
        if (s.enviando) return
        _state.update { it.copy(enviando = true) }
        viewModelScope.launch {
            repository.reportar(presentacion.id, ubicacion, precio).fold(
                onSuccess = { r ->
                    val extra = if (r.enModeracion) " Como es muy distinto a otros precios, también lo revisará un moderador." else ""
                    _state.update {
                        it.copy(
                            enviando = false,
                            aviso = "Reporte enviado. Se publicará cuando ${r.confirmacionesRequeridas} personas lo confirmen.$extra",
                        )
                    }
                    cargarMisReportes()
                    onEnviado()
                },
                onFailure = { e -> _state.update { it.copy(enviando = false, aviso = e.asAppError().mensajeReporte()) } },
            )
        }
    }

    fun cargarPendientes(origen: Location, radioKm: Int) {
        if (_state.value.pendientes !is UiState.Success) _state.update { it.copy(pendientes = UiState.Loading) }
        viewModelScope.launch {
            repository.pendientes(origen, radioKm).fold(
                onSuccess = { l -> _state.update { it.copy(pendientes = if (l.isEmpty()) UiState.Empty else UiState.Success(l)) } },
                onFailure = { e -> _state.update { it.copy(pendientes = UiState.Error(e.asAppError().mensajeComunidad())) } },
            )
        }
    }

    fun cargarMisReportes() {
        if (_state.value.misReportes !is UiState.Success) _state.update { it.copy(misReportes = UiState.Loading) }
        viewModelScope.launch {
            repository.misReportes().fold(
                onSuccess = { l -> _state.update { it.copy(misReportes = if (l.isEmpty()) UiState.Empty else UiState.Success(l)) } },
                onFailure = { e -> _state.update { it.copy(misReportes = UiState.Error(e.asAppError().mensajeComunidad())) } },
            )
        }
    }

    /**
     * Confirma o rechaza un reporte. Al terminar (bien o mal) el reporte sale de la lista de pendientes
     * de este usuario, porque ya votó o porque ya no se puede votar, y se llama a [onListo].
     */
    fun votar(reporteId: Int, confirma: Boolean, precioObservado: Double?, onListo: () -> Unit) {
        if (_state.value.votando) return
        _state.update { it.copy(votando = true) }
        viewModelScope.launch {
            val r = repository.votar(reporteId, confirma, precioObservado)
            val aviso = r.fold(
                onSuccess = { mensajeVoto(it, confirma) },
                onFailure = { e -> e.asAppError().mensajeVoto() },
            )
            _state.update { s ->
                val pendientes = s.pendientes
                val sinEste = if (pendientes is UiState.Success) {
                    pendientes.data.filterNot { it.reporteId == reporteId }.let { if (it.isEmpty()) UiState.Empty else UiState.Success(it) }
                } else pendientes
                // Un error de red no saca el reporte: se puede volver a intentar.
                val quitar = r.isSuccess || r.exceptionOrNull()?.asAppError() !is AppError.SinConexion
                s.copy(votando = false, aviso = aviso, pendientes = if (quitar) sinEste else pendientes)
            }
            if (r.isSuccess || r.exceptionOrNull()?.asAppError() !is AppError.SinConexion) onListo()
        }
    }

    fun avisoMostrado() = _state.update { it.copy(aviso = null) }
}

private fun AppError.mensajeComunidad(): String = when (this) {
    AppError.SinConexion -> "Sin conexión. Revisa tu internet e inténtalo de nuevo."
    AppError.NoAutorizado -> "Tu sesión terminó. Inicia sesión de nuevo."
    is AppError.Servidor -> if (codigo == 429) "Hiciste muchas acciones seguidas. Espera un poco." else "El servidor tuvo un problema. Inténtalo en unos minutos."
    AppError.RespuestaInvalida -> "El servidor respondió algo inesperado."
    else -> "No se pudo completar la operación."
}

private fun AppError.mensajeReporte(): String = when (this) {
    AppError.Conflicto -> "Ya reportaste este producto en este comercio en las últimas 24 horas."
    is AppError.Validacion -> "El servidor no aceptó el reporte: revisa el producto, el comercio y el precio."
    else -> mensajeComunidad()
}

private fun AppError.mensajeVoto(): String = when (this) {
    AppError.SinPermiso -> NO_PUEDES_VERIFICAR_EL_PROPIO
    AppError.Conflicto -> "Este reporte ya se resolvió o ya lo votaste."
    AppError.NoEncontrado -> "Este reporte ya no existe."
    is AppError.Validacion -> "El servidor no aceptó el voto."
    else -> mensajeComunidad()
}
