package com.btg47.tldr.inicio

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.btg47.tldr.fondo.Fondo
import com.btg47.tldr.fondo.PintaFondo
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.LetraContenida
import com.btg47.tldr.ui.mundo

@Composable
fun Inicio(inicial: Revision, enEspera: ResumenEnEspera? = null) {
    val quieto = animacionesDesactivadas()
    val haptica by rememberUpdatedState(LocalHapticFeedback.current)
    val estado = remember(inicial) {
        EstadoInicio(inicial, Fondo(), quieto) { haptica.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    }
    LaunchedEffect(estado, quieto) { estado.quieto = quieto }
    if (!quieto) Reloj(estado)

    BoxWithConstraints(Modifier.fillMaxSize().background(Colores.Fondo)) {
        val densidad = LocalDensity.current
        val barras = WindowInsets.systemBars
        val barraArriba = with(densidad) { barras.getTop(this).toDp() }
        val barraAbajo = with(densidad) { barras.getBottom(this).toDp() }
        val medidas = remember(maxWidth, maxHeight, barraArriba, barraAbajo) {
            Medidas(maxWidth, maxHeight, barraArriba, barraAbajo)
        }
        val toque = remember { Toque() }
        BackHandler(enabled = estado.abierto != null) { estado.regresa(Fondo.ANCHO / 2, 690f) }

        Box(Modifier.fillMaxSize().anotaToques(estado, toque, medidas)) {
            Escenario(estado, medidas)
            LetraContenida { Mesa(estado, medidas, toque) }
            Delante(estado, medidas)
            Relevo(estado, medidas)
            Tablero(estado, medidas)
            Cunas(estado, medidas)
            LetraContenida { Pie(estado, medidas, toque, enEspera) }
        }
    }
}

/** El último lugar tocado, en las medidas del fondo: de ahí se abren los círculos. */
class Toque {
    var x = Fondo.ANCHO / 2
    var y = 690f
}

/** Mueve todo mientras la app está visible. Al ocultarla se detiene y al volver sigue donde iba. */
@Composable
private fun Reloj(estado: EstadoInicio) {
    val dueno = LocalLifecycleOwner.current
    LaunchedEffect(estado, dueno) {
        dueno.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var antes = withFrameNanos { it }
            while (true) withFrameNanos { ahora ->
                estado.avanza(((ahora - antes) / 1e9f).coerceIn(0f, .032f))
                antes = ahora
            }
        }
    }
}

/** Ve cada toque antes que nadie: guarda dónde fue y salta el relevo. */
private fun Modifier.anotaToques(estado: EstadoInicio, toque: Toque, medidas: Medidas) = pointerInput(estado, medidas) {
    val unidad = medidas.escala * density
    awaitEachGesture {
        val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        toque.x = abajo.position.x / unidad
        toque.y = abajo.position.y / unidad
        // El toque que salta el relevo no hace nada más
        if (estado.saltaRelevo()) abajo.consume()
    }
}

@Composable
private fun Escenario(estado: EstadoInicio, medidas: Medidas) {
    val letras = rememberTextMeasurer()
    val pinta = remember(letras) { PintaFondo(letras) }
    Canvas(
        Modifier.fillMaxSize().pointerInput(estado, medidas) {
            detectTapGestures {
                val x = it.x / density / medidas.escala
                val y = it.y / density / medidas.escala - medidas.bajaFondo
                if (y in 610f..702f) estado.tocaHorizonte(x)
            }
        },
    ) {
        estado.cuadro
        enUnidades(medidas) { with(pinta) { pinta(estado.fondo, medidas.bajaFondo, medidas.arriba.value / medidas.escala) } }
    }
}

/** Cartas que pasan por delante de los mazos de la mesa. */
@Composable
private fun Delante(estado: EstadoInicio, medidas: Medidas) {
    if (estado.abierto != null) return
    val letras = rememberTextMeasurer()
    val pinta = remember(letras) { PintaFondo(letras) }
    Canvas(Modifier.fillMaxSize()) {
        estado.cuadro
        enUnidades(medidas) { with(pinta) { pintaDelante(estado.fondo, medidas.bajaFondo) } }
    }
}

internal inline fun DrawScope.enUnidades(medidas: Medidas, crossinline dibuja: DrawScope.() -> Unit) =
    scale(medidas.escala * density, Offset.Zero) { dibuja() }

/** Las tarjetas del mazo abierto y las que van saliendo, de atrás hacia adelante. */
@Composable
private fun Tablero(estado: EstadoInicio, medidas: Medidas) {
    val frente = estado.mano.firstOrNull()
    Box(
        Modifier
            .offset(20.dp, medidas.tarjetaArriba)
            .size(medidas.tarjetaAncho, medidas.tarjetaAlto)
            .then(if (frente != null) Modifier.gestoDeTarjeta(estado) else Modifier),
    ) {
        for (i in estado.mano.indices.reversed()) {
            val tarjeta = estado.mano[i]
            key(tarjeta.turno) { Tarjeta(tarjeta, estado, lugar = i) }
        }
        estado.salientes.forEach { key(it.turno) { Tarjeta(it, estado, lugar = -1) } }
    }
}

@Composable
private fun BoxScope.Relevo(estado: EstadoInicio, medidas: Medidas) {
    val newsletter = estado.relevo ?: return
    NombreQueCruza(newsletter.mundo, estado.revision.mazo(newsletter).size, estado, medidas)
}

/** Contador, Después o el acceso a En espera, y la navegación. */
@Composable
private fun Pie(estado: EstadoInicio, medidas: Medidas, toque: Toque, enEspera: ResumenEnEspera?) {
    val abierto = estado.abierto
    val porVer = abierto?.let { estado.revision.mazo(it).size } ?: estado.revision.porVer
    Box(Modifier.offset(y = medidas.linea).fillMaxWidth().height(48.dp).graphicsLayer {
        estado.cuadro
        // En el relevo entra junto con las tarjetas
        alpha = if (estado.relevo != null) ((estado.tiempoRelevo - .95f) / .3f).coerceIn(0f, 1f) else 1f
    }) {
        PorVer(porVer)
        if (abierto != null) {
            Despues { estado.mano.firstOrNull()?.let { estado.decide(it, Decision.Despues) } }
        } else if (enEspera != null) {
            PlacaEnEspera(enEspera, estado)
        }
    }
    Navegacion(medidas) { estado.regresa(toque.x, toque.y) }
}
