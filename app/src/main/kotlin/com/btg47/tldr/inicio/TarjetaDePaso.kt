package com.btg47.tldr.inicio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.Resumen
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular

/** Lo que dice un paso de la primera vez, que cambia cuando ya se hizo o no se pudo. */
@Composable
internal fun TextoDePaso(tarjeta: TarjetaViva, paso: Paso, estado: EstadoInicio, modifier: Modifier) {
    val listo = paso != Paso.Orden && estado.listo(paso)
    val explica = when {
        listo && paso == Paso.Outlook -> "Desliza la tarjeta a la derecha para seguir. Así vas a guardar tus noticias."
        listo -> "Desliza la tarjeta a la derecha para seguir."
        paso == Paso.Avisos && estado.avisosNegados -> "Android no dio el permiso. Puedes dejarlo para después y encenderlo en Config."
        paso != Paso.Outlook -> paso.noticia.resumen
        estado.avisoDeOutlook == Aviso.NoConecto -> "No se pudo conectar Outlook. Vuelve a intentarlo."
        estado.avisoDeOutlook == Aviso.ConectarSinInternet -> "No hay internet para conectar Outlook. Conéctate y vuelve a intentarlo."
        else -> paso.noticia.resumen
    }
    Column(modifier.verticalScroll(tarjeta.desliza).padding(start = 24.dp, end = 24.dp, top = 16.dp)) {
        val titulo = titular(if (paso == Paso.Orden) 38.sp else 42.sp, .95f)
        BasicText(
            if (listo) paso.hecho else paso.noticia.titulo,
            Modifier.padding(bottom = 11.dp).llega(tarjeta, estado, 1).sinAire(titulo), titulo,
        )
        if (paso == Paso.Orden) {
            Orden(estado, Modifier.llega(tarjeta, estado, 2))
        } else {
            BasicText(
                explica, Modifier.llega(tarjeta, estado, 2).semantics { liveRegion = LiveRegionMode.Polite },
                Resumen.copy(fontSize = 17.sp),
            )
        }
    }
}

@Composable
private fun Orden(estado: EstadoInicio, modifier: Modifier) {
    CambianDeLugar(animacionesDesactivadas(), modifier.padding(top = 4.dp), estado.revision.todos) { i, newsletter, suModifier ->
        Row(suModifier.fillMaxWidth().heightIn(min = 62.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            BasicText("${i + 1}", Modifier.width(30.dp), titular(30.sp).copy(color = newsletter.mundo.textoAcento), maxLines = 1)
            BasicText(newsletter.nombre, Modifier.weight(1f), titular(42.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (i > 0) Sube(newsletter, estado)
        }
    }
}

/** El botón del centro pide lo que falta y no pasa la tarjeta; los de los lados son los gestos. */
@Composable
internal fun AccionesDePaso(tarjeta: TarjetaViva, paso: Paso, estado: EstadoInicio, mundo: Mundo, activas: Boolean) {
    val acepta = { estado.decide(tarjeta, Decision.Guardar) }
    val conectando = estado.avisoDeOutlook == Aviso.Conectando
    FilaDeAcciones {
        if (paso.seSalta) Accion("← Ahora no", "Ahora no", Iconos.No, activas) { estado.decide(tarjeta, Decision.Eliminar) }
        when {
            paso == Paso.Orden -> BotonPrincipal(paso.boton, null, mundo, activas, acepta)
            estado.listo(paso) -> BotonPrincipal("Listo, desliza", Iconos.Sigue, mundo, activas) { estado.asoma(tarjeta) }
            paso != Paso.Outlook -> BotonPrincipal(paso.boton, null, mundo, activas) { estado.alPedir(paso) }
            else -> BotonPrincipal(if (conectando) "Conectando…" else paso.boton, null, mundo, activas && !conectando) {
                estado.apura(700f)
                estado.alConectar()
            }
        }
        if (paso != Paso.Orden && estado.listo(paso)) {
            Accion("Seguir →", "Seguir", Iconos.Si, activas, acepta)
        } else if (paso.seSalta) {
            Accion("${paso.acepta} →", paso.acepta, Iconos.Si, activas, acepta)
        }
    }
}
