package com.kesta.app.ui.components

import androidx.compose.runtime.Composable

@Composable
actual fun ManejarAtras(enabled: Boolean, onAtras: () -> Unit) {
    // iOS no tiene botón atrás del sistema: cada pantalla ya tiene su flecha "Volver".
}
