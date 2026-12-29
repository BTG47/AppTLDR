package com.btg47.tldr.inicio

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.fondo.Curva
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.fondo.vaiven
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.FormaBoton
import com.btg47.tldr.ui.FormaTarjeta
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.LetraContenida
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.Poligono
import com.btg47.tldr.ui.Resumen
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.fijo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.poligono
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular
import com.btg47.tldr.ui.tituloDeNoticia
import kotlin.math.sin

internal val Suave = Curva(.2f, 1f, .3f, 1f)
private val CorteImagen = Poligono(0f, 0f, 1f, 0f, 1f, .82f, 0f, 1f)

// El filo del acento respira entre estas dos formas
private val filoDesde = floatArrayOf(0f, .04f, .99f, .014f, 1f, .97f, .02f, 1f)
private val filoHasta = floatArrayOf(.01f, .03f, 1f, .024f, .99f, .99f, 0f, .986f)

/** Lugar de la tarjeta que solo se prepara al iniciar. */
internal const val ENSAYO = 3

/** [lugar]: 0 enfrente, 1 detrás, 2 preparada y todavía invisible, -1 saliendo, o [ENSAYO]. */
@Composable
internal fun Tarjeta(tarjeta: TarjetaViva, estado: EstadoInicio, medidas: Medidas, lugar: Int) {
    val mundo = tarjeta.noticia.newsletter.mundo
    val alFrente = lugar == 0
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                estado.cuadro
                val hundida = 1 - tarjeta.alzada.valor
                alpha = when {
                    // Casi transparente y no del todo: si no, Android no la dibuja y no queda preparada
                    lugar == ENSAYO -> .004f
                    lugar == 2 || !estado.seVe(tarjeta) -> 0f
                    else -> 1f
                }
                translationX = tarjeta.x * density
                translationY = (tarjeta.y + hundida * 12) * density
                val porRepartir = if (tarjeta.repartida && tarjeta.y > 0) tarjeta.y / FUERA_ABAJO * 7 else 0f
                rotationZ = tarjeta.x / 26 + hundida * (2.6f + sin(estado.fondo.tiempo * .7f) * .7f) + porRepartir
                scaleX = 1 - hundida * .045f
                scaleY = scaleX
            }
            .then(if (alFrente) Modifier else Modifier.clearAndSetSemantics {}),
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer()
                .dropShadow(FormaTarjeta, Shadow(18.dp, Color.Black, offset = DpOffset(0.dp, 10.dp), alpha = .45f)),
        )
        Filo(estado, mundo)
        Column(Modifier.fillMaxSize().graphicsLayer().clip(FormaTarjeta).background(Colores.Tarjeta)) {
            val altoImagen by animateDpAsState(if (tarjeta.abierta) 84.dp else medidas.imagen, tween(340), label = "imagen")
            ImagenDeNoticia(tarjeta, estado, mundo, Modifier.fillMaxWidth().height(altoImagen))
            if (tarjeta.paso != null) {
                TextoDePaso(tarjeta, tarjeta.paso, estado, Modifier.weight(1f).fillMaxWidth())
                LetraContenida { AccionesDePaso(tarjeta, tarjeta.paso, estado, mundo, alFrente) }
                return@Column
            }
            Texto(tarjeta, estado, mundo, Modifier.weight(1f))
            val contexto = LocalContext.current
            LetraContenida {
                Acciones(
                    tarjeta.noticia, mundo, alFrente, conGuardar = !tarjeta.guardada,
                    abre = { if (estado.seVe(tarjeta)) contexto.abreArticulo(estado.vista(tarjeta.noticia).url) },
                    decide = { estado.decide(tarjeta, it) },
                )
            }
        }
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { estado.cuadro; alpha = ((1 - tarjeta.alzada.valor) * .62f).coerceIn(0f, 1f) }
                .background(Color.Black, FormaTarjeta),
        )
    }
}

