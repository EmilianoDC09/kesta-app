package com.kesta.app.ui.ofertas

import com.kesta.app.core.ui.UiState
import com.kesta.app.data.catalog.Presentacion
import com.kesta.app.data.catalog.Producto
import com.kesta.app.data.comparison.Canal
import com.kesta.app.data.comparison.Comparacion
import com.kesta.app.data.comparison.PrecioEnComercio
import com.kesta.app.data.comparison.ResumenCanal
import com.kesta.app.ui.comparison.CanalOfertaUi
import com.kesta.app.ui.comparison.ComercioUi
import com.kesta.app.ui.comparison.DetalleComparacionUi
import com.kesta.app.ui.comparison.OfertaAhorroUi
import com.kesta.app.ui.comparison.PrecioOfertaUi
import com.kesta.app.ui.comparison.ResumenCanalUi
import com.kesta.app.ui.comparison.SinComparacionUi
import com.kesta.app.ui.comparison.SinPreciosUi
import com.kesta.app.ui.home.OfertaUi
import com.kesta.app.ui.home.ProductoFrecuenteUi

/*
 * Convierte lo que responde el servidor (productos y sus precios) en lo que se muestra.
 *
 * Regla del contrato: el ahorro es la diferencia entre los precios MEDIANOS de los dos canales,
 * y el canal más barato es el de la mediana más baja. Todo sale de [Comparacion], que calcula
 * mínimo, mediana y máximo con la misma lista de comercios que ve el usuario.
 */

/** Una presentación con los precios que se encontraron cerca del usuario. */
data class DatosPrecio(
    val producto: Producto,
    val presentacion: Presentacion,
    val comparacion: Comparacion,
)

/** Una presentación con precios en los dos canales: se puede calcular el ahorro. */
data class Oferta(
    val producto: Producto,
    val presentacion: Presentacion,
    val comparacion: Comparacion,
) {
    init {
        require(comparacion.formal != null && comparacion.informal != null) { "Una oferta necesita los dos canales" }
    }

    val formal: ResumenCanal get() = comparacion.formal!!
    val informal: ResumenCanal get() = comparacion.informal!!

    /** Canal con la mediana más baja; null si las medianas empatan. */
    val canalMasBarato: Canal? get() = comparacion.canalMasBarato

    /** Diferencia entre las medianas, en pesos (0 si empatan). */
    val ahorroPesos: Double get() = comparacion.ahorroPesos ?: 0.0

    /** La misma diferencia como porcentaje de la mediana más cara. */
    val ahorroPorcentaje: Double get() = comparacion.ahorroPorcentaje ?: 0.0

    /** Mediana del canal más barato (la de cualquiera si empatan). */
    val medianaMasBaja: Double get() = minOf(formal.mediana, informal.mediana)

    /**
     * Comercio más barato de [canal]. La lista viene ordenada por cercanía y minBy se queda con el
     * primero, así que si dos comercios tienen el mismo precio gana el más cercano.
     */
    fun mejorComercio(canal: Canal): PrecioEnComercio =
        comparacion.comercios.filter { it.canal == canal }.minBy { it.precio }
}

/** Las presentaciones con precios en supermercado Y en tianguis, de mayor a menor ahorro. */
fun construirOfertas(datos: List<DatosPrecio>): List<Oferta> =
    datos
        .filter { it.comparacion.formal != null && it.comparacion.informal != null }
        .map { Oferta(it.producto, it.presentacion, it.comparacion) }
        .sortedByDescending { it.ahorroPorcentaje }

/** Una presentación con precios en un solo canal de la zona: no se puede calcular un ahorro. */
data class SinComparacion(
    val producto: Producto,
    val presentacion: Presentacion,
    /** El precio más bajo del único canal que sí tiene precios. */
    val precio: PrecioEnComercio,
    /** El canal que no tiene precios en la zona. */
    val falta: Canal,
)

