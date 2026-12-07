package com.kesta.app.data.push

import com.kesta.app.core.network.bodyOrNull
import com.kesta.app.core.network.safeRequest
import com.kesta.app.data.auth.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * Tarea 5: une el telefono (token FCM) con la cuenta en el backend para recibir avisos de bajada de precio.
 *
 * - Al iniciar sesion y al abrir la app con sesion: POST /dispositivos (el backend hace upsert por token,
 *   asi que repetirlo no duplica nada) y se guarda el dispositivoId en la sesion.
 * - Cuando FCM rota el token (onNewToken): se vuelve a registrar si hay sesion.
 * - Al cerrar sesion: el repositorio de sesion manda el dispositivoId en /auth/logout y aqui se invalida
 *   el token en FCM, para que el telefono deje de recibir avisos aunque el servidor no haya respondido.
 *
 * Nada de esto bloquea ni hace fallar el login: sin red o sin Firebase, la app funciona igual sin avisos.
 */
class DispositivoRepository(
    private val apiClient: HttpClient,
    private val tokenStore: TokenStore,
    private val fuente: PushTokenSource,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val mutex = Mutex()
    private var registro: Job? = null

    /** [tokenConocido]: el que entrega onNewToken; si es null se pide a FCM. */
    fun registrarEnSegundoPlano(tokenConocido: String? = null) {
        registro = scope.launch { registrar(tokenConocido) }
    }

    /** true si el backend quedo con este telefono registrado para la cuenta actual. */
    suspend fun registrar(tokenConocido: String? = null): Boolean = mutex.withLock {
        if (tokenStore.get() == null) return@withLock false // invitado o sesion cerrada
        val token = tokenConocido ?: tokenDeFcm() ?: return@withLock false

        val respuesta = safeRequest {
            apiClient.post("dispositivos") { setBody(RegistrarDispositivoRequest(fuente.plataforma, token)) }
        }.getOrNull() ?: return@withLock false
        val dispositivo = respuesta.bodyOrNull<DispositivoResponse>() ?: return@withLock false
        tokenStore.updateDispositivo(dispositivo.dispositivoId)
        true
    }

    /**
     * Se llama durante el logout, despues de avisar al servidor. Cancela un registro en curso
     * (para que no vuelva a dar de alta el telefono) e invalida el token en FCM.
     */
    suspend fun alCerrarSesion() {
        registro?.cancel()
        try {
            withTimeoutOrNull(ELIMINAR_TOKEN_TIMEOUT_MS) { fuente.eliminarToken() }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Sin red: el servidor ya recibio el dispositivoId en el logout (si respondio). La app, ademas,
            // descarta cualquier aviso que llegue sin sesion (KestaMessagingService).
        }
    }

    private suspend fun tokenDeFcm(): String? = try {
        fuente.obtenerToken()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null // Google Play Services ausente o sin red: se reintenta en la siguiente apertura de la app
    }

    /** Id del usuario con sesion en este telefono, o null. Lo usa el servicio de push para validar cada aviso. */
    suspend fun usuarioEnSesion(): Int? = tokenStore.get()?.usuario?.id

    private companion object {
        const val ELIMINAR_TOKEN_TIMEOUT_MS = 3_000L
    }
}
