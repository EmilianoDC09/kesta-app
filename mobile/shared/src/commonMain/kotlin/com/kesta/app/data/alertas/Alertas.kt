package com.kesta.app.data.alertas

import kotlinx.serialization.Serializable

/** Una alerta de precio del usuario (ALE-03..06): avisar cuando la presentación baje a [precioObjetivo] o menos. */
data class Alerta(
    val id: Int,
    val presentacionId: Int,
    /** "Leche Alpura 1 L". */
    val producto: String,
    val precioObjetivo: Double,
    val radioKm: Double,
    val activa: Boolean,
)

/** Un aviso que el backend generó porque se cumplió una alerta (ALE-07). Es lo que lista la campana. */
data class Aviso(
    val id: Int,
    /** Null si la alerta ya se borró: el aviso queda en el historial igual. */
    val alertaId: Int?,
    /** Para abrir la comparación al tocar el aviso. Null en avisos muy viejos sin presentación. */
    val presentacionId: Int?,
    val titulo: String,
    val cuerpo: String,
    /** Fecha ISO. */
    val fechaEnvio: String,
    val leido: Boolean,
)

/** Resultado de crear una alerta. */
data class AlertaCreada(
    val alerta: Alerta,
    /** Ya había un precio que cumplía el objetivo: el aviso se envió en ese momento. */
    val notificada: Boolean,
    /** El usuario ya tenía una alerta de ese producto y se reemplazó (una por producto). */
    val reemplazada: Boolean,
)

@Serializable
internal data class AlertaDto(
    val id: Int,
    val presentacionId: Int,
    val producto: String? = null,
    val precioObjetivo: Double,
    val radioKm: Double = 5.0,
    val activa: Boolean = true,
    val notificada: Boolean = false,
)

@Serializable
internal data class ListaAlertasDto(val datos: List<AlertaDto> = emptyList())

@Serializable
internal data class CentroDto(val lat: Double, val lng: Double)

@Serializable
internal data class CrearAlertaDto(
    val presentacionId: Int,
    val precioObjetivo: Double,
    val centro: CentroDto,
    val radioKm: Double,
)

@Serializable
internal data class ActivarAlertaDto(val activa: Boolean)

@Serializable
internal data class AvisoDto(
    val id: Int,
    val alertaId: Int? = null,
    val presentacionId: Int? = null,
    val titulo: String,
    val cuerpo: String,
    val fechaEnvio: String = "",
    val leida: Boolean = true,
)

@Serializable
internal data class ListaAvisosDto(
    val datos: List<AvisoDto> = emptyList(),
    val noLeidas: Int = 0,
)

@Serializable
internal data class NoLeidasDto(val noLeidas: Int = 0)

/** Sin ids, el backend marca todos los avisos de la cuenta. */
@Serializable
internal data class MarcarLeidosDto(val ids: List<Int>? = null)

internal fun AlertaDto.aAlerta() = Alerta(
    id = id,
    presentacionId = presentacionId,
    producto = producto?.takeIf { it.isNotBlank() } ?: "Producto",
    precioObjetivo = precioObjetivo,
    radioKm = radioKm,
    activa = activa,
)

internal fun AvisoDto.aAviso() = Aviso(
    id = id,
    alertaId = alertaId,
    presentacionId = presentacionId,
    titulo = titulo,
    cuerpo = cuerpo,
    fechaEnvio = fechaEnvio,
    leido = leida,
)
