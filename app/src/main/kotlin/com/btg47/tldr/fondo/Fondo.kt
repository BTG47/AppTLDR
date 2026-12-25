package com.btg47.tldr.fondo

import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoMesa
import kotlin.math.exp
import kotlin.math.min
import kotlin.random.Random

/** Un mundo que se abre en círculo desde ([x], [y]). [avance] va de 0 a 1. */
class Capa(val mundo: Mundo, val x: Float, val y: Float, var avance: Float)

class Onda(val x: Float, val y: Float) {
    var avance = 0f
}

/** Carta que cae sobre la mesa como estrella fugaz. */
class Meteoro(val x: Float, val cerca: Boolean, azar: Float) {
    var avance = 0f
    val duracion = 1.05f + azar * .5f
    val dx = 150 + azar * 90
    val tamano = .85f + azar * .5f
    val giro = azar * 6
}

class Golpe(val x: Float, val tamano: Float, val giro: Float) {
    var avance = 0f
}

/**
 * El movimiento del fondo, sin nada de dibujo. Las medidas son las del diseño: 384 de ancho
 * por 832 de alto, con el horizonte anclado abajo.
 */
class Fondo {
    var tiempo = 6f
        private set
    val capas = mutableListOf(Capa(MundoMesa, INICIO_X, INICIO_Y, 1f))
    val ondas = mutableListOf<Onda>()
    val lluvia = mutableListOf<Meteoro>()
    val golpes = mutableListOf<Golpe>()

    /** Cuánto ha corrido la cinta. Avanza siempre y acelera con cada decisión. */
    var cinta = 0f
        private set
    private var prisa = 0f

    private val vaivenX = Resorte(rigidez = 70f, amortiguacion = 9f)
    private val vaivenY = Resorte(rigidez = 110f, amortiguacion = 11f)
    private var arrastre = 0f
    val mecidaX get() = vaivenX.valor
    val mecidaY get() = vaivenY.valor
    val paralaje get() = arrastre + vaivenX.valor

    /** En la mesa, unas cartas pasan por delante de los mazos; fuera de ella, todas van al fondo. */
    var enMesa = true
        private set
    private var faltaParaCaer = .4f
    private var caidas = 0

    fun abre(mundo: Mundo, x: Float, y: Float, inmediato: Boolean) {
        if (inmediato) capas.clear()
        capas += Capa(mundo, x, y, if (inmediato) 1f else 0f)
    }

    /** Una decisión empuja el fondo hacia donde salió la tarjeta. [dx]: 1 derecha, -1 izquierda, 0 arriba. */
    fun empuja(dx: Int) {
        vaivenX.velocidad += dx * 520
        vaivenY.velocidad += if (dx == 0) -300f else 110f
        prisa += if (dx == 0) 420 else 620
        ondas += if (dx == 0) Onda(ANCHO / 2, 640f) else Onda(if (dx > 0) ANCHO else 0f, 520f)
    }

    fun cae(x: Float) {
        if (lluvia.size < 7) lluvia += Meteoro(x, cerca = ++caidas % 3 == 0, Random.nextFloat())
    }

    /** [arrastreTarjeta]: cuánto se ha movido la tarjeta de enfrente; el fondo la sigue apenas. */
    fun avanza(dt: Float, arrastreTarjeta: Float, enMesa: Boolean) {
        tiempo += dt
        this.enMesa = enMesa
        vaivenX.avanza(0f, dt, .01f)
        vaivenY.avanza(0f, dt, .01f)
        prisa *= exp(-dt * 3.2f)
        cinta += (22 + prisa) * dt
        arrastre += (arrastreTarjeta * .07f - arrastre) * min(1f, dt * 9)
        ondas.removeAll { it.avance += dt / .6f; it.avance >= 1 }
        capas.forEach { it.avance = min(1f, it.avance + dt / .55f) }
        val completa = capas.indexOfLast { it.avance >= 1 }
        repeat(completa) { capas.removeAt(0) }
        if (enMesa) llueve(dt)
        lluvia.removeAll {
            it.avance += dt / it.duracion
            val choca = it.avance >= 1
            if (choca) {
                golpes += Golpe(it.x, it.tamano, it.giro)
                vaivenY.velocidad -= 16 * it.tamano
            }
            choca
        }
        golpes.removeAll { it.avance += dt / .75f; it.avance >= 1 }
    }

    private fun llueve(dt: Float) {
        faltaParaCaer -= dt
        if (faltaParaCaer < 0) {
            faltaParaCaer = .55f + Random.nextFloat() * .9f
            cae(24 + Random.nextFloat() * 340)
        }
    }

    /** Sin animaciones, todo queda en reposo. */
    fun aquieta() {
        ondas.clear()
        lluvia.clear()
        golpes.clear()
        arrastre = 0f
        prisa = 0f
        vaivenX.fija(0f)
        vaivenY.fija(0f)
        while (capas.size > 1) capas.removeAt(0)
        capas.single().avance = 1f
    }

    companion object {
        const val ANCHO = 384f
        const val ALTO = 832f

        /** El botón Inicio, de donde sale el círculo al regresar a la mesa. */
        const val INICIO_X = 115f
        const val INICIO_Y = 780f
    }
}
