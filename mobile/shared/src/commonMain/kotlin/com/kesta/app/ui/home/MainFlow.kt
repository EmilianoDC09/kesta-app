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
import com.kesta.app.data.alertas.EventosAvisos
import com.kesta.app.ui.alertas.AlertasViewModel
import com.kesta.app.ui.alertas.AvisosContent
import com.kesta.app.ui.alertas.CrearAlertaDialog
import com.kesta.app.ui.alertas.PestanaAvisos
import com.kesta.app.data.location.Location
import com.kesta.app.data.location.rememberLocationProvider
import com.kesta.app.data.location.rememberPermisoUbicacion
import com.kesta.app.data.push.rememberPermisoNotificaciones
import com.kesta.app.data.auth.Usuario
import com.kesta.app.data.canasta.CanastaResumen
import com.kesta.app.data.catalog.Presentacion
import com.kesta.app.data.catalog.Producto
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
import com.kesta.app.ui.comunidad.ComunidadContent
import com.kesta.app.ui.comunidad.ComunidadViewModel
import com.kesta.app.ui.comunidad.PestanaComunidad
import com.kesta.app.ui.comunidad.ReportarPrecioContent
import com.kesta.app.ui.comunidad.VerificarReporteContent
import com.kesta.app.ui.comunidad.aComercioUi
import com.kesta.app.ui.comunidad.aMiReporteUi
import com.kesta.app.ui.comunidad.aPendienteUi
import com.kesta.app.ui.comunidad.aProductoBusquedaUi
import com.kesta.app.ui.cuenta.CuentaContent
import com.kesta.app.ui.cuenta.CuentaViewModel
import com.kesta.app.ui.cuenta.aPerfilUi
import com.kesta.app.ui.mapa.ComercioMapaUi
import com.kesta.app.ui.mapa.MapaContent
import com.kesta.app.ui.mapa.aComercioMapaUi
import com.kesta.app.ui.mapa.comerciosDestacados
import com.kesta.app.ui.ofertas.datosDe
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
private enum class Destino {
    INICIO, MAYOR_AHORRO, COMPARACION, CANASTAS, CANASTA, RECOMENDACION, REPORTAR, COMUNIDAD, VERIFICAR, MAPA, CUENTA, AVISOS,
}

