package com.kesta.app.ui.alertas

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PrecioObjetivoTest {
    @Test
    fun aceptaPuntoOComaYRedondeaACentavos() {
        assertEquals(25.5, precioObjetivoDe("25.50"))
        assertEquals(25.5, precioObjetivoDe(" 25,5 "))
        assertEquals(19.99, precioObjetivoDe("19.989"))
    }

    @Test
    fun rechazaVacioCeroYExcesivos() {
        assertNull(precioObjetivoDe(""))
        assertNull(precioObjetivoDe("0"))
        assertNull(precioObjetivoDe("abc"))
        assertNull(precioObjetivoDe("100001"))
    }
}
