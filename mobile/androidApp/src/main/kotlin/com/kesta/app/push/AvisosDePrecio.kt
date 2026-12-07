package com.kesta.app.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.kesta.app.MainActivity
import com.kesta.app.R

/** Canal y construccion de la notificacion "Bajo el precio" (tarea 5). */
object AvisosDePrecio {
    const val CANAL = "alertas_precio"

    /** Accion del intent de la notificacion: MainActivity la reconoce y abre la pantalla de avisos. */
    const val ACCION_ABRIR_AVISOS = "com.kesta.app.ABRIR_AVISOS"
    private const val COLOR_KESTA = 0xFF0A4033.toInt() // verde Kesta

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(
            CANAL,
            context.getString(R.string.canal_alertas_nombre),
            // HIGH: aparece como aviso emergente y con sonido, aunque el usuario este en otra app.
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = context.getString(R.string.canal_alertas_descripcion) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /**
     * Muestra el aviso. [id] = alertaId: un aviso nuevo de la misma alerta reemplaza al anterior
     * en vez de acumularse. No hace nada si el usuario no dio permiso de notificaciones.
     */
    fun mostrar(context: Context, id: Int, titulo: String, cuerpo: String) {
        val conPermiso = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!conPermiso) return

        val abrirApp = PendingIntent.getActivity(
            context,
            id,
            // Accion propia (no la del lanzador) para que MainActivity sepa que debe abrir los avisos.
            // CLEAR_TOP + SINGLE_TOP: si la app ya estaba abierta, la misma actividad recibe el intent en
            // onNewIntent sin reiniciarse (no se pierde la sesion ni la pantalla).
            Intent(context, MainActivity::class.java)
                .setAction(ACCION_ABRIR_AVISOS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notificacion = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion_precio)
            .setColor(COLOR_KESTA)
            .setContentTitle(titulo)
            .setContentText(cuerpo)
            .setStyle(NotificationCompat.BigTextStyle().bigText(cuerpo)) // el cuerpo no cabe en una linea
            .setPriority(NotificationCompat.PRIORITY_HIGH) // Android 7 y anteriores (sin canales)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setAutoCancel(true)
            .setContentIntent(abrirApp)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notificacion)
        } catch (e: SecurityException) {
            // El permiso se revoco entre la revision y el aviso.
        }
    }
}