/** Aplica [f] a cada elemento de una lista en cualquier estado (carga, vacío, error se conservan). */
private fun <A, B> UiState<List<A>>.mapLista(f: (A) -> B): UiState<List<B>> = when (this) {
    is UiState.Success -> UiState.Success(data.map(f))
    is UiState.Error -> this
    UiState.Empty -> UiState.Empty
    UiState.Idle -> UiState.Idle
    UiState.Loading -> UiState.Loading
}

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
    // Comunidad: pantalla a la que vuelve "Reportar precio", pestaña elegida y reporte que se verifica.
    var regresoReporte by rememberSaveable { mutableStateOf(Destino.INICIO.name) }
    var pestanaComunidad by rememberSaveable { mutableStateOf(PestanaComunidad.POR_VERIFICAR.name) }
    var reporteId by rememberSaveable { mutableIntStateOf(-1) }
    var comercioNombre by rememberSaveable { mutableStateOf(FiltroComercio.TODOS.name) }
    // Avisos (campana): pantalla a la que vuelve y pestaña elegida. La comparación también recuerda de
    // dónde se abrió, porque ahora se llega desde "Mayor ahorro" o desde un aviso.
    var regresoAvisos by rememberSaveable { mutableStateOf(Destino.INICIO.name) }
    var pestanaAvisos by rememberSaveable { mutableStateOf(PestanaAvisos.AVISOS.name) }
    var regresoComparacion by rememberSaveable { mutableStateOf(Destino.MAYOR_AHORRO.name) }
    // Diálogo "Avisarme si baja" abierto en la comparación.
    var creandoAlerta by rememberSaveable { mutableStateOf(false) }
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

    // Permiso de notificaciones (Android 13+), para los avisos de bajada de precio. Solo con cuenta:
    // un invitado no tiene alertas. Se pide DESPUÉS del de ubicación: dos ventanas de permiso a la vez
    // hacen que Android descarte la segunda.
    val permisoAvisos = rememberPermisoNotificaciones()
    fun pedirPermisoAvisos() {
        if (usuario != null && !permisoAvisos.concedido() && !permisoAvisos.yaSePregunto()) permisoAvisos.solicitar()
    }

    // Permiso de ubicación.
    val permiso = rememberPermisoUbicacion { aceptado ->
        // Si lo niega se queda en el centro de Morelia.
        if (aceptado) locationVm.usarUbicacionActual()
        pedirPermisoAvisos()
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

    // ViewModel de la comunidad (reportar y verificar precios). Uno por cuenta, como el de canastas.
    val comunidadVm: ComunidadViewModel = viewModel(
        key = "comunidad-${usuario?.id ?: "invitado"}",
        factory = viewModelFactory {
            initializer { ComunidadViewModel(AppContainer.comunidadRepository, AppContainer.catalogRepository) }
        },
    )
    val comunidad by comunidadVm.state.collectAsStateWithLifecycle()

    // ViewModel de la cuenta (perfil, radio de búsqueda y contraseña). Uno por cuenta.
    val cuentaVm: CuentaViewModel = viewModel(
        key = "cuenta-${usuario?.id ?: "invitado"}",
        factory = viewModelFactory { initializer { CuentaViewModel(AppContainer.cuentaRepository) } },
    )
    val cuenta by cuentaVm.state.collectAsStateWithLifecycle()

    // ViewModel de los avisos de precio (campana y alertas). Uno por cuenta.
    val alertasVm: AlertasViewModel = viewModel(
        key = "alertas-${usuario?.id ?: "invitado"}",
        factory = viewModelFactory { initializer { AlertasViewModel(AppContainer.alertasRepository) } },
    )
    val alertas by alertasVm.state.collectAsStateWithLifecycle()
    // Avisos que llegan por push con la app abierta, y la notificación del sistema que el usuario tocó.
    val avisosLlegados by EventosAvisos.llegadas.collectAsStateWithLifecycle()
    val abrirAvisosPendiente by EventosAvisos.abrirAvisos.collectAsStateWithLifecycle()
    val sesionIniciada = usuario != null
    // Indicador y animación del carrito en la barra inferior (como invitado no hay canastas).
    val numeroCanastas = if (sesionIniciada) canasta.numeroCanastas ?: 0 else 0
    val pulsoCanasta = canasta.productosAgregados

    val search by searchVm.state.collectAsStateWithLifecycle()
    val ubicacion by locationVm.state.collectAsStateWithLifecycle()
    val listado by comparisonVm.listado.collectAsStateWithLifecycle()
    val comparacion by comparisonVm.state.collectAsStateWithLifecycle()

    // Cada búsqueda vuelve a pedir los precios aunque los productos sean los mismos: así un precio
    // que la comunidad acaba de verificar aparece sin reiniciar la app.
    fun nuevaBusqueda(texto: String) {
        comparisonVm.olvidarListado()
        searchVm.nuevaBusqueda(texto)
    }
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
        if (destino != Destino.COMPARACION) regresoComparacion = destino.name
        presentacionId = id
        creandoAlerta = false
        // Forzada: si la comunidad verificó un precio desde la última vez, debe aparecer ya.
        comparisonVm.cargar(id, ubicacion.ubicacion, ubicacion.radioKm, forzar = true)
        destino = Destino.COMPARACION
    }

    // Reportes por verificar cerca: se piden al entrar con sesión (para la tarjeta del Inicio) y cada
    // vez que cambia la ubicación. En "Comunidad" también se piden los reportes propios.
    LaunchedEffect(sesionIniciada, ubicacion.ubicacion, ubicacion.radioKm) {
        if (sesionIniciada) comunidadVm.cargarPendientes(ubicacion.ubicacion, ubicacion.radioKm)
    }
    LaunchedEffect(destino, sesionIniciada) {
        if (sesionIniciada && destino == Destino.COMUNIDAD) {
            comunidadVm.cargarPendientes(ubicacion.ubicacion, ubicacion.radioKm)
            comunidadVm.cargarMisReportes()
        }
    }
    // En "Reportar precio", la lista de comercios cercanos sigue a la ubicación. Usa su propio radio
    // corto (RADIO_REPORTE_KM), no el de la cuenta: se reporta lo que se tiene a la mano.
    LaunchedEffect(destino, ubicacion.ubicacion) {
        if (destino == Destino.REPORTAR) comunidadVm.cargarComercios(ubicacion.ubicacion)
    }

    // El perfil trae el radio de búsqueda guardado en la cuenta; en cuanto llega (o cambia en "Cuenta")
    // se aplica a la búsqueda, el mapa, las canastas y la comunidad. Como invitado se queda en 3 km.
    LaunchedEffect(sesionIniciada) {
        if (sesionIniciada) cuentaVm.cargarPerfil()
    }
    val radioCuenta = (cuenta.perfil as? UiState.Success)?.data?.radioBusquedaKm
    LaunchedEffect(radioCuenta) {
        if (radioCuenta != null) locationVm.cambiarRadio(radioCuenta)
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
            pedirPermisoAvisos()
        } else if (!permiso.yaSePregunto()) {
            permiso.solicitar() // el de notificaciones se pide al responder este
        } else {
            pedirPermisoAvisos()
        }
    }

    // Volver al Home deja la búsqueda en blanco, para que el Home muestre todos los productos.
    fun irAlInicio() {
        nuevaBusqueda("")
        destino = Destino.INICIO
    }

    // "Reportar precio" (botón + de la barra o desde una comparación, con el producto ya elegido).
    fun abrirReporte(producto: Producto? = null, presentacion: Presentacion? = null) {
        if (destino != Destino.REPORTAR) regresoReporte = destino.name
        comunidadVm.iniciarReporte(producto, presentacion, ubicacion.ubicacion)
        destino = Destino.REPORTAR
    }

    // "Ubicación": el mapa usa las comparaciones de la búsqueda; si estaba filtrada (texto o categoría),
    // se vuelve a buscar sin filtro para que el mapa considere todos los productos.
    fun abrirMapa() {
        if (search.consulta.isNotBlank() || search.categoriaId != null) nuevaBusqueda("")
        destino = Destino.MAPA
    }

    fun abrirCuenta() {
        destino = Destino.CUENTA
    }

    // La campana: abre los avisos y, con sesión, los marca como vistos.
    fun abrirAvisos(pestana: PestanaAvisos = PestanaAvisos.AVISOS) {
        // Desde la comparación se vuelve al Inicio: la comparación puede haberse abierto desde los avisos
        // y "atrás" quedaría dando vueltas entre las dos pantallas.
        if (destino != Destino.AVISOS) regresoAvisos = if (destino == Destino.COMPARACION) Destino.INICIO.name else destino.name
        pestanaAvisos = pestana.name
        destino = Destino.AVISOS
        if (sesionIniciada) alertasVm.abrir()
    }

    // Contador de la campana: al entrar con sesión, al volver al Inicio o a Mayor ahorro, y cada vez que
    // llega un aviso por push con la app abierta.
    val conCampana = destino == Destino.INICIO || destino == Destino.MAYOR_AHORRO
    LaunchedEffect(sesionIniciada, conCampana, avisosLlegados) {
        if (sesionIniciada && conCampana) alertasVm.cargarNoLeidos()
    }
    // Si la pantalla de avisos está abierta cuando llega uno, se recarga para que aparezca.
    LaunchedEffect(avisosLlegados) {
        if (sesionIniciada && destino == Destino.AVISOS && avisosLlegados > 0) alertasVm.abrir()
    }
    // El usuario tocó la notificación del sistema: se abre la campana (solo si hay sesión).
    LaunchedEffect(abrirAvisosPendiente, sesionIniciada) {
        if (abrirAvisosPendiente && sesionIniciada) {
            EventosAvisos.aperturaAtendida()
            abrirAvisos()
        }
    }

    fun abrirComunidad(pestana: PestanaComunidad) {
        pestanaComunidad = pestana.name
        destino = Destino.COMUNIDAD
    }

    // "Buscar productos" desde una canasta: abre la búsqueda con todo el catálogo.
    fun buscarProductos() {
        nuevaBusqueda("")
        destino = Destino.MAYOR_AHORRO
    }

    // Botón atrás de Android: Comparación -> Mayor ahorro -> Inicio; Recomendación -> Canasta ->
    // Mis canastas -> Inicio; Verificar -> Comunidad -> Inicio; Reportar -> pantalla de origen.
    // En el Inicio no se intercepta: el sistema cierra la app.
    ManejarAtras(enabled = destino != Destino.INICIO) {
        when (destino) {
            Destino.COMPARACION -> { destino = Destino.valueOf(regresoComparacion) }
            Destino.AVISOS -> { destino = Destino.valueOf(regresoAvisos) }
            Destino.MAYOR_AHORRO -> irAlInicio()
            Destino.RECOMENDACION -> { destino = Destino.CANASTA }
            Destino.CANASTA -> { destino = Destino.CANASTAS }
            Destino.CANASTAS -> irAlInicio()
            Destino.REPORTAR -> { destino = Destino.valueOf(regresoReporte) }
            Destino.VERIFICAR -> { destino = Destino.COMUNIDAD }
            Destino.COMUNIDAD -> irAlInicio()
            Destino.MAPA -> irAlInicio()
            Destino.CUENTA -> irAlInicio()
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
                nuevaBusqueda(texto)
                destino = Destino.MAYOR_AHORRO
            },
            onProductoClick = { nombre ->
                nuevaBusqueda(nombre)
                destino = Destino.MAYOR_AHORRO
            },
            onVerMayorAhorro = {
                nuevaBusqueda("")
                destino = Destino.MAYOR_AHORRO
            },
            onCanasta = { abrirCanastas() },
            canastas = numeroCanastas,
            pulsoCanasta = pulsoCanasta,
            onReportar = { abrirReporte() },
            onMapa = { abrirMapa() },
            onPerfil = { abrirCuenta() },
            onAlertas = { abrirAvisos() },
            noLeidos = if (sesionIniciada) alertas.noLeidos else 0,
            onComunidad = { abrirComunidad(PestanaComunidad.POR_VERIFICAR) },
            porVerificar = (comunidad.pendientes as? UiState.Success)?.data?.size ?: 0,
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
                onBuscar = { texto ->
                    comparisonVm.olvidarListado()
                    searchVm.buscar(texto)
                },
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
                onReportar = { abrirReporte() },
                onMapa = { abrirMapa() },
                onPerfil = { abrirCuenta() },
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
                onAlertas = { abrirAvisos() },
                noLeidos = if (sesionIniciada) alertas.noLeidos else 0,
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
                onVolver = { destino = Destino.valueOf(regresoComparacion) },
                onComoLlegar = { lat, lng -> comoLlegar(lat, lng) },
                onReintentar = comparisonVm::actualizar,
                onReportar = { abrirReporte(producto, presentacion) },
                // Como invitado no hay alertas: el botón no aparece.
                onAvisarme = if (sesionIniciada) ({ creandoAlerta = true }) else null,
            )
        }

        Destino.AVISOS -> AvisosContent(
            sesionIniciada = sesionIniciada,
            pestana = PestanaAvisos.valueOf(pestanaAvisos),
            avisos = alertas.avisos,
            alertas = alertas.alertas,
            onPestana = { pestanaAvisos = it.name },
            onAbrirAviso = { id -> abrirComparacion(id) },
            onAbrirAlerta = { id -> abrirComparacion(id) },
            onActiva = alertasVm::cambiarActiva,
            onEliminar = alertasVm::eliminar,
            onReintentar = alertasVm::abrir,
            onIniciarSesion = onLogout,
            onVolver = { destino = Destino.valueOf(regresoAvisos) },
        )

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
            onReportar = { abrirReporte() },
            onUbicacion = { abrirMapa() },
            onPerfil = { abrirCuenta() },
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

        Destino.REPORTAR -> ReportarPrecioContent(
            sesionIniciada = sesionIniciada,
            productoElegido = comunidad.producto?.let { p -> comunidad.presentacion?.let { "${p.nombre} · ${it.etiqueta}" } },
            busqueda = comunidad.busqueda,
            resultados = comunidad.productos.mapLista { it.aProductoBusquedaUi() },
            comercios = comunidad.comercios.mapLista { it.aComercioUi() },
            busquedaComercio = comunidad.busquedaComercio,
            comerciosEncontrados = comunidad.comerciosEncontrados.mapLista { it.aComercioUi() },
            comercioElegido = comunidad.comercioElegido?.aComercioUi(),
            precioTexto = comunidad.precioTexto,
            errorPrecio = comunidad.errorPrecio,
            enviando = comunidad.enviando,
            puedeEnviar = comunidad.puedeEnviar,
            faltante = comunidad.faltante,
            onBusquedaChange = comunidadVm::onBusquedaChange,
            onBuscar = comunidadVm::buscarProductos,
            onElegirPresentacion = comunidadVm::elegirPresentacion,
            onCambiarProducto = comunidadVm::cambiarProducto,
            onBusquedaComercioChange = comunidadVm::onBusquedaComercioChange,
            onBuscarComercio = comunidadVm::buscarComercios,
            onElegirComercio = comunidadVm::elegirComercio,
            onCambiarComercio = comunidadVm::cambiarComercio,
            onPrecioChange = comunidadVm::onPrecioChange,
            // Al enviarse, se muestra en "Mis reportes" como pendiente.
            onEnviar = { comunidadVm.enviar { abrirComunidad(PestanaComunidad.MIS_REPORTES) } },
            onReintentarComercios = { comunidadVm.cargarComercios(ubicacion.ubicacion) },
            onIniciarSesion = onLogout,
            onVolver = { destino = Destino.valueOf(regresoReporte) },
        )

        Destino.COMUNIDAD -> ComunidadContent(
            sesionIniciada = sesionIniciada,
            pestana = PestanaComunidad.valueOf(pestanaComunidad),
            pendientes = comunidad.pendientes.mapLista { it.aPendienteUi() },
            misReportes = comunidad.misReportes.mapLista { it.aMiReporteUi() },
            onPestana = { pestanaComunidad = it.name },
            onAbrirPendiente = { id ->
                reporteId = id
                destino = Destino.VERIFICAR
            },
            onReportar = { abrirReporte() },
            onReintentar = {
                comunidadVm.cargarPendientes(ubicacion.ubicacion, ubicacion.radioKm)
                comunidadVm.cargarMisReportes()
            },
            onIniciarSesion = onLogout,
            onVolver = ::irAlInicio,
        )

        Destino.VERIFICAR -> {
            val pendiente = (comunidad.pendientes as? UiState.Success)?.data?.firstOrNull { it.reporteId == reporteId }
            val id = reporteId
            VerificarReporteContent(
                reporte = pendiente?.aPendienteUi(),
                votando = comunidad.votando,
                onConfirmar = { comunidadVm.votar(id, confirma = true, precioObservado = null) { destino = Destino.COMUNIDAD } },
                onRechazar = { precio -> comunidadVm.votar(id, confirma = false, precioObservado = precio) { destino = Destino.COMUNIDAD } },
                onVolver = { destino = Destino.COMUNIDAD },
            )
        }

        Destino.MAPA -> {
            val resultados = search.resultados
            val estadoMapa: UiState<List<ComercioMapaUi>> = when {
                resultados is UiState.Error -> resultados
                listado is UiState.Error -> listado as UiState.Error
                resultados is UiState.Empty || listado is UiState.Empty -> UiState.Empty
                resultados is UiState.Success && listado is UiState.Success -> {
                    val datos = datosDe(resultados.data, (listado as UiState.Success).data)
                    val destacados = comerciosDestacados(datos).map { it.aComercioMapaUi() }
                    if (destacados.isEmpty()) UiState.Empty else UiState.Success(destacados)
                }
                else -> UiState.Loading
            }
            val productos = (resultados as? UiState.Success)?.data?.size
            MapaContent(
                centro = ubicacion.ubicacion,
                radioKm = ubicacion.radioKm,
                origen = if (ubicacion.origen == OrigenUbicacion.UBICACION_ACTUAL) "Mi ubicación actual" else "Centro de Morelia",
                estado = estadoMapa,
                basadoEn = productos?.let { if (it == 1) "según 1 producto" else "según $it productos" },
                onComoLlegar = { lat, lng -> comoLlegar(lat, lng) },
                onReintentar = {
                    if (search.resultados is UiState.Error) searchVm.reintentar() else comparisonVm.reintentarListado()
                },
                onInicio = ::irAlInicio,
                onReportar = { abrirReporte() },
                onCanasta = { abrirCanastas() },
                onPerfil = { abrirCuenta() },
                canastas = numeroCanastas,
                pulsoCanasta = pulsoCanasta,
            )
        }

        Destino.CUENTA -> CuentaContent(
            sesionIniciada = sesionIniciada,
            perfil = when (val p = cuenta.perfil) {
                is UiState.Success -> UiState.Success(p.data.aPerfilUi())
                is UiState.Error -> p
                UiState.Empty -> UiState.Empty
                UiState.Idle, UiState.Loading -> UiState.Loading
            },
            radioKm = ubicacion.radioKm,
            guardandoRadio = cuenta.guardandoRadio,
            cambiandoContrasena = cuenta.cambiandoContrasena,
            errorContrasenaActual = cuenta.errorContrasenaActual,
            cerrandoSesion = cerrandoSesion,
            onRadio = cuentaVm::cambiarRadio,
            onCambiarContrasena = { actual, nueva, alTerminar -> cuentaVm.cambiarContrasena(actual, nueva, alTerminar) },
            onLimpiarErrorContrasena = cuentaVm::limpiarErrorContrasena,
            onMisCanastas = { abrirCanastas() },
            onMisReportes = { abrirComunidad(PestanaComunidad.MIS_REPORTES) },
            onCerrarSesion = onLogout,
            onIniciarSesion = onLogout,
            onReintentar = cuentaVm::cargarPerfil,
            onInicio = ::irAlInicio,
            onUbicacion = { abrirMapa() },
            onReportar = { abrirReporte() },
            onCanasta = { abrirCanastas() },
            canastas = numeroCanastas,
            pulsoCanasta = pulsoCanasta,
        )
    }

    AvisoTemporal(
        mensaje = canasta.aviso ?: comunidad.aviso ?: alertas.aviso ?: cuenta.aviso,
        onOcultar = {
            when {
                canasta.aviso != null -> canastaVm.avisoMostrado()
                comunidad.aviso != null -> comunidadVm.avisoMostrado()
                alertas.aviso != null -> alertasVm.avisoMostrado()
                else -> cuentaVm.avisoMostrado()
            }
        },
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 110.dp),
    )

    if (creandoAlerta && destino == Destino.COMPARACION && presentacionId >= 0) {
        val encontrados = (search.resultados as? UiState.Success)?.data.orEmpty()
        val producto = encontrados.firstOrNull { p -> p.presentaciones.any { it.id == presentacionId } }
        val presentacion = producto?.presentaciones?.firstOrNull { it.id == presentacionId }
        // El precio vigente más bajo de la zona, para orientar el objetivo (los desactualizados no cuentan).
        val masBajo = (comparacion as? UiState.Success)?.data?.comercios
            ?.filterNot { it.desactualizado }?.minOfOrNull { it.precio }
        val id = presentacionId
        CrearAlertaDialog(
            producto = if (producto != null && presentacion != null) "${producto.nombre} · ${presentacion.etiqueta}" else "Este producto",
            precioMasBajo = masBajo,
            radioKm = ubicacion.radioKm,
            creando = alertas.creando,
            onCrear = { objetivo ->
                alertasVm.crear(id, objetivo, ubicacion.ubicacion, ubicacion.radioKm.toDouble()) { creandoAlerta = false }
            },
            onDismiss = { creandoAlerta = false },
        )
    }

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