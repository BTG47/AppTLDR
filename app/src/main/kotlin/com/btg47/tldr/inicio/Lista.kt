package com.btg47.tldr.inicio

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.fondo.vaiven
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.Poligono
import com.btg47.tldr.ui.Resumen
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.fijo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.poligono
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val CorteMini = Poligono(0f, 0f, 1f, 0f, .85f, 1f, 0f, 1f)
private val FranjaTocada = Poligono(.04f, 0f, .99f, .04f, .95f, .94f, 0f, 1f)
private val EcoTocado = Poligono(.04f, .06f, 1f, 0f, .96f, 1f, 0f, .96f)
private val FiltroApagado = Color(0xFFC2C3CC)

// La barra del filtro elegido, y las dos formas entre las que respira su eco
private val barra = floatArrayOf(.02f, .1f, 1f, 0f, .95f, .92f, .06f, 1f)
private val ecoDesde = floatArrayOf(.04f, .22f, .99f, .04f, .97f, .88f, .02f, .96f)
private val ecoHasta = floatArrayOf(.06f, .04f, 1f, .16f, .93f, .94f, 0f, 1f)

/** El mismo resorte de la tarjeta. */
private const val RIGIDEZ = 330f
private val amortigua = 26f / (2 * sqrt(RIGIDEZ))

