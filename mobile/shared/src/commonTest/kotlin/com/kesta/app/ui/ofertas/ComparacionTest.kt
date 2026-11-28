package com.kesta.app.ui.ofertas

import com.kesta.app.core.ui.UiState
import com.kesta.app.data.catalog.Categoria
import com.kesta.app.data.catalog.Presentacion
import com.kesta.app.data.catalog.Producto
import com.kesta.app.data.comparison.Canal
import com.kesta.app.data.comparison.Comparacion
import com.kesta.app.data.comparison.Fuente
import com.kesta.app.data.comparison.PrecioEnComercio
import com.kesta.app.data.location.Location
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Criterios de aceptación de la tarea 2 (comparación formal vs. informal):
 * - el precio mínimo de cada canal es el más bajo de los comercios de ese canal en la lista;
 * - el ahorro es la diferencia entre los precios medianos;
 * - si falta un canal, se avisa en lugar de mostrar un ahorro;
 * - los comercios van del más cercano al más lejano.
 */
class ComparacionTest {

    private val origen = Location(lat = 19.7027, lng = -101.1925)

    /** Un comercio a [km] kilómetros al norte del usuario (1° de latitud ≈ 111 km). */
    private fun precio(
        id: Int,
        canal: Canal,
        monto: Double,
        km: Double,
        fuente: Fuente = Fuente.PROFECO,
        direccion: String? = "Calle $id",
    ) = PrecioEnComercio(
        ubicacionId = id,
        comercio = "Comercio $id",
        direccion = direccion,
        ubicacion = Location(lat = origen.lat + km / 111.0, lng = origen.lng),
        canal = canal,
        precio = monto,
        fuente = fuente,
        fechaCaptura = "2026-11-14T09:30:00.000Z",
        verificado = true,
        desactualizado = false,
    )

    private val leche = Producto(
        id = 1,
        nombre = "Leche entera",
        categoria = Categoria(1, "Lácteos"),
        presentaciones = listOf(
            Presentacion(10, "Alpura", 1.0, "L"),
            Presentacion(11, "Lala", 1.0, "L"),
            Presentacion(12, "Santa Clara", 1.0, "L"),
        ),
    )

    /** Supermercados a $45 (3 km), $20 (1 km) y $40 (2 km); un tianguis a $25 (0.5 km). */
    private fun comparacionDosCanales() = Comparacion.desde(
        listOf(
            precio(1, Canal.FORMAL, 45.0, km = 3.0),
            precio(2, Canal.FORMAL, 20.0, km = 1.0),
            precio(3, Canal.FORMAL, 40.0, km = 2.0),
            precio(4, Canal.INFORMAL, 25.0, km = 0.5, fuente = Fuente.COMUNIDAD),
        ),
        origen,
    )

    @Test
    fun resumenDeCanalConCantidadImpar() {
        val formal = comparacionDosCanales().formal!!
        assertEquals(20.0, formal.minimo)
        assertEquals(40.0, formal.mediana)
        assertEquals(45.0, formal.maximo)
        assertEquals(3, formal.cantidadComercios)
    }

    @Test
    fun medianaConCantidadParEsElPromedioDeLosDosCentrales() {
        val c = Comparacion.desde(
            listOf(10.0, 40.0, 20.0, 30.0).mapIndexed { i, p -> precio(i, Canal.FORMAL, p, km = i + 1.0) },
            origen,
        )
        assertEquals(25.0, c.formal!!.mediana)
    }

    @Test
    fun ahorroEsLaDiferenciaEntreMedianasNoEntreMinimos() {
        val c = comparacionDosCanales()
        // Por mínimos ganaría el supermercado ($20 vs $25); por medianas gana el tianguis ($25 vs $40).
        assertEquals(Canal.INFORMAL, c.canalMasBarato)
        assertEquals(15.0, c.ahorroPesos)
        assertEquals(37.5, c.ahorroPorcentaje)
    }

    @Test
    fun comerciosOrdenadosDelMasCercanoAlMasLejano() {
        val distancias = comparacionDosCanales().comercios.map { it.distanciaKm!! }
        assertEquals(distancias.sorted(), distancias)
        assertEquals(listOf(4, 2, 3, 1), comparacionDosCanales().comercios.map { it.ubicacionId })
    }

    @Test
    fun siFaltaUnCanalNoHayAhorro() {
        val c = Comparacion.desde(listOf(precio(1, Canal.FORMAL, 30.0, km = 1.0)), origen)
        assertEquals(Canal.INFORMAL, c.canalSinPrecios)
        assertNull(c.ahorroPesos)
        assertNull(c.ahorroPorcentaje)
        assertNull(c.canalMasBarato)
    }

    @Test
    fun medianasIgualesNoTienenCanalMasBarato() {
        val c = Comparacion.desde(
            listOf(precio(1, Canal.FORMAL, 30.0, km = 1.0), precio(2, Canal.INFORMAL, 30.0, km = 2.0)),
            origen,
        )
        assertNull(c.canalMasBarato)
        assertEquals(0.0, c.ahorroPesos)
    }