/** Las presentaciones que tienen precios en un solo canal (la app avisa que falta el otro). */
fun construirSinComparacion(datos: List<DatosPrecio>): List<SinComparacion> =
    datos.mapNotNull { d ->
        val falta = d.comparacion.canalSinPrecios ?: return@mapNotNull null
        val unico = d.comparacion.comercios.filter { it.canal != falta }.minByOrNull { it.precio }
            ?: return@mapNotNull null
        SinComparacion(d.producto, d.presentacion, unico, falta)
    }

/** Las presentaciones que la búsqueda encontró pero que no tienen ningún precio en la zona. */
fun construirSinPrecios(datos: List<DatosPrecio>): List<DatosPrecio> =
    datos.filter { it.comparacion.comercios.isEmpty() }

/** Qué canal ve el filtro "Comercio" de Mayor ahorro. */
enum class FiltroComercio(val etiqueta: String, val canal: Canal?) {
    TODOS("Todos", null),
    SUPERMERCADO("Supermercado", Canal.FORMAL),
    TIANGUIS("Tianguis", Canal.INFORMAL),
}

enum class OrdenOfertas(val etiqueta: String) {
    MAYOR_AHORRO("Mayor ahorro"),
    MENOR_PRECIO("Menor precio"),
    MAS_CERCANO("Más cercano"),
}

/**
 * Aplica "Comercio" y "Ordenar por". La búsqueda y la categoría ya las resolvió el servidor.
 * "Comercio" deja las ofertas en las que ese canal es el más barato (y las que empatan).
 * "Menor precio" ordena por la mediana más baja; "Más cercano", por el comercio más cercano.
 */
fun filtrarOfertas(
    ofertas: List<Oferta>,
    comercio: FiltroComercio,
    orden: OrdenOfertas,
): List<Oferta> {
    val filtradas = ofertas.filter { o ->
        comercio.canal == null || o.canalMasBarato == null || o.canalMasBarato == comercio.canal
    }
    return when (orden) {
        OrdenOfertas.MAYOR_AHORRO -> filtradas.sortedByDescending { it.ahorroPorcentaje }
        OrdenOfertas.MENOR_PRECIO -> filtradas.sortedBy { it.medianaMasBaja }
        OrdenOfertas.MAS_CERCANO -> filtradas.sortedBy { it.comparacion.comercios.firstOrNull()?.distanciaKm ?: Double.MAX_VALUE }
    }
}

// ---------------------------------------------------------------------------
// De los datos a lo que dibujan las pantallas (textos ya con formato)
// ---------------------------------------------------------------------------

/**
 * Emoji de cada producto, por palabra clave. Cubre los productos de la canasta de Profeco
 * (backend/src/etl/mapeo-canasta.json) y algunos comunes más; el aceite usa el ícono por defecto.
 *
 * Cada clave debe aparecer al inicio de una palabra del nombre ("atun" coincide con "Atún enlatado").
 * Las claves que terminan en espacio exigen la palabra completa: "sal " coincide con "Sal molida"
 * pero no con "Jitomate saladette", y "res " no coincide con "Resistol".
 *
 * El ORDEN importa: gana la primera clave que coincide. Por eso las más específicas van antes que
 * las generales ("leche evaporada" antes que "leche", "puré" antes que "tomate", "galletas saladas"
 * antes que "sal ").
 */
