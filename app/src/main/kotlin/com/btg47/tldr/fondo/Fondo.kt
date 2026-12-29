package com.btg47.tldr.fondo

import androidx.compose.ui.graphics.Color
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoMesa
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.random.Random

/**
 * Un mundo que se abre en círculo desde ([x], [y]). [avance] va de 0 a 1; por debajo de 0 todavía espera su turno.
 * [letrero]: lo que dice su cinta. [avisa]: su cinta cambia por [Fondo.aviso] cuando hay uno.
 */
class Capa(val mundo: Mundo, val x: Float, val y: Float, var avance: Float, val letrero: String = mundo.nombre, val avisa: Boolean = false)

class Onda(val x: Float, val y: Float) {
    var avance = 0f
}

/** Carta que cae sobre la mesa como estrella fugaz. */
class Meteoro(val x: Float, val cerca: Boolean, azar: Float, var avance: Float) {
    val duracion = 2f + azar * .9f
    val dx = 150 + azar * 90
    val tamano = .85f + azar * .5f
    val giro = azar * 6
}

/** Un listón de Guardado, colgado del horizonte: se mece como un péndulo que tarda en detenerse. */
class Liston(lugar: Int) {
    val x = 132 + lugar * 21.5f

    /** En radianes. */
    val giro = Resorte(rigidez = 62f, amortiguacion = 3.4f)
}

class Golpe(val x: Float, val tamano: Float, val giro: Float) {
    var avance = 0f
}

/** El océano de un mazo dentro de la luna. [nivel] va de 0, vacío, a 1. */
class Marea(val nivel: Resorte) {
    var mundo: Mundo = MundoMesa
}

/**
 * El movimiento del fondo, sin nada de dibujo. Las medidas son las del diseño: 384 de ancho
 * por 832 de alto, con el horizonte anclado abajo.
 */
class Fondo {
    var tiempo = 6f
        private set
    val capas = mutableListOf(Capa(MundoMesa, INICIO_X, INICIO_Y, 1f, avisa = true))
    val ondas = mutableListOf<Onda>()
    val lluvia = mutableListOf<Meteoro>()
    val golpes = mutableListOf<Golpe>()

    /** Los de Guardado, y el color de cada noticia guardada, hasta donde alcancen. */
    val listones = List(LISTONES) { Liston(it) }
    var guardadas: List<Color> = emptyList()

    val engranaje = Engranaje()

    /** El aro del llavero, donde chocan las cartas. */
    val globo = Globo()
    var mareas: List<Marea> = emptyList()

    /** Altura del centro de la luna en la mesa. */
    var alturaLuna = 398f

    /** Hacia qué etiqueta mira la mesa y cuánto se ha girado el globo: la luna y las estrellas se corren con ellos. */
    var camara = 0f
    var rollo = 0f

    /** Una carta chocó con el globo; recibe su tamaño. */
    var alChocar: (Float) -> Unit = {}

    /** Cuánto ha corrido la cinta. Avanza siempre y acelera con cada decisión. */
    var cinta = 0f
        private set
    private var prisa = 0f

    /** Al terminar por hoy, el horizonte sube. */
    var terminado = false
    var alza = 0f
        private set

    /** Lo que dice la cinta en lugar de su letrero, en los mundos que avisan. */
    var aviso: String? = null

    /** Cuánto baja la cinta de la mesa al jalarla. */
    val jalon = Resorte(rigidez = 330f, amortiguacion = 26f)
    var jalando = false

    private val vaivenX = Resorte(rigidez = 70f, amortiguacion = 9f)
    private val vaivenY = Resorte(rigidez = 110f, amortiguacion = 11f)
    private var arrastre = 0f
    val mecidaX get() = vaivenX.valor
    val mecidaY get() = vaivenY.valor
    val paralaje get() = arrastre + vaivenX.valor

    /** En la mesa, unas cartas pasan por delante de las etiquetas; fuera de ella, todas van al fondo. */
    var enMesa = true
        private set
    private var faltaParaCaer = .4f
    private var caidas = 0

    /** [espera]: segundos antes de que el círculo empiece. */
    fun abre(
        mundo: Mundo, x: Float, y: Float, inmediato: Boolean, espera: Float = 0f,
        letrero: String = mundo.nombre, avisa: Boolean = mundo === MundoMesa,
    ) {
        // Un mundo que todavía no asomaba ya no se abre
        if (inmediato) capas.clear() else capas.removeAll { it.avance < 0 }
        if (capas.size == 1 && capas[0].mundo === mundo && capas[0].letrero == letrero && capas[0].avisa == avisa) return
        capas += Capa(mundo, x, y, if (inmediato) 1f else -espera / ABRIR, letrero, avisa)
    }

