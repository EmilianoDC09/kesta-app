package com.kesta.app.ui.canasta

import com.kesta.app.data.canasta.CanastaDetalle
import com.kesta.app.data.canasta.LineaCompra
import com.kesta.app.data.canasta.ProductoEnCanasta
import com.kesta.app.data.canasta.Recomendacion
import com.kesta.app.data.canasta.RecomendacionCombinacion
import com.kesta.app.data.canasta.RecomendacionUnaTienda
import com.kesta.app.data.canasta.TiendaRecomendada
import com.kesta.app.data.comparison.Canal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Criterios de aceptación de la tarea 3: la recomendación aparece para una sola tienda y para una
 * combinación de dos, con costo total, ahorro frente a la opción más cara y productos sin precio.
 */
class CanastaUiTest {

    private fun producto(item: Int, presentacion: Int, nombre: String, cantidad: Double, ref: Double?) =
        ProductoEnCanasta(item, presentacion, nombre, "Marca$presentacion", 1.0, "pza", cantidad, ref)

    /** Canasta de 5 productos; el 5 (Tortilla) no tiene precio en ninguna tienda. */
    private val canasta = CanastaDetalle(
        id = 7,
        nombre = "Despensa",
        productos = listOf(
            producto(1, 101, "Leche entera", 2.0, 28.0),
            producto(2, 102, "Huevo blanco", 1.0, 45.5),
            producto(3, 103, "Arroz", 1.0, 30.0),
            producto(4, 104, "Frijol negro", 3.0, 25.0),
            producto(5, 105, "Tortilla", 1.0, null),
        ),
    )

    private val walmart = TiendaRecomendada(3, "Walmart", Canal.FORMAL, "Av. Camelinas 100", 1.24)
    private val tianguis = TiendaRecomendada(2, "Tianguis del Pedregal", Canal.INFORMAL, null, 2.0)

    private fun linea(presentacion: Int, cantidad: Double, precio: Double, tienda: TiendaRecomendada) =
        LineaCompra(presentacion, "etiqueta servidor", cantidad, precio, precio * cantidad, tienda.ubicacionId)

    private val unaTienda = RecomendacionUnaTienda(
        tienda = walmart,
        total = 237.0,
        completa = false,
        productosSinPrecio = listOf(105),
        desglose = listOf(
            linea(101, 2.0, 28.0, walmart),
            linea(102, 1.0, 46.0, walmart),
            linea(103, 1.0, 29.0, walmart),
            linea(104, 3.0, 28.0, walmart),
        ),
        ahorroVsOpcionMasCara = null,
        tiendasConsideradas = 4,
    )

    private val combinacion = RecomendacionCombinacion(
        tiendas = listOf(walmart, tianguis),
        total = 222.0,
        completa = false,
        productosSinPrecio = listOf(105),
        asignacion = listOf(
            linea(101, 2.0, 28.0, walmart),
            linea(102, 1.0, 46.0, walmart),
            linea(103, 1.0, 29.0, walmart),
            linea(104, 3.0, 23.0, tianguis),
        ),
        ahorroVsMejorUnaTienda = null,
        ahorroVsOpcionMasCara = null,
    )

    @Test
    fun detalleMuestraCantidadesSubtotalesYTotal() {
        val ui = canasta.aCanastaDetalleUi()
        assertEquals("5 productos", ui.resumen)
        assertEquals(5, ui.productos.size)
        val leche = ui.productos.first()
        assertEquals("2", leche.cantidadTexto)
        assertEquals("$28.00 c/u", leche.precioUnitario)
        assertEquals("$56.00", leche.subtotal)
        assertTrue(leche.puedeRestar)
        assertFalse(ui.productos[1].puedeRestar, "Con cantidad 1 el «−» se desactiva: para llegar a 0 se usa Quitar")
        // 56 + 45.50 + 30 + 75; la tortilla no tiene referencia y no cuenta.
        assertEquals("$206.50", ui.totalReferencia)
        assertEquals("1 producto sin precio de referencia (no cuenta en el total)", ui.avisoReferencia)
        assertNull(ui.productos.last().subtotal)
    }

