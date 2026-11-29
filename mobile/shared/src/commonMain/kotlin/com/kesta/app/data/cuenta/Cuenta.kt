package com.kesta.app.data.cuenta

import kotlinx.serialization.Serializable

/** Datos de la cuenta (AUT-05). */
data class Perfil(
    val id: Int,
    val nombre: String,
    val correo: String,
    /** "usuario", "moderador" o "admin". */
    val rol: String,
    val ciudad: String?,
    /** Radio (km) que la app usa por defecto en la búsqueda, el mapa, las canastas y la comunidad. */
    val radioBusquedaKm: Int,
    /** Fecha ISO de registro. */
    val fechaRegistro: String,
)

@Serializable
internal data class PerfilDto(
    val id: Int,
    val nombre: String,
    val correo: String,
    val rol: String = "usuario",
    val ciudad: String? = null,
    val radioBusquedaKm: Double = 3.0,
    val fechaRegistro: String = "",
)

@Serializable
internal data class PreferenciasDto(val radioBusquedaKm: Int)

@Serializable
internal data class CambioContrasenaDto(val actual: String, val nueva: String)

@Serializable
internal data class TokensNuevosDto(val accessToken: String, val refreshToken: String)

internal fun PerfilDto.aPerfil() = Perfil(
    id = id,
    nombre = nombre,
    correo = correo,
    rol = rol,
    ciudad = ciudad?.takeIf { it.isNotBlank() },
    radioBusquedaKm = kotlin.math.round(radioBusquedaKm).toInt().coerceIn(1, 50),
    fechaRegistro = fechaRegistro,
)
