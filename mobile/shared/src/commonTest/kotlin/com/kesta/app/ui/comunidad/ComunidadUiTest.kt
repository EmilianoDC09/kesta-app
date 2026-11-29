package com.kesta.app.ui.comunidad

import com.kesta.app.data.catalog.Categoria
import com.kesta.app.data.catalog.Presentacion
import com.kesta.app.data.catalog.Producto
import com.kesta.app.data.comparison.Canal
import com.kesta.app.data.comunidad.ComercioCercano
import com.kesta.app.data.comunidad.EstadoReporte
import com.kesta.app.data.comunidad.MiReporte
import com.kesta.app.data.comunidad.ReportePendiente
import com.kesta.app.data.comunidad.ResultadoVoto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComunidadUiTest {

    private val pendiente = ReportePendiente(
        reporteId = 9,
        precio = 24.5,
        observadoEn = "2026-11-28T17:30:00.000Z",
        presentacionId = 3,
        producto = "Leche entera",
        marca = "Alpura",
        contenido = 1.0,
        unidad = "L",
        canal = Canal.INFORMAL,
        comercio = "Tianguis del Pedregal",
        direccion = "Colonia El Pedregal",
        distanciaKm = 1.87,
        confirmaciones = 1,
        refutaciones = 0,
    )

    @Test
    fun leerPrecioAceptaFormatosComunes() {
        assertEquals(24.5, leerPrecio("24.5").getOrNull())
        assertEquals(24.5, leerPrecio("24,50").getOrNull())
        assertEquals(24.5, leerPrecio(" $24.50 ").getOrNull())
        assertEquals(30.0, leerPrecio("30").getOrNull())
    }

    @Test
    fun leerPrecioRechazaValoresInvalidos() {
        assertTrue(leerPrecio("").isFailure)
        assertTrue(leerPrecio("abc").isFailure)
        assertTrue(leerPrecio("0").isFailure)
        assertTrue(leerPrecio("-3").isFailure)
        assertTrue(leerPrecio("24.555").isFailure, "Más de dos decimales")
        assertTrue(leerPrecio("100001").isFailure, "El servidor acepta hasta 100,000")
        assertEquals("Escribe el precio que viste.", leerPrecio("").exceptionOrNull()?.message)
    }

    @Test
    fun pendienteMuestraProductoPresentacionComercioYProgreso() {
        val ui = pendiente.aPendienteUi()
        assertEquals("Alpura · 1 L", ui.presentacion)
        assertEquals("$24.50", ui.precio)
        assertEquals("Tianguis", ui.canal)
        assertTrue(ui.informal)
        assertEquals("Colonia El Pedregal · 1.9 km", ui.detalle)
        assertEquals("Visto el 28 nov 2026", ui.fecha)
        assertEquals("1 de 2 confirmaciones", ui.confirmaciones)
        assertNull(ui.rechazos)
        assertEquals("1 de 2 rechazos", pendiente.copy(refutaciones = 1).aPendienteUi().rechazos)
    }

    @Test
    fun pendienteSinPresentacionUsaLaMarca() {
        assertEquals("Alpura", pendiente.copy(contenido = null, unidad = null).aPendienteUi().presentacion)
    }

    @Test
    fun misReportesExplicanCadaEstado() {
        val base = MiReporte(1, 24.5, "2026-11-28T17:30:00Z", "Leche entera", "Alpura", "Walmart", EstadoReporte.PENDIENTE, 1, 0)
        val pend = base.aMiReporteUi()
        assertEquals("Pendiente · 1 de 2 confirmaciones", pend.etiquetaEstado)
        assertEquals(NO_PUEDES_VERIFICAR_EL_PROPIO, pend.nota)
        assertEquals("Publicado", base.copy(estado = EstadoReporte.APROBADO).aMiReporteUi().etiquetaEstado)
        val rech = base.copy(estado = EstadoReporte.RECHAZADO).aMiReporteUi()
        assertEquals("Descartado", rech.etiquetaEstado)
        assertTrue(rech.nota.contains("no aparece en la comparación"))
    }

    @Test
    fun mensajesDespuesDeVotar() {
        assertTrue(mensajeVoto(ResultadoVoto(EstadoReporte.APROBADO, 2, 0), confirmo = true).contains("se publicó"))
        assertTrue(mensajeVoto(ResultadoVoto(EstadoReporte.RECHAZADO, 0, 2), confirmo = false).contains("se descartó"))
        assertEquals(
            "Gracias por confirmar. Lleva 1 de 2 confirmaciones.",
            mensajeVoto(ResultadoVoto(EstadoReporte.PENDIENTE, 1, 0), confirmo = true),
        )
        assertEquals(
            "Gracias por avisar. Lleva 1 de 2 rechazos.",
            mensajeVoto(ResultadoVoto(EstadoReporte.PENDIENTE, 0, 1), confirmo = false),
        )
    }

    @Test
    fun comercioYProductoParaElegir() {
        val c = ComercioCercano(6, "Mercado Independencia", Canal.INFORMAL, "Centro", 0.2).aComercioUi()
        assertEquals("Tianguis", c.canal)
        assertEquals("Centro · 0.2 km", c.detalle)
        val p = Producto(3, "Leche entera", Categoria(3, "Lácteos"), listOf(Presentacion(3, "Alpura", 1.0, "L"))).aProductoBusquedaUi()
        assertEquals(listOf(3 to "Alpura · 1 L"), p.presentaciones)
        assertEquals("🥛", p.icono)
    }
}

class FaltaParaReportarTest {
    @Test
    fun diceQueFaltaEnElOrdenDeLosPasos() {
        // El caso de la captura: comercio y precio listos, pero sin tocar una presentación.
        assertTrue(faltaParaReportar(productoElegido = false, comercioElegido = true, precioTexto = "24,5")!!.startsWith("Falta el producto"))
        assertEquals("Falta elegir el comercio donde viste el precio.", faltaParaReportar(true, false, "24,5"))
        assertEquals("Escribe el precio que viste.", faltaParaReportar(true, true, ""))
        assertEquals("Usa máximo dos decimales (centavos).", faltaParaReportar(true, true, "24.555"))
        assertNull(faltaParaReportar(true, true, "24,5"))
    }
}
