package com.kesta.app.ui.mapa

import com.kesta.app.data.catalog.Categoria
import com.kesta.app.data.catalog.Presentacion
import com.kesta.app.data.catalog.Producto
import com.kesta.app.data.comparison.Canal
import com.kesta.app.data.comparison.Comparacion
import com.kesta.app.data.comparison.Fuente
import com.kesta.app.data.comparison.PrecioEnComercio
import com.kesta.app.data.location.Location
import com.kesta.app.ui.ofertas.DatosPrecio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MapaUiTest {
    private val origen = Location(19.7027, -101.1925)

    private fun precio(id: Int, canal: Canal, monto: Double, km: Double) = PrecioEnComercio(
        ubicacionId = id,
        comercio = "Comercio $id",
        direccion = "Calle $id",
        ubicacion = Location(origen.lat + km / 111.0, origen.lng),
        canal = canal,
        precio = monto,
        fuente = Fuente.PROFECO,
        fechaCaptura = "2026-11-28T10:00:00Z",
        verificado = true,
        desactualizado = false,
    )

    private fun datos(nombre: String, presentacion: Int, vararg precios: PrecioEnComercio) = DatosPrecio(
        producto = Producto(presentacion, nombre, Categoria(1, "Abarrotes"), emptyList()),
        presentacion = Presentacion(presentacion, "Marca", 1.0, "kg"),
        comparacion = Comparacion.desde(precios.toList(), origen),
    )

    @Test
    fun ganaElComercioConElPrecioMasBajoDeCadaProducto() {
        val lista = comerciosDestacados(
            listOf(
                // El tianguis (2) gana arroz y frijol; Walmart (1) gana leche.
                datos("Arroz", 1, precio(1, Canal.FORMAL, 30.0, 1.0), precio(2, Canal.INFORMAL, 24.0, 2.0), precio(3, Canal.FORMAL, 32.0, 0.5)),
                datos("Frijol", 2, precio(1, Canal.FORMAL, 40.0, 1.0), precio(2, Canal.INFORMAL, 35.0, 2.0)),
                datos("Leche", 3, precio(1, Canal.FORMAL, 25.0, 1.0), precio(2, Canal.INFORMAL, 28.0, 2.0)),
            ),
        )
        assertEquals(listOf(2, 1), lista.map { it.ubicacionId }, "Primero quien gana más productos")
        val tianguis = lista.first()
        assertEquals(2, tianguis.mejores.size)
        // Arroz: mediana 30, precio 24 -> 20% menos; frijol: mediana 37.5, 35 -> 6.7%. Mayor ahorro primero.
        assertEquals("Arroz · Marca · 1 kg", tianguis.mejores.first().producto)
        assertEquals(20.0, tianguis.mejores.first().ahorroPorcentaje!!, 0.001)
    }

    @Test
    fun noCuentanLosProductosSinCompetenciaNiLosEmpates() {
        val lista = comerciosDestacados(
            listOf(
                datos("Solo uno", 1, precio(1, Canal.FORMAL, 30.0, 1.0)),
                datos("Empate total", 2, precio(1, Canal.FORMAL, 20.0, 1.0), precio(2, Canal.INFORMAL, 20.0, 2.0)),
            ),
        )
        assertTrue(lista.isEmpty())
    }

    @Test
    fun siDosEmpatanEnElMinimoGananAmbosYDesempataLaDistancia() {
        val lista = comerciosDestacados(
            listOf(datos("Huevo", 1, precio(1, Canal.FORMAL, 40.0, 3.0), precio(2, Canal.INFORMAL, 40.0, 1.0), precio(3, Canal.FORMAL, 50.0, 0.2))),
        )
        assertEquals(listOf(2, 1), lista.map { it.ubicacionId })
    }

    @Test
    fun tarjetaDelMapa() {
        val ui = comerciosDestacados(
            listOf(datos("Arroz", 1, precio(1, Canal.FORMAL, 30.0, 1.0), precio(2, Canal.INFORMAL, 24.0, 2.0), precio(3, Canal.FORMAL, 32.0, 0.5))),
        ).first().aComercioMapaUi()
        assertEquals("Tianguis", ui.canal)
        assertTrue(ui.informal)
        assertEquals("Calle 2 · 2.0 km", ui.detalle)
        assertEquals("Precio más bajo en 1 producto", ui.resumen)
        assertEquals("Arroz · Marca · 1 kg" to "$24.00 · 20.0% menos que la mediana", ui.ejemplos.single())
    }
}
