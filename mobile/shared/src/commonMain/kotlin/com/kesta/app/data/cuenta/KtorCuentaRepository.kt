package com.kesta.app.data.cuenta

import com.kesta.app.core.error.AppError
import com.kesta.app.core.error.AppException
import com.kesta.app.core.network.bodyOrNull
import com.kesta.app.core.network.safeRequest
import com.kesta.app.data.auth.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.put
import io.ktor.client.request.setBody

class KtorCuentaRepository(
    private val client: HttpClient,
    private val tokenStore: TokenStore,
) : CuentaRepository {

    override suspend fun perfil(): Result<Perfil> {
        val r = safeRequest { client.get("usuarios/perfil") }.getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<PerfilDto>() ?: return invalida()
        return Result.success(cuerpo.aPerfil())
    }

    override suspend fun cambiarRadio(km: Int): Result<Perfil> {
        val r = safeRequest { client.patch("usuarios/perfil") { setBody(PreferenciasDto(km.coerceIn(1, 50))) } }
            .getOrElse { return Result.failure(it) }
        val cuerpo = r.bodyOrNull<PerfilDto>() ?: return invalida()
        return Result.success(cuerpo.aPerfil())
    }

    override suspend fun cambiarContrasena(actual: String, nueva: String): Result<Unit> {
        val r = safeRequest { client.put("usuarios/contrasena") { setBody(CambioContrasenaDto(actual, nueva)) } }
            .getOrElse { return Result.failure(it) }
        val tokens = r.bodyOrNull<TokensNuevosDto>() ?: return invalida()
        // El servidor revocó todas las sesiones: sin guardar el refresh token nuevo, la app se cerraría
        // sola en cuanto venciera el token de acceso.
        tokenStore.updateTokens(tokens.accessToken, tokens.refreshToken)
        return Result.success(Unit)
    }

    private fun <T> invalida(): Result<T> = Result.failure(AppException(AppError.RespuestaInvalida))
}