@Composable
private fun Filo(estado: EstadoInicio, mundo: Mundo) {
    val forma = remember { Path() }
    val puntos = remember { FloatArray(filoDesde.size) }
    Box(Modifier.fillMaxSize().graphicsLayer().drawBehind {
        estado.cuadro
        val t = vaiven(estado.fondo.tiempo, 9f)
        for (i in puntos.indices) puntos[i] = mezcla(filoDesde[i], filoHasta[i], t)
        forma.poligono(Rect(6.dp.toPx(), 0f, size.width + 5.dp.toPx(), size.height + 5.dp.toPx()), puntos)
        drawPath(forma, mundo.acento)
    })
}

/** Entrada escalonada al abrir un mazo: cada parte llega 40 ms después de la anterior. */
internal fun Modifier.llega(tarjeta: TarjetaViva, estado: EstadoInicio, orden: Int) = graphicsLayer {
    estado.cuadro
    val p = Suave((tarjeta.entrada - orden * .04f) / .38f)
    translationX = (1 - p) * 26 * density
    alpha = p
}

@Composable
private fun ImagenDeNoticia(tarjeta: TarjetaViva, estado: EstadoInicio, mundo: Mundo, modifier: Modifier) {
    val archivo by remember(estado, tarjeta) { derivedStateOf { estado.vista(tarjeta.noticia).imagen } }
    val imagen = archivo?.let { imagenDeNoticia(it) }
    // Si llega cuando la tarjeta ya se ve, aparece poco a poco sobre la palabra
    val aparece = animateFloatAsState(if (imagen != null) 1f else 0f, tween(340), label = "aparece")
    val cubre by remember(aparece) { derivedStateOf { aparece.value == 1f } }
    Box(
        modifier.graphicsLayer {
            clip = true
            // Al abrir un mazo la imagen se descubre de izquierda a derecha
            shape = if (tarjeta.entrada >= .42f) CorteImagen else {
                estado.cuadro
                val p = Suave(tarjeta.entrada / .42f)
                Poligono(0f, 0f, p, 0f, p, 1 - .18f * p, 0f, 1f)
            }
        }.background(tarjeta.noticia.hondo),
    ) {
        if (imagen == null || !cubre) {
            val densidad = LocalDensity.current
            val palabra = titular(densidad.fijo(132f), .8f).copy(color = tarjeta.noticia.colorDePalabra, letterSpacing = (-.03).em)
            BasicText(
                tarjeta.noticia.palabra,
                Modifier.clearAndSetSemantics {}
                    .offset((-8).dp, 22.dp)
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .graphicsLayer { estado.cuadro; translationX = -46 * density * vaiven(estado.fondo.tiempo, 24f) }
                    .sinAire(palabra),
                style = palabra,
                softWrap = false, maxLines = 1,
            )
        }
        if (imagen != null) {
            Image(
                imagen, contentDescription = null, contentScale = ContentScale.Crop,
                colorFilter = remember(mundo) { dosTintas(mundo.tinte) },
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    estado.cuadro
                    alpha = aparece.value
                    val t = vaiven(estado.fondo.tiempo, 22f)
                    scaleX = mezcla(1.03f, 1.12f, t)
                    scaleY = scaleX
                    translationX = -.02f * size.width * t
                    translationY = .015f * size.height * t
                },
            )
        }
    }
}

@Composable
private fun Texto(tarjeta: TarjetaViva, estado: EstadoInicio, mundo: Mundo, modifier: Modifier) {
    val noticia = tarjeta.noticia
    Column(
        modifier.padding(horizontal = 24.dp)
            .then(if (tarjeta.abierta) Modifier.verticalScroll(tarjeta.desliza) else Modifier)
            .padding(top = 10.dp),
    ) {
        Row(Modifier.fillMaxWidth().llega(tarjeta, estado, 1), Arrangement.SpaceBetween) {
            val dato = cuerpo(13.5.sp).copy(color = Colores.Secundario)
            if (noticia.patrocinio) MarcaDePatrocinio(Modifier.padding(end = 8.dp))
            BasicText(noticia.seccion, Modifier.weight(1f), dato, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(tarjeta.dias?.let(::caducaEn) ?: noticia.tiempo, Modifier.padding(start = 8.dp), dato, maxLines = 1)
        }
        val titulo = remember(noticia.titulo) { tituloDeNoticia(noticia.titulo) }
        BasicText(
            noticia.titulo,
            Modifier.padding(top = 9.dp, bottom = 11.dp).llega(tarjeta, estado, 2).sinAire(titulo),
            style = titulo,
        )
        if (tarjeta.abierta) {
            BasicText(noticia.resumen, style = Resumen)
            LeerMas("Leer menos", mundo) { tarjeta.abierta = false }
        } else {
            ResumenCortado(tarjeta, mundo, Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp).llega(tarjeta, estado, 3))
        }
    }
}

