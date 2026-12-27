package com.btg47.tldr.fondo

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * El globo de la mesa. Con [avance] 0 asoma por la izquierda y es el aro del llavero; con 1 rodó hasta abajo
 * y coincide con el horizonte de los demás mundos.
 */
class Globo {
    var avance = 0f
        private set
    var x = 0f
        private set
    var y = 0f
        private set
    var radio = RADIO_MESA
        private set

    /** Hacia dónde apunta su borde visible, en radianes. */
    var giro = 0f
        private set

    /** [centro]: altura del borde en la mesa. [baja]: lo que se corre el horizonte en esta pantalla. */
    fun coloca(avance: Float, centro: Float, baja: Float, paralaje: Float, mecida: Float) {
        this.avance = avance
        giro = -avance * CUARTO
        radio = mezcla(RADIO_MESA, RADIO, avance)
        val bordeX = mezcla(BORDE_MESA + paralaje * .12f, CENTRO_X + paralaje * .6f, avance)
        val bordeY = mezcla(centro, CENTRO_Y - RADIO + baja - mecida, avance) - sin(avance * PI.toFloat()) * 30
        x = bordeX - radio * cos(giro)
        y = bordeY - radio * sin(giro)
    }

    /** Punto a [d] radianes de donde apunta el globo y a [alza] de su borde. */
    fun bordeX(d: Float, alza: Float = 0f) = x + (radio + alza) * cos(giro + d)
    fun bordeY(d: Float, alza: Float = 0f) = y + (radio + alza) * sin(giro + d)

    /** Dónde choca una carta que cae sobre [a], de 24 a 364 a lo ancho del horizonte. */
    fun lugar(a: Float) = mezcla(((a - 24) / 340 - .5f) * ALCANCE, asin(((a - CENTRO_X) / RADIO).coerceIn(-1f, 1f)), avance)

    companion object {
        const val RADIO = 1200f
        const val CENTRO_X = 262f
        const val CENTRO_Y = 1864f
        const val RADIO_MESA = 560f
        const val BORDE_MESA = 42f

        /** Cuánto del borde se ve en la mesa, en radianes. */
        const val ALCANCE = .74f
        const val CUARTO = (PI / 2).toFloat()
    }
}
