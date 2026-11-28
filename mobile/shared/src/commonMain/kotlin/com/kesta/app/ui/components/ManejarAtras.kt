package com.kesta.app.ui.components

import androidx.compose.runtime.Composable

/**
 * Intercepta el botón (o gesto) "atrás" del sistema mientras [enabled] sea true y llama a [onAtras].
 * Con [enabled] en false el sistema actúa como siempre (en el Inicio, cerrar la app).
 *
 * En Android usa el BackHandler de androidx.activity; en iOS no hace nada, porque no hay botón atrás.
 */
@Composable
expect fun ManejarAtras(enabled: Boolean = true, onAtras: () -> Unit)