private val ICONOS: List<Pair<String, String>> = listOf(
    // Lácteos
    "leche evaporada" to "🥫",
    "leche condensada" to "🥫",
    "leche" to "🥛",
    "yogur" to "🥛",
    "queso" to "🧀",
    "mantequilla" to "🧈",
    "huevo" to "🥚",
    // Carnes y pescados
    "pollo" to "🍗",
    "res " to "🥩",
    "cerdo" to "🥓",
    "atun" to "🐟",
    "sardina" to "🥫",
    // Granos y harinas
    "arroz" to "🍚",
    "avena" to "🥣",
    "frijol" to "🫘",
    "lenteja" to "🫘",
    "garbanzo" to "🫘",
    "harina de maiz" to "🌽",
    "harina" to "🌾",
    "pasta" to "🍝",
    "sopa" to "🍝",
    "espagueti" to "🍝",
    "fideo" to "🍝",
    // Tortillas, pan y galletas
    "tostada" to "🌮",
    "tortilla" to "🫓",
    "pan de caja" to "🍞",
    "pan de molde" to "🍞",
    "bolillo" to "🥖",
    "pan " to "🍞",
    "galletas saladas" to "🍘",
    "galleta" to "🍪",
    // Abarrotes. El aceite no tiene clave a propósito: Unicode no tiene un emoji de aceite de cocina
    // (🫒 es aceituna, 🛢️ barril de petróleo, 🧴 crema), así que usa el ícono por defecto.
    "cafe" to "☕",
    "azucar" to "🍬",
    "mayonesa" to "🫙",
    "salsa" to "🫙",
    "pure" to "🥫",
    "chile" to "🌶️",
    "sal " to "🧂",
    // Frutas y verduras
    "jitomate" to "🍅",
    "tomate" to "🍅",
    "papaya" to "🥭",
    "papa " to "🥔",
    "zanahoria" to "🥕",
    "cebolla" to "🧅",
    "aguacate" to "🥑",
    "limon" to "🍋",
    "naranja" to "🍊",
    "manzana" to "🍎",
    "platano" to "🍌",
    "banano" to "🍌",
    // Higiene y limpieza
    "jabon" to "🧼",
    "papel" to "🧻",
    "detergente" to "🧺",
    // Bebidas
    "refresco" to "🥤",
    "agua" to "💧",
)

/** Minúsculas y sin acentos, para que "Atún" y "atun" sean lo mismo. */
private fun normalizar(texto: String): String = texto.lowercase()
    .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u')
    .replace('ü', 'u')

/** Emoji del producto según su nombre; 🛒 si no se reconoce. */
fun iconoDe(nombre: String): String {
    // Espacios al inicio y al final para que " clave" marque inicio de palabra y "clave " su final.
    val texto = " " + normalizar(nombre).replace(Regex("[^a-z0-9ñ]+"), " ") + " "
    return ICONOS.firstOrNull { (clave, _) -> " $clave" in texto }?.second ?: "🛒"
}

private fun Presentacion.etiqueta(): String = etiquetaPresentacion(marca, cantidad, unidad)

/** 1 -> "1 comercio"; 3 -> "3 comercios". */
private fun Int.comoComercios(): String = if (this == 1) "1 comercio" else "$this comercios"

/** "tianguis", "supermercado": para usar el canal dentro de una frase. */
private val Canal.enFrase: String get() = etiqueta.lowercase()

private fun Canal.otro(): Canal = if (this == Canal.FORMAL) Canal.INFORMAL else Canal.FORMAL

private fun PrecioEnComercio.detalle(): String =
    listOfNotNull(distanciaKm?.comoKm(), "${fuente.etiqueta}, ${fechaCorta(fechaCaptura)}").joinToString(" · ")

private fun PrecioEnComercio.aPrecioOfertaUi(unidad: String) = PrecioOfertaUi(
    canal = canal.etiqueta,
    informal = canal == Canal.INFORMAL,
    comercio = comercio,
    detalle = detalle(),
    verificado = verificado,
    precio = precio.comoPesos(),
    unidad = "/$unidad",
    lat = ubicacion.lat,
    lng = ubicacion.lng,
)

private fun Oferta.aCanalOfertaUi(resumen: ResumenCanal): CanalOfertaUi {
    val barato = canalMasBarato
    return CanalOfertaUi(
        canal = resumen.canal.etiqueta,
        informal = resumen.canal == Canal.INFORMAL,
        mediana = resumen.mediana.comoPesos(),
        unidad = "/${presentacion.unidad}",
        rango = "Mín ${resumen.minimo.comoPesos()} · Máx ${resumen.maximo.comoPesos()} · ${resumen.cantidadComercios.comoComercios()}",
        masBarato = barato == resumen.canal,
        tachado = barato != null && barato != resumen.canal,
        mejorComercio = mejorComercio(resumen.canal).aPrecioOfertaUi(presentacion.unidad),
    )
}

