package com.btg47.tldr.fondo

import kotlin.math.PI
import kotlin.math.roundToInt

private const val VUELTA = (2 * PI).toFloat()

/** Lo que ocupa un diente, en radianes. */
private const val DIENTE = VUELTA / Engranaje.DIENTES

/** El engranaje de Config. Gira solo; al elegir la hora obedece al dedo y siempre descansa con un diente bajo la flecha. */
class Engranaje {
    private val giro = Resorte(valor = .3f, rigidez = 210f, amortiguacion = 19f)

    /** En radianes; crece hacia la derecha. */
    val angulo get() = giro.valor
    var eligiendo = false
        private set
    private var enDedo = false
    private var tomado = 0f

    /** El ángulo en que descansaba al empezar a elegir. */
    private var cero = 0f

    /** Cuántos dientes ha avanzado desde que se empezó a elegir. */
    val dientes get() = ((angulo - cero) / DIENTE).roundToInt()

    fun elige() {
        // La flecha apunta a lo más alto; el centro de cada diente está a medio paso
        cero = -VUELTA / 4 - (((-VUELTA / 4 - angulo) / DIENTE - .5f).roundToInt() + .5f) * DIENTE
        giro.velocidad = 0f
        eligiendo = true
    }

    fun deja() {
        eligiendo = false
        enDedo = false
        giro.velocidad = 0f
    }

    fun toma() {
        enDedo = true
        tomado = angulo
        giro.velocidad = 0f
    }

    /** [recorrido]: cuánto se ha movido el dedo a los lados desde que lo tomó. */
    fun gira(recorrido: Float) {
        giro.valor = tomado + recorrido / RADIO
    }

    fun suelta(velocidad: Float) {
        enDedo = false
        giro.velocidad = velocidad / RADIO
    }

    /** Un diente más o menos: empieza ya pasado de la mitad, para que la hora cambie al tocar el botón. */
    fun pasa(cuantos: Int) = giro.fija(cero + (dientes + cuantos * .55f) * DIENTE)

    fun avanza(dt: Float, prisa: Float) {
        when {
            !eligiendo -> giro.valor += (.055f + prisa * .0009f) * dt
            !enDedo -> giro.avanza(cero + ((angulo + giro.velocidad * .1f - cero) / DIENTE).roundToInt() * DIENTE, dt, .0002f)
        }
    }

    fun aquieta() {
        if (eligiendo && !enDedo) giro.fija(cero + dientes * DIENTE)
    }

    companion object {
        const val DIENTES = 48
        const val RADIO = 336f
        const val CENTRO_X = 250f
        const val CENTRO_Y = 1012f
    }
}
