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
import com.btg47.tldr.datos.EstadoCorreo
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
    ConDudas("Puede faltar una noticia de TLDR  ///  Revisa tu bandeja"),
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
            val avisos = buzon.correos(token, desde.atStartOfDay(ZoneId.systemDefault()).toInstant()).sortedBy { it.remitente }
                .mapNotNull { procesa(token, it, desde) }
            // Que falte una edición completa importa más
            if (Aviso.Ilegible in avisos) Aviso.Ilegible else avisos.firstOrNull()
        }
    } catch (_: SesionCaducada) {
        Aviso.Desconectado
    } catch (e: FallaOutlook) {
        Log.w(TAG, "No se pudo actualizar", e)
        Aviso.Falla
    } catch (_: IOException) {
        Aviso.SinInternet
    }

    /** Devuelve qué avisar, si hace falta. El correo solo se mueve con todas sus noticias ya guardadas. */
    private fun procesa(token: String, correo: Correo, desde: LocalDate): Aviso? {
        val previo = almacen.correo(correo.id)
        if (previo?.seAbandono(hoy()) == true) return null
        when (previo?.estado) {
            EstadoCorreo.Movido -> return null
            EstadoCorreo.Extraido -> Unit
            EstadoCorreo.ConDudas -> return Aviso.ConDudas
            EstadoCorreo.ConError, null -> {
                val html = buzon.html(token, correo)
                val edicion = try {
                    extrae(correo.remitente, html, correo.recibido.atZone(ZoneId.systemDefault()).toLocalDate())
                } catch (e: CorreoIlegible) {
                    // shortcut: se avisa sin decir cuál es, hasta que Config (#15) lo muestre
                    Log.w(TAG, "Correo ilegible de ${correo.remitente}", e)
                    almacen.marcaError(correo.id, hoy())
                    return Aviso.Ilegible
                }
                if (edicion.fecha < desde) return null
                almacen.agrega(correo.id, edicion, hoy())
                if (edicion.dudas.isNotEmpty()) {
                    Log.w(TAG, "Dudas en ${correo.remitente}: ${edicion.dudas}")
                    return Aviso.ConDudas
                }
            }
        }
        mueve(token, correo)
        return null
    }

    /** Si Outlook no deja, sus noticias ya llegaron: no se avisa y se intenta en la siguiente sincronización. */
    private fun mueve(token: String, correo: Correo) {
        try {
            buzon.mueveAEliminados(token, correo)
            almacen.marcaMovido(correo.id)
        } catch (e: FallaOutlook) {
            Log.w(TAG, "No se pudo mover un correo de ${correo.remitente}", e)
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