    @Test
    fun recomendacionMuestraTiendaUnicaYCombinacionDeDos() {
        val ui = armarRecomendacion(Recomendacion(unaTienda, combinacion), canasta)
        val una = assertNotNull(ui.unaTienda)
        val dos = assertNotNull(ui.combinacion)
        assertEquals("Todo en una tienda", una.titulo)
        assertEquals("$237.00", una.total)
        assertEquals(1, una.compras.size)
        assertEquals("Combinando 2 tiendas", dos.titulo)
        assertEquals("$222.00", dos.total)
        assertEquals(listOf("Walmart", "Tianguis del Pedregal"), dos.compras.map { it.comercio })
        assertEquals("$69.00", dos.compras[1].subtotal)
        assertEquals("Tianguis", dos.compras[1].canal)
        assertTrue(dos.compras[1].informal)
        assertEquals("Av. Camelinas 100 · 1.2 km", dos.compras[0].detalle)
        assertEquals(NOTA_TRASLADO, dos.nota)
        assertNull(ui.avisoCombinacion)
        // Mismos productos cubiertos y $15 más barata: se recomienda la combinación.
        assertTrue(ui.recomiendaCombinacion)
    }

    @Test
    fun recomendacionIndicaLosProductosSinPrecio() {
        val ui = armarRecomendacion(Recomendacion(unaTienda, combinacion), canasta)
        assertEquals(listOf("Tortilla · Marca105 · 1 pza"), ui.unaTienda!!.sinPrecio)
        assertEquals(listOf("Tortilla · Marca105 · 1 pza"), ui.combinacion!!.sinPrecio)
        assertNotNull(ui.unaTienda!!.notaTotal)
        // Los nombres salen de la canasta, no de la etiqueta del servidor.
        assertEquals("Leche entera · Marca101 · 1 pza  ×2" to "$56.00", ui.unaTienda!!.compras[0].lineas[0])
        // Sin una tienda con todos los productos no hay ahorro que calcular, y se explica.
        assertFalse(ui.unaTienda!!.hayAhorro)
    }

    @Test
    fun ahorroFrenteALaOpcionMasCara() {
        val completa = unaTienda.copy(completa = true, productosSinPrecio = emptyList(), ahorroVsOpcionMasCara = 34.5)
        val combo = combinacion.copy(completa = true, productosSinPrecio = emptyList(), ahorroVsOpcionMasCara = 49.5, ahorroVsMejorUnaTienda = 15.0)
        val ui = armarRecomendacion(Recomendacion(completa, combo), canasta)
        assertTrue(ui.unaTienda!!.hayAhorro)
        assertEquals("Ahorras $34.50 frente a la tienda más cara de tu zona", ui.unaTienda!!.ahorro)
        assertEquals(
            "Ahorras $49.50 frente a la tienda más cara de tu zona y $15.00 frente a la mejor tienda única",
            ui.combinacion!!.ahorro,
        )
        assertTrue(ui.unaTienda!!.sinPrecio.isEmpty())
        assertNull(ui.unaTienda!!.notaTotal)
    }

    @Test
    fun siCombinarNoMejoraSeAvisaEnLugarDeMostrarla() {
        val unaSola = combinacion.copy(tiendas = listOf(walmart), total = 237.0)
        val ui = armarRecomendacion(Recomendacion(unaTienda, unaSola), canasta)
        assertNull(ui.combinacion)
        assertEquals(COMBINAR_NO_MEJORA, ui.avisoCombinacion)
        assertFalse(ui.recomiendaCombinacion)
    }

    @Test
    fun combinacionMasCaraNoSeRecomienda() {
        val cara = combinacion.copy(total = 250.0)
        val ui = armarRecomendacion(Recomendacion(unaTienda, cara), canasta)
        assertNotNull(ui.combinacion)
        assertFalse(ui.recomiendaCombinacion)
    }

    @Test
    fun combinacionQueCubreMasProductosSeRecomiendaAunqueCueste() {
        val cubreTodo = combinacion.copy(total = 260.0, completa = true, productosSinPrecio = emptyList())
        val ui = armarRecomendacion(Recomendacion(unaTienda, cubreTodo), canasta)
        assertTrue(ui.recomiendaCombinacion)
    }

    @Test
    fun sinTiendasEnLaZona() {
        val ui = armarRecomendacion(Recomendacion(null, null), canasta)
        assertEquals(SIN_TIENDAS, ui.sinTiendas)
        assertNull(ui.unaTienda)
        assertNull(ui.combinacion)
    }
}
