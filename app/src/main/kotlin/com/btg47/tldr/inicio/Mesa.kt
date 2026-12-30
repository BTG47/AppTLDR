package com.btg47.tldr.inicio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.fondo.ALTURA_AVISO
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.fondo.tramo
import com.btg47.tldr.fondo.vaiven
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.FormaPlaca
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.poligono
import com.btg47.tldr.ui.titular
import kotlin.math.roundToInt

/** Lo que se toca de la mesa: el llavero, el globo y el encabezado. Las etiquetas las dibuja [Etiquetas], por encima. */
@Composable
internal fun Mesa(estado: EstadoInicio, medidas: Medidas, vacia: Pair<String, String>, toque: Toque) {
    // Sigue compuesta aunque no se vea, para que regresar no cueste un cuadro
    Box(Modifier.fillMaxSize().then(if (estado.pantalla == Pantalla.Mesa) Modifier else Modifier.clearAndSetSemantics {})) {
        Box(Modifier.fillMaxSize().gestoDeLlavero(estado, medidas))
        Encabezado(estado, medidas, vacia, toque, Modifier.offset(20.dp, medidas.mesa).width(medidas.tarjetaAncho))
        Accesos(estado, medidas)
    }
}

/** El título de la mesa o de la Lista cuando no hay Nuevas, y su explicación, que la mesa solo muestra sin newsletters. */
internal fun vacia(revision: Revision, aviso: Aviso?, buscando: Boolean): Pair<String, String> = if (revision.newsletters.isNotEmpty() && revision.llegaronHoy) {
    "No hay noticias por ver" to ""
} else if (revision.newsletters.isEmpty() && revision.todos.isNotEmpty()) {
    "Todo está apagado" to "Enciende un newsletter en Config para ver sus noticias."
} else when (aviso) {
    null if !buscando -> "Hoy no han llegado noticias" to "TLDR suele llegar entre semana, de 6:30 a 9:00. Jala hacia abajo para volver a buscar."
    Aviso.ConDudas -> "Hoy no han llegado noticias" to "Puede faltar una noticia de un correo anterior. Puedes leerlo en Outlook."
    null, Aviso.Actualizando -> "Buscando noticias…" to ""
    Aviso.Conectando -> "Aún no hay noticias" to "Termina de iniciar sesión en la página de Microsoft."
    Aviso.SinInternet -> "Aún no hay noticias" to "Cuando tengas internet, jala hacia abajo para buscarlas."
    Aviso.Falla -> "Aún no hay noticias" to "Puede ser algo pasajero. Espera unos minutos y jala hacia abajo."
    Aviso.Ilegible -> "Aún no hay noticias" to "Llegó un correo de TLDR que la app no entiende. Puedes leerlo en Outlook."
    else -> "Aún no hay noticias" to "Toca la cinta e inicia sesión. La app buscará los TLDR que lleguen a tu correo."
}

/** Lo que se toca y se lee de la cinta. La dibuja el fondo. */
@Composable
internal fun CintaDeAviso(aviso: Aviso, medidas: Medidas, alConectar: () -> Unit) {
    val lugar = Modifier.offset(y = medidas.arriba + (ALTURA_AVISO * medidas.escala).dp - 24.dp).fillMaxWidth().height(48.dp)
    val texto = aviso.texto.replace("  ///  ", ". ")
    if (aviso.conecta) {
        Box(lugar.boton(texto, alConectar))
    } else {
        // Sin atender el dedo, para que también se pueda jalar desde aquí
        Box(lugar.semantics { contentDescription = texto; liveRegion = LiveRegionMode.Polite })
    }
}

