package com.kesta.app.ui.cuenta

import com.kesta.app.data.cuenta.Perfil

/** Radios que se pueden elegir en "Cuenta" (km). El servidor acepta de 1 a 50. */
val OPCIONES_RADIO_KM = listOf(1, 2, 3, 5, 10, 20)

private val MESES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

data class PerfilUi(
    val nombre: String,
    val correo: String,
    /** Letra del avatar. */
    val inicial: String,
    /** "Moderador" o "Administrador"; null para una cuenta normal. */
    val rol: String?,
    /** "Miembro desde nov 2026"; null si no llegó la fecha. */
    val miembroDesde: String?,
    val ciudad: String?,
)

fun Perfil.aPerfilUi(): PerfilUi {
    val anio = fechaRegistro.take(4).toIntOrNull()
    val mes = fechaRegistro.drop(5).take(2).toIntOrNull()
    return PerfilUi(
        nombre = nombre,
        correo = correo,
        inicial = nombre.trim().firstOrNull()?.uppercase() ?: "?",
        rol = when (rol) {
            "moderador" -> "Moderador"
            "admin" -> "Administrador"
            else -> null
        },
        miembroDesde = if (anio != null && mes != null && mes in 1..12) "Miembro desde ${MESES[mes - 1]} $anio" else null,
        ciudad = ciudad,
    )
}

/** Errores del formulario de cambio de contraseña, campo por campo. */
data class ErroresContrasena(
    val actual: String? = null,
    val nueva: String? = null,
    val confirmacion: String? = null,
) {
    val valido: Boolean get() = actual == null && nueva == null && confirmacion == null
}

/** Las mismas reglas que el servidor (mínimo 8, máximo 128, distinta de la actual) más la confirmación. */
fun validarCambioContrasena(actual: String, nueva: String, confirmacion: String) = ErroresContrasena(
    actual = if (actual.isEmpty()) "Escribe tu contraseña actual." else null,
    nueva = when {
        nueva.length < 8 -> "Debe tener al menos 8 caracteres."
        nueva.length > 128 -> "Debe tener como máximo 128 caracteres."
        nueva == actual -> "Debe ser distinta de la actual."
        else -> null
    },
    confirmacion = if (confirmacion != nueva) "No coincide con la contraseña nueva." else null,
)
