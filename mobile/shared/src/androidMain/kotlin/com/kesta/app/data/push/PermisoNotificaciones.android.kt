package com.kesta.app.data.push

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

private class AndroidPermisoNotificaciones(
    private val context: Context,
    private val lanzador: ManagedActivityResultLauncher<String, Boolean>,
) : PermisoNotificaciones {

    private val preferencias = context.getSharedPreferences("kesta_notificaciones", Context.MODE_PRIVATE)

    override fun concedido(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    // Igual que con la ubicacion: la ventana se muestra sola una vez; despues se activa en Ajustes.
    override fun yaSePregunto() = preferencias.getBoolean(CLAVE_YA_SE_PREGUNTO, false)

    override fun solicitar() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        preferencias.edit().putBoolean(CLAVE_YA_SE_PREGUNTO, true).apply()
        lanzador.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private companion object {
        const val CLAVE_YA_SE_PREGUNTO = "ya_se_pregunto"
    }
}

@Composable
actual fun rememberPermisoNotificaciones(): PermisoNotificaciones {
    val context = LocalContext.current.applicationContext
    // Si lo niega no se insiste: la app funciona igual, solo sin avisos.
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return remember(context, lanzador) { AndroidPermisoNotificaciones(context, lanzador) }
}
