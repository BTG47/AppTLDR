package com.btg47.tldr.inicio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.titular
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Contador; Después, Cerrar o el acceso a En espera; y la navegación. */
@Composable
internal fun Pie(estado: EstadoInicio, medidas: Medidas, toque: Toque) {
    if (estado.pantalla == Pantalla.PrimeraVez) return
    val abierto = estado.abierto
    val enEspera = estado.revision.enEspera
    val conPlaca = estado.seJala && enEspera.isNotEmpty()
    Box(
        Modifier.offset(y = medidas.linea).fillMaxWidth().height(48.dp).graphicsLayer {
            estado.cuadro
            // En el relevo entra junto con las tarjetas
            alpha = if (estado.relevo != null) ((estado.tiempoRelevo - .95f) / .3f).coerceIn(0f, 1f) else 1f
        },
    ) {
        when (estado.pantalla) {
            Pantalla.Mesa -> Cuantas(estado.revision.porVer, "por ver")
            Pantalla.Lista -> Cuantas(estado.filtradas.size, "por ver")
            Pantalla.Guardado -> estado.filtradas.size.let { Cuantas(it, if (it == 1) "guardada" else "guardadas") }
            Pantalla.Mazo -> Cuantas(abierto?.let { estado.revision.mazo(it).size } ?: 0, "por ver")
            Pantalla.EnEspera -> Cuantas(enEspera.size, "en espera")
            Pantalla.Fin, Pantalla.Config, Pantalla.PrimeraVez -> Unit
        }
        when {
            abierto != null -> Discreto("Después", Iconos.Despues) { estado.mano.firstOrNull()?.let { estado.decide(it, Decision.Despues) } }
            estado.detalle != null -> Discreto("Cerrar", Iconos.Cerrar) { estado.cierraDetalle() }
            conPlaca -> PlacaEnEspera(enEspera, estado) { estado.abreEnEspera(toque.x, toque.y) }
        }
    }
    // Fuera de la línea porque también se puede deshacer mientras corre el relevo
    estado.porDeshacer?.let {
        // Cede lugar a la placa de En espera
        val x = if (conPlaca) (-46).dp else 0.dp
        key(it) { Deshacer(it, estado, Modifier.offset(x, medidas.linea).fillMaxWidth().wrapContentWidth()) }
    }
    Navegacion(estado, medidas, { estado.regresa(toque.x, toque.y) }, { estado.abreGuardado(toque.x, toque.y) })
}

/** Cada cuánto se anota lo que queda, en milisegundos. */
private const val PASO_DESHACER = 100

/** Dura 5 segundos: su línea se agota mientras tanto. Si Android vuelve a crear la pantalla, sigue donde iba. */
@Composable
private fun Deshacer(accion: PorDeshacer, estado: EstadoInicio, modifier: Modifier) {
    val entrada = remember { Animatable(0f) }
    val linea = remember { Animatable(if (estado.quieto) 1f else accion.queda / DURA_DESHACER.toFloat()) }
    LaunchedEffect(Unit) {
        // Sin animaciones la línea se queda completa; el tiempo corre igual
        if (estado.quieto) {
            entrada.snapTo(1f)
        } else {
            launch { entrada.animateTo(1f, tween(300) { Suave(it) }) }
            launch { linea.animateTo(0f, tween(accion.queda, easing = LinearEasing)) }
        }
        while (accion.queda > 0) {
            delay(PASO_DESHACER.toLong())
            accion.queda -= PASO_DESHACER
        }
        estado.vence(accion)
    }
    val deFiltros = if (estado.conFiltros) estado.mundoConFiltros else MundoMesa
    val color = ((estado.abierto ?: estado.detalle?.noticia?.newsletter)?.mundo ?: deFiltros).textoAcento
    Row(
        modifier.boton("Deshacer ${accion.decision.name.lowercase()}", estado::deshace).height(48.dp)
            .graphicsLayer {
                translationX = (1 - entrada.value) * 26 * density
                alpha = entrada.value
            }
            .drawBehind {
                val margen = 14.dp.toPx()
                drawRect(
                    color, Offset(margen, size.height - 11.dp.toPx()),
                    Size((size.width - 2 * margen) * linea.value, 3.dp.toPx()),
                )
            }
            .padding(horizontal = 14.dp),
        Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
    ) {
        Icono(Iconos.Regresar, Colores.Texto, 17.dp)
        BasicText("Deshacer", style = titular(18.sp), maxLines = 1)
    }
}