fun Oferta.aOfertaAhorroUi(): OfertaAhorroUi {
    val barato = canalMasBarato
    val primero = if (barato == Canal.INFORMAL) informal else formal
    val segundo = if (barato == Canal.INFORMAL) formal else informal
    return OfertaAhorroUi(
        presentacionId = presentacion.id,
        producto = producto.nombre,
        icono = iconoDe(producto.nombre),
        presentacion = presentacion.etiqueta(),
        ahorroPorcentaje = if (barato == null) "Mismo precio" else "Ahorro ${ahorroPorcentaje.comoPorcentaje()}",
        ahorroPesos = if (barato == null) "" else "${ahorroPesos.comoPesos()} MXN",
        canales = listOf(aCanalOfertaUi(primero), aCanalOfertaUi(segundo)),
    )
}

/**
 * La versión corta de la oferta para las tarjetas del Home: mediana del canal más barato frente a
 * la del otro. Null si las medianas empatan (no hay ahorro que mostrar).
 */
fun Oferta.aOfertaUi(): OfertaUi? {
    val barato = canalMasBarato ?: return null
    val (deBarato, deOtro) = if (barato == Canal.FORMAL) formal to informal else informal to formal
    return OfertaUi(
        nombre = producto.nombre,
        precio = deBarato.mediana.comoPesos(),
        precioAnterior = deOtro.mediana.comoPesos(),
        ahorro = "Ahorro ${ahorroPorcentaje.comoPorcentaje()}",
        comercio = "Precio mediano en ${barato.enFrase}",
        icono = iconoDe(producto.nombre),
    )
}

/** Un producto para "Productos frecuentes": su precio más bajo. Null si no tiene precios. */
fun DatosPrecio.aProductoFrecuenteUi(): ProductoFrecuenteUi? {
    val precio = comparacion.comercios.minOfOrNull { it.precio } ?: return null
    return ProductoFrecuenteUi(
        nombre = producto.nombre,
        precio = precio.comoPesos(),
        icono = iconoDe(producto.nombre),
    )
}

/** Aviso cuando falta un canal: el contrato pide decirlo en lugar de mostrar un ahorro. */
fun avisoCanalFaltante(falta: Canal): String =
    "Todavía no hay precios de ${falta.enFrase} en tu zona, así que no podemos calcular el ahorro."

const val AVISO_SIN_PRECIOS = "No hay precios de este producto en tu zona."

fun SinComparacion.aSinComparacionUi() = SinComparacionUi(
    presentacionId = presentacion.id,
    producto = producto.nombre,
    icono = iconoDe(producto.nombre),
    presentacion = presentacion.etiqueta(),
    aviso = avisoCanalFaltante(falta),
    precio = precio.aPrecioOfertaUi(presentacion.unidad),
)

fun DatosPrecio.aSinPreciosUi() = SinPreciosUi(
    presentacionId = presentacion.id,
    producto = producto.nombre,
    icono = iconoDe(producto.nombre),
    presentacion = presentacion.etiqueta(),
    aviso = AVISO_SIN_PRECIOS,
)

/** Lo que dibuja "Mayor ahorro": las ofertas y, aparte, lo que no se puede comparar. */
data class PantallaMayorAhorro(
    val estado: UiState<List<OfertaAhorroUi>>,
    val sinComparacion: List<SinComparacionUi> = emptyList(),
    val sinPrecios: List<SinPreciosUi> = emptyList(),
)

/** Junta cada presentación de los productos con su comparación de precios (las que ya llegaron). */
fun datosDe(productos: List<Producto>, comparaciones: Map<Int, Comparacion>): List<DatosPrecio> =
    productos.flatMap { p -> p.presentaciones.mapNotNull { pr -> comparaciones[pr.id]?.let { DatosPrecio(p, pr, it) } } }

