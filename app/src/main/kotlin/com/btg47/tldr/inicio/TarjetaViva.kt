package com.btg47.tldr.inicio

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.fondo.Resorte
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Noticia
import kotlin.math.abs
import kotlin.math.max

/** Hacia dónde sale una tarjeta. [Abajo] es dejarla como estaba, no una decisión. */
enum class Salida(val x: Int, val y: Int) { Derecha(1, 0), Izquierda(-1, 0), Arriba(0, -1), Abajo(0, 1) }

val Decision.salida
    get() = when (this) {
        Decision.Guardar -> Salida.Derecha
        Decision.Eliminar -> Salida.Izquierda
        Decision.Despues -> Salida.Arriba
    }

/**
 * Una tarjeta en pantalla: su posición respecto al reposo, en dp, y su velocidad.
 * [turno] la distingue de otra de la misma noticia, porque Después la repite mientras la anterior sale.
 * [deFila]: se abrió desde la pila, la Lista o Guardado; entonces no pertenece a un mazo ni se manda a Después.
 * [dias]: los que le quedan si está En espera. [guardada]: ya lo está, así que solo se puede eliminar.
 * [paso]: es de la primera vez y no una noticia.
 */
class TarjetaViva(
    val noticia: Noticia, val turno: Int, val deFila: Boolean = false, val dias: Int? = null, val guardada: Boolean = false,
    val paso: Paso? = null,
) {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f

    /** 0: detrás, girada y en sombra. 1: al frente. */
    val alzada = Resorte(rigidez = 260f, amortiguacion = 24f)
    var abierta by mutableStateOf(false)

    /** Arriba y abajo son del texto. */
    val soloALosLados get() = paso != null || abierta && !deFila

    /** El resumen no cabe completo: solo entonces se puede expandir. */
    var seCorta by mutableStateOf(false)

    /** Las de la Lista y de Guardado se expanden solas en cuanto se sabe que [seCorta]. */
    var seExpande = false

    /** Cuánto se ha recorrido el texto expandido. */
    val desliza = ScrollState(0)

    /** Segundos desde que se abrió su mazo; el contenido entra escalonado. */
    var entrada = 9f
    var repartida = false

    fun regresa(dt: Float) {
        vx += (-x * 330 - vx * 26) * dt
        vy += (-y * 330 - vy * 26) * dt
        x += vx * dt
        y += vy * dt
        if (abs(x) < .05f && abs(vx) < .6f) { x = 0f; vx = 0f }
        if (abs(y) < .05f && abs(vy) < .6f) { y = 0f; vy = 0f }
    }

    fun reposa() {
        x = 0f
        y = 0f
        vx = 0f
        vy = 0f
        entrada = 9f
    }

    private var salida: Salida? = null

    /** Sale con la velocidad que llevaba, o con una mínima si se decidió con un botón. */
    fun lanza(hacia: Salida) {
        salida = hacia
        vx = if (hacia.x != 0) hacia.x * max(900f, abs(vx)) else 0f
        vy = if (hacia.y != 0) hacia.y * max(1300f, abs(vy)) else vy * .3f
    }

    /** Devuelve si ya salió de la pantalla. */
    fun sale(dt: Float): Boolean {
        val hacia = salida ?: return true
        vx += hacia.x * 5200 * dt
        vy += hacia.y * 5200 * dt
        x += vx * dt
        y += vy * dt
        return abs(x) > 480 || abs(y) > 860
    }
}
