package com.btg47.tldr.inicio

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

private const val MUESTRAS = 5
private const val QUIETO_MS = 70L

/**
 * El dedo mueve la tarjeta de enfrente desde el primer pixel. Vive en el tablero y no en cada tarjeta para que
 * las coordenadas no se muevan con ella y la siguiente responda en cuanto la anterior sale.
 */
fun Modifier.gestoDeTarjeta(estado: EstadoInicio) = pointerInput(estado) {
    awaitEachGesture {
        val inicio = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        // El toque que salta el relevo llega ya consumido
        if (inicio.isConsumed) return@awaitEachGesture
        val tarjeta = estado.toma() ?: return@awaitEachGesture
        // En la segunda pasada del mismo evento ya se sabe si lo tomó un botón de la tarjeta
        awaitPointerEvent(PointerEventPass.Main)
        val enBoton = inicio.isConsumed
        val velocidad = Velocidad()
        velocidad.anota(inicio.uptimeMillis, tarjeta.x, tarjeta.y)
        var arrastra = false
        while (true) {
            val cambio = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == inicio.id }
            // Un dedo que se levanta ya consumido es Android quedándose con el gesto, por ejemplo para regresar
            if (cambio == null || cambio.isConsumed && !cambio.pressed) {
                estado.cancela()
                return@awaitEachGesture
            }
            if (cambio.changedToUp()) {
                if (arrastra) {
                    cambio.consume()
                    velocidad.cierra(cambio.uptimeMillis)
                    estado.suelta(velocidad.x, velocidad.y)
                } else {
                    estado.cancela()
                    // Pudo dejar de ser la de enfrente si se deshizo con otro dedo
                    if (!enBoton && tarjeta === estado.mano.firstOrNull()) tarjeta.abierta = !tarjeta.abierta && tarjeta.seCorta
                }
                return@awaitEachGesture
            }
            val recorrido = cambio.position - inicio.position
            if (!arrastra && recorrido.getDistance() > viewConfiguration.touchSlop) {
                // Expandida, arriba y abajo son del texto; si se abrió desde una fila y el texto está arriba, bajar la cierra
                val cierra = tarjeta.deFila && recorrido.y > 0 && tarjeta.desliza.value == 0
                if ((tarjeta.abierta || tarjeta.paso != null) && abs(recorrido.y) > abs(recorrido.x) && !cierra) {
                    estado.cancela()
                    return@awaitEachGesture
                }
                arrastra = true
            }
            // Desde aquí el gesto ya no es un toque: los botones lo sueltan
            if (arrastra) cambio.consume()
            estado.arrastra(recorrido.x / density, recorrido.y / density)
            velocidad.anota(cambio.uptimeMillis, tarjeta.x, tarjeta.y)
        }
    }
}

/** Velocidad de los últimos movimientos; si el dedo se detuvo antes de soltar, es cero. */
internal class Velocidad {
    private val tiempos = LongArray(MUESTRAS)
    private val xs = FloatArray(MUESTRAS)
    private val ys = FloatArray(MUESTRAS)
    private var total = 0
    var x = 0f
        private set
    var y = 0f
        private set

    fun anota(ms: Long, px: Float, py: Float) {
        val i = total++ % MUESTRAS
        tiempos[i] = ms
        xs[i] = px
        ys[i] = py
    }

    fun cierra(ms: Long) {
        val ultima = (total - 1) % MUESTRAS
        if (ms - tiempos[ultima] > QUIETO_MS) return
        val primera = if (total > MUESTRAS) total % MUESTRAS else 0
        val segundos = (ms - tiempos[primera]).coerceAtLeast(8) / 1000f
        x = (xs[ultima] - xs[primera]) / segundos
        y = (ys[ultima] - ys[primera]) / segundos
    }
}
