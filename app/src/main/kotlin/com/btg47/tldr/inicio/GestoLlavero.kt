package com.btg47.tldr.inicio

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/** Antes de este tiempo, mover el dedo gira el globo; después, pasa de una etiqueta a otra. */
private const val ELIGE_MS = 180L

private enum class Modo { Toque, Elige, Gira }

/**
 * Presionar enfoca una etiqueta, con el dedo abajo se puede pasar a otra y se abre al soltar; soltar fuera cancela.
 * Si no caben todas, mover el dedo pronto gira el globo.
 */
internal fun Modifier.gestoDeLlavero(estado: EstadoInicio, medidas: Medidas) =
    pasaElRaton(estado, medidas).pointerInput(estado, estado.llavero, medidas) { atiende(estado, medidas) }

private suspend fun PointerInputScope.atiende(estado: EstadoInicio, medidas: Medidas) {
    val unidad = medidas.escala * density
    val llavero = estado.llavero
    awaitEachGesture {
        val inicio = awaitFirstDown(requireUnconsumed = true)
        if (!estado.seJala) return@awaitEachGesture
        // En "Terminaste por hoy" no hay etiquetas que tocar
        val primera = if (estado.pantalla == Pantalla.Mesa) llavero.bajo(inicio.position.x / unidad, inicio.position.y / unidad) else null
        if (primera == null) {
            estado.tocaGlobo(inicio.position.x / unidad, inicio.position.y / unidad)
            jala(estado, inicio, unidad)
            return@awaitEachGesture
        }
        estado.enfoca(primera)
        val velocidad = Velocidad()
        llavero.tomaGiro()
        var modo = Modo.Toque
        while (true) {
            val cambio = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == inicio.id }
            // También termina si mientras tanto se abrió un mazo que esperaba su turno
            if (cambio == null || cambio.isConsumed || estado.pantalla != Pantalla.Mesa) {
                estado.sueltaGiro(0f)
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
                estado.sueltaGiro(0f)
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
                estado.gira(recorrido.y / unidad)
                velocidad.anota(cambio.uptimeMillis, 0f, llavero.rollo)
            }
        }
    }
}

/** Fuera de las etiquetas, jalar hacia abajo actualiza. */
private suspend fun AwaitPointerEventScope.jala(estado: EstadoInicio, inicio: PointerInputChange, unidad: Float) {
    var jalando = false
    var cancelado = true
    try {
        while (true) {
            val cambio = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == inicio.id }
            if (cambio == null || cambio.isConsumed || !estado.seJala) return
            if (cambio.changedToUp()) {
                cancelado = false
                return
            }
            val recorrido = cambio.position - inicio.position
            if (!jalando && recorrido.y > viewConfiguration.touchSlop && recorrido.y > abs(recorrido.x)) {
                jalando = true
                estado.tomaJalon()
            }
            if (jalando) estado.jala(recorrido.y / unidad)
        }
    } finally {
        // También si la pantalla cambia de medidas con el dedo abajo
        if (jalando) estado.sueltaJalon(cancelado)
    }
}

/** Con ratón, la etiqueta que está debajo se enfoca sin presionar. */
private fun Modifier.pasaElRaton(estado: EstadoInicio, medidas: Medidas) = pointerInput(estado, medidas) {
    val unidad = medidas.escala * density
    awaitPointerEventScope {
        while (true) {
            val evento = awaitPointerEvent()
            val raton = evento.changes.first()
            if (raton.type != PointerType.Mouse || raton.pressed || !estado.llavero.enMesa || estado.pantalla != Pantalla.Mesa) continue
            when (evento.type) {
                PointerEventType.Enter, PointerEventType.Move ->
                    estado.enfoca(estado.llavero.bajo(raton.position.x / unidad, raton.position.y / unidad))
                PointerEventType.Exit -> estado.enfoca(null)
            }
        }
    }
}
