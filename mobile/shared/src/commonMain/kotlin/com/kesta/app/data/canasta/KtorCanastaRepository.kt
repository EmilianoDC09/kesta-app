package com.kesta.app.data.canasta

import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.AppException
import com.kesta.app.core.network.bodyOrNull
import com.kesta.app.core.network.safeRequest
import com.kesta.app.data.location.Location
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** CAN-01..CAN-08 con el cliente autenticado (adjunta el token y lo renueva si vence). */
class KtorCanastaRepository(private val client: HttpClient) : CanastaRepository {

    override suspend fun canastas(): Result<List<CanastaResumen>> {
        val r = safeRequest { client.get("canastas") }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<CanastasRespuestaDto>() ?: return invalida()
        return Result.success(cuerpo.datos.map { it.aCanastaResumen() })
    }

    override suspend fun crear(nombre: String): Result<Int> {
        val r = safeRequest { client.post("canastas") { setBody(NombreCanastaDto(nombre.trim())) } }
            .getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<CanastaCreadaDto>() ?: return invalida()
        return Result.success(cuerpo.id)
    }

    override suspend fun detalle(canastaId: Int): Result<CanastaDetalle> {
        val r = safeRequest { client.get("canastas/$canastaId") }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<CanastaDetalleDto>() ?: return invalida()
        return Result.success(cuerpo.aCanastaDetalle())
    }

    override suspend fun agregar(canastaId: Int, presentacionId: Int, cantidad: Double): Result<Unit> =
        safeRequest {
            client.post("canastas/$canastaId/items") { setBody(AgregarProductoDto(presentacionId, cantidad)) }
        }.map { }

    override suspend fun cambiarCantidad(canastaId: Int, itemId: Int, cantidad: Double): Result<Unit> =
        safeRequest { client.put("canastas/$canastaId/items/$itemId") { setBody(CantidadDto(cantidad)) } }.map { }

    override suspend fun quitar(canastaId: Int, itemId: Int): Result<Unit> =
        safeRequest { client.delete("canastas/$canastaId/items/$itemId") }.map { }

    override suspend fun eliminar(canastaId: Int): Result<Unit> =
        safeRequest { client.delete("canastas/$canastaId") }.map { }

    override suspend fun recomendacion(canastaId: Int, origen: Location, radioKm: Int): Result<Recomendacion> =
        coroutineScope {
            fun HttpRequestBuilder.zona() {
                parameter("lat", origen.lat)
                parameter("lng", origen.lng)
                parameter("radioKm", radioKm)
            }
            // Las dos estrategias en paralelo: el contrato pide mostrar tanto la tienda única como la combinación.
            val una = async {
                safeRequest {
                    client.get("canastas/$canastaId/optimizacion") {
                        zona()
                        parameter("estrategia", "una_tienda")
                    }
                }
            }
            val multi = async {
                safeRequest {
                    client.get("canastas/$canastaId/optimizacion") {
                        zona()
                        parameter("estrategia", "multi_tienda")
                        parameter("maxTiendas", 2)
                    }
                }
            }
            val rUna = una.await().getOrElse { return@coroutineScope Result.failure(it) }
            val rMulti = multi.await().getOrElse { return@coroutineScope Result.failure(it) }
            val cuerpoUna = rUna.bodyOrNull<UnaTiendaRespuestaDto>() ?: return@coroutineScope invalida()
            val cuerpoMulti = rMulti.bodyOrNull<MultiTiendaRespuestaDto>() ?: return@coroutineScope invalida()
            Result.success(Recomendacion(cuerpoUna.aUnaTienda(), cuerpoMulti.aCombinacion()))
        }

    private fun <T> invalida(): Result<T> = Result.failure(AppException(AppError.RespuestaInvalida))
}
