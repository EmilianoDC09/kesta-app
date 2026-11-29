package com.kesta.app.ui.ofertas

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class IconosTest {

    /**
     * Los productos canónicos de backend/src/etl/mapeo-canasta.json, sin "Aceite": no hay un emoji
     * adecuado y usa el ícono por defecto (ver [aceiteUsaElIconoPorDefecto]).
     */
    private val canasta = listOf(
        "Arroz", "Atún", "Avena", "Azúcar", "Frijol", "Lenteja", "Harina de Maíz", "Harina de Trigo",
        "Pasta para Sopa", "Tortilla de Maíz", "Pan Blanco Bolillo", "Huevo", "Leche Ultrapasteurizada",
        "Carne Pollo", "Carne Res", "Carne Cerdo", "Sardina", "Sal Molida de Mesa", "Jabón de Tocador",
        "Papel Higiénico", "Detergente P/ropa", "Café Soluble", "Pan de Caja", "Galletas Saladas", "Mayonesa",
        "Leche en Polvo", "Garbanzo", "Tostadas de Maíz", "Puré de Tomate", "Mantequilla", "Galletas Dulces",
        "Leche Evaporada", "Chile Seco", "Manzana", "Plátano", "Papaya", "Limón", "Cebolla", "Jitomate", "Papa",
        "Zanahoria",
    )

    @Test
    fun todosLosProductosDeLaCanastaTienenIcono() {
        canasta.forEach { assertNotEquals("🛒", iconoDe(it), "Sin icono: $it") }
    }

    @Test
    fun iconosQueAntesEstabanMal() {
        assertEquals("☕", iconoDe("Café Soluble"))
        assertEquals("🐟", iconoDe("Atún en agua"))
        assertEquals("🛒", iconoDe("Aceite vegetal"))
    }

    @Test
    fun lasClavesEspecificasGananALasGenerales() {
        assertEquals("🥭", iconoDe("Papaya"))
        assertEquals("🥔", iconoDe("Papa blanca"))
        assertEquals("🥫", iconoDe("Puré de Tomate"))
        assertEquals("🍅", iconoDe("Jitomate saladette"))
        assertEquals("🍘", iconoDe("Galletas Saladas"))
        assertEquals("🧂", iconoDe("Sal Molida de Mesa"))
        assertEquals("🥫", iconoDe("Leche Evaporada"))
        assertEquals("🥛", iconoDe("Leche entera"))
        assertEquals("🌽", iconoDe("Harina de Maíz"))
        assertEquals("🌾", iconoDe("Harina de Trigo"))
        assertEquals("🥖", iconoDe("Pan Blanco Bolillo"))
        assertEquals("🍞", iconoDe("Pan de Caja"))
    }

    @Test
    fun soloCoincideAlInicioDeUnaPalabra() {
        assertEquals("🛒", iconoDe("Fresa"))
        assertEquals("🥩", iconoDe("Carne Res"))
        // Las claves cortas exigen la palabra completa.
        assertEquals("🍅", iconoDe("Jitomate saladette"))
        assertEquals("🛒", iconoDe("Panela"))
        assertEquals("🍞", iconoDe("Pan dulce"))
    }

    @Test
    fun funcionaConLaEtiquetaCompletaDelDialogo() {
        assertEquals("☕", iconoDe("Café Soluble · Nescafé · 200 g"))
    }

    @Test
    fun aceiteUsaElIconoPorDefecto() {
        assertEquals("🛒", iconoDe("Aceite"))
        assertEquals("🛒", iconoDe("Aceite vegetal · La Costena · 1 L"))
    }
}
