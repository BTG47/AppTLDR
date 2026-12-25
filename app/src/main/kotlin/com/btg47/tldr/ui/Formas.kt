package com.btg47.tldr.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** Polígono en fracciones del rectángulo: x0, y0, x1, y1… */
class Poligono(private vararg val puntos: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Generic(Path().also { it.poligono(Rect(0f, 0f, size.width, size.height), puntos) })
}

fun Path.poligono(marco: Rect, puntos: FloatArray) {
    rewind()
    for (i in puntos.indices step 2) {
        val x = marco.left + marco.width * puntos[i]
        val y = marco.top + marco.height * puntos[i + 1]
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Bordes de la tarjeta, ligeramente inclinados. */
val FormaTarjeta = Poligono(0f, .024f, 1f, 0f, 1f, .978f, 0f, 1f)
val FormaBoton = Poligono(.05f, 0f, 1f, 0f, .95f, 1f, 0f, 1f)
val FormaMazo = Poligono(0f, .05f, 1f, 0f, 1f, .95f, 0f, 1f)
val FormaPlaca = Poligono(.05f, 0f, 1f, .04f, .96f, 1f, 0f, .96f)
val FormaRotulo = Poligono(.04f, 0f, 1f, .08f, .96f, 1f, 0f, .9f)
