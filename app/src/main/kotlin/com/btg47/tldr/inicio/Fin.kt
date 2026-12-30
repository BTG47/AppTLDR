package com.btg47.tldr.inicio

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.Resumen
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular
import java.time.DayOfWeek
import java.time.LocalDate

/** "Terminaste por hoy". Se jala para actualizar igual que en la mesa. */
@Composable
internal fun Fin(estado: EstadoInicio, medidas: Medidas, aviso: Aviso?, hoy: LocalDate, toque: Toque) {
    if (estado.pantalla != Pantalla.Fin) return
    Box(Modifier.fillMaxSize().gestoDeLlavero(estado, medidas)) {
        Column(Modifier.offset(28.dp, 190.dp + medidas.arriba)) {
            val titulo = titular(76.sp, .86f).copy(letterSpacing = (-.015).em)
            BasicText(
                "Terminaste\npor hoy",
                Modifier.sinAire(titulo).semantics {
                    liveRegion = LiveRegionMode.Polite
                    customActions = listOf(CustomAccessibilityAction("Actualizar") { estado.alJalar(); true })
                },
                titulo,
            )
            BasicText(cuandoLlegan(hoy, aviso), Modifier.padding(top = 18.dp, bottom = 26.dp).widthIn(max = 270.dp), Resumen)
            Icono(Iconos.Luna, Colores.Texto, 54.dp)
        }
        // Donde está en la mesa: si apagar un newsletter terminó el día, hace falta para volver a encenderlo
        BotonDeConfig(estado, toque, Modifier.align(Alignment.TopEnd).offset((-10).dp, medidas.mesa - 2.dp))
    }
}

/** TLDR llega entre semana. */
private fun cuandoLlegan(hoy: LocalDate, aviso: Aviso?) = when {
    aviso?.conecta == true -> "Vuelve a conectar Outlook para recibir las siguientes."
    hoy.dayOfWeek == DayOfWeek.FRIDAY || hoy.dayOfWeek == DayOfWeek.SATURDAY -> "Las siguientes noticias llegan el lunes, entre las 6:30 y las 9:00."
    else -> "Las noticias de mañana llegan entre las 6:30 y las 9:00."
}
