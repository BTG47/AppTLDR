package com.btg47.tldr.inicio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.titular

/** Contador, Después o el acceso a En espera, y la navegación. */
@Composable
internal fun Pie(estado: EstadoInicio, medidas: Medidas, toque: Toque, enEspera: ResumenEnEspera?) {
    val abierto = estado.abierto
    val porVer = abierto?.let { estado.revision.mazo(it).size } ?: estado.revision.porVer
    Box(
        Modifier.offset(y = medidas.linea).fillMaxWidth().height(48.dp).graphicsLayer {
            estado.cuadro
            // En el relevo entra junto con las tarjetas
            alpha = if (estado.relevo != null) ((estado.tiempoRelevo - .95f) / .3f).coerceIn(0f, 1f) else 1f
        },
    ) {
        PorVer(porVer)
        if (abierto != null) {
            Despues { estado.mano.firstOrNull()?.let { estado.decide(it, Decision.Despues) } }
        } else if (enEspera != null) {
            PlacaEnEspera(enEspera, estado)
        }
    }
    Navegacion(medidas) { estado.regresa(toque.x, toque.y) }
}

/** Cuántas noticias faltan; el número salta al cambiar. */
@Composable
internal fun BoxScope.PorVer(cuantas: Int) {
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
        BasicText("por ver", Modifier.alignByBaseline(), cuerpo(13.5.sp))
    }
}

@Composable
internal fun BoxScope.Despues(alTocar: () -> Unit) {
    Row(
        Modifier.align(Alignment.CenterEnd).padding(end = 24.dp).boton(null, alTocar).height(48.dp),
        Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
    ) {
        Icono(Iconos.Despues, Colores.Texto, 15.dp)
        BasicText("Después", style = cuerpo(13.5.sp))
    }
}

@Composable
internal fun Navegacion(medidas: Medidas, alInicio: () -> Unit) {
    Row(
        Modifier.offset(y = medidas.alto - medidas.abajo - 88.dp).fillMaxWidth().height(64.dp).padding(horizontal = 24.dp),
        Arrangement.SpaceAround, Alignment.CenterVertically,
    ) {
        Destino("Inicio", Iconos.Inicio, Color.White, FontWeight.Black, Modifier.boton(null, alInicio))
        // Su pantalla llega en #14
        Destino("Guardado", Iconos.Guardar, Colores.Navegacion, FontWeight.Bold, Modifier)
    }
}

@Composable
private fun Destino(nombre: String, icono: ImageVector, color: Color, peso: FontWeight, modifier: Modifier) {
    Row(
        modifier.height(48.dp).padding(horizontal = 18.dp),
        Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
    ) {
        Icono(icono, color, 20.dp)
        BasicText(nombre, style = titular(17.sp, peso = peso).copy(color = color), maxLines = 1)
    }
}
