package com.kesta.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kesta.app.core.ui.UiState
import com.kesta.app.data.location.Location
import com.kesta.app.data.location.rememberLocationProvider
import com.kesta.app.data.location.rememberPermisoUbicacion
import com.kesta.app.data.auth.Usuario
import com.kesta.app.data.canasta.CanastaResumen
import com.kesta.app.di.AppContainer
import com.kesta.app.ui.canasta.AgregarACanastaDialog
import com.kesta.app.ui.canasta.AvisoTemporal
import com.kesta.app.ui.canasta.CanastaDetalleContent
import com.kesta.app.ui.canasta.CanastaDetalleUi
import com.kesta.app.ui.canasta.CanastaResumenUi
import com.kesta.app.ui.canasta.CanastaViewModel
import com.kesta.app.ui.canasta.CanastasContent
import com.kesta.app.ui.canasta.RecomendacionContent
import com.kesta.app.ui.canasta.RecomendacionUi
import com.kesta.app.ui.canasta.aCanastaDetalleUi
import com.kesta.app.ui.canasta.aCanastaResumenUi
import com.kesta.app.ui.canasta.armarRecomendacion
import com.kesta.app.ui.components.ManejarAtras
import com.kesta.app.ui.comparison.ComparacionDetalleContent
import com.kesta.app.ui.comparison.ComparisonViewModel
import com.kesta.app.ui.comparison.DetalleComparacionUi
import com.kesta.app.ui.comparison.MayorAhorroContent
import com.kesta.app.ui.location.LocationViewModel
import com.kesta.app.ui.location.OrigenUbicacion
import com.kesta.app.ui.ofertas.FiltroComercio
import com.kesta.app.ui.ofertas.OrdenOfertas
import com.kesta.app.ui.ofertas.armarDetalle
import com.kesta.app.ui.ofertas.armarHome
import com.kesta.app.ui.ofertas.armarMayorAhorro
import com.kesta.app.ui.ofertas.urlDeRuta
import com.kesta.app.ui.search.SearchViewModel

/** Las pantallas entre las que se puede navegar. */
private enum class Destino { INICIO, MAYOR_AHORRO, COMPARACION, CANASTAS, CANASTA, RECOMENDACION }

/** La lista de canastas con los textos que dibuja la pantalla. */
private fun UiState<List<CanastaResumen>>.aUi(): UiState<List<CanastaResumenUi>> = when (this) {
    is UiState.Success -> UiState.Success(data.map { it.aCanastaResumenUi() })
    is UiState.Error -> this
    UiState.Empty -> UiState.Empty
    UiState.Idle, UiState.Loading -> UiState.Loading
}

/**
 * Guarda la pantalla actual como texto ("INICIO" o "MAYOR_AHORRO") para que, al girar el teléfono,
 * la app siga en la misma pantalla en lugar de volver al Home.
 */
private val DestinoSaver = Saver<Destino, String>(save = { it.name }, restore = { Destino.valueOf(it) })

/** Texto de la primera opción del filtro de categorías (significa "sin filtro"). */
private const val TODAS_LAS_CATEGORIAS = "Todas"

/**
 * Es el "director de orquesta" de las pantallas. No dibuja nada por sí mismo:
 * conecta las pantallas con sus ViewModels y decide cuál mostrar.
 *
 * - SearchViewModel: lo que se busca y el filtro de categoría.
 * - ComparisonViewModel: la comparación de precios formal vs. informal de los productos encontrados.
 * - LocationViewModel: desde dónde se busca y a qué distancia.
 */
