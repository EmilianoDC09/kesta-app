package com.kesta.app.ui.cuenta

import com.kesta.app.data.cuenta.Perfil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CuentaUiTest {
    @Test
    fun validaElCambioDeContrasena() {
        assertTrue(validarCambioContrasena("Original123", "Nueva12345", "Nueva12345").valido)
        val vacia = validarCambioContrasena("", "Nueva12345", "Nueva12345")
        assertEquals("Escribe tu contraseña actual.", vacia.actual)
        assertEquals("Debe tener al menos 8 caracteres.", validarCambioContrasena("a", "corta", "corta").nueva)
        assertEquals("Debe ser distinta de la actual.", validarCambioContrasena("Igual1234", "Igual1234", "Igual1234").nueva)
        val distinta = validarCambioContrasena("Original123", "Nueva12345", "Nueva1234X")
        assertFalse(distinta.valido)
        assertEquals("No coincide con la contraseña nueva.", distinta.confirmacion)
    }

    @Test
    fun perfilParaLaPantalla() {
        val base = Perfil(3, "maria López", "maria@kesta.test", "usuario", "Morelia", 3, "2026-11-14T09:30:00.000Z")
        val ui = base.aPerfilUi()
        assertEquals("M", ui.inicial)
        assertNull(ui.rol)
        assertEquals("Miembro desde nov 2026", ui.miembroDesde)
        assertEquals("Moderador", base.copy(rol = "moderador").aPerfilUi().rol)
        assertEquals("Administrador", base.copy(rol = "admin").aPerfilUi().rol)
        assertNull(base.copy(fechaRegistro = "").aPerfilUi().miembroDesde)
    }

    @Test
    fun opcionesDeRadioDentroDeLoQueAceptaElServidor() {
        assertTrue(OPCIONES_RADIO_KM.all { it in 1..50 })
        assertTrue(3 in OPCIONES_RADIO_KM, "El valor por defecto debe poder elegirse")
    }
}
