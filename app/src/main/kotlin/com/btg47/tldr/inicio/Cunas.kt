package com.btg47.tldr.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.btg47.tldr.fondo.Curva
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.FormaRotulo
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.Poligono
import com.btg47.tldr.ui.fijo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular
import kotlin.math.tan

private val filoGuardar = Poligono(0f, 0f, 1f, .4f, 0f, .96f)
private val caraGuardar = Poligono(0f, .07f, .93f, .4f, 0f, 1f)
private val filoEliminar = Poligono(1f, 0f, 0f, .4f, 1f, 1f)
private val caraEliminar = Poligono(1f, .04f, .07f, .404f, 1f, .95f)

/** La decisión atraviesa la tarjeta: Guardar entra por la izquierda, Eliminar por la derecha y Después sube. */
@Composable
internal fun Cunas(estado: EstadoInicio, medidas: Medidas) {
    val mundo = estado.elegido?.mundo ?: MundoMesa
    val paso = estado.pasoEnCunas
    val arriba = medidas.tarjetaArriba + (medidas.tarjetaAlto - 330.dp) / 2
    Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
        Cuna(
            estado, Decision.Guardar, paso?.let { if (it != Paso.Orden && estado.listo(it)) "Seguir" else it.acepta } ?: "Guardar", if (paso != null) Iconos.Si else Iconos.Guardar, filoGuardar, mundo.acento, caraGuardar, Color.White,
            Colores.Tinta, Modifier.offset(y = arriba).align(Alignment.TopStart),
        )
        Cuna(
            estado, Decision.Eliminar, if (paso != null) "Ahora no" else "Eliminar", if (paso != null) Iconos.No else Iconos.Eliminar, filoEliminar, Color.White, caraEliminar, Color.Black,
            Color.White, Modifier.offset(y = arriba).align(Alignment.TopEnd),
        )
        Row(
            Modifier.offset(y = medidas.linea - 90.dp).align(Alignment.TopCenter)
                .graphicsLayer {
                    estado.cuadro
                    val p = estado.cuna(Decision.Despues)
                    alpha = if (p < .002f) 0f else p
                    translationY = (1 - p) * 40 * density
                }
                .background(Color.White, FormaRotulo).padding(horizontal = 24.dp, vertical = 7.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            Icono(Iconos.Despues, Colores.Tinta, 20.dp)
            BasicText("Después", style = titular(LocalDensity.current.fijo(27f), 1.2f).copy(color = Colores.Tinta))
        }
    }
}

@Composable
private fun Cuna(
    estado: EstadoInicio, decision: Decision, texto: String, icono: ImageVector,
    filo: Poligono, colorFilo: Color, cara: Poligono, colorCara: Color, tinta: Color, modifier: Modifier,
) {
    val lado = if (decision == Decision.Guardar) -1 else 1
    Box(
        modifier.size(268.dp, 330.dp).graphicsLayer {
            estado.cuadro
            val p = estado.cuna(decision)
            alpha = if (p < .002f) 0f else 1f
            translationX = lado * (1 - p) * 1.04f * size.width
        }.background(colorFilo, filo).background(colorCara, cara),
    ) {
        Column(
            Modifier.align(if (lado < 0) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 20.dp)
                .graphicsLayer {
                    estado.cuadro
                    // Crece de golpe cuando la decisión ya está tomada
                    val lista = ((estado.cuna(decision) - .94f) / .06f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(if (lado < 0) 0f else 1f, .5f)
                    scaleX = 1 + .14f * lista
                    scaleY = scaleX
                },
            Arrangement.spacedBy(6.dp), if (lado < 0) Alignment.Start else Alignment.End,
        ) {
            Icono(icono, tinta, 40.dp)
            BasicText(texto, style = titular(LocalDensity.current.fijo(29f), 1.2f).copy(color = tinta))
        }
    }
}

private val entraRapido = Curva(.1f, .8f, .2f, 1f)
private val saleRapido = Curva(.7f, 0f, .9f, .4f)

/** Entra rápido, casi se detiene para leerse y sale rápido. */
private fun cruce(p: Float) = when {
    p < .38f -> mezcla(420f, 6f, entraRapido(p / .38f))
    p < .66f -> mezcla(6f, -8f, (p - .38f) / .28f)
    else -> mezcla(-8f, -520f, saleRapido((p - .66f) / .34f))
}

/** Se inclina con la velocidad: hacia atrás al entrar y hacia adelante al salir. */
private fun Modifier.inclinaAlCruzar(estado: EstadoInicio, retraso: Float) = drawWithContent {
    estado.cuadro
    val p = (estado.tiempoRelevo - retraso) / DURA_CRUCE
    val grados = when {
        p < .38f -> mezcla(-14f, 0f, entraRapido(p / .38f))
        p < .66f -> 0f
        else -> mezcla(0f, -10f, saleRapido((p - .66f) / .34f))
    }
    drawIntoCanvas {
        it.save()
        it.translate(size.width / 2, size.height / 2)
        it.skew(tan(Math.toRadians(grados.toDouble())).toFloat(), 0f)
        it.translate(-size.width / 2, -size.height / 2)
        drawContent()
        it.restore()
    }
}

private const val DURA_CRUCE = 1.15f

/** Relevo: el nombre del mazo siguiente cruza en grande con lo que falta por ver. */
@Composable
internal fun BoxScope.NombreQueCruza(mundo: Mundo, porVer: Int, estado: EstadoInicio, medidas: Medidas) {
    val densidad = LocalDensity.current
    Column(Modifier.align(Alignment.TopStart).offset(y = medidas.tarjetaArriba + 196.dp)) {
        val nombre = titular(densidad.fijo(128f), .82f).copy(letterSpacing = (-.02).em)
        BasicText(
            mundo.nombre,
            Modifier.graphicsLayer { estado.cuadro; translationX = cruce(estado.tiempoRelevo / DURA_CRUCE) * density }
                .inclinaAlCruzar(estado, 0f)
                .padding(start = 22.dp).sinAire(nombre),
            nombre, softWrap = false, maxLines = 1,
        )
        BasicText(
            "$porVer por ver",
            Modifier.padding(start = 30.dp, top = 16.dp)
                .graphicsLayer { estado.cuadro; translationX = cruce((estado.tiempoRelevo - .06f) / DURA_CRUCE) * density }
                .inclinaAlCruzar(estado, .06f)
                .background(mundo.acento, FormaRotulo).padding(start = 20.dp, end = 20.dp, top = 5.dp, bottom = 6.dp),
            titular(densidad.fijo(24f), 1.1f).copy(color = mundo.sobreAcento),
        )
    }
}