@Composable
fun MainFlow(usuario: Usuario?, cerrandoSesion: Boolean, onLogout: () -> Unit) {
    // Pantalla que se está viendo.
    var destino by rememberSaveable(stateSaver = DestinoSaver) { mutableStateOf(Destino.INICIO) }
    // Presentación que se está comparando en la pantalla de comparación (-1 = ninguna).
    var presentacionId by rememberSaveable { mutableIntStateOf(-1) }
    // Canasta abierta en el detalle y la recomendación (-1 = ninguna).
    var canastaId by rememberSaveable { mutableIntStateOf(-1) }
    // Presentación que se está agregando a una canasta desde la búsqueda (-1 = diálogo cerrado).
    var agregandoId by rememberSaveable { mutableIntStateOf(-1) }
    var comercioNombre by rememberSaveable { mutableStateOf(FiltroComercio.TODOS.name) }
    var ordenNombre by rememberSaveable { mutableStateOf(OrdenOfertas.MAYOR_AHORRO.name) }
    val comercio = FiltroComercio.valueOf(comercioNombre)
    val orden = OrdenOfertas.valueOf(ordenNombre)

    // ViewModel de la búsqueda
    val searchVm: SearchViewModel = viewModel(
        factory = viewModelFactory { initializer { SearchViewModel(AppContainer.catalogRepository) } },
    )
    // El GPS y el permiso dependen del teléfono, por eso vienen de cada plataforma (Android / iOS).
    val locationProvider = rememberLocationProvider()
    // ViewModel de la ubicación
    val locationVm: LocationViewModel = viewModel(
        factory = viewModelFactory { initializer { LocationViewModel(locationProvider) } },
    )

    // Permiso de ubicación.
    val permiso = rememberPermisoUbicacion { aceptado ->
        // Si lo niega se queda en el centro de Morelia.
        if (aceptado) locationVm.usarUbicacionActual()
    }

    // ViewModel de la comparación de precios formal vs informal.
    val comparisonVm: ComparisonViewModel = viewModel(
        factory = viewModelFactory { initializer { ComparisonViewModel(AppContainer.priceRepository) } },
    )

    // ViewModel de las canastas. Una instancia por cuenta: al cambiar de usuario no quedan datos del anterior.
    val canastaVm: CanastaViewModel = viewModel(
        key = "canastas-${usuario?.id ?: "invitado"}",
        factory = viewModelFactory { initializer { CanastaViewModel(AppContainer.canastaRepository) } },
    )
    val canasta by canastaVm.state.collectAsStateWithLifecycle()
    val sesionIniciada = usuario != null
    // Indicador y animación del carrito en la barra inferior (como invitado no hay canastas).
    val numeroCanastas = if (sesionIniciada) canasta.numeroCanastas ?: 0 else 0
    val pulsoCanasta = canasta.productosAgregados

    val search by searchVm.state.collectAsStateWithLifecycle()
    val ubicacion by locationVm.state.collectAsStateWithLifecycle()
    val listado by comparisonVm.listado.collectAsStateWithLifecycle()
    val comparacion by comparisonVm.state.collectAsStateWithLifecycle()
    val home = armarHome(search.resultados, listado)
    val uriHandler = LocalUriHandler.current

    // Cada vez que cambian los productos encontrados (o la ubicación o el radio), se piden sus precios.
    // Si ya se pidió exactamente lo mismo, el ViewModel no lo repite.
    val productos = (search.resultados as? UiState.Success)?.data
    LaunchedEffect(productos, ubicacion.ubicacion, ubicacion.radioKm) {
        if (productos != null) {
            // Un producto puede tener varias presentaciones (1 kg, 500 g...), se compara cada una.
            val ids = productos.flatMap { p -> p.presentaciones.map { it.id } }
            comparisonVm.cargarListado(ids, ubicacion.ubicacion, ubicacion.radioKm)
        }
    }

    // En la pantalla de comparación, se pide la comparación de la presentación elegida; si cambia la
    // ubicación o el radio, se vuelve a pedir. Si ya se pidió exactamente lo mismo, no se repite.
    LaunchedEffect(destino, presentacionId, ubicacion.ubicacion, ubicacion.radioKm) {
        if (destino == Destino.COMPARACION && presentacionId >= 0) {
            comparisonVm.cargar(presentacionId, ubicacion.ubicacion, ubicacion.radioKm)
        }
    }

    // "Cómo llegar": ruta desde donde está el usuario hasta el comercio. Android la abre en la app de
    // mapas si hay una instalada y, si no, en el navegador.
    fun comoLlegar(lat: Double, lng: Double) {
        runCatching { uriHandler.openUri(urlDeRuta(ubicacion.ubicacion, Location(lat, lng))) }
    }

    // Abre la comparación de una presentación. Se pide aquí mismo (no solo en el LaunchedEffect) para
    // que la pantalla nunca muestre, ni un instante, la comparación de otra presentación.
    fun abrirComparacion(id: Int) {
        presentacionId = id
        comparisonVm.cargar(id, ubicacion.ubicacion, ubicacion.radioKm)
        destino = Destino.COMPARACION
    }

    // Al entrar con sesión se cargan las canastas para que el carrito muestre cuántas hay desde el inicio.
    LaunchedEffect(sesionIniciada) {
        if (sesionIniciada) canastaVm.cargarLista()
    }

    // Canastas: la lista se recarga cada vez que se entra (el número de productos pudo cambiar) y la
    // canasta abierta se pide al entrar a su detalle o a su recomendación.
    LaunchedEffect(destino, canastaId, sesionIniciada) {
        if (sesionIniciada) {
            if (destino == Destino.CANASTAS) canastaVm.cargarLista()
            val enCanasta = destino == Destino.CANASTA || destino == Destino.RECOMENDACION
            if (enCanasta && canastaId >= 0) canastaVm.abrir(canastaId)
        }
    }
    // La recomendación se pide al entrar y cada vez que cambia la ubicación o el radio. Si la canasta
    // no cambió desde la última vez, el ViewModel no la repite.
    LaunchedEffect(destino, canastaId, ubicacion.ubicacion, ubicacion.radioKm) {
        if (destino == Destino.RECOMENDACION && canastaId >= 0) {
            canastaVm.recomendar(ubicacion.ubicacion, ubicacion.radioKm)
        }
    }

    fun abrirCanastas() {
        destino = Destino.CANASTAS
    }

    fun abrirCanasta(id: Int) {
        canastaId = id
        canastaVm.abrir(id)
        destino = Destino.CANASTA
    }

    // "Agregar a canasta" desde la búsqueda: abre el diálogo y trae las canastas para elegir una.
    fun agregarACanasta(presentacion: Int) {
        agregandoId = presentacion
        if (sesionIniciada) canastaVm.cargarLista()
    }

    // Al abrir la app, con permiso ya concedido se usa la ubicación del teléfono; si nunca se
    // ha pedido (primera vez tras instalar), se muestra la ventana de permiso.
    LaunchedEffect(Unit) {
        if (permiso.concedido()) {
            locationVm.arrancarConUbicacionActual()
        } else if (!permiso.yaSePregunto()) {
            permiso.solicitar()
        }
    }

    // Volver al Home deja la búsqueda en blanco, para que el Home muestre todos los productos.
    fun irAlInicio() {
        searchVm.nuevaBusqueda("")
        destino = Destino.INICIO
    }

    // "Buscar productos" desde una canasta: abre la búsqueda con todo el catálogo.
    fun buscarProductos() {
        searchVm.nuevaBusqueda("")
        destino = Destino.MAYOR_AHORRO
    }

    // Botón atrás de Android: Comparación -> Mayor ahorro -> Inicio y Recomendación -> Canasta ->
    // Mis canastas -> Inicio. En el Inicio no se intercepta: el sistema cierra la app.
    ManejarAtras(enabled = destino != Destino.INICIO) {
        when (destino) {
            Destino.COMPARACION -> { destino = Destino.MAYOR_AHORRO }
            Destino.MAYOR_AHORRO -> irAlInicio()
            Destino.RECOMENDACION -> { destino = Destino.CANASTA }
            Destino.CANASTA -> { destino = Destino.CANASTAS }
            Destino.CANASTAS -> irAlInicio()
            Destino.INICIO -> Unit
        }
    }

    // Muestra la pantalla que corresponda según [destino], con el aviso breve y el diálogo encima.
    Box(Modifier.fillMaxSize()) {
    when (destino) {
        Destino.INICIO -> HomeContent(
            usuario = usuario,
            cerrandoSesion = cerrandoSesion,
            onLogout = onLogout,
            ubicacion = when {
                ubicacion.buscando -> "Buscando…"
                ubicacion.origen == OrigenUbicacion.UBICACION_ACTUAL -> ubicacion.direccion?.titulo ?: "Mi ubicación actual"
                else -> "Centro de Morelia"
            },
            usandoUbicacionActual = ubicacion.origen == OrigenUbicacion.UBICACION_ACTUAL,
            direccionActual = ubicacion.direccion?.titulo ?: "Mi ubicación actual",
            detalleDireccionActual = ubicacion.direccion?.detalle ?: "Usar el GPS del teléfono",
            onElegirUbicacion = { usarActual ->
                when {
                    !usarActual -> locationVm.usarCentroDeMorelia()
                    permiso.concedido() -> locationVm.usarUbicacionActual()
                    else -> permiso.solicitar() // al aceptar, el resultado activa la ubicación actual
                }
            },
            ofertas = home.ofertas,
            frecuentes = home.frecuentes,
            mensajeEstado = home.mensaje,
            onReintentar = if (home.hayError) {
                { if (search.resultados is UiState.Error) searchVm.reintentar() else comparisonVm.reintentarListado() }
            } else null,
            // El buscador del Home abre "Mayor ahorro" con lo que se escribió.
            onBuscar = { texto ->
                searchVm.nuevaBusqueda(texto)
                destino = Destino.MAYOR_AHORRO
            },
            onProductoClick = { nombre ->
                searchVm.nuevaBusqueda(nombre)
                destino = Destino.MAYOR_AHORRO
            },
            onVerMayorAhorro = {
                searchVm.nuevaBusqueda("")
                destino = Destino.MAYOR_AHORRO
            },
            onCanasta = { abrirCanastas() },
            canastas = numeroCanastas,
            pulsoCanasta = pulsoCanasta,
        )

        Destino.MAYOR_AHORRO -> {
            val pantalla = armarMayorAhorro(search.resultados, listado, comercio, orden)
            MayorAhorroContent(
                usuario = usuario,
                cerrandoSesion = cerrandoSesion,
                onLogout = onLogout,
                estado = pantalla.estado,
                sinComparacion = pantalla.sinComparacion,
                sinPrecios = pantalla.sinPrecios,
                categorias = listOf(TODAS_LAS_CATEGORIAS) + search.categorias.map { it.nombre },
                categoriaElegida = search.categorias.firstOrNull { it.id == search.categoriaId }?.nombre ?: "Categorías",
                comercioElegido = if (comercio == FiltroComercio.TODOS) "Comercio" else comercio.etiqueta,
                ordenElegido = orden.etiqueta,
                consultaAplicada = search.consulta,
                onBuscar = searchVm::buscar,
                // "Cómo llegar" del comercio más barato de cada canal.
                onUbicacion = { precio ->
                    val lat = precio.lat
                    val lng = precio.lng
                    if (lat != null && lng != null) comoLlegar(lat, lng)
                },
                onVerDetalle = { id -> abrirComparacion(id) },
                onAgregarACanasta = { id -> agregarACanasta(id) },
                onCanasta = { abrirCanastas() },
                canastas = numeroCanastas,
                pulsoCanasta = pulsoCanasta,
                onCategoria = { nombre ->
                    searchVm.elegirCategoria(search.categorias.firstOrNull { it.nombre == nombre }?.id)
                },
                onComercio = { etiqueta -> comercioNombre = FiltroComercio.entries.first { it.etiqueta == etiqueta }.name },
                onOrden = { etiqueta -> ordenNombre = OrdenOfertas.entries.first { it.etiqueta == etiqueta }.name },
                onReintentar = {
                    if (search.resultados is UiState.Error) searchVm.reintentar() else comparisonVm.reintentarListado()
                },
                onVolver = ::irAlInicio,
                onInicio = ::irAlInicio,
            )
        }

        Destino.COMPARACION -> {
            // El título sale de los resultados de la búsqueda; si ya no está ahí, se usa uno genérico.
            val encontrados = (search.resultados as? UiState.Success)?.data.orEmpty()
            val producto = encontrados.firstOrNull { p -> p.presentaciones.any { it.id == presentacionId } }
            val presentacion = producto?.presentaciones?.firstOrNull { it.id == presentacionId }
            val estadoDetalle: UiState<DetalleComparacionUi> = when (val c = comparacion) {
                is UiState.Success -> UiState.Success(armarDetalle(producto, presentacion, c.data))
                UiState.Idle, UiState.Loading -> UiState.Loading
                UiState.Empty -> UiState.Empty
                is UiState.Error -> c
            }
            ComparacionDetalleContent(
                estado = estadoDetalle,
                titulo = producto?.nombre ?: "Comparación de precios",
                subtitulo = presentacion?.etiqueta ?: "",
                onVolver = { destino = Destino.MAYOR_AHORRO },
                onComoLlegar = { lat, lng -> comoLlegar(lat, lng) },
                onReintentar = comparisonVm::actualizar,
            )
        }

        Destino.CANASTAS -> CanastasContent(
            sesionIniciada = sesionIniciada,
            estado = canasta.lista.aUi(),
            ocupado = canasta.ocupado,
            onCrear = { nombre -> canastaVm.crear(nombre) },
            onAbrir = { id -> abrirCanasta(id) },
            onIniciarSesion = onLogout,
            onReintentar = canastaVm::cargarLista,
            onInicio = ::irAlInicio,
            canastas = numeroCanastas,
            pulsoCanasta = pulsoCanasta,
        )

        Destino.CANASTA -> {
            val estadoCanasta: UiState<CanastaDetalleUi> = when (val d = canasta.detalle) {
                is UiState.Success ->
                    if (canasta.canastaId == canastaId) UiState.Success(d.data.aCanastaDetalleUi()) else UiState.Loading
                is UiState.Error -> d
                else -> UiState.Loading
            }
            val nombreEnLista = (canasta.lista as? UiState.Success)?.data?.firstOrNull { it.id == canastaId }?.nombre
            CanastaDetalleContent(
                estado = estadoCanasta,
                titulo = nombreEnLista ?: "Canasta",
                onVolver = { destino = Destino.CANASTAS },
                onEliminar = {
                    canastaVm.eliminar(canastaId)
                    destino = Destino.CANASTAS
                },
                onCantidad = canastaVm::cambiarCantidad,
                onQuitar = canastaVm::quitar,
                onRecomendar = { destino = Destino.RECOMENDACION },
                onBuscarProductos = ::buscarProductos,
                onReintentar = canastaVm::recargarDetalle,
            )
        }

        Destino.RECOMENDACION -> {
            val detalle = (canasta.detalle as? UiState.Success)?.data?.takeIf { canasta.canastaId == canastaId }
            val estadoRecomendacion: UiState<RecomendacionUi> = when (val r = canasta.recomendacion) {
                is UiState.Success ->
                    if (detalle != null) UiState.Success(armarRecomendacion(r.data, detalle)) else UiState.Loading
                is UiState.Error -> r
                UiState.Empty -> UiState.Empty
                else -> UiState.Loading
            }
            RecomendacionContent(
                estado = estadoRecomendacion,
                titulo = detalle?.nombre ?: "",
                onVolver = { destino = Destino.CANASTA },
                onReintentar = canastaVm::reintentarRecomendacion,
            )
        }
    }

    AvisoTemporal(
        mensaje = canasta.aviso,
        onOcultar = canastaVm::avisoMostrado,
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp),
    )

    if (agregandoId >= 0) {
        val encontrados = (search.resultados as? UiState.Success)?.data.orEmpty()
        val producto = encontrados.firstOrNull { p -> p.presentaciones.any { it.id == agregandoId } }
        val presentacion = producto?.presentaciones?.firstOrNull { it.id == agregandoId }
        val id = agregandoId
        AgregarACanastaDialog(
            producto = if (producto != null && presentacion != null) "${producto.nombre} · ${presentacion.etiqueta}" else "Producto",
            sesionIniciada = sesionIniciada,
            canastas = canasta.lista.aUi(),
            ocupado = canasta.ocupado,
            onElegir = { c ->
                canastaVm.agregar(c.id, c.nombre, id)
                agregandoId = -1
            },
            onCrear = { nombre ->
                canastaVm.crear(nombre, presentacionId = id)
                agregandoId = -1
            },
            onIniciarSesion = {
                agregandoId = -1
                onLogout()
            },
            onReintentar = canastaVm::cargarLista,
            onDismiss = { agregandoId = -1 },
        )
    }
    }
}