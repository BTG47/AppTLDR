package com.btg47.tldr.inicio

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput

/** Antes de este tiempo, mover el dedo gira el globo; después, pasa de una etiqueta a otra. */
private const val ELIGE_MS = 180L

private enum class Modo { Toque, Elige, Gira }

/**
 * Presionar enfoca una etiqueta, con el dedo abajo se puede pasar a otra y se abre al soltar; soltar fuera cancela.
 * Si no caben todas, mover el dedo pronto gira el globo.
 */
internal fun Modifier.gestoDeLlavero(estado: EstadoInicio, medidas: Medidas) = pointerInput(estado, medidas) {
    val unidad = medidas.escala * density
    val llavero = estado.llavero
    awaitEachGesture {
        val inicio = awaitFirstDown(requireUnconsumed = true)
        if (estado.abierto != null) return@awaitEachGesture
        val primera = llavero.bajo(inicio.position.x / unidad, inicio.position.y / unidad)
        if (primera == null) {
            estado.tocaGlobo(inicio.position.x / unidad, inicio.position.y / unidad)
            return@awaitEachGesture
        }
        estado.enfoca(primera)
        val velocidad = Velocidad()
        val desde = llavero.rollo
        var modo = Modo.Toque
        while (true) {
            val cambio = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == inicio.id }
            if (cambio == null || cambio.isConsumed) {
                if (modo == Modo.Gira) estado.sueltaGiro(0f)
                estado.enfoca(null)
                return@awaitEachGesture
            }
            val x = cambio.position.x / unidad
            val y = cambio.position.y / unidad
            if (cambio.changedToUp()) {
                cambio.consume()
                if (modo == Modo.Gira) {
                    velocidad.cierra(cambio.uptimeMillis)
                    estado.sueltaGiro(velocidad.y)
                    return@awaitEachGesture
                }
                val elegida = llavero.bajo(x, y)
                if (elegida != null && elegida === llavero.enfocada) estado.abre(elegida.newsletter)
                estado.enfoca(null)
                return@awaitEachGesture
            }
            val recorrido = cambio.position - inicio.position
            if (modo == Modo.Toque) modo = when {
                cambio.uptimeMillis - inicio.uptimeMillis > ELIGE_MS -> Modo.Elige
                recorrido.getDistance() <= viewConfiguration.touchSlop -> Modo.Toque
                llavero.tope > 0 -> Modo.Gira
                else -> Modo.Elige
            }
            if (modo == Modo.Elige) estado.enfoca(llavero.bajo(x, y), vibracion = true)
            if (modo == Modo.Gira) {
                estado.enfoca(null)
                estado.gira(desde + recorrido.y / unidad)
                velocidad.anota(cambio.uptimeMillis, 0f, llavero.rollo)
            }
        }
    }
}
