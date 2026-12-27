package com.btg47.tldr.fondo

import kotlin.math.abs

/** Valor con resorte: conserva su velocidad al interrumpirlo o cambiar de meta. */
class Resorte(var valor: Float = 0f, private val rigidez: Float, private val amortiguacion: Float) {
    var velocidad = 0f

    /** [rigidez] y [amortiguacion] se pueden cambiar a medio camino: hay movimientos que van distinto de como regresan. */
    fun avanza(
        meta: Float, dt: Float, reposo: Float,
        rigidez: Float = this.rigidez, amortiguacion: Float = this.amortiguacion,
    ) {
        velocidad += ((meta - valor) * rigidez - velocidad * amortiguacion) * dt
        valor += velocidad * dt
        if (abs(meta - valor) < reposo && abs(velocidad) < reposo * 10) fija(meta)
    }

    fun fija(en: Float) {
        valor = en
        velocidad = 0f
    }
}

/** Curva cúbica de Bézier como la de CSS, sin crear objetos por cuadro. */
class Curva(private val x1: Float, private val y1: Float, private val x2: Float, private val y2: Float) {
    private fun punto(a: Float, b: Float, t: Float) =
        3 * (1 - t) * (1 - t) * t * a + 3 * (1 - t) * t * t * b + t * t * t

    operator fun invoke(x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f
        var desde = 0f
        var hasta = 1f
        repeat(14) {
            val medio = (desde + hasta) / 2
            if (punto(x1, x2, medio) < x) desde = medio else hasta = medio
        }
        return punto(y1, y2, (desde + hasta) / 2)
    }
}

/** Qué parte del tramo de [desde] a [hasta] lleva [v], de 0 a 1. */
fun tramo(v: Float, desde: Float, hasta: Float) = ((v - desde) / (hasta - desde)).coerceIn(0f, 1f)

fun suaviza(k: Float) = k * k * (3 - 2 * k)

fun mezcla(a: Float, b: Float, t: Float) = a + (b - a) * t

/** Va y viene suavemente entre 0 y 1; cada tramo dura [segundos]. */
fun vaiven(tiempo: Float, segundos: Float): Float {
    val vuelta = (tiempo / segundos) % 2
    val x = if (vuelta > 1) 2 - vuelta else vuelta
    return suaviza(x)
}
