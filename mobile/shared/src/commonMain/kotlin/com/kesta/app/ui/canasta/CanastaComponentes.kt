package com.kesta.app.ui.canasta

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kesta.app.core.ui.UiState
import com.kesta.app.ui.components.KestaControlShape
import com.kesta.app.ui.components.KestaPrimaryButton
import com.kesta.app.ui.components.KestaTextField
import com.kesta.app.ui.ofertas.iconoDe
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaGreenLight
import com.kesta.app.ui.theme.KestaTextMuted
import com.kesta.app.ui.theme.KestaTextPrimary
import kotlinx.coroutines.delay

/* Piezas que comparten las pantallas de canasta. */

/** Encabezado verde: flecha de volver (opcional), título, subtítulo y una acción a la derecha. */
@Composable
internal fun EncabezadoCanasta(
    titulo: String,
    subtitulo: String?,
    onVolver: (() -> Unit)?,
    accion: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(KestaGreen)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onVolver != null) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onVolver),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (!subtitulo.isNullOrBlank()) {
                Text(subtitulo, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        }
        accion()
    }
}

/** Mensaje centrado con un botón opcional (vacío, invitado, error). */
@Composable
internal fun MensajeCanasta(
    texto: String,
    boton: String? = null,
    esError: Boolean = false,
    onBoton: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        Text(
            texto,
            color = if (esError) MaterialTheme.colorScheme.error else KestaTextMuted,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
        if (boton != null) {
            Button(
                onClick = onBoton,
                shape = KestaControlShape,
                colors = ButtonDefaults.buttonColors(containerColor = KestaGreen),
            ) { Text(boton) }
        }
    }
}

@Composable
internal fun Cargando() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = KestaGreen)
    }
}

/** Pide el nombre de una canasta nueva. */
@Composable
internal fun NuevaCanastaDialog(
    ocupado: Boolean,
    onCrear: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var nombre by rememberSaveable { mutableStateOf("") }
    val valido = nombre.trim().length in 1..100
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Nueva canasta") },
        text = {
            KestaTextField(
                value = nombre,
                onValueChange = { nombre = it.take(100) },
                placeholder = "Ej. Despensa de la semana",
                imeAction = ImeAction.Done,
                onImeAction = { if (valido && !ocupado) onCrear(nombre) },
            )
        },
        confirmButton = {
            TextButton(onClick = { onCrear(nombre) }, enabled = valido && !ocupado) {
                Text("Crear", color = if (valido && !ocupado) KestaGreen else KestaTextMuted, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = KestaTextMuted) }
        },
    )
}

/** Confirmación antes de una acción que no se puede deshacer. */
@Composable
internal fun ConfirmarDialog(
    titulo: String,
    texto: String,
    accion: String,
    onConfirmar: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp),
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = onConfirmar) {
                Text(accion, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = KestaTextMuted) }
        },
    )
}

/**
 * "Agregar a canasta" desde la búsqueda. Lo principal son las canastas del usuario: cada una es una
 * tarjeta grande que agrega el producto con un toque. Crear una canasta nueva es la opción secundaria
 * y queda plegada, salvo que el usuario todavía no tenga canastas.
 * Como invitado solo ofrece iniciar sesión, porque las canastas se guardan en la cuenta.
 */
@Composable
fun AgregarACanastaDialog(
    producto: String,
    sesionIniciada: Boolean,
    canastas: UiState<List<CanastaResumenUi>>,
    ocupado: Boolean,
    onElegir: (CanastaResumenUi) -> Unit,
    onCrear: (String) -> Unit,
    onIniciarSesion: () -> Unit,
    onReintentar: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.White,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Agregar a canasta", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
                ProductoAAgregar(producto)
                if (sesionIniciada) {
                    ElegirOCrear(
                        canastas = canastas,
                        ocupado = ocupado,
                        onElegir = onElegir,
                        onCrear = onCrear,
                        onReintentar = onReintentar,
                    )
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                        Text("Cancelar", color = KestaTextMuted)
                    }
                } else {
                    Text(
                        "Inicia sesión para guardar productos en tus canastas.",
                        fontSize = 14.sp,
                        color = KestaTextMuted,
                    )
                    KestaPrimaryButton(text = "Iniciar sesión", onClick = onIniciarSesion)
                    TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Ahora no", color = KestaTextMuted)
                    }
                }
            }
        }
    }
}