    /** Una decisión empuja el fondo hacia donde salió la tarjeta. [dx]: 1 derecha, -1 izquierda, 0 arriba. */
    fun empuja(dx: Int) {
        vaivenX.velocidad += dx * 520
        vaivenY.velocidad += if (dx == 0) -300f else 110f
        prisa += if (dx == 0) 420 else 620
        ondas += if (dx == 0) Onda(ANCHO / 2, 640f) else Onda(if (dx > 0) ANCHO else 0f, 520f)
    }

    /** Lo que se cambia en Config acelera la cinta y el engranaje; negativo, los regresa un poco. */
    fun apura(cuanto: Float) {
        prisa += cuanto
    }

    /** [x]: a qué altura del globo choca, de 24 a 364. [avance]: cuánto lleva ya recorrido. */
    fun cae(x: Float, avance: Float = 0f) {
        if (lluvia.size < 7) lluvia += Meteoro(x, cerca = ++caidas % 3 == 0, Random.nextFloat(), avance)
    }

    /** El dedo pasó de [desde] a [hasta]: empuja los listones que tiene cerca. */
    fun mece(desde: Float, hasta: Float) = listones.forEach {
        val cerca = 1 - abs(it.x - hasta) / 34
        if (cerca > 0) it.giro.velocidad += ((desde - hasta) * .09f).coerceIn(-1.6f, 1.6f) * cerca
    }

    /** [arrastreTarjeta]: cuánto se ha movido la tarjeta de enfrente; el fondo la sigue apenas. */
    fun avanza(dt: Float, arrastreTarjeta: Float, enMesa: Boolean) {
        tiempo += dt
        this.enMesa = enMesa
        vaivenX.avanza(0f, dt, .01f)
        vaivenY.avanza(0f, dt, .01f)
        if (!jalando) jalon.avanza(0f, dt, .01f)
        listones.forEach { it.giro.avanza((-mecidaX * .006f).coerceIn(-.5f, .5f), dt, .0005f) }
        prisa *= exp(-dt * 3.2f)
        cinta += (22 + prisa) * dt
        engranaje.avanza(dt, prisa)
        arrastre += (arrastreTarjeta * .07f - arrastre) * min(1f, dt * 9)
        alza += (metaDeAlza - alza) * min(1f, dt * 4)
        ondas.removeAll { it.avance += dt / .6f; it.avance >= 1 }
        capas.forEach { it.avance = min(1f, it.avance + dt / ABRIR) }
        val completa = capas.indexOfLast { it.avance >= 1 }
        repeat(completa) { capas.removeAt(0) }
        if (enMesa) llueve(dt)
        lluvia.removeAll {
            it.avance += dt / it.duracion
            val choca = it.avance >= 1
            if (choca) {
                golpes += Golpe(it.x, it.tamano, it.giro)
                vaivenY.velocidad -= 16 * it.tamano
                alChocar(it.tamano)
            }
            choca
        }
        golpes.removeAll { it.avance += dt / .75f; it.avance >= 1 }
    }

    private val metaDeAlza get() = if (terminado) ALZA else 0f

    private fun llueve(dt: Float) {
        faltaParaCaer -= dt
        if (faltaParaCaer < 0) {
            faltaParaCaer = .85f + Random.nextFloat() * 1.4f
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
        alza = metaDeAlza
        vaivenX.fija(0f)
        vaivenY.fija(0f)
        listones.forEach { it.giro.fija(0f) }
        engranaje.aquieta()
        if (!jalando) jalon.fija(0f)
        while (capas.size > 1) capas.removeAt(0)
        capas.single().avance = 1f
    }

    companion object {
        /** Lo que tarda un mundo en abrirse, en segundos. */
        private const val ABRIR = .55f

        /** Cuánto sube el horizonte al terminar por hoy. */
        private const val ALZA = 120f

        /** Cuántos listones caben en Guardado. */
        const val LISTONES = 12

        const val ANCHO = 384f
        const val ALTO = 832f

        /** El botón Inicio, de donde sale el círculo al regresar a la mesa. */
        const val INICIO_X = 115f
        const val INICIO_Y = 780f
    }
}