/** Lo que dibuja el Home: las mejores ofertas y los productos con su precio más bajo. */
data class PantallaHome(
    val ofertas: List<OfertaUi> = emptyList(),
    val frecuentes: List<ProductoFrecuenteUi> = emptyList(),
    /** "Cargando…" o el error, para no dejar el Home en blanco sin explicación. Null = nada que avisar. */
    val mensaje: String? = null,
    val hayError: Boolean = false,
)

/**
 * Decide qué se ve en el Home. Mientras carga, o si algo falla, el Home queda sin esas secciones
 * (no hay estados de carga propios en el Home). Muestra hasta 5 ofertas y 6 productos.
 */
fun armarHome(
    resultados: UiState<List<Producto>>,
    listado: UiState<Map<Int, Comparacion>>,
): PantallaHome {
    val (mensaje, hayError) = when {
        resultados is UiState.Error -> resultados.message to true
        resultados is UiState.Success && listado is UiState.Error -> listado.message to true
        resultados is UiState.Idle || resultados is UiState.Loading -> "Cargando productos…" to false
        resultados is UiState.Success && (listado is UiState.Idle || listado is UiState.Loading) -> "Cargando productos…" to false
        else -> null to false
    }
    if (resultados !is UiState.Success || listado !is UiState.Success) return PantallaHome(mensaje = mensaje, hayError = hayError)
    val datos = datosDe(resultados.data, listado.data)
    return PantallaHome(
        ofertas = construirOfertas(datos).mapNotNull { it.aOfertaUi() }.take(5),
        frecuentes = datos.mapNotNull { it.aProductoFrecuenteUi() }.distinctBy { it.nombre }.take(6),
    )
}

/**
 * Decide qué se ve en "Mayor ahorro" a partir de:
 * - [resultados]: los productos que encontró la búsqueda (ya con texto y categoría aplicados);
 * - [listado]: la comparación de precios de cada presentación de esos productos.
 * [comercio] y [orden] se aplican aquí porque no los conoce el servidor.
 *
 * Toda presentación encontrada aparece: como oferta (dos canales), con aviso (un canal) o como
 * "sin precios en tu zona". Así una búsqueda nunca dice "no encontramos" si el producto existe.
 */
