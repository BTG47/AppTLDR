package com.btg47.tldr.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.R

private val Barlow = FontFamily(
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_bold, FontWeight.Bold),
)
private val Condensada = FontFamily(
    Font(R.font.barlow_condensed_blackitalic, FontWeight.Black, FontStyle.Italic),
    Font(R.font.barlow_condensed_bolditalic, FontWeight.Bold, FontStyle.Italic),
)
private val alCentro = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

fun titular(tamano: TextUnit, alto: Float = 1f, peso: FontWeight = FontWeight.Black) = TextStyle(
    color = Colores.Texto,
    fontFamily = Condensada, fontWeight = peso, fontStyle = FontStyle.Italic,
    fontSize = tamano, lineHeight = alto.em, lineHeightStyle = alCentro,
)

fun cuerpo(tamano: TextUnit, alto: Float = 1.2f, peso: FontWeight = FontWeight.Medium) = TextStyle(
    color = Colores.Texto,
    fontFamily = Barlow, fontWeight = peso,
    fontSize = tamano, lineHeight = alto.em, lineHeightStyle = alCentro,
)

/** Los titulares largos bajan de 33 a 28 sp. */
fun tituloDeNoticia(titulo: String) =
    titular(if (titulo.length > 58) 28.sp else 33.sp).copy(lineBreak = LineBreak.Heading)

val Resumen = cuerpo(15.5.sp, alto = 1.5f).copy(color = Colores.Resumen)

/**
 * Controles y rótulos crecen con la letra del teléfono hasta [tope]: su lugar en el diseño es fijo.
 * El título y el resumen de la noticia crecen sin límite.
 */
@Composable
fun LetraContenida(tope: Float = 1.2f, contenido: @Composable () -> Unit) {
    val densidad = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(densidad.density, densidad.fontScale.coerceAtMost(tope)), contenido)
}

/** Para palabras que son dibujo, no lectura: no crecen con la letra del teléfono. */
fun Density.fijo(tamano: Float): TextUnit = tamano.dp.toSp()
