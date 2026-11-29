package com.kesta.app.ui.cuenta

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kesta.app.core.ui.UiState
import com.kesta.app.ui.canasta.MensajeCanasta
import com.kesta.app.ui.components.KestaBottomBar
import com.kesta.app.ui.components.KestaControlShape
import com.kesta.app.ui.components.KestaPasswordField
import com.kesta.app.ui.components.KestaTab
import com.kesta.app.ui.components.SystemBarsIcons
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGold
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaGreenLight
import com.kesta.app.ui.theme.KestaRed
import com.kesta.app.ui.theme.KestaTabInactive
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary

/** "Cuenta": perfil, radio de búsqueda, cambio de contraseña, accesos a la actividad y cerrar sesión. */
@Composable
fun CuentaContent(
    sesionIniciada: Boolean,
    perfil: UiState<PerfilUi>,
    radioKm: Int,
    guardandoRadio: Boolean,
    cambiandoContrasena: Boolean,
    errorContrasenaActual: String?,
    cerrandoSesion: Boolean,
    onRadio: (Int) -> Unit,
    /** (actual, nueva, alTerminar): alTerminar se llama si el cambio se guardó. */
    onCambiarContrasena: (String, String, () -> Unit) -> Unit,
    onLimpiarErrorContrasena: () -> Unit,
    onMisCanastas: () -> Unit,
    onMisReportes: () -> Unit,
    onCerrarSesion: () -> Unit,
    onIniciarSesion: () -> Unit,
    onReintentar: () -> Unit,
    onInicio: () -> Unit,
    onUbicacion: () -> Unit,
    onReportar: () -> Unit,
    onCanasta: () -> Unit,
    modifier: Modifier = Modifier,
    canastas: Int = 0,
    pulsoCanasta: Int = 0,
) {
    SystemBarsIcons(lightIcons = true)
    var cambiando by rememberSaveable { mutableStateOf(false) }
    val datos = (perfil as? UiState.Success)?.data
    Surface(modifier = modifier.fillMaxSize(), color = Color.White) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                EncabezadoCuenta(datos)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        !sesionIniciada -> MensajeCanasta(
                            "Inicia sesión o crea una cuenta para guardar tus canastas, reportar precios y elegir tu radio de búsqueda.",
                            boton = "Iniciar sesión",
                            onBoton = onIniciarSesion,
                        )
                        perfil is UiState.Error -> MensajeCanasta(perfil.message, boton = "Reintentar", esError = true, onBoton = onReintentar)
                        datos == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = KestaGreen)
                        }
                        else -> Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            Seccion("Preferencias") {
                                RadioDeBusqueda(radioKm, guardandoRadio, onRadio)
                            }
                            Seccion("Seguridad") {
                                Opcion(Icons.Filled.Lock, "Cambiar contraseña", "Cierra tus sesiones en otros dispositivos") {
                                    cambiando = true
                                }
                            }
                            Seccion("Mi actividad") {
                                Opcion(Icons.Filled.ShoppingCart, "Mis canastas", "Tus listas y dónde conviene comprarlas", onMisCanastas)
                                Opcion(Icons.Filled.CheckCircle, "Mis reportes de precios", "Su estado: pendiente, publicado o descartado", onMisReportes)
                            }
                            val extras = listOfNotNull(datos.ciudad?.let { "Ciudad: $it" }, datos.miembroDesde)
                            if (extras.isNotEmpty()) {
                                Text(extras.joinToString(" · "), fontSize = 12.sp, color = KestaTextMuted)
                            }
                            OutlinedButton(
                                onClick = onCerrarSesion,
                                enabled = !cerrandoSesion,
                                shape = KestaControlShape,
                                border = BorderStroke(1.dp, KestaRed),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                if (cerrandoSesion) {
                                    CircularProgressIndicator(color = KestaRed, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                } else {
                                    Text("Cerrar sesión", color = KestaRed, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            KestaBottomBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                selected = KestaTab.PERFIL,
                onInicio = onInicio,
                onUbicacion = onUbicacion,
                onReportar = onReportar,
                onCanasta = onCanasta,
                onPerfil = {},
                canastas = canastas,
                pulsoCanasta = pulsoCanasta,
            )
        }
    }
    if (cambiando) {
        CambiarContrasenaDialog(
            cambiando = cambiandoContrasena,
            errorActualServidor = errorContrasenaActual,
            onGuardar = { actual, nueva -> onCambiarContrasena(actual, nueva) { cambiando = false } },
            onLimpiarErrorServidor = onLimpiarErrorContrasena,
            onDismiss = {
                cambiando = false
                onLimpiarErrorContrasena()
            },
        )
    }
}

