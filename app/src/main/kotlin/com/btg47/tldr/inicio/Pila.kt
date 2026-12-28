package com.btg47.tldr.inicio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.fondo.tramo
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Noticia
import kotlin.math.abs
import kotlin.math.max

/** Al proyectar más de esto, en dp, la fila se decide. */
internal const val PUNTO_FILA = 90f

/** Lo que tarda la pila en hacerse atrás al abrir una de sus noticias, en segundos. */
private const val HACIA_ATRAS = .3f

/** Una noticia en una fila: cuánto se ha corrido a los lados, en dp, y su velocidad. [espera]: si es de la pila de En espera. */
class FilaViva(val noticia: Noticia, val espera: EnEspera? = null) {
    constructor(espera: EnEspera) : this(espera.noticia, espera)

    var x = 0f
    var vx = 0f
    var tomada = false

    /** Dónde estaba al tomarla: puede venir de regreso. */
    var tomadaX = 0f
    var pasoElPunto = false

    /** Hacia dónde sale: 1 derecha, -1 izquierda, 0 si no se ha decidido. Es estado para que deje de atender el dedo. */
    private var salida by mutableStateOf(0)
    val saliendo get() = salida != 0

    fun lanza(hacia: Int) {
        salida = hacia
        vx = hacia * max(900f, abs(vx))
    }

    /** Se deshizo mientras salía: regresa desde donde esté. */
    fun vuelve() {
        salida = 0
    }

    /** Devuelve si ya salió de la pantalla. */
    fun avanza(dt: Float): Boolean {
        if (saliendo) {
            vx += salida * 5200 * dt
        } else {
            if (tomada || x == 0f && vx == 0f) return false
            vx += (-x * 330 - vx * 26) * dt
        }
        x += vx * dt
        if (!saliendo && abs(x) < .05f && abs(vx) < .6f) reposa()
        return saliendo && abs(x) > 440
    }

    fun reposa() {
        x = 0f
        vx = 0f
    }
}

/** Las filas en pantalla, de la pila de En espera, la Lista o Guardado. Las que se deciden siguen aquí hasta que terminan de salir. */
class Pila {
    val filas = mutableStateListOf<FilaViva>()

    /** Segundos desde que se abrió: las filas entran escalonadas. */
    var tiempo = 0f
        private set

    /** Cuánto se ha hecho atrás, de 0 a 1, para dejar el frente a una noticia abierta. */
    var atras = 0f
        private set

    /** La última que se deshizo: la lista se recorre hasta donde está. */
    var regresada by mutableStateOf<FilaViva?>(null)
        private set

    fun abre(enOrden: List<FilaViva>) {
        filas.clear()
        tiempo = 0f
        atras = 0f
        regresada = null
        acomoda(enOrden)
    }

    /** Deja las de [enOrden], en ese orden, sin perder el movimiento de las que ya estaban. */
    fun acomoda(enOrden: List<FilaViva>) {
        val estaban = filas.associateBy { it.noticia.id }
        val quedan = enOrden.map { estaban[it.noticia.id] ?: it }.toMutableList()
        filas.forEachIndexed { i, fila -> if (fila.saliendo && fila !in quedan) quedan.add(i.coerceAtMost(quedan.size), fila) }
        if (quedan == filas.toList()) return
        filas.clear()
        filas += quedan
    }

    /** [noticia] volvió a su lugar en [enOrden]. Si ya había salido, llega desde [x]; si no, desde donde esté. */
    fun regresa(noticia: Noticia, enOrden: List<FilaViva>, x: Float) {
        filas.firstOrNull { it.noticia == noticia }?.vuelve()
        val seguiaAhi = filas.any { it.noticia == noticia }
        acomoda(enOrden)
        val fila = filas.first { it.noticia == noticia }
        if (!seguiaAhi) fila.x = x
        regresada = fila
    }

    /** Devuelve si alguna fila terminó de salir. */
    fun avanza(dt: Float, conDetalle: Boolean): Boolean {
        tiempo += dt
        atras = tramo(atras + (if (conDetalle) dt else -dt) / HACIA_ATRAS, 0f, 1f)
        return filas.removeAll { it.avanza(dt) }
    }

    /** Sin animaciones, todo queda en su meta. */
    fun aquieta(conDetalle: Boolean) {
        tiempo = 9f
        atras = if (conDetalle) 1f else 0f
        filas.removeAll { it.saliendo }
        filas.forEach { if (!it.tomada) it.reposa() }
    }
}
