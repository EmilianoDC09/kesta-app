package com.kesta.app.data.alertas

import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.AppException
import com.kesta.app.core.network.bodyOrNull
import com.kesta.app.core.network.safeRequest
import com.kesta.app.data.location.Location
import io.ktor.client.HttpClient
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode

class KtorAlertasRepository(private val client: HttpClient) : AlertasRepository {

    override suspend fun alertas(): Result<List<Alerta>> {
        val r = safeRequest { client.get("alertas") }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<ListaAlertasDto>() ?: return invalida()
        return Result.success(cuerpo.datos.map { it.aAlerta() })
    }

    override suspend fun crear(presentacionId: Int, precioObjetivo: Double, centro: Location, radioKm: Double): Result<AlertaCreada> {
        val r = safeRequest {
            client.post("alertas") {
                setBody(CrearAlertaDto(presentacionId, precioObjetivo, CentroDto(centro.lat, centro.lng), radioKm.coerceIn(0.5, 50.0)))
            }
        }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<AlertaDto>() ?: return invalida()
        // 201 = nueva; 200 = reemplazó la que ya existía de ese producto.
        return Result.success(AlertaCreada(cuerpo.aAlerta(), cuerpo.notificada, reemplazada = r.status == HttpStatusCode.OK))
    }

    override suspend fun cambiarActiva(alertaId: Int, activa: Boolean): Result<Alerta> {
        val r = safeRequest { client.put("alertas/$alertaId") { setBody(ActivarAlertaDto(activa)) } }
            .getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<AlertaDto>() ?: return invalida()
        return Result.success(cuerpo.aAlerta())
    }

    override suspend fun eliminar(alertaId: Int): Result<Unit> =
        safeRequest { client.delete("alertas/$alertaId") }.map { }

    override suspend fun avisos(): Result<List<Aviso>> {
        val r = safeRequest { client.get("notificaciones") { parameter("limite", LIMITE_AVISOS) } }
            .getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<ListaAvisosDto>() ?: return invalida()
        return Result.success(cuerpo.datos.map { it.aAviso() })
    }

    override suspend fun noLeidos(): Result<Int> {
        val r = safeRequest { client.get("notificaciones/no-leidas") }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<NoLeidasDto>() ?: return invalida()
        return Result.success(cuerpo.noLeidas)
    }

    override suspend fun marcarLeidos(): Result<Int> {
        val r = safeRequest { client.post("notificaciones/leidas") { setBody(MarcarLeidosDto()) } }
            .getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<NoLeidasDto>() ?: return invalida()
        return Result.success(cuerpo.noLeidas)
    }

    private fun <T> invalida(): Result<T> = Result.failure(AppException(AppError.RespuestaInvalida))

    private companion object {
        const val LIMITE_AVISOS = 50
    }
}
