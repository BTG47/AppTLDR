package com.btg47.tldr.revision

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Cuánto dura una noticia En espera, desde la medianoche en que terminó el día de su edición. */
const val DIAS_EN_ESPERA = 3L

/** Una noticia sin decidir de un día anterior. [dias]: los que le quedan contando hoy, de 3 a 1. */
data class EnEspera(val noticia: Noticia, val dias: Int)

/** En [hoy] ya no se muestran las noticias de una edición de este día. */
fun LocalDate.yaCaduco(hoy: LocalDate) = this < hoy.minusDays(DIAS_EN_ESPERA)

fun diasQueQuedan(edicion: LocalDate, hoy: LocalDate): Int = (DIAS_EN_ESPERA + 1 - ChronoUnit.DAYS.between(edicion, hoy)).toInt()
