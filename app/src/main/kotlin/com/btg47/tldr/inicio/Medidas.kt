package com.btg47.tldr.inicio

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.btg47.tldr.fondo.Fondo

/**
 * Acomoda el diseño de 384 x 832 dp a la pantalla. El diseño ya reserva lugar para barras del sistema normales;
 * [arriba] y [abajo] son solo lo que las de este teléfono piden de más.
 */
class Medidas(val ancho: Dp, val alto: Dp, barraArriba: Dp, barraAbajo: Dp, letra: Float = 1f) {
    val arriba = (barraArriba - 36.dp).coerceAtLeast(0.dp)
    val abajo = (barraAbajo - 24.dp).coerceAtLeast(0.dp)

    /** Cuántos dp mide una unidad del fondo, que se dibuja sobre 384 de ancho. */
    val escala = ancho.value / Fondo.ANCHO

    /** Lo que se recorre el horizonte para seguir al borde de abajo, en unidades del fondo. */
    val bajaFondo = (alto - abajo).value / escala - Fondo.ALTO

    val mesa = 94.dp + arriba
    val tarjetaArriba = 104.dp + arriba
    val tarjetaAncho = ancho - 40.dp
    val tarjetaAlto = alto - abajo - arriba - 292.dp
    /** Con letra grande, la imagen cede lugar al texto. */
    val imagen = (188 / letra.coerceAtLeast(1f)).dp
    val linea = alto - abajo - 126.dp

    // --- El llavero, en unidades del fondo ---

    /** Altura a la que el globo se asoma: el centro entre el encabezado y el pie. */
    val centroMesa = 402 + (bajaFondo + arriba.value / escala) / 2
    val cartaAncho = tarjetaAncho.value / escala
    val cartaAlto = tarjetaAlto.value / escala
    val altoImagen = imagen.value / escala
    val cartaAbajo = (tarjetaArriba + tarjetaAlto).value / escala

    companion object {
        /** La pantalla del diseño. */
        val DISENO = Medidas(384.dp, 832.dp, 0.dp, 0.dp)
    }
}