/** Corta el resumen en el último renglón que cabe y solo entonces ofrece "Leer más". */
@Composable
private fun ResumenCortado(tarjeta: TarjetaViva, mundo: Mundo, modifier: Modifier) {
    val mide = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val alto = constraints.maxHeight
        val ancho = constraints.maxWidth
        val densidad = LocalDensity.current
        val renglones = remember(tarjeta.noticia, alto, ancho, densidad) {
            val completo = mide.measure(tarjeta.noticia.resumen, Resumen, constraints = Constraints(maxWidth = ancho))
            if (completo.size.height <= alto) Int.MAX_VALUE
            else with(densidad) { ((alto - 36.dp.toPx()) / (completo.size.height / completo.lineCount)).toInt() }.coerceAtLeast(1)
        }
        SideEffect {
            tarjeta.seCorta = renglones != Int.MAX_VALUE
            if (tarjeta.seCorta && tarjeta.seExpande) tarjeta.abierta = true
            tarjeta.seExpande = false
        }
        Column {
            BasicText(tarjeta.noticia.resumen, style = Resumen, maxLines = renglones, overflow = TextOverflow.Ellipsis)
            if (renglones != Int.MAX_VALUE) LeerMas("Leer más", mundo) { tarjeta.abierta = true }
        }
    }
}

@Composable
private fun LeerMas(texto: String, mundo: Mundo, alTocar: () -> Unit) {
    Box(Modifier.boton(null, alTocar).height(36.dp).padding(end = 20.dp), Alignment.CenterStart) {
        BasicText(texto, style = cuerpo(14.5.sp, peso = FontWeight.Bold).copy(color = mundo.textoAcento))
    }
}

@Composable
private fun Acciones(noticia: Noticia, mundo: Mundo, activas: Boolean, conGuardar: Boolean, abre: () -> Unit, decide: (Decision) -> Unit) {
    FilaDeAcciones {
        Accion("← Eliminar", "Eliminar ${noticia.titulo}", Iconos.Eliminar, activas) { decide(Decision.Eliminar) }
        BotonPrincipal("Abrir artículo", Iconos.Abrir, mundo, activas, abre)
        if (conGuardar) Accion("Guardar →", "Guardar ${noticia.titulo}", Iconos.Guardar, activas) { decide(Decision.Guardar) }
    }
}

@Composable
internal fun FilaDeAcciones(contenido: @Composable RowScope.() -> Unit) = Row(
    Modifier.padding(start = 12.dp, end = 12.dp, bottom = 22.dp).height(48.dp),
    Arrangement.spacedBy(4.dp), Alignment.CenterVertically, contenido,
)

@Composable
internal fun RowScope.BotonPrincipal(texto: String, icono: ImageVector?, mundo: Mundo, activo: Boolean, alTocar: () -> Unit) {
    Row(
        Modifier.weight(1f).boton(null, alTocar, activo).height(44.dp).background(mundo.acento, FormaBoton),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        BasicText(texto, style = titular(19.sp).copy(color = mundo.sobreAcento), maxLines = 1)
        if (icono != null) {
            Spacer(Modifier.width(6.dp))
            Icono(icono, mundo.sobreAcento, 18.dp)
        }
    }
}

@Composable
internal fun Accion(leyenda: String, descripcion: String, icono: ImageVector, activa: Boolean, alTocar: () -> Unit) {
    Column(
        Modifier.width(72.dp).height(48.dp).boton(descripcion, alTocar, activa),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        Icono(icono, Colores.Icono, 20.dp)
        BasicText(
            leyenda, style = cuerpo(11.5.sp, 1f).copy(color = Colores.Icono, textAlign = TextAlign.Center),
            softWrap = false, maxLines = 1,
        )
    }
}
