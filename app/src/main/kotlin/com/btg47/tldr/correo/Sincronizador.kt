package com.btg47.tldr.correo

import android.app.Activity
import android.content.SharedPreferences
import android.util.Log
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.btg47.tldr.datos.Almacen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/** Lo que dice la cinta de la mesa en lugar de "TLDR". Con [conecta], tocarla inicia sesión. */
enum class Aviso(val texto: String, val conecta: Boolean = false) {
    SinConectar("Conectar Outlook", conecta = true),
    Conectando("Conectando con Outlook…"),
    Desconectado("Outlook se desconectó  ///  Volver a conectar", conecta = true),
    NoConecto("No se pudo conectar Outlook  ///  Toca para reintentar", conecta = true),
    ConectarSinInternet("Sin internet para conectar Outlook  ///  Toca para reintentar", conecta = true),
    Actualizando("Actualizando…"),
    SinInternet("Sin internet  ///  Jala para reintentar"),
    Falla("No se pudo revisar tu correo  ///  Jala para reintentar"),
    Ilegible("No se pudo leer un correo de TLDR  ///  Sigue en tu bandeja"),
}

/** Pasa las ediciones de la bandeja al [Almacen]. Se usa desde el hilo principal. */
@Stable
class Sincronizador(
    private val almacen: Almacen,
    private val buzon: Buzon,
    private val cuenta: Cuenta,
    private val preferencias: SharedPreferences,
    private val alcance: CoroutineScope,
    /** Cada vez que termina una sincronización, haya salido bien o no. */
    private val alTerminar: suspend () -> Unit = {},
    val hoy: () -> LocalDate = LocalDate::now,
) {
    var aviso by mutableStateOf<Aviso?>(null)
        private set

    /** Cuántas veces terminó de sincronizar: al cambiar, hay que volver a leer el almacén. */
    var vueltas by mutableIntStateOf(0)
        private set

    private val turno = Mutex()

    /** [aMano]: se pidió jalando, así que la cinta avisa mientras trabaja. */
    fun actualiza(aMano: Boolean = false) {
        alcance.launch { sincroniza(aMano) }
    }

    fun conecta(pantalla: Activity) {
        alcance.launch { iniciaSesion(pantalla) }
    }

    suspend fun sincroniza(aMano: Boolean = false) {
        if (aviso == Aviso.Conectando || aMano && aviso?.conecta == true) return
        if (aMano) aviso = Aviso.Actualizando
        // Si ya hay una en marcha, esa cambia la cinta al terminar
        if (!turno.tryLock()) return
        try {
            aviso = withContext(Dispatchers.IO) { trae() }
            vueltas++
        } finally {
            turno.unlock()
        }
        alcance.launch { alTerminar() }
    }

    suspend fun iniciaSesion(pantalla: Activity) {
        if (aviso == Aviso.Conectando) return
        val antes = aviso
        aviso = Aviso.Conectando
        turno.withLock {
            aviso = Aviso.Conectando
            aviso = try {
                if (cuenta.conecta(pantalla)) Aviso.Actualizando else antes
            } catch (e: IOException) {
                Log.w(TAG, "No se pudo conectar", e)
                if (e is FallaOutlook) Aviso.NoConecto else Aviso.ConectarSinInternet
            }
        }
        if (aviso == Aviso.Actualizando) sincroniza()
    }

    private fun trae(): Aviso? = try {
        val token = cuenta.token()
        if (token == null) {
            Aviso.SinConectar
        } else {
            val desde = primerDia()
            // Por nombre, para que la primera vez la mesa quede en el orden AI, Dev, InfoSec
            val ilegibles = buzon.correos(token, desde.atStartOfDay(ZoneId.systemDefault()).toInstant()).sortedBy { it.remitente }
                .filterNot { almacen.yaExtraido(it.id) }
                .count { !extraeUno(token, it, desde) }
            if (ilegibles > 0) Aviso.Ilegible else null
        }
    } catch (_: SesionCaducada) {
        Aviso.Desconectado
    } catch (e: FallaOutlook) {
        Log.w(TAG, "No se pudo actualizar", e)
        Aviso.Falla
    } catch (_: IOException) {
        Aviso.SinInternet
    }

    /** Devuelve si se entendió. */
    private fun extraeUno(token: String, correo: Correo, desde: LocalDate): Boolean {
        val html = buzon.html(token, correo)
        return try {
            val edicion = extrae(correo.remitente, html)
            if (edicion.fecha >= desde) almacen.agrega(correo.id, edicion)
            true
        } catch (e: CorreoIlegible) {
            // shortcut: se reintenta y se avisa en cada sincronización, sin decir cuál es, hasta que #9 y #15 lo manejen
            Log.w(TAG, "Correo ilegible de ${correo.remitente}", e)
            false
        }
    }

    /** El día de la primera sincronización: lo anterior no se lee. */
    private fun primerDia(): LocalDate = preferencias.getString(DESDE, null)?.let(LocalDate::parse)
        ?: hoy().also { preferencias.edit { putString(DESDE, "$it") } }

    private companion object {
        const val TAG = "Sincronizador"
        const val DESDE = "desde"
    }
}