fun armarMayorAhorro(
    resultados: UiState<List<Producto>>,
    listado: UiState<Map<Int, Comparacion>>,
    comercio: FiltroComercio,
    orden: OrdenOfertas,
): PantallaMayorAhorro = when (resultados) {
    UiState.Idle, UiState.Loading -> PantallaMayorAhorro(UiState.Loading)
    UiState.Empty -> PantallaMayorAhorro(UiState.Empty)
    is UiState.Error -> PantallaMayorAhorro(UiState.Error(resultados.message))
    is UiState.Success -> when (listado) {
        UiState.Idle, UiState.Loading -> PantallaMayorAhorro(UiState.Loading)
        UiState.Empty -> PantallaMayorAhorro(UiState.Empty)
        is UiState.Error -> PantallaMayorAhorro(UiState.Error(listado.message))
        is UiState.Success -> {
            val ids = resultados.data.flatMap { p -> p.presentaciones.map { it.id } }
            if (ids.none { it in listado.data }) {
                // Todavía son las comparaciones de la búsqueda anterior: se espera a las nuevas.
                PantallaMayorAhorro(UiState.Loading)
            } else {
                val datos = datosDe(resultados.data, listado.data)
                val ofertas = filtrarOfertas(construirOfertas(datos), comercio, orden)
                val sin = construirSinComparacion(datos)
                    .filter { comercio.canal == null || it.precio.canal == comercio.canal }
                // Sin precios no tienen canal: solo se listan cuando no se filtra por comercio.
                val sinPrecios = if (comercio.canal == null) construirSinPrecios(datos) else emptyList()
                if (ofertas.isEmpty() && sin.isEmpty() && sinPrecios.isEmpty()) {
                    PantallaMayorAhorro(UiState.Empty)
                } else {
                    PantallaMayorAhorro(
                        estado = UiState.Success(ofertas.map { it.aOfertaAhorroUi() }),
                        sinComparacion = sin.map { it.aSinComparacionUi() },
                        sinPrecios = sinPrecios.map { it.aSinPreciosUi() },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Pantalla de comparación de una presentación
// ---------------------------------------------------------------------------

private fun ResumenCanal?.aResumenCanalUi(canal: Canal, masBarato: Canal?): ResumenCanalUi =
    if (this == null) {
        ResumenCanalUi(
            canal = canal.etiqueta,
            informal = canal == Canal.INFORMAL,
            minimo = null,
            mediana = null,
            maximo = null,
            comercios = "Sin precios en tu zona",
            masBarato = false,
        )
    } else {
        ResumenCanalUi(
            canal = canal.etiqueta,
            informal = canal == Canal.INFORMAL,
            minimo = minimo.comoPesos(),
            mediana = mediana.comoPesos(),
            maximo = maximo.comoPesos(),
            comercios = cantidadComercios.comoComercios(),
            masBarato = masBarato == canal,
        )
    }

private fun PrecioEnComercio.aComercioUi(unidad: String) = ComercioUi(
    comercio = comercio,
    canal = canal.etiqueta,
    informal = canal == Canal.INFORMAL,
    precio = precio.comoPesos(),
    unidad = if (unidad.isBlank()) "" else "/$unidad",
    direccion = direccion ?: "Dirección no disponible",
    distancia = distanciaKm?.comoKm() ?: "",
    fuente = fuente.etiqueta,
    fecha = fechaCorta(fechaCaptura),
    verificado = verificado,
    desactualizado = desactualizado,
    lat = ubicacion.lat,
    lng = ubicacion.lng,
)

/**
 * Arma la pantalla de comparación. [producto] y [presentacion] solo dan el título; pueden ser null
 * si ya no están en los resultados de la búsqueda (por ejemplo, tras restaurar la app).
 */
fun armarDetalle(
    producto: Producto?,
    presentacion: Presentacion?,
    comparacion: Comparacion,
): DetalleComparacionUi {
    val barato = comparacion.canalMasBarato
    val falta = comparacion.canalSinPrecios
    val pesos = comparacion.ahorroPesos
    val porcentaje = comparacion.ahorroPorcentaje
    val hayAhorro = barato != null && pesos != null && porcentaje != null
    val veredicto = when {
        comparacion.comercios.isEmpty() -> AVISO_SIN_PRECIOS
        falta != null -> avisoCanalFaltante(falta)
        !hayAhorro -> "Supermercado y tianguis tienen el mismo precio mediano: no hay ahorro."
        else ->
            "Comprando en ${barato!!.enFrase} ahorras ${pesos!!.comoPesos()} (${porcentaje!!.comoPorcentaje()}) " +
                "frente a ${barato.otro().enFrase}, comparando precios medianos."
    }
    val unidad = presentacion?.unidad ?: ""
    return DetalleComparacionUi(
        producto = producto?.nombre ?: "Comparación de precios",
        icono = iconoDe(producto?.nombre ?: ""),
        presentacion = presentacion?.etiqueta() ?: "",
        formal = comparacion.formal.aResumenCanalUi(Canal.FORMAL, barato),
        informal = comparacion.informal.aResumenCanalUi(Canal.INFORMAL, barato),
        ahorroPesos = if (hayAhorro) pesos!!.comoPesos() else null,
        ahorroPorcentaje = if (hayAhorro) porcentaje!!.comoPorcentaje() else null,
        veredicto = veredicto,
        esAviso = comparacion.comercios.isEmpty() || falta != null,
        // Comparacion.desde ya los dejó del más cercano al más lejano.
        comercios = comparacion.comercios.map { it.aComercioUi(unidad) },
    )
}
