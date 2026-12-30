package com.btg47.tldr.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.Poligono
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.fijo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular
import kotlin.math.abs
import kotlin.math.min

private val FormaCarta = Poligono(0f, .05f, 1f, 0f, .99f, .95f, .01f, 1f)
private val caraDeGuardar = Poligono(0f, 0f, 1f, 0f, .86f, 1f, 0f, 1f)
private val filoDeEliminar = Poligono(.14f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
private val caraDeEliminar = Poligono(.17f, .035f, 1f, .035f, 1f, .965f, .035f, .965f)

private val CartaPronto = Color(0xFF2C2F39)
private val CartaCalma = Color(0xFF1B1D24)
private val NumeroCalma = Color(0xFF9B9DA9)

internal fun caducaEn(dias: Int) = if (dias == 1) "Caduca en 1 día" else "Caduca en $dias días"

/** Entre más cerca de caducar, la carta es más grande y encendida. */
private class Urgencia(val alto: Dp, val margen: Dp, val carta: Color, val numero: Color, val nombre: Color, val dato: Color, val titulo: Color)

private fun urgencia(dias: Int, mundo: Mundo) = when {
    dias < 2 -> Urgencia(132.dp, 6.dp, mundo.acento, mundo.sobreAcento, mundo.sobreAcento, mundo.sobreAcento, mundo.sobreAcento)
    dias < 3 -> Urgencia(112.dp, 14.dp, CartaPronto, mundo.textoAcento, mundo.textoAcento, Colores.Secundario, Colores.Texto)
    else -> Urgencia(104.dp, 26.dp, CartaCalma, NumeroCalma, Colores.Secundario, Colores.Secundario, Colores.Texto)
}

/** La pila de noticias En espera: la que caduca antes va arriba y al frente. */
@Composable
internal fun PilaEnEspera(estado: EstadoInicio, medidas: Medidas, toque: Toque, quieto: Boolean) {
    if (estado.pantalla != Pantalla.EnEspera) return
    val pila = estado.pila
    val atras = estado.detalle != null
    val lista = rememberLazyListState()
    LlevaALaQueRegresa(pila, lista)
    LazyColumn(
        Modifier
            .offset(y = 92.dp + medidas.arriba).fillMaxWidth().height(medidas.linea - 98.dp - medidas.arriba)
            .graphicsLayer {
                estado.cuadro
                val p = Suave(pila.atras)
                alpha = 1 - .88f * p
                scaleX = 1 - .05f * p
                scaleY = scaleX
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .desvaneceOrillas()
            .then(if (atras) Modifier.clearAndSetSemantics {} else Modifier),
        state = lista,
        contentPadding = PaddingValues(top = 14.dp, bottom = 96.dp),
        // Cada carta tapa el borde de la que sigue
        verticalArrangement = Arrangement.spacedBy((-8).dp),
        userScrollEnabled = !atras,
    ) {
        itemsIndexed(pila.filas, key = { _, fila -> fila.noticia.id }) { i, fila ->
            val seMueve = if (quieto) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
            Box(Modifier.zIndex(-i.toFloat()).then(seMueve)) { FilaEnEspera(fila, i, estado) { estado.abreDetalle(fila, toque.x, toque.y) } }
        }
    }
}

/** Recorre la lista hasta la fila que se deshizo, si no se ve. */
@Composable
internal fun LlevaALaQueRegresa(pila: Pila, lista: LazyListState) = LaunchedEffect(pila.regresada) {
    // La que regresa hasta arriba quedaría fuera: la lista conserva a la vista las que ya estaban
    val lugar = pila.filas.indexOf(pila.regresada ?: return@LaunchedEffect)
    val seVe = lista.layoutInfo.visibleItemsInfo.any { it.index == lugar && it.offset >= 0 }
    if (lugar >= 0 && !seVe) lista.scrollToItem(lugar)
}

internal fun Modifier.desvaneceOrillas() = drawWithCache {
    val orillas = Brush.verticalGradient(
        0f to Color.Transparent, 12.dp.toPx() / size.height to Color.Black,
        1 - 96.dp.toPx() / size.height to Color.Black, 1f to Color.Transparent,
    )
    onDrawWithContent {
        drawContent()
        drawRect(orillas, blendMode = BlendMode.DstIn)
    }
}

@Composable
private fun FilaEnEspera(fila: FilaViva, lugar: Int, estado: EstadoInicio, alTocar: () -> Unit) {
    val espera = fila.espera ?: return
    val nivel = urgencia(espera.dias, fila.noticia.newsletter.mundo)
    val giro = if (lugar % 2 == 0) -1.1f else .9f
    val patrocinio = if (fila.noticia.patrocinio) "Patrocinio, " else ""
    Fila(fila, lugar, estado, patrocinio + caducaEn(espera.dias), alTocar, Modifier.graphicsLayer { rotationZ = giro }.padding(horizontal = nivel.margen)) {
        Carta(espera, nivel, it, Modifier.sigueAlDedo(fila, estado))
    }
}

internal fun Modifier.sigueAlDedo(fila: FilaViva, estado: EstadoInicio) = graphicsLayer { estado.cuadro; translationX = fila.x * density }

/**
 * Lo que tienen en común las filas de En espera, la Lista y Guardado: entran escalonadas, se deslizan para decidir y se tocan
 * para abrirse. [dato]: lo que el lector de pantalla dice después del título y el newsletter. [contenido] recibe si está presionada.
 */
@Composable
internal fun Fila(
    fila: FilaViva, lugar: Int, estado: EstadoInicio, dato: String, alTocar: () -> Unit, modifier: Modifier = Modifier,
    contenido: @Composable BoxScope.(presionada: Boolean) -> Unit,
) {
    val dedo = remember { MutableInteractionSource() }
    val presionada by dedo.collectIsPressedAsState()
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                estado.cuadro
                val p = Suave((estado.pila.tiempo - min(lugar, 8) * .035f) / .4f)
                alpha = p
                translationX = (1 - p) * 26 * density
            }
            .then(modifier)
            .deslizaFila(fila, estado)
            .clickable(dedo, indication = null, enabled = !fila.saliendo, onClick = alTocar)
            .clearAndSetSemantics {
                contentDescription = "${fila.noticia.titulo}, ${fila.noticia.newsletter.nombre}. $dato"
                role = Role.Button
                onClick { alTocar(); true }
                customActions = listOfNotNull(Decision.Guardar.takeIf { !estado.soloElimina }, Decision.Eliminar).map {
                    CustomAccessibilityAction(it.name) { estado.decideFila(fila, it); true }
                }
            },
    ) {
        if (!estado.soloElimina) Detras(fila, estado, 1, Iconos.Guardar, Colores.Tinta, Modifier.matchParentSize().background(Color.White, caraDeGuardar))
        Detras(
            fila, estado, -1, Iconos.Eliminar, Color.White,
            Modifier.matchParentSize().background(Color.White, filoDeEliminar).background(Color.Black, caraDeEliminar),
        )
        contenido(presionada)
    }
}