@Composable
private fun EncabezadoCuenta(perfil: PerfilUi?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(KestaGreen)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(KestaGold), contentAlignment = Alignment.Center) {
            Text(perfil?.inicial ?: "?", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(perfil?.nombre ?: "Mi cuenta", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (perfil != null) {
                Text(perfil.correo, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
            }
            if (perfil?.rol != null) {
                Text(
                    perfil.rol,
                    color = KestaGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(6.dp)).background(Color.White)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(titulo, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaTextMuted)
        contenido()
    }
}

/** Radio de búsqueda: una pastilla por opción; la elegida en verde. */
@Composable
private fun RadioDeBusqueda(radioKm: Int, guardando: Boolean, onRadio: (Int) -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Radio de búsqueda", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary, modifier = Modifier.weight(1f))
            if (guardando) CircularProgressIndicator(color = KestaGreen, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        }
        Text(
            "Qué tan lejos buscamos comercios para comparar precios, el mapa, tus canastas y los reportes por verificar.",
            fontSize = 12.sp,
            color = KestaTextMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OPCIONES_RADIO_KM.forEach { km ->
                val elegido = km == radioKm
                Text(
                    "$km km",
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (elegido) Color.White else KestaTextPrimary,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (elegido) KestaGreen else KestaTabInactive)
                        .clickable { onRadio(km) }
                        .padding(vertical = 10.dp),
                )
            }
        }
        if (radioKm !in OPCIONES_RADIO_KM) {
            Text("Radio actual: $radioKm km", fontSize = 12.sp, color = KestaTextMuted)
        }
    }
}

@Composable
private fun Opcion(icono: ImageVector, titulo: String, detalle: String, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier.fillMaxWidth().clip(forma).border(1.dp, KestaBorder, forma).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(KestaGreenLight), contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = null, tint = KestaGreen, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            Text(detalle, fontSize = 12.sp, color = KestaTextMuted)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = KestaTextMuted)
    }
}

@Composable
private fun CambiarContrasenaDialog(
    cambiando: Boolean,
    errorActualServidor: String?,
    onGuardar: (actual: String, nueva: String) -> Unit,
    onLimpiarErrorServidor: () -> Unit,
    onDismiss: () -> Unit,
) {
    var actual by rememberSaveable { mutableStateOf("") }
    var nueva by rememberSaveable { mutableStateOf("") }
    var confirmacion by rememberSaveable { mutableStateOf("") }
    var errores by rememberSaveable(stateSaver = ErroresSaver) { mutableStateOf(ErroresContrasena()) }
    val guardar: () -> Unit = {
        val e = validarCambioContrasena(actual, nueva, confirmacion)
        errores = e
        if (e.valido) onGuardar(actual, nueva)
    }
    AlertDialog(
        onDismissRequest = { if (!cambiando) onDismiss() },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Cambiar contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KestaPasswordField(
                    value = actual,
                    onValueChange = {
                        actual = it
                        errores = errores.copy(actual = null)
                        onLimpiarErrorServidor()
                    },
                    placeholder = "Contraseña actual",
                    error = errores.actual ?: errorActualServidor,
                    enabled = !cambiando,
                    imeAction = ImeAction.Next,
                )
                KestaPasswordField(
                    value = nueva,
                    onValueChange = {
                        nueva = it
                        errores = errores.copy(nueva = null)
                    },
                    placeholder = "Contraseña nueva (mínimo 8)",
                    error = errores.nueva,
                    enabled = !cambiando,
                    imeAction = ImeAction.Next,
                )
                KestaPasswordField(
                    value = confirmacion,
                    onValueChange = {
                        confirmacion = it
                        errores = errores.copy(confirmacion = null)
                    },
                    placeholder = "Repite la contraseña nueva",
                    error = errores.confirmacion,
                    enabled = !cambiando,
                    onDone = guardar,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = guardar, enabled = !cambiando) {
                if (cambiando) {
                    CircularProgressIndicator(color = KestaGreen, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Text("Guardar", color = KestaGreen, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !cambiando) { Text("Cancelar", color = KestaTextMuted) }
        },
    )
}

/** Guarda los errores del diálogo al girar la pantalla (tres textos opcionales). */
private val ErroresSaver = androidx.compose.runtime.saveable.listSaver<ErroresContrasena, String?>(
    save = { listOf(it.actual, it.nueva, it.confirmacion) },
    restore = { ErroresContrasena(it[0], it[1], it[2]) },
)
