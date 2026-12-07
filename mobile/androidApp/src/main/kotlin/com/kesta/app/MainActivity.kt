package com.kesta.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.kesta.app.data.alertas.EventosAvisos
import com.kesta.app.push.AvisosDePrecio

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Solo en el primer arranque: al girar la pantalla el intent original sigue ahi y no debe reabrir los avisos.
        if (savedInstanceState == null) atenderIntent(intent)

        setContent {
            App()
        }
    }

    /** La app ya estaba abierta y el usuario toco un aviso de precio. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        atenderIntent(intent)
    }

    private fun atenderIntent(intent: Intent?) {
        if (intent?.action == AvisosDePrecio.ACCION_ABRIR_AVISOS) EventosAvisos.pedirAbrirAvisos()
    }
}
