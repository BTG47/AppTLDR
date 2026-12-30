package com.btg47.tldr.avisos

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.btg47.tldr.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDateTime

private const val CADA_MINUTOS = 30L
internal const val SINCRONIZA = "sincroniza"
internal const val AVISA = "avisa"
internal const val CAMBIA_EL_DIA = "cambiaElDia"

/** Trae los correos sin abrir la app. Android la despierta cada 30 minutos y [tocaSincronizar] decide si hace falta. */
class Sincroniza(contexto: Context, datos: WorkerParameters) : CoroutineWorker(contexto, datos) {
    override suspend fun doWork(): Result = withContext(Dispatchers.Main) {
        val sincronizador = (applicationContext as App).sincronizador
        // Se esperan también las imágenes: si no, Android puede cerrar la app a media descarga
        if (tocaSincronizar(LocalDateTime.now(), sincronizador.ultima)) sincronizador.actualiza().join()
        Result.success()
    }
}

/** Despierta a la hora elegida en Config, avisa con lo que haya y se programa para el día siguiente. */
class Avisa(contexto: Context, datos: WorkerParameters) : CoroutineWorker(contexto, datos) {
    override suspend fun doWork(): Result = withContext(Dispatchers.Main) {
        val app = applicationContext as App
        app.notificador.revisaElDia()
        // Va después de este: reemplazarlo lo cancelaría
        applicationContext.programaElAviso(app.ajustes.hora, ExistingWorkPolicy.APPEND_OR_REPLACE)
        Result.success()
    }
}

/** A medianoche las Nuevas pasan a En espera, y el widget lo muestra sin que se abra la app. */
class CambiaElDia(contexto: Context, datos: WorkerParameters) : CoroutineWorker(contexto, datos) {
    override suspend fun doWork(): Result = withContext(Dispatchers.Main) {
        (applicationContext as App).alDia.actualiza()
        applicationContext.programaElCambioDeDia(ExistingWorkPolicy.APPEND_OR_REPLACE)
        Result.success()
    }
}

/** Sobrevive a que se cierre la app o se reinicie el teléfono. Se puede repetir sin perder el ritmo. */
fun Context.programaLaSincronizacion() {
    val conInternet = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    val pedido = PeriodicWorkRequestBuilder<Sincroniza>(Duration.ofMinutes(CADA_MINUTOS)).setConstraints(conInternet).build()
    WorkManager.getInstance(this).enqueueUniquePeriodicWork(SINCRONIZA, ExistingPeriodicWorkPolicy.UPDATE, pedido)
}

/** [hora]: en minutos desde la medianoche. */
fun Context.programaElAviso(hora: Int, siYaHay: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) = programa<Avisa>(AVISA, hora, siYaHay)

fun Context.programaElCambioDeDia(siYaHay: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) = programa<CambiaElDia>(CAMBIA_EL_DIA, 0, siYaHay)

private inline fun <reified T : ListenableWorker> Context.programa(nombre: String, hora: Int, siYaHay: ExistingWorkPolicy) {
    // Un segundo después: si despertara justo antes de la hora, todavía no tocaría
    val pedido = OneTimeWorkRequestBuilder<T>().setInitialDelay(faltaPara(hora, LocalDateTime.now()).plusSeconds(1)).build()
    WorkManager.getInstance(this).enqueueUniqueWork(nombre, siYaHay, pedido)
}
