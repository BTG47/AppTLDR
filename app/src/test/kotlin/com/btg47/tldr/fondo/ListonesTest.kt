package com.btg47.tldr.fondo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Los listones de Guardado: el dedo mece los que tiene cerca y vuelven a su lugar. */
class ListonesTest {
    private val fondo = Fondo()

    private fun pasan(segundos: Float) = repeat((segundos * 60).toInt()) { fondo.avanza(1 / 60f, 0f, enMesa = false) }

    private fun giro(lugar: Int) = fondo.listones[lugar].giro.valor

    /** Recorre 30 a la derecha sobre los primeros listones. */
    private fun pasaElDedo(hacia: Int = 1) = repeat(3) {
        val x = 140f + it * 10
        fondo.mece(x, x + 10 * hacia)
        pasan(.017f)
    }

    @Test
    fun `los que toca el dedo se van con él, los demás no, y luego se detienen`() {
        pasaElDedo()
        pasan(.05f)
        // Colgado hacia abajo, un giro negativo lleva la punta a la derecha
        assertTrue(giro(1) < -.02f)
        assertEquals(0f, giro(11), 0f)
        pasan(6f)
        assertEquals(0f, giro(1), 0f)
    }

    @Test
    fun `a medio vaivén se pueden mecer otra vez, sin brincar`() {
        pasaElDedo()
        pasan(.1f)
        val antes = giro(1)
        fondo.mece(160f, 150f)
        assertEquals(antes, giro(1), 0f)
        repeat(3) { pasaElDedo(hacia = -1) }
        pasan(.05f)
        assertTrue(giro(1) > antes)
    }

    @Test
    fun `eliminar una los empuja, y sin animaciones quedan quietos`() {
        fondo.empuja(-1)
        pasan(.2f)
        assertTrue(giro(11) != 0f)
        fondo.aquieta()
        assertTrue(fondo.listones.all { it.giro.valor == 0f })
    }
}