/** La cuña de una decisión, del ancho que la carta deja libre. [lado]: hacia dónde se desliza, 1 derecha o -1 izquierda. */
@Composable
private fun BoxScope.Detras(fila: FilaViva, estado: EstadoInicio, lado: Int, icono: ImageVector, tinta: Color, cara: Modifier) {
    Box(
        Modifier.matchParentSize().padding(vertical = 5.dp).graphicsLayer {
            estado.cuadro
            alpha = if (fila.x * lado > .5f) 1f else 0f
        },
    ) {
        Box(
            Modifier.align(if (lado > 0) Alignment.CenterStart else Alignment.CenterEnd).fillMaxSize()
                .graphicsLayer {
                    estado.cuadro
                    val ancho = (abs(fila.x) * density).coerceIn(0f, size.width)
                    // Se acorta desde su orilla de la pantalla, sin volver a medir
                    transformOrigin = TransformOrigin(if (lado > 0) 0f else 1f, .5f)
                    scaleX = ancho / size.width
                },
        ) { Box(cara) }
        Box(
            Modifier.align(if (lado > 0) Alignment.CenterStart else Alignment.CenterEnd).graphicsLayer {
                estado.cuadro
                val libre = abs(fila.x) * density
                translationX = lado * (libre - size.width) / 2
                alpha = ((libre - size.width) / (12 * density)).coerceIn(0f, 1f)
                scaleX = if (abs(fila.x) > PUNTO_FILA) 1.25f else 1f
                scaleY = scaleX
            },
        ) { Icono(icono, tinta, 24.dp) }
    }
}