/** El producto que se va a agregar, para que el usuario confirme que es el correcto. */
@Composable
private fun ProductoAAgregar(producto: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(KestaGreenLight)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(iconoDe(producto), fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Text(producto, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = KestaTextPrimary)
    }
}

@Composable
private fun ElegirOCrear(
    canastas: UiState<List<CanastaResumenUi>>,
    ocupado: Boolean,
    onElegir: (CanastaResumenUi) -> Unit,
    onCrear: (String) -> Unit,
    onReintentar: () -> Unit,
) {
    val sinCanastas = canastas is UiState.Empty
    // Sin canastas no hay nada que elegir: el formulario para crear la primera aparece abierto.
    var creando by rememberSaveable { mutableStateOf(false) }
    var nombre by rememberSaveable { mutableStateOf("") }
    val valido = nombre.trim().length in 1..100

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (canastas) {
            UiState.Idle, UiState.Loading -> Box(
                Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = KestaGreen, modifier = Modifier.size(28.dp))
            }
            UiState.Empty -> Text(
                "Todavía no tienes canastas. Ponle nombre a la primera:",
                fontSize = 14.sp,
                color = KestaTextMuted,
            )
            is UiState.Error -> Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(canastas.message, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
                TextButton(onClick = onReintentar) { Text("Reintentar", color = KestaGreen, fontWeight = FontWeight.Bold) }
            }
            is UiState.Success -> {
                Text("Elige una de tus canastas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = KestaTextMuted)
                Column(
                    Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    canastas.data.forEach { c ->
                        CanastaParaElegir(c, enabled = !ocupado) { onElegir(c) }
                    }
                }
            }
        }

        if (creando || sinCanastas) {
            KestaTextField(
                value = nombre,
                onValueChange = { nombre = it.take(100) },
                placeholder = "Ej. Despensa de la semana",
                enabled = !ocupado,
                imeAction = ImeAction.Done,
                onImeAction = { if (valido && !ocupado) onCrear(nombre) },
            )
            KestaPrimaryButton(
                text = "Crear y agregar",
                onClick = { onCrear(nombre) },
                enabled = valido,
                loading = ocupado,
            )
        } else if (canastas is UiState.Success) {
            // Opción secundaria: discreta, debajo de las canastas.
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !ocupado) { creando = true }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = KestaGreen, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Crear una canasta nueva", fontSize = 14.sp, color = KestaGreen, fontWeight = FontWeight.Medium)
            }
        }
    }
}

/** Una canasta del usuario: tarjeta grande que agrega el producto con un solo toque. */
@Composable
private fun CanastaParaElegir(canasta: CanastaResumenUi, enabled: Boolean, onClick: () -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(forma)
            .border(1.dp, KestaBorder, forma)
            .clickable(enabled = enabled, onClickLabel = "Agregar a ${canasta.nombre}", onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(KestaGreenLight),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = KestaGreen, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(canasta.nombre, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = KestaTextPrimary)
            Text(canasta.productos, fontSize = 13.sp, color = KestaTextMuted)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.size(36.dp).clip(CircleShape).background(if (enabled) KestaGreen else KestaBorder),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

/** Mensaje breve sobre la pantalla que desaparece solo a los 3 segundos. */
@Composable
fun AvisoTemporal(mensaje: String?, onOcultar: () -> Unit, modifier: Modifier = Modifier) {
    if (mensaje == null) return
    LaunchedEffect(mensaje) {
        delay(3_000)
        onOcultar()
    }
    Text(
        mensaje,
        color = Color.White,
        fontSize = 14.sp,
        modifier = modifier
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(KestaTextPrimary.copy(alpha = 0.92f))
            .clickable(onClick = onOcultar)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}