    @Test
    fun detalleMuestraElMinimoDeLaMismaLista() {
        val c = comparacionDosCanales()
        val detalle = armarDetalle(leche, leche.presentaciones[0], c)
        val minimoFormalDeLaLista = detalle.comercios.filter { !it.informal }.minBy { it.precio.drop(1).toDouble() }.precio
        assertEquals(minimoFormalDeLaLista, detalle.formal.minimo)
        assertEquals("$40.00", detalle.formal.mediana)
        assertEquals("$45.00", detalle.formal.maximo)
        assertEquals("$25.00", detalle.informal.minimo)
        assertTrue(detalle.informal.masBarato)
        assertFalse(detalle.formal.masBarato)
    }

    @Test
    fun detalleMuestraAhorroDireccionFuenteYOrden() {
        val detalle = armarDetalle(leche, leche.presentaciones[0], comparacionDosCanales())
        assertEquals("$15.00", detalle.ahorroPesos)
        assertEquals("37.5%", detalle.ahorroPorcentaje)
        assertFalse(detalle.esAviso)
        assertEquals("Leche entera", detalle.producto)
        assertEquals("Alpura · 1 L", detalle.presentacion)
        val primero = detalle.comercios.first()
        assertEquals("Comercio 4", primero.comercio)
        assertEquals("Calle 4", primero.direccion)
        assertEquals("Comunidad", primero.fuente)
        assertEquals("14 nov 2026", primero.fecha)
        assertEquals("/L", primero.unidad)
        assertTrue(primero.verificado)
    }

    @Test
    fun detalleAvisaCuandoFaltaUnCanal() {
        val c = Comparacion.desde(listOf(precio(1, Canal.FORMAL, 30.0, km = 1.0, direccion = null)), origen)
        val detalle = armarDetalle(leche, leche.presentaciones[0], c)
        assertTrue(detalle.esAviso)
        assertNull(detalle.ahorroPesos)
        assertEquals(avisoCanalFaltante(Canal.INFORMAL), detalle.veredicto)
        assertNull(detalle.informal.mediana)
        assertEquals("Sin precios en tu zona", detalle.informal.comercios)
        assertEquals("Dirección no disponible", detalle.comercios.single().direccion)
    }

    @Test
    fun mayorAhorroUsaMedianasYListaTodoLoEncontrado() {
        val comparaciones = mapOf(
            10 to comparacionDosCanales(),
            11 to Comparacion.desde(listOf(precio(5, Canal.FORMAL, 28.0, km = 1.0)), origen),
            12 to Comparacion.desde(emptyList(), origen),
        )
        val pantalla = armarMayorAhorro(
            UiState.Success(listOf(leche)),
            UiState.Success(comparaciones),
            FiltroComercio.TODOS,
            OrdenOfertas.MAYOR_AHORRO,
        )
        val oferta = (pantalla.estado as UiState.Success).data.single()
        assertEquals(10, oferta.presentacionId)
        assertEquals("Ahorro 37.5%", oferta.ahorroPorcentaje)
        assertEquals("$15.00 MXN", oferta.ahorroPesos)
        assertEquals(listOf("Tianguis", "Supermercado"), oferta.canales.map { it.canal })
        assertTrue(oferta.canales[1].tachado)
        assertEquals("Comercio 2", oferta.canales[1].mejorComercio.comercio)

        val sin = pantalla.sinComparacion.single()
        assertEquals("Lala · 1 L", sin.presentacion)
        assertEquals(avisoCanalFaltante(Canal.INFORMAL), sin.aviso)

        assertEquals("Santa Clara · 1 L", pantalla.sinPrecios.single().presentacion)
    }

    @Test
    fun filtroDeComercioDejaSoloOfertasDondeEseCanalEsMasBarato() {
        val pantalla = armarMayorAhorro(
            UiState.Success(listOf(leche)),
            UiState.Success(mapOf(10 to comparacionDosCanales(), 12 to Comparacion.desde(emptyList(), origen))),
            FiltroComercio.SUPERMERCADO,
            OrdenOfertas.MAYOR_AHORRO,
        )
        // El tianguis es más barato y los productos sin precios no tienen canal: no queda nada.
        assertEquals(UiState.Empty, pantalla.estado)
    }

    @Test
    fun homeMuestraMedianasYOmiteEmpates() {
        val empate = Comparacion.desde(
            listOf(precio(1, Canal.FORMAL, 30.0, km = 1.0), precio(2, Canal.INFORMAL, 30.0, km = 2.0)),
            origen,
        )
        val home = armarHome(
            UiState.Success(listOf(leche)),
            UiState.Success(mapOf(10 to comparacionDosCanales(), 11 to empate)),
        )
        val oferta = home.ofertas.single()
        assertEquals("$25.00", oferta.precio)
        assertEquals("$40.00", oferta.precioAnterior)
        assertEquals("Ahorro 37.5%", oferta.ahorro)
    }
}