@Composable
private fun Carta(espera: EnEspera, nivel: Urgencia, presionada: Boolean, modifier: Modifier) {
    val urgente = espera.dias < 2
    fun tinta(color: Color) = if (presionada) Colores.Tinta else color
    Row(
        modifier.fillMaxWidth().heightIn(min = nivel.alto)
            .dropShadow(FormaCarta, Shadow(9.dp, Color.Black, offset = DpOffset(0.dp, 9.dp), alpha = .6f))
            .background(if (presionada) Colores.Texto else nivel.carta, FormaCarta)
            .padding(end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(if (urgente) 104.dp else 92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val numero = titular(LocalDensity.current.fijo(if (urgente) 118f else 76f), .84f).copy(letterSpacing = (-.03).em)
            BasicText("${espera.dias}", Modifier.sinAire(numero), numero.copy(color = tinta(nivel.numero)), softWrap = false, maxLines = 1)
            val dias = cuerpo(12.5.sp, 1f).copy(color = tinta(nivel.dato))
            BasicText(if (espera.dias == 1) "día" else "días", Modifier.padding(top = 5.dp), dias)
        }
        Column(Modifier.weight(1f).padding(start = 4.dp, top = 8.dp, bottom = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(
                    espera.noticia.newsletter.nombre, maxLines = 1,
                    style = cuerpo(12.5.sp, peso = FontWeight.Bold).copy(color = tinta(nivel.nombre)),
                )
                if (espera.noticia.patrocinio) MarcaDePatrocinio()
                BasicText(
                    espera.noticia.seccion, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = cuerpo(12.5.sp).copy(color = tinta(nivel.dato)),
                )
            }
            BasicText(
                espera.noticia.titulo, Modifier.padding(top = 5.dp),
                titular(if (urgente) 24.sp else 20.sp, 1.06f).copy(color = tinta(nivel.titulo)),
                maxLines = if (urgente) 3 else 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A los lados, la fila sigue al dedo; arriba y abajo, el gesto es de la lista. */
private fun Modifier.deslizaFila(fila: FilaViva, estado: EstadoInicio) = pointerInput(fila, estado) {
    awaitEachGesture {
        val inicio = awaitFirstDown(requireUnconsumed = false)
        // Si venía de regreso, se detiene desde que se toca
        val enCamino = fila.x != 0f
        if (enCamino && !estado.tomaFila(fila)) return@awaitEachGesture
        val velocidad = Velocidad()
        var suelta = false
        try {
            val alPasar = awaitHorizontalTouchSlopOrCancellation(inicio.id) { cambio, _ -> cambio.consume() } ?: return@awaitEachGesture
            if (!enCamino && !estado.tomaFila(fila)) return@awaitEachGesture
            // La carta empieza a moverse donde el gesto dejó de ser un toque, para que no brinque
            val desde = fila.x - alPasar.position.x / density
            velocidad.anota(alPasar.uptimeMillis, fila.x, 0f)
            var ultimo = alPasar.uptimeMillis
            suelta = horizontalDrag(alPasar.id) {
                it.consume()
                ultimo = it.uptimeMillis
                estado.arrastraFila(fila, desde + it.position.x / density)
                velocidad.anota(it.uptimeMillis, fila.x, 0f)
            }
            velocidad.cierra(currentEvent.changes.firstOrNull { it.id == inicio.id }?.uptimeMillis ?: ultimo)
        } finally {
            // También si la fila deja de verse con el dedo encima
            if (fila.tomada) estado.sueltaFila(fila, velocidad.x, cancelado = !suelta)
        }
    }
}
