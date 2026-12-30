package com.btg47.tldr.avisos

import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.btg47.tldr.App
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.widget.descripcion
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class TrabajosTest {
    private val app = ApplicationProvider.getApplicationContext<App>()
    private val dia = LocalDate.of(2026, 12, 28)

    @Before
    fun prepara() = WorkManagerTestInitHelper.initializeTestWorkManager(app)

    private fun pendientes(nombre: String) =
        WorkManager.getInstance(app).getWorkInfosForUniqueWork(nombre).get().filter { it.state == WorkInfo.State.ENQUEUED }

    private fun hora(trabajo: WorkInfo) = Instant.ofEpochMilli(trabajo.nextScheduleTimeMillis).atZone(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }

    @Test
    fun `de 6 a 10 se sincroniza siempre, y el resto del día cada 3 horas`() {
        val haceMediaHora = { h: Int, m: Int -> tocaSincronizar(dia.atTime(h, m), dia.atTime(h, m).minusMinutes(30)) }
        assertEquals(listOf(false, true, true, false), listOf(haceMediaHora(5, 59), haceMediaHora(6, 0), haceMediaHora(9, 59), haceMediaHora(10, 0)))
        assertEquals(false, tocaSincronizar(dia.atTime(12, 30), dia.atTime(10, 1)))
        // Android la despertó un poco antes
        assertEquals(true, tocaSincronizar(dia.atTime(12, 58), dia.atTime(10, 1)))
        assertEquals(true, tocaSincronizar(dia.atTime(2, 0), null))
        // El reloj del teléfono se atrasó
        assertEquals(true, tocaSincronizar(dia.atTime(13, 0), dia.plusDays(2).atTime(13, 0)))
    }

    @Test
    fun `la próxima hora del aviso es hoy o mañana`() {
        assertEquals(Duration.ofMinutes(1), faltaPara(600, dia.atTime(9, 59)))
        assertEquals(Duration.ofHours(24), faltaPara(600, dia.atTime(10, 0)))
        assertEquals(Duration.ofMinutes(15), faltaPara(0, dia.atTime(23, 45)))
    }

    @Test
    fun `cambiar la hora vuelve a programar un solo aviso`() {
        app.programaElAviso(600)
        app.programaElAviso(615)
        assertEquals(listOf(615), pendientes(AVISA).map(::hora))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun trabaja(trabajo: CoroutineWorker) {
        val resultado = MainScope().async { trabajo.doWork() }
        // El trabajo usa el hilo principal, que es este: no se puede esperar bloqueándolo
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!resultado.isCompleted) Thread.sleep(10)
        }
        assertEquals(Result.success(), resultado.getCompleted())
    }

    @Test
    fun `después de avisar queda programado el siguiente`() {
        trabaja(TestListenableWorkerBuilder<Avisa>(app).build())
        assertEquals(listOf(app.ajustes.hora), pendientes(AVISA).map(::hora))
    }

    @Test
    fun `a medianoche el widget cambia de día, y queda programada la siguiente`() {
        val hoy = LocalDate.now()
        app.almacen.agrega("1", Edicion("AI", hoy.minusDays(1), listOf(NoticiaExtraida("De ayer", "Website", "Resumen", "https://example.com", null))), hoy)
        trabaja(TestListenableWorkerBuilder<CambiaElDia>(app).build())
        assertEquals("De ayer, AI. Caduca en 3 días. 1 en espera", app.alDia.contenido.value.descripcion)
        assertEquals(listOf(0), pendientes(CAMBIA_EL_DIA).map(::hora))
    }

    @Test
    fun `la sincronización se repite cada 30 minutos con internet, y abrir la app no la duplica`() {
        repeat(2) { app.programaLaSincronizacion() }
        val trabajo = pendientes(SINCRONIZA).single()
        assertEquals(Duration.ofMinutes(30).toMillis(), trabajo.periodicityInfo?.repeatIntervalMillis)
        assertEquals(NetworkType.CONNECTED, trabajo.constraints.requiredNetworkType)
    }
}