/** Las Nuevas de todos los newsletters, en el orden de la mesa, o las Guardadas. [vacia]: título y explicación si no hay ninguna Nueva. */
@Composable
internal fun Lista(estado: EstadoInicio, medidas: Medidas, vacia: Pair<String, String>, toque: Toque, quieto: Boolean) {
    if (!estado.conFiltros) return
    val enGuardado = estado.pantalla == Pantalla.Guardado
    val atras = estado.detalle != null
    // Sin noticias se jala para actualizar, igual que en la mesa
    if (estado.seJala) Box(Modifier.fillMaxSize().gestoDeLlavero(estado, medidas))
    Column(
        Modifier
            .offset(y = 92.dp + medidas.arriba).fillMaxWidth().height(medidas.linea - 98.dp - medidas.arriba)
            .graphicsLayer {
                estado.cuadro
                val p = Suave(estado.pila.atras)
                alpha = 1 - .88f * p
                scaleX = 1 - .05f * p
                scaleY = scaleX
                // Baja con la cinta al jalar, para que no la tape
                translationY = estado.fondo.jalon.valor * medidas.escala * density
            }
            .then(if (atras) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        val filtro = estado.filtro
        if (estado.filtrables.isNotEmpty()) {
            // Cada pantalla tiene su filtro: la barra no viaja de una a otra
            key(enGuardado) { Newsletters(estado, toque, quieto) }
            val secciones = estado.secciones
            if (filtro != null && secciones.size > 1) Secciones(filtro, secciones, estado)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (estado.pila.filas.isNotEmpty()) {
                // Con otro filtro se empieza desde arriba
                key(enGuardado, filtro, estado.seccion) { Filas(estado, toque, quieto) }
            } else if (enGuardado) {
                Nada("Nada guardado", "Desliza una noticia a la derecha y se queda aquí hasta que la borres.", icono = Iconos.Guardar)
            } else if (estado.revision.porVer == 0) {
                Nada(vacia.first, vacia.second, Modifier.semantics { customActions = listOf(CustomAccessibilityAction("Actualizar") { estado.alJalar(); true }) })
            } else if (filtro != null) {
                val otras = estado.revision.porVer
                val quedan = if (otras == 1) "Te queda 1 noticia" else "Te quedan $otras noticias"
                Nada("Terminaste ${filtro.nombre}", "$quedan en los otros newsletters.", icono = Iconos.Luna)
            }
        }
    }
}

/** Una sola barra viaja con resorte hasta el newsletter elegido. */
@Composable
private fun Newsletters(estado: EstadoInicio, toque: Toque, quieto: Boolean) {
    val mundo = estado.mundoConFiltros
    val lugares = remember { mutableStateMapOf<Newsletter?, Pair<Float, Float>>() }
    val x = remember { Animatable(0f) }
    val ancho = remember { Animatable(0f) }
    val destino = lugares[estado.filtro]
    LaunchedEffect(destino) {
        val (suX, suAncho) = destino ?: return@LaunchedEffect
        if (quieto || ancho.value == 0f) {
            x.snapTo(suX)
            ancho.snapTo(suAncho)
        } else {
            launch { x.animateTo(suX, spring(amortigua, RIGIDEZ)) }
            launch { ancho.animateTo(suAncho, spring(amortigua, RIGIDEZ)) }
        }
    }
    val acento by animateColorAsState(mundo.acento, tween(if (quieto) 0 else 350), label = "acento")
    val eco by animateColorAsState(mundo.textoAcento, tween(if (quieto) 0 else 350), label = "eco")
    val forma = remember { Path() }
    val puntos = remember { FloatArray(barra.size) }
    Row(
        Modifier.fillMaxWidth().height(48.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp).drawBehind {
            estado.cuadro
            if (ancho.value <= 0f) return@drawBehind
            val t = vaiven(estado.fondo.tiempo, 5f)
            for (i in puntos.indices) puntos[i] = mezcla(ecoDesde[i], ecoHasta[i], t)
            val marco = Rect(x.value, 8.dp.toPx(), x.value + ancho.value, 40.dp.toPx())
            forma.poligono(Rect(marco.left - 5.dp.toPx(), marco.top - 3.dp.toPx(), marco.right + 5.dp.toPx(), marco.bottom + 3.dp.toPx()), puntos)
            drawPath(forma, eco, alpha = .5f)
            forma.poligono(marco, barra)
            drawPath(forma, acento)
        },
    ) {
        for (newsletter in listOf(null) + estado.filtrables) {
            val elegido = newsletter == estado.filtro
            val color by animateColorAsState(if (elegido) mundo.sobreAcento else FiltroApagado, tween(if (quieto) 0 else 200), label = "filtro")
            Box(
                Modifier.onPlaced { lugares[newsletter] = it.positionInParent().x to it.size.width.toFloat() }
                    .boton(null, { estado.filtra(newsletter, x = toque.x, y = toque.y) }, activo = estado.detalle == null)
                    .semantics { selected = elegido }
                    .fillMaxHeight().padding(horizontal = 12.dp),
                Alignment.Center,
            ) { BasicText(newsletter?.nombre ?: "Todo", style = titular(21.sp).copy(color = color), maxLines = 1) }
        }
    }
}

/** Tocar la elegida quita su filtro. */
@Composable
private fun Secciones(newsletter: Newsletter, secciones: List<String>, estado: EstadoInicio) {
    key(newsletter) {
        Row(
            Modifier.fillMaxWidth().height(46.dp).horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            Arrangement.spacedBy(4.dp),
        ) {
            for (seccion in secciones) {
                val elegida = seccion == estado.seccion
                Box(
                    Modifier.boton(null, { estado.filtra(newsletter, seccion.takeIf { !elegida }) }, activo = estado.detalle == null)
                        .semantics { selected = elegida }
                        .height(44.dp).padding(horizontal = 9.dp)
                        .drawBehind {
                            val alto = 3.dp.toPx()
                            if (elegida) drawRect(newsletter.mundo.textoAcento, Offset(0f, size.height - 6.dp.toPx() - alto), Size(size.width, alto))
                        },
                    Alignment.Center,
                ) {
                    val estilo = cuerpo(14.sp, peso = if (elegida) FontWeight.Bold else FontWeight.Medium)
                    BasicText(seccion, style = estilo.copy(color = if (elegida) Color.White else Colores.Secundario), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Filas(estado: EstadoInicio, toque: Toque, quieto: Boolean) {
    val pila = estado.pila
    val lista = rememberLazyListState()
    LlevaALaQueRegresa(pila, lista)
    LazyColumn(
        Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.desvaneceOrillas(),
        state = lista,
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        userScrollEnabled = estado.detalle == null,
    ) {
        itemsIndexed(pila.filas, key = { _, fila -> fila.noticia.id }) { i, fila ->
            val seMueve = if (quieto) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)
            val noticia = fila.noticia
            val dato = listOf(noticia.seccion, noticia.etiqueta).filter { it.isNotEmpty() }.joinToString(", ")
            Fila(fila, i, estado, dato, { estado.abreDetalle(fila, toque.x, toque.y) }, seMueve.sigueLaCurva { lista.layoutInfo.viewportSize.height }) {
                FilaDeLista(fila, estado, presionada = it)
            }
        }
    }
}

/** La fila se corre hasta unos 16 dp según su altura, como el horizonte. */
private fun Modifier.sigueLaCurva(altoDeLaLista: () -> Int) = layout { medible, limites ->
    val fila = medible.measure(limites)
    layout(fila.width, fila.height) {
        val alto = altoDeLaLista().coerceAtLeast(1)
        val y = coordinates?.positionInParent()?.y ?: 0f
        val u = (y + fila.height / 2 - alto * .4f) / alto
        fila.place((46.dp.toPx() * u * u).roundToInt(), 0)
    }
}

@Composable
private fun BoxScope.FilaDeLista(fila: FilaViva, estado: EstadoInicio, presionada: Boolean) {
    val noticia = fila.noticia
    val mundo = noticia.newsletter.mundo
    fun tinta(color: Color) = if (presionada) Colores.Tinta else color
    if (presionada) {
        Box(Modifier.matchParentSize().padding(start = 84.dp, end = 20.dp, top = 5.dp, bottom = 1.dp).background(mundo.acento, EcoTocado))
        Box(Modifier.matchParentSize().padding(start = 84.dp, end = 20.dp, top = 4.dp, bottom = 4.dp).background(Colores.Texto, FranjaTocada))
    }
    Row(Modifier.fillMaxWidth().height(86.dp).sigueAlDedo(fila, estado), verticalAlignment = Alignment.CenterVertically) {
        // Empieza 24 dp fuera de la pantalla, para que la curva no la despegue de la orilla
        Miniatura(noticia, estado, mundo, Modifier.width(112.dp).wrapContentWidth(Alignment.End, unbounded = true).size(136.dp, 78.dp))
        Column(Modifier.weight(1f).padding(start = 8.dp, end = 36.dp)) {
            val dato = cuerpo(12.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BasicText(noticia.newsletter.nombre, style = cuerpo(12.5.sp, peso = FontWeight.Bold).copy(color = tinta(mundo.textoAcento)), maxLines = 1)
                BasicText(
                    noticia.seccion, Modifier.weight(1f), dato.copy(color = tinta(Colores.Secundario)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                BasicText(noticia.etiqueta, style = dato.copy(color = tinta(Colores.Secundario)), maxLines = 1)
            }
            BasicText(
                noticia.titulo, Modifier.padding(top = 5.dp), titular(19.5.sp, 1.06f).copy(color = tinta(Colores.Texto)),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** La imagen a dos tintas o, sin ella, el nombre de la sección recortado. */
@Composable
private fun Miniatura(noticia: Noticia, estado: EstadoInicio, mundo: Mundo, modifier: Modifier) {
    val archivo by remember(estado, noticia) { derivedStateOf { estado.vista(noticia).imagen } }
    val imagen = archivo?.let { imagenDeNoticia(it, mini = true) }
    Box(modifier.clip(CorteMini).background(mundo.hondo)) {
        if (imagen != null) {
            Image(
                imagen, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                colorFilter = remember(mundo) { dosTintas(mundo.tinte) },
            )
        } else {
            val palabra = titular(LocalDensity.current.fijo(74f), 78 / 74f).copy(color = mundo.acento, letterSpacing = (-.03).em)
            BasicText(
                noticia.seccion.substringBefore(" & "),
                Modifier.offset(x = 20.dp).wrapContentSize(Alignment.TopStart, unbounded = true),
                palabra, softWrap = false, maxLines = 1,
            )
        }
    }
}

@Composable
private fun Nada(titulo: String, explica: String, modifier: Modifier = Modifier, icono: ImageVector? = null) {
    Column(Modifier.padding(start = 28.dp, end = 28.dp, top = 90.dp)) {
        val estilo = titular(72.sp, .86f)
        BasicText(titulo, modifier.sinAire(estilo).semantics { liveRegion = LiveRegionMode.Polite }, estilo)
        BasicText(explica, Modifier.padding(top = 18.dp, bottom = 26.dp).widthIn(max = 280.dp), Resumen)
        if (icono != null) Icono(icono, Colores.Texto, 54.dp)
    }
}
