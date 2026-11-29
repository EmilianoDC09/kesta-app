package com.kesta.app.data.comunidad

import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.AppException
import com.kesta.app.core.network.bodyOrNull
import com.kesta.app.core.network.safeRequest
import com.kesta.app.data.location.Location
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody

class KtorComunidadRepository(private val client: HttpClient) : ComunidadRepository {

    override suspend fun comerciosCercanos(origen: Location, radioKm: Int): Result<List<ComercioCercano>> {
        val r = safeRequest {
            client.get("comercios/cercanos") {
                parameter("lat", origen.lat)
                parameter("lng", origen.lng)
                parameter("radioKm", radioKm)
                parameter("limite", 50)
            }
        }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<ComerciosCercanosDto>() ?: return invalida()
        return Result.success(cuerpo.datos.map { it.aComercio() })
    }

    override suspend fun reportar(presentacionId: Int, ubicacionId: Int, precio: Double): Result<ReporteEnviado> {
        val r = safeRequest {
            client.post("reportes-precio") { setBody(NuevoReporteDto(presentacionId, ubicacionId, precio)) }
        }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<ReporteEnviadoDto>() ?: return invalida()
        return Result.success(ReporteEnviado(cuerpo.reporteId, cuerpo.confirmacionesRequeridas, cuerpo.enModeracion))
    }

    override suspend fun pendientes(origen: Location, radioKm: Int): Result<List<ReportePendiente>> {
        val r = safeRequest {
            client.get("reportes-precio/pendientes") {
                parameter("lat", origen.lat)
                parameter("lng", origen.lng)
                // El servidor acepta hasta 20 km.
                parameter("radioKm", radioKm.coerceIn(1, 20))
                parameter("limite", 50)
            }
        }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<PendientesDto>() ?: return invalida()
        return Result.success(cuerpo.datos.map { it.aPendiente() })
    }

    override suspend fun misReportes(): Result<List<MiReporte>> {
        val r = safeRequest {
            client.get("reportes-precio/mios") { parameter("limite", 50) }
        }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<MisReportesDto>() ?: return invalida()
        return Result.success(cuerpo.datos.map { it.aMiReporte() })
    }

    override suspend fun votar(reporteId: Int, confirma: Boolean, precioObservado: Double?): Result<ResultadoVoto> {
        val r = safeRequest {
            client.post("reportes-precio/$reporteId/verificaciones") {
                // Al confirmar no se manda precio: el servidor exige que coincida con el reportado.
                setBody(VotoDto(if (confirma) "confirma" else "refuta", if (confirma) null else precioObservado))
            }
        }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<ResultadoVotoDto>() ?: return invalida()
        return Result.success(ResultadoVoto(cuerpo.estado.aEstado(), cuerpo.confirmaciones, cuerpo.refutaciones))
    }

    private fun <T> invalida(): Result<T> = Result.failure(AppException(AppError.RespuestaInvalida))
}
