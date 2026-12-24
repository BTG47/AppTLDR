package com.btg47.tldr.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.fondo.PintaFondo
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.fondo.vaiven
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.FormaMazo
import com.btg47.tldr.ui.FormaPlaca
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.fijo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.poligono
import com.btg47.tldr.ui.titular

/** Lo que dice el acceso a En espera: cuántas hay y cuántas caducan en 1 día, con el newsletter de la más urgente. */
class ResumenEnEspera(val total: Int, val caducanEnUnDia: Int, val urgente: Newsletter)

private val hoja = floatArrayOf(0f, .05f, 1f, 0f, .99f, .96f, .01f, 1f)
private const val ALTO_MAZO = 132
private const val ENTRE_MAZOS = 18

/** Un mazo por newsletter para elegir por dónde empezar. */
@Composable
internal fun Mesa(estado: EstadoInicio, medidas: Medidas, toque: Toque) {
    val visible by remember(estado) {
        derivedStateOf { estado.cuadro; estado.abierto == null || estado.fuera.values.any { it.valor < .98f } }
    }
    // Sigue compuesta aunque no se vea, para que regresar no cueste un cuadro
    Box(
        Modifier.offset(20.dp, 94.dp + medidas.arriba).width(medidas.tarjetaAncho)
            .graphicsLayer { alpha = if (visible) 1f else 0f }
            .then(if (estado.abierto == null) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        Encabezado(estado)
        estado.revision.newsletters.forEachIndexed { i, newsletter ->
            val arriba = 54 + i * (ALTO_MAZO + ENTRE_MAZOS)
            MazoEnMesa(estado, newsletter, i, Modifier.offset(y = arriba.dp).fillMaxWidth().height(ALTO_MAZO.dp)) {
                val centro = 94.dp + medidas.arriba + (arriba + ALTO_MAZO / 2).dp
                estado.abre(
                    newsletter, toque.x, toque.y,
                    desde = (centro - medidas.tarjetaArriba - medidas.tarjetaAlto / 2).value,
                )
            }
        }
    }
}

@Composable
private fun Encabezado(estado: EstadoInicio) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).graphicsLayer {
            estado.cuadro
            alpha = 1 - (estado.fuera.values.maxOfOrNull { it.valor } ?: 0f).coerceIn(0f, 1f)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("¿Por dónde empiezas?", Modifier.padding(start = 4.dp).weight(1f), titular(27.sp), maxLines = 1)
        // Se ven como en el diseño, pero sus pantallas llegan en #13 y #15
        IconoDeMesa(Iconos.Lista, "Ver como lista")
        IconoDeMesa(Iconos.Config, "Config", Modifier.offset(x = 10.dp))
    }
}

@Composable
private fun IconoDeMesa(icono: ImageVector, descripcion: String, modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp, 48.dp).semantics { contentDescription = descripcion }, Alignment.Center) {
        Icono(icono, Colores.Icono, 22.dp)
    }
}

/** Carta horizontal sobre dos hojas ladeadas; la cara es una ventana a su mundo. */
@Composable
private fun MazoEnMesa(estado: EstadoInicio, newsletter: Newsletter, indice: Int, modifier: Modifier, alTocar: () -> Unit) {
    val mundo = newsletter.mundo
    val quedan = estado.revision.mazo(newsletter).size
    val resorte = estado.fuera.getValue(newsletter)
    val forma = remember { Path() }
    val abre = estado.abierto == null && quedan > 0
    Box(
        modifier
            .graphicsLayer {
                estado.cuadro
                val p = resorte.valor
                val desvanece = (1 - p).coerceIn(0f, 1f) * if (quedan > 0) 1f else .45f
                rotationZ = if (indice % 2 == 0) -1.2f else 1.1f
                alpha = desvanece
                if (newsletter == estado.elegido) {
                    scaleX = 1 + .06f * p
                    scaleY = scaleX
                } else {
                    translationX = p * (if (indice % 2 == 0) -420 else 420) * density
                }
            }
            .boton("${newsletter.nombre}, $quedan por ver", alTocar, abre, encoge = .965f)
            .drawBehind {
                estado.cuadro
                val t = estado.fondo.tiempo
                hojaLadeada(forma, Colores.Hoja, 2.6f, 7f, vaiven(t + indice, 8f))
                hojaLadeada(forma, mundo.acento, -1.4f, 5f, vaiven(t + indice, 6f))
            },
    ) {
        // El mazo ya se anuncia completo con su descripción
        Box(
            Modifier.fillMaxSize().clearAndSetSemantics {}
                .graphicsLayer { clip = true; shape = FormaMazo }.background(Color.Black),
        ) {
            Ventana(estado, newsletter, indice)
            val densidad = LocalDensity.current
            BasicText(
                newsletter.nombre, Modifier.align(Alignment.BottomStart).padding(start = 18.dp).offset(y = 1.dp),
                titular(densidad.fijo(84f), .8f).copy(letterSpacing = (-.02).em), maxLines = 1, softWrap = false,
            )
            BasicText(
                if (quedan > 0) "$quedan" else "Listo",
                Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 18.dp), titular(densidad.fijo(34f)),
            )
        }
    }
}