/** Dónde está cada etiqueta para el lector de pantalla y el teclado. El dedo se atiende en [gestoDeLlavero]. */
@Composable
private fun Accesos(estado: EstadoInicio, medidas: Medidas) {
    val llavero = estado.llavero
    val density = LocalDensity.current.density
    val gira = if (llavero.tope == 0f) Modifier else Modifier.semantics {
        verticalScrollAxisRange = ScrollAxisRange({ -llavero.rollo }, { llavero.tope })
        scrollBy { _, y ->
            llavero.tomaGiro()
            estado.gira((-y / density / medidas.escala).coerceIn(-llavero.tope - llavero.rollo, -llavero.rollo))
            estado.sueltaGiro(0f)
            true
        }
    }
    Box(Modifier.fillMaxSize().then(gira)) {
        llavero.etiquetas.forEach { etiqueta ->
            val quedan = etiqueta.porVer
            val abre = { estado.abre(etiqueta.newsletter) }
            Box(
                Modifier
                    .offset {
                        val unidad = medidas.escala * density
                        IntOffset(
                            ((llavero.reposoX(etiqueta) - LARGO / 2) * unidad).roundToInt(),
                            ((llavero.reposoY(etiqueta) - llavero.altoEtiqueta / 2) * unidad).roundToInt(),
                        )
                    }
                    .size((LARGO * medidas.escala).dp, (llavero.altoEtiqueta * medidas.escala).dp)
                    .semantics {
                        contentDescription = "${etiqueta.newsletter.nombre}, ${if (quedan > 0) "$quedan por ver" else "listo"}"
                        role = Role.Button
                        if (quedan > 0) onClick { abre(); true } else disabled()
                    }
                    .onFocusChanged {
                        if (it.isFocused) {
                            llavero.aLaVista(etiqueta)
                            estado.enfoca(etiqueta)
                        } else if (llavero.enfocada === etiqueta) estado.enfoca(null)
                    }
                    .onKeyEvent {
                        val entra = it.key == Key.Enter || it.key == Key.DirectionCenter || it.key == Key.Spacebar
                        if (entra && it.type == KeyEventType.KeyUp) abre()
                        entra
                    }
                    .focusable(enabled = estado.pantalla == Pantalla.Mesa),
            )
        }
    }
}

/** Las etiquetas del llavero. Van sobre las tarjetas: la elegida cubre la suya y se abre para descubrirla. */
@Composable
internal fun Etiquetas(estado: EstadoInicio, medidas: Medidas) {
    val letras = rememberTextMeasurer()
    val llavero = estado.llavero
    val ventanas = llavero.etiquetas.map { key(it.indice) { rememberGraphicsLayer() } }
    val pinta = remember(letras, llavero) { PintaLlavero(letras, ventanas) }
    // Si no caben todas, se desvanecen al acercarse al encabezado y al pie
    val orilla = remember(medidas) {
        val u = medidas.escala
        val centro = medidas.centroMesa
        Brush.verticalGradient(
            0f to Color.Black, 28 / 562f to Color.Transparent, 508 / 562f to Color.Transparent, 1f to Color.Black,
            startY = (centro - 270) * u, endY = (centro + 292) * u,
        )
    }
    // Al abrir una, deja de desvanecerlas poco a poco
    fun desvanece() = if (estado.llavero.tope > 0) 1 - tramo(estado.llavero.avance, 0f, .3f) else 0f
    Canvas(
        Modifier.fillMaxSize().graphicsLayer {
            estado.cuadro
            alpha = 1 - estado.fuera
            compositingStrategy = if (desvanece() > 0) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        },
    ) {
        estado.cuadro
        if (estado.llavero.abierto || estado.fuera == 1f) return@Canvas
        enUnidades(medidas) { with(pinta) { pinta(estado.llavero, estado.fondo, medidas.escala * density) } }
        if (desvanece() > 0) {
            scale(density, Offset.Zero) { drawRect(orilla, size = size, alpha = desvanece(), blendMode = BlendMode.DstOut) }
        }
    }
}

