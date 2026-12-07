package com.kesta.app

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.kesta.app.platform.KestaAndroid
import com.kesta.app.push.AvisosDePrecio

class KestaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Context para el almacenamiento de la sesion y URL del backend segun la compilacion.
        KestaAndroid.init(this, BuildConfig.API_BASE_URL)
        iniciarFirebase()
        // El canal debe existir antes del primer aviso (Android 8+). Crearlo de nuevo no hace nada.
        AvisosDePrecio.crearCanal(this)
    }

    /**
     * Firebase con los valores FIREBASE_* de local.properties (ver androidApp/build.gradle.kts).
     * Se hace aqui y no en una Activity: cuando llega un aviso con la app cerrada, Android crea el proceso,
     * corre Application.onCreate y luego KestaMessagingService, sin abrir ninguna pantalla.
     */
    private fun iniciarFirebase() {
        if (BuildConfig.FIREBASE_APP_ID.isBlank()) {
            Log.w(TAG, "Sin FIREBASE_* en local.properties: los avisos de bajada de precio quedan deshabilitados")
            return
        }
        if (FirebaseApp.getApps(this).isNotEmpty()) return
        FirebaseApp.initializeApp(
            this,
            FirebaseOptions.Builder()
                .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                .setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
                .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                .build(),
        )
    }

    private companion object {
        const val TAG = "Kesta"
    }
}