private fun DrawScope.hojaLadeada(forma: Path, color: Color, giro: Float, baja: Float, t: Float) {
    forma.poligono(Rect(Offset.Zero, size), hoja)
    val caida = (baja + 2 * t) * density
    withTransform({
        translate(top = caida)
        rotate(giro * mezcla(1f, .35f, t))
    }) { drawPath(forma, color) }
}

@Composable
private fun Ventana(estado: EstadoInicio, newsletter: Newsletter, indice: Int) {
    val letras = rememberTextMeasurer()
    val pinta = remember(letras) { PintaFondo(letras) }
    val cuantos = estado.revision.newsletters.size
    // Cada ventana se repinta por turnos: a su tamaño no se nota y ahorra dos de cada tres
    val turno by remember(estado, indice) { derivedStateOf { (estado.cuadro + indice) / cuantos } }
    Box(Modifier.fillMaxSize().graphicsLayer().drawBehind {
        turno
        val unidad = size.width / 344f
        scale(unidad, Offset.Zero) {
            translate(top = -640f) { with(pinta) { pintaVentana(newsletter.mundo, estado.fondo.tiempo + indice * 9) } }
        }
    })
}

@Composable
internal fun BoxScope.PlacaEnEspera(resumen: ResumenEnEspera, estado: EstadoInicio) {
    val forma = remember { Path() }
    // Su pantalla llega en #12
    Row(
        Modifier.align(Alignment.CenterEnd).wrapContentHeight(unbounded = true).padding(end = 14.dp)
            .drawBehind {
                estado.cuadro
                val t = vaiven(estado.fondo.tiempo, 5f)
                val puntos = FloatArray(8) { mezcla(filoPlacaDesde[it], filoPlacaHasta[it], t) }
                forma.poligono(Rect(5.dp.toPx(), 3.dp.toPx(), size.width + 5.dp.toPx(), size.height + 5.dp.toPx()), puntos)
                drawPath(forma, resumen.urgente.mundo.acento)
            }
            .background(Colores.Texto, FormaPlaca).heightIn(min = 51.dp)
            .padding(start = 18.dp, end = 22.dp, top = 5.dp, bottom = 6.dp),
        Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
    ) {
        Icono(Iconos.Reloj, Colores.Tinta, 24.dp)
        Column {
            BasicText("${resumen.total} en espera", style = titular(22.sp).copy(color = Colores.Tinta), maxLines = 1)
            if (resumen.caducanEnUnDia > 0) {
                val caducan = if (resumen.caducanEnUnDia == 1) "1 caduca" else "${resumen.caducanEnUnDia} caducan"
                BasicText("$caducan en 1 día", style = cuerpo(12.5.sp, 1f, FontWeight.Bold).copy(color = Colores.Tinta), maxLines = 1)
            }
        }
    }
}

private val filoPlacaDesde = floatArrayOf(.05f, 0f, 1f, .04f, .96f, 1f, 0f, .96f)
private val filoPlacaHasta = floatArrayOf(.03f, .06f, .99f, 0f, .98f, .95f, .01f, 1f)
