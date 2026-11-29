package com.kesta.app.ui.components


import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kesta.app.ui.theme.KestaBorder
import com.kesta.app.ui.theme.KestaGold
import com.kesta.app.ui.theme.KestaGreen
import com.kesta.app.ui.theme.KestaTextMuted
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

/** Pestañas de la barra inferior */
enum class KestaTab { INICIO, UBICACION, CANASTA, PERFIL }


@Composable
fun KestaBottomBar(
    selected: KestaTab?,
    onInicio: () -> Unit,
    onUbicacion: () -> Unit,
    onReportar: () -> Unit,
    onCanasta: () -> Unit,
    onPerfil: () -> Unit,
    modifier: Modifier = Modifier,
    expandida: Boolean = true,
    /** Cuántas canastas tiene el usuario: se muestra en el ícono del carrito (0 = sin indicador). */
    canastas: Int = 0,
    /**
     * Contador que sube cada vez que se agrega un producto a una canasta. Cuando cambia, el carrito
     * se anima para confirmar que el producto se agregó.
     */
    pulsoCanasta: Int = 0,
) {
    val animacion = rememberAnimacionCanasta(pulsoCanasta)
    // Mientras se anima, la barra se muestra completa aunque el usuario haya hecho scroll.
    val completa = expandida || animacion.activa

    val progreso by animateFloatAsState(
        targetValue = if (completa) 1f else 0f,
        animationSpec = tween(durationMillis = 800),
        label = "barraInferior",
    )

    Surface(modifier = modifier.fillMaxWidth(), color = Color.Transparent) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Qué tan lejos está cada opción del botón central, para que al juntarse se deslicen hacia él.
            val ancho = maxWidth - 20.dp
            val hueco = (ancho - (TAB * 4 + BOTON)) / 4
            val distanciaExterna = ancho / 2 - TAB / 2
            val distanciaInterna = ancho / 2 - (TAB + hueco + TAB / 2)

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(CAPSULA)
                    .graphicsLayer {
                        alpha = progreso
                        val escala = 0.3f + 0.7f * progreso
                        scaleX = escala
                    }
                    .shadow(10.dp, CircleShape)
                    .background(Color.White, CircleShape)
                    .border(1.dp, KestaBorder, CircleShape),
            )

            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BarTab(Icons.Filled.Home, "Inicio", selected == KestaTab.INICIO, completa, onInicio,
                    Modifier.juntarHaciaElCentro(progreso, distanciaExterna))
                BarTab(Icons.Filled.Place, "Ubicación", selected == KestaTab.UBICACION, completa, onUbicacion,
                    Modifier.juntarHaciaElCentro(progreso, distanciaInterna))
                ReportButton(onReportar)
                CanastaTab(
                    selected = selected == KestaTab.CANASTA,
                    habilitada = completa,
                    canastas = canastas,
                    animacion = animacion,
                    onClick = onCanasta,
                    modifier = Modifier.juntarHaciaElCentro(progreso, -distanciaInterna),
                )
                BarTab(Icons.Filled.Person, "Perfil", selected == KestaTab.PERFIL, completa, onPerfil,
                    Modifier.juntarHaciaElCentro(progreso, -distanciaExterna))
            }
        }
    }
}

private val TAB = 50.dp
private val BOTON = 60.dp
private val CAPSULA = 64.dp

private fun Modifier.juntarHaciaElCentro(progreso: Float, distancia: Dp): Modifier = graphicsLayer {
    translationX = (1f - progreso) * distancia.toPx()
    alpha = progreso
    val escala = 0.4f + 0.6f * progreso
    scaleX = escala
    scaleY = escala
}