@Composable
private fun Encabezado(estado: EstadoInicio, medidas: Medidas, vacia: Pair<String, String>, toque: Toque, modifier: Modifier) {
    val sinNewsletters = estado.llavero.etiquetas.isEmpty()
    Column(
        modifier.graphicsLayer {
            estado.cuadro
            alpha = (1 - tramo(estado.llavero.avance, 0f, .2f)) * (1 - estado.fuera)
            // Baja con la cinta al jalar, para que no lo tape
            translationY = estado.fondo.jalon.valor * medidas.escala * density
        },
    ) {
        Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            val titulo = if (estado.revision.porVer == 0) vacia.first else "¿Por dónde empiezas?"
            // Jalar no se puede con el lector de pantalla
            val actualiza = Modifier.semantics { customActions = listOf(CustomAccessibilityAction("Actualizar") { estado.alJalar(); true }) }
            BasicText(
                titulo, Modifier.padding(start = 4.dp).weight(1f).then(actualiza), titular(27.sp), maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 27.sp),
            )
            val enMesa = estado.pantalla == Pantalla.Mesa
            IconoDeMesa(Iconos.Lista, Modifier.boton("Ver como lista", { estado.abreLista(toque.x, toque.y) }, activo = enMesa))
            BotonDeConfig(estado, toque, Modifier.offset(x = 10.dp), activo = enMesa)
        }
        if (sinNewsletters) BasicText(vacia.second, Modifier.padding(horizontal = 4.dp), cuerpo(15.5.sp).copy(color = Colores.Secundario))
    }
}

@Composable
internal fun BotonDeConfig(estado: EstadoInicio, toque: Toque, modifier: Modifier, activo: Boolean = true) =
    IconoDeMesa(Iconos.Config, modifier.boton("Config", { estado.abreConfig(toque.x, toque.y) }, activo))

@Composable
private fun IconoDeMesa(icono: ImageVector, modifier: Modifier) {
    Box(modifier.size(44.dp, 48.dp), Alignment.Center) {
        Icono(icono, Colores.Icono, 22.dp)
    }
}

@Composable
internal fun BoxScope.PlacaEnEspera(enEspera: List<EnEspera>, estado: EstadoInicio, alTocar: () -> Unit) {
    val forma = remember { Path() }
    val caducanEnUnDia = enEspera.count { it.dias == 1 }
    val acento = enEspera.first().noticia.newsletter.mundo.acento
    Row(
        Modifier.align(Alignment.CenterEnd).wrapContentHeight(unbounded = true).padding(end = 14.dp).boton(null, alTocar)
            .drawBehind {
                estado.cuadro
                val t = vaiven(estado.fondo.tiempo, 5f)
                val puntos = FloatArray(8) { mezcla(filoPlacaDesde[it], filoPlacaHasta[it], t) }
                forma.poligono(Rect(5.dp.toPx(), 3.dp.toPx(), size.width + 5.dp.toPx(), size.height + 5.dp.toPx()), puntos)
                drawPath(forma, acento)
            }
            .background(Colores.Texto, FormaPlaca).heightIn(min = 51.dp)
            .padding(start = 18.dp, end = 22.dp, top = 5.dp, bottom = 6.dp),
        Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
    ) {
        Icono(Iconos.Reloj, Colores.Tinta, 24.dp)
        Column {
            BasicText("${enEspera.size} en espera", style = titular(22.sp).copy(color = Colores.Tinta), maxLines = 1)
            if (caducanEnUnDia > 0) {
                val caducan = if (caducanEnUnDia == 1) "1 caduca" else "$caducanEnUnDia caducan"
                BasicText("$caducan en 1 día", style = cuerpo(12.5.sp, 1f, FontWeight.Bold).copy(color = Colores.Tinta), maxLines = 1)
            }
        }
    }
}

private val filoPlacaDesde = floatArrayOf(.05f, 0f, 1f, .04f, .96f, 1f, 0f, .96f)
private val filoPlacaHasta = floatArrayOf(.03f, .06f, .99f, 0f, .98f, .95f, .01f, 1f)
