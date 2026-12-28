package com.btg47.tldr.inicio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.fondo.tramo
import com.btg47.tldr.revision.EnEspera
import kotlin.math.abs
import kotlin.math.max

/** Al proyectar más de esto, en dp, la fila se decide. */
internal const val PUNTO_FILA = 90f

/** Lo que tarda la pila en hacerse atrás al abrir una de sus noticias, en segundos. */
private const val HACIA_ATRAS = .3f

/** Una noticia de la pila: cuánto se ha corrido a los lados, en dp, y su velocidad. */
class FilaViva(val espera: EnEspera) {
    var x = 0f
    var vx = 0f
    var tomada = false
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

/** Las noticias En espera en pantalla. Las que se deciden siguen aquí hasta que terminan de salir. */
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

    fun abre(enEspera: List<EnEspera>) {
        filas.clear()
        tiempo = 0f
        atras = 0f
        regresada = null
        acomoda(enEspera)
    }

    /** Deja las de [enEspera], en ese orden, sin perder el movimiento de las que ya estaban. */
    fun acomoda(enEspera: List<EnEspera>) {
        val estaban = filas.associateBy { it.espera.noticia.id }
        val quedan = enEspera.map { estaban[it.noticia.id] ?: FilaViva(it) }.toMutableList()
        filas.forEachIndexed { i, fila -> if (fila.saliendo && fila !in quedan) quedan.add(i.coerceAtMost(quedan.size), fila) }
        if (quedan == filas.toList()) return
        filas.clear()
        filas += quedan
    }

    /** [espera] volvió a la pila. Si ya había salido, llega desde [x]; si no, desde donde esté. */
    fun regresa(espera: EnEspera, enEspera: List<EnEspera>, x: Float) {
        filas.firstOrNull { it.espera == espera }?.vuelve()
        val seguiaAhi = filas.any { it.espera == espera }
        acomoda(enEspera)
        val fila = filas.first { it.espera == espera }
        if (!seguiaAhi) fila.x = x
        regresada = fila
    }

    fun avanza(dt: Float, conDetalle: Boolean) {
        tiempo += dt
        atras = tramo(atras + (if (conDetalle) dt else -dt) / HACIA_ATRAS, 0f, 1f)
        filas.removeAll { it.avanza(dt) }
    }

    /** Sin animaciones, todo queda en su meta. */
    fun aquieta(conDetalle: Boolean) {
        tiempo = 9f
        atras = if (conDetalle) 1f else 0f
        filas.removeAll { it.saliendo }
        filas.forEach { if (!it.tomada) it.reposa() }
    }
}
