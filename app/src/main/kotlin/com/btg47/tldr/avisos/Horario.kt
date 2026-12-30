package com.btg47.tldr.avisos

import java.time.Duration
import java.time.LocalDateTime

/** Cuando llegan los TLDR, por la mañana, se revisa cada vez que Android despierta a la app. */
private val MANANA = 6..9

/** El resto del día, cada 3 horas. Con holgura, porque Android no despierta a la app a la hora exacta. */
private val CADA_TANTO: Duration = Duration.ofHours(3).minusMinutes(15)

/** [ultima]: la última sincronización que pudo leer la bandeja. */
fun tocaSincronizar(ahora: LocalDateTime, ultima: LocalDateTime?): Boolean =
    ahora.hour in MANANA || ultima == null || Duration.between(ultima, ahora).abs() >= CADA_TANTO

/** Cuánto falta para la próxima vez que sean [minutos] desde la medianoche. */
fun faltaPara(minutos: Int, ahora: LocalDateTime): Duration {
    val hoy = ahora.toLocalDate().atTime(minutos / 60, minutos % 60)
    return Duration.between(ahora, if (ahora < hoy) hoy else hoy.plusDays(1))
}