/** Cuántas noticias faltan; el número salta al cambiar. */
@Composable
internal fun BoxScope.Cuantas(cuantas: Int, que: String) {
    val salto = remember { Animatable(1f) }
    LaunchedEffect(cuantas) {
        salto.snapTo(0f)
        salto.animateTo(1f, tween(300) { Suave(it) })
    }
    Row(Modifier.align(Alignment.CenterStart).padding(start = 24.dp), Arrangement.spacedBy(5.dp)) {
        BasicText(
            "$cuantas",
            Modifier.alignByBaseline().graphicsLayer {
                translationY = (1 - salto.value) * 9 * density
                alpha = .2f + .8f * salto.value
            },
            titular(28.sp),
        )
        BasicText(que, Modifier.alignByBaseline(), cuerpo(13.5.sp))
    }
}

@Composable
internal fun BoxScope.Discreto(texto: String, icono: ImageVector, alTocar: () -> Unit) {
    Row(
        Modifier.align(Alignment.CenterEnd).padding(end = 24.dp).boton(null, alTocar).height(48.dp),
        Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
    ) {
        Icono(icono, Colores.Texto, 15.dp)
        BasicText(texto, style = cuerpo(13.5.sp))
    }
}

internal const val ICONO_GUARDADO = "ícono de Guardado"

/** Se pasa un poco de su meta, al subir y al bajar. */
private val Rebota = CubicBezierEasing(.2f, 1.8f, .4f, 1f)

/** Al guardar una noticia, el ícono salta. Si se guarda otra a medio salto, sube desde donde esté. */
@Composable
private fun Modifier.salta(estado: EstadoInicio): Modifier {
    val alto = remember { Animatable(0f) }
    LaunchedEffect(estado, estado.saltos) {
        if (estado.quieto) return@LaunchedEffect alto.snapTo(0f)
        if (estado.saltos > 0) alto.animateTo(1f, tween(170, easing = Rebota))
        alto.animateTo(0f, tween(250, easing = Rebota))
    }
    return graphicsLayer {
        translationY = -7.dp.toPx() * alto.value
        scaleX = 1 + .25f * alto.value
        scaleY = scaleX
    }
}

@Composable
internal fun Navegacion(estado: EstadoInicio, medidas: Medidas, alInicio: () -> Unit, alGuardado: () -> Unit) {
    Row(
        Modifier.offset(y = medidas.alto - medidas.abajo - 88.dp).fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
        Arrangement.SpaceAround, Alignment.CenterVertically,
    ) {
        Destino("Inicio", Iconos.Inicio, !estado.conFiltros && estado.pantalla != Pantalla.Config, alInicio)
        Destino("Guardado", Iconos.Guardar, estado.pantalla == Pantalla.Guardado, alGuardado, Modifier.salta(estado).testTag(ICONO_GUARDADO))
    }
}

@Composable
private fun Destino(nombre: String, icono: ImageVector, resalta: Boolean, alTocar: () -> Unit, modifierDelIcono: Modifier = Modifier) {
    val color = if (resalta) Color.White else Colores.Navegacion
    Row(
        Modifier.boton(null, alTocar).height(48.dp).padding(horizontal = 18.dp),
        Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
    ) {
        Box(modifierDelIcono) { Icono(icono, color, 20.dp) }
        BasicText(nombre, style = titular(17.sp, peso = if (resalta) FontWeight.Black else FontWeight.Bold).copy(color = color), maxLines = 1)
    }
}
