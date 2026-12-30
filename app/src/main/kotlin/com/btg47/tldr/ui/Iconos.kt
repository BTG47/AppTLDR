package com.btg47.tldr.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Trazo de 2.2 y esquinas rectas, sobre una cuadrícula de 24. */
private fun trazo(nombre: String, vararg caminos: String) =
    ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
        caminos.forEach {
            addPath(
                addPathNodes(it),
                stroke = SolidColor(Color.White), strokeLineWidth = 2.2f, strokeLineCap = StrokeCap.Square,
            )
        }
    }.build()

/** También se dibuja en el widget, que no usa Compose. */
internal const val TRAZO_DE_LUNA = "M19 15A8.5 8.5 0 0 1 9 5a8.5 8.5 0 1 0 10 10z"

object Iconos {
    val Eliminar = trazo("Eliminar", "M4 6h16M9 6V3h6v3M6 6l1 15h10l1-15")
    val Guardar = trazo("Guardar", "M6 3h12v18l-6-5-6 5z")
    val Despues = trazo("Después", "M12 20V5M5 12l7-7 7 7")
    val Abrir = trazo("Abrir", "M7 17L18 6M9 6h9v9")
    val Regresar = trazo("Regresar", "M9 5L4 10l5 5M4 10h11v9")
    val Lista = trazo("Lista", "M4 6h16M4 12h16M4 18h16")
    val Config = trazo("Config", "M4 7h9M19 7h1M4 17h1M11 17h9", "M13 4h6v6h-6zM5 14h6v6H5z")
    val Inicio = trazo("Inicio", "M4 11l8-7 8 7v9H4z")
    val Cerrar = trazo("Cerrar", "M12 4v15M5 12l7 7 7-7")
    val No = trazo("No", "M5 5l14 14M19 5L5 19")
    val Si = trazo("Sí", "M4 12.5l5.5 5.5L20 6.5")
    val Sigue = trazo("Sigue", "M4 12h15M13 6l6 6-6 6")
    val Luna = trazo("Luna", TRAZO_DE_LUNA)
    val Reloj = trazo("Reloj", "M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12z", "M12 7v5l3.5 2.5")
}

@Composable
fun Icono(icono: ImageVector, color: Color, tamano: Dp) {
    Image(icono, contentDescription = null, Modifier.size(tamano), colorFilter = ColorFilter.tint(color))
}
