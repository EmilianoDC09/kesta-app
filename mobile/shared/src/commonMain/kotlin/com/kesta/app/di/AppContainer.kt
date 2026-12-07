package com.kesta.app.di

import com.kesta.app.core.config.ApiConfig
import com.kesta.app.core.network.createHttpClient
import com.kesta.app.core.storage.createSecureStore
import com.kesta.app.data.alertas.AlertasRepository
import com.kesta.app.data.alertas.KtorAlertasRepository
import com.kesta.app.data.auth.KtorSessionRepository
import com.kesta.app.data.auth.SessionRepository
import com.kesta.app.data.auth.TokenStore
import com.kesta.app.data.auth.createApiClient
import com.kesta.app.data.canasta.CanastaRepository
import com.kesta.app.data.canasta.KtorCanastaRepository
import com.kesta.app.data.catalog.CatalogRepository
import com.kesta.app.data.comunidad.ComunidadRepository
import com.kesta.app.data.cuenta.CuentaRepository
import com.kesta.app.data.cuenta.KtorCuentaRepository
import com.kesta.app.data.comunidad.KtorComunidadRepository
import com.kesta.app.data.catalog.KtorCatalogRepository
import com.kesta.app.data.comparison.KtorPriceRepository
import com.kesta.app.data.comparison.PriceRepository
import com.kesta.app.data.location.LocationProvider
import com.kesta.app.data.location.MoreliaLocation
import com.kesta.app.data.push.DispositivoRepository
import com.kesta.app.data.push.createPushTokenSource
import com.kesta.app.data.status.ApiStatusRepository
import com.kesta.app.data.status.KtorApiStatusRepository

/**
 * Inyeccion manual de dependencias. Suficiente para el MVP; no se agrega
 * Koin hasta que haya una razon concreta.
 *
 * authClient: sin token, solo para /auth/login, /auth/registro, /auth/renovar, /auth/logout.
 * apiClient: con token y renovacion automatica, para todo lo demas.
 */
object AppContainer {
    private val baseUrl by lazy { ApiConfig.baseUrl }
    private val tokenStore by lazy { TokenStore(createSecureStore()) }
    private val authClient by lazy { createHttpClient(baseUrl) }
    private val apiClient by lazy { createApiClient(baseUrl, authClient, tokenStore) }

    /** Tarea 5: registro del telefono para avisos push. Lo usa tambien KestaMessagingService (Android). */
    val dispositivoRepository: DispositivoRepository by lazy {
        DispositivoRepository(apiClient, tokenStore, createPushTokenSource())
    }

    val sessionRepository: SessionRepository by lazy {
        KtorSessionRepository(authClient, apiClient, tokenStore, dispositivoRepository)
    }

    val apiStatusRepository: ApiStatusRepository by lazy {
        KtorApiStatusRepository(apiClient)
    }

    val catalogRepository: CatalogRepository by lazy {
        KtorCatalogRepository(apiClient)
    }
    val priceRepository: PriceRepository by lazy {
        KtorPriceRepository(apiClient)
    }
    val canastaRepository: CanastaRepository by lazy {
        KtorCanastaRepository(apiClient)
    }
    val comunidadRepository: ComunidadRepository by lazy {
        KtorComunidadRepository(apiClient)
    }
    val cuentaRepository: CuentaRepository by lazy {
        KtorCuentaRepository(apiClient, tokenStore)
    }
    /** Tarea 5: alertas de precio y avisos (la campana del Inicio). */
    val alertasRepository: AlertasRepository by lazy {
        KtorAlertasRepository(apiClient)
    }
}
