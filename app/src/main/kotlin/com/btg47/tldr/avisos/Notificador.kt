package com.btg47.tldr.avisos

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.core.content.edit
import com.btg47.tldr.MainActivity
import com.btg47.tldr.R
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

/** Las dos notificaciones de la app: la diaria, a la hora de Config, y la de la sesión caducada. Se usa desde el hilo principal. */
class Notificador(
    private val contexto: Context,
    private val almacen: Almacen,
    private val ajustes: Ajustes,
    private val preferencias: SharedPreferences,
    private val ahora: () -> LocalDateTime = LocalDateTime::now,
) {
    private val android = contexto.getSystemService(NotificationManager::class.java)
    private val turno = Mutex()

    /**
     * La diaria, si ya es hora, hoy no ha salido y hay Nuevas por ver. Se llama a la hora elegida y después de cada
     * sincronización: así sale en cuanto llegan las primeras, si a su hora no había ninguna.
     */
    suspend fun revisaElDia() = turno.withLock {
        val momento = ahora()
        val hoy = momento.toLocalDate()
        if (!ajustes.aviso || momento.hour * 60 + momento.minute < ajustes.hora) return@withLock
        // El día siguiente cuenta si al cambiar de zona horaria vuelve a ser ayer
        if (preferencias.getString(ULTIMO_DIA, null).let { it == "$hoy" || it == "${hoy.plusDays(1)}" }) return@withLock
        val revision = almacen.lee(hoy)
        if (revision.porVer == 0) return@withLock
        val titulo = if (revision.porVer == 1) "1 noticia nueva" else "${revision.porVer} noticias nuevas"
        if (notifica(DIARIA, "Aviso diario", titulo, revision.reparto())) preferencias.edit { putString(ULTIMO_DIA, "$hoy") }
    }

    /** La de la sesión sale una sola vez hasta que se vuelva a conectar. [aviso]: cómo terminó la última sincronización. */
    fun revisaLaSesion(aviso: Aviso?) {
        when (aviso) {
            Aviso.Desconectado -> {
                if (preferencias.getBoolean(SESION_AVISADA, false)) return
                val salio = notifica(SESION, "Conexión con Outlook", "Outlook se desconectó", "Toca para abrir la app y volver a conectar.")
                if (salio) preferencias.edit { putBoolean(SESION_AVISADA, true) }
            }
            // Se pudo leer la bandeja
            null, Aviso.Ilegible, Aviso.ConDudas -> {
                android.cancel(SESION)
                preferencias.edit { putBoolean(SESION_AVISADA, false) }
            }
            else -> Unit
        }
    }

    /** Devuelve si Android la dejó salir: si no, todavía cuenta como pendiente. */
    private fun notifica(id: Int, canal: String, titulo: String, texto: String): Boolean {
        if (contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
        // Crear un canal que ya existe no hace nada
        android.createNotificationChannel(NotificationChannel("$id", canal, NotificationManager.IMPORTANCE_DEFAULT))
        // Igual que tocar el ícono: si la app ya estaba abierta, sigue donde iba
        val abre = Intent(contexto, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        android.notify(
            id,
            Notification.Builder(contexto, "$id").setSmallIcon(R.drawable.ic_notificacion).setContentTitle(titulo).setContentText(texto)
                .setContentIntent(PendingIntent.getActivity(contexto, 0, abre, PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build(),
        )
        return true
    }

    companion object {
        const val DIARIA = 1
        const val SESION = 2
        private const val ULTIMO_DIA = "ultimoDia"
        private const val SESION_AVISADA = "sesionAvisada"
    }
}

/** Cuántas Nuevas hay de cada newsletter, como "16 AI, 16 Dev". */
private fun Revision.reparto() = newsletters.map { it.nombre to mazo(it).size }.filter { it.second > 0 }.joinToString(", ") { (nombre, cuantas) -> "$cuantas $nombre" }