@Composable
private fun BarTab(
    icon: ImageVector,
    description: String,
    selected: Boolean,
    /** Con la barra juntada las opciones no se pueden tocar aunque estén debajo del botón. */
    habilitada: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(TAB)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) KestaGreen.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(enabled = !selected && habilitada, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (selected) KestaGreen else KestaTextMuted,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** Estado de la animación del carrito: rebote, sacudida y un anillo que se expande. */
private class AnimacionCanasta {
    val rebote = Animatable(1f)
    val giro = Animatable(0f)
    /** 0 -> 1 mientras el anillo crece; en reposo vale 1 (invisible). */
    val anillo = Animatable(1f)
    var activa by mutableStateOf(false)
}

/**
 * Anima el carrito cada vez que [pulso] cambia. No se anima al aparecer la barra (por ejemplo al
 * cambiar de pantalla con un pulso que ya existía), solo cuando cambia mientras está visible.
 */
@Composable
private fun rememberAnimacionCanasta(pulso: Int): AnimacionCanasta {
    val animacion = remember { AnimacionCanasta() }
    var ultimo by remember { mutableIntStateOf(pulso) }
    LaunchedEffect(pulso) {
        if (pulso == ultimo) return@LaunchedEffect
        ultimo = pulso
        animacion.activa = true
        coroutineScope {
            launch {
                animacion.anillo.snapTo(0f)
                animacion.anillo.animateTo(1f, tween(durationMillis = 700))
            }
            launch {
                animacion.giro.snapTo(0f)
                animacion.giro.animateTo(
                    0f,
                    keyframes {
                        durationMillis = 500
                        -14f at 100
                        12f at 200
                        -8f at 300
                        4f at 400
                    },
                )
            }
            animacion.rebote.snapTo(1f)
            animacion.rebote.animateTo(1.35f, tween(durationMillis = 150))
            animacion.rebote.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium))
        }
        // Deja ver la palomita del indicador un momento antes de volver al número de canastas.
        delay(600)
        animacion.activa = false
    }
    return animacion
}

/**
 * Pestaña del carrito: igual que las demás, más el número de canastas del usuario y la animación de
 * "producto agregado" (el carrito rebota y se sacude, un anillo verde se expande y el indicador
 * muestra una palomita verde).
 */
@Composable
private fun CanastaTab(
    selected: Boolean,
    habilitada: Boolean,
    canastas: Int,
    animacion: AnimacionCanasta,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val descripcion = when (canastas) {
        0 -> "Mi canasta"
        1 -> "Mi canasta, 1 canasta"
        else -> "Mi canasta, $canastas canastas"
    }
    Box(modifier = modifier.size(TAB), contentAlignment = Alignment.Center) {
        // Anillo que se expande y se desvanece al agregar un producto.
        Box(
            Modifier
                .size(40.dp)
                .graphicsLayer {
                    val p = animacion.anillo.value
                    scaleX = 1f + 0.6f * p
                    scaleY = 1f + 0.6f * p
                    alpha = 1f - p
                }
                .border(2.dp, KestaGreen, CircleShape),
        )
        Box(
            modifier = Modifier
                .size(TAB)
                .clip(RoundedCornerShape(18.dp))
                .background(if (selected) KestaGreen.copy(alpha = 0.12f) else Color.Transparent)
                .clickable(enabled = !selected && habilitada, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.ShoppingCart,
                contentDescription = descripcion,
                tint = if (selected || animacion.activa) KestaGreen else KestaTextMuted,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = animacion.rebote.value
                        scaleY = animacion.rebote.value
                        rotationZ = animacion.giro.value
                    },
            )
        }
        if (canastas > 0 || animacion.activa) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = 4.dp)
                    .graphicsLayer {
                        scaleX = animacion.rebote.value
                        scaleY = animacion.rebote.value
                    }
                    .defaultMinSize(minWidth = 18.dp, minHeight = 18.dp)
                    .clip(CircleShape)
                    .background(if (animacion.activa) KestaGreen else KestaGold)
                    .border(1.5.dp, Color.White, CircleShape)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when {
                        animacion.activa -> "✓"
                        canastas > 9 -> "9+"
                        else -> canastas.toString()
                    },
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ReportButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(BOTON)
            .clip(CircleShape)
            .background(Color.White)
            .background(KestaGold.copy(alpha = 0.20f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(50.dp).clip(CircleShape).background(KestaGold),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Reportar precio",
                tint = Color.White,
                modifier = Modifier.size(36.dp),
            )
        }
    }
}

/** Detecta hacia dónde hace scroll el usuario */
class ControlBarraInferior : NestedScrollConnection {
    var expandida by mutableStateOf(true)
        private set

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        // El umbral evita que un temblor pequeño del dedo cambie la barra.
        if (available.y < -UMBRAL_SCROLL) expandida = false
        else if (available.y > UMBRAL_SCROLL) expandida = true
        return Offset.Zero
    }
}

private const val UMBRAL_SCROLL = 8f

@Composable
fun rememberControlBarraInferior(): ControlBarraInferior = remember { ControlBarraInferior() }