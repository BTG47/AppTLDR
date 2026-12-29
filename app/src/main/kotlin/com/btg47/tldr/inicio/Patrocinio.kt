package com.btg47.tldr.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Poligono
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.mundo

private const val PATROCINIO = "Patrocinio"
private val FormaMarca = Poligono(.07f, 0f, 1f, 0f, .93f, 1f, 0f, 1f)
private val HondoDePatrocinio = Color(0xFF2A2C34)
private val PalabraDePatrocinio = Color(0xFF5E616E)

/** Siempre blanca, para que un patrocinio no parezca parte del newsletter. */
@Composable
internal fun MarcaDePatrocinio(modifier: Modifier = Modifier) {
    BasicText(
        PATROCINIO, modifier.background(Colores.Texto, FormaMarca).padding(start = 9.dp, end = 9.dp, top = 1.dp, bottom = 2.dp),
        cuerpo(12.sp, peso = FontWeight.Bold).copy(color = Colores.Tinta), maxLines = 1, softWrap = false,
    )
}

/** Un patrocinio trae su marca en lugar del tiempo de lectura. */
internal val Noticia.tiempo get() = if (patrocinio) "" else etiqueta

/** Lo que se lee en grande cuando no hay imagen. El patrocinio principal va sin sección. */
internal val Noticia.palabra get() = seccion.ifEmpty { if (patrocinio) PATROCINIO else "" }.substringBefore(" & ")
internal val Noticia.hondo get() = if (patrocinio) HondoDePatrocinio else newsletter.mundo.hondo
internal val Noticia.colorDePalabra get() = if (patrocinio) PalabraDePatrocinio else newsletter.mundo.acento

/** Lo que el lector de pantalla dice de una fila, después del título. */
internal val Noticia.datos get() = listOf(if (patrocinio) PATROCINIO else "", seccion, tiempo).filter { it.isNotEmpty() }.joinToString(", ")
