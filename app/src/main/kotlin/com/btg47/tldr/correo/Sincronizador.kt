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
import com.btg47.tldr.revision.yaCaduco
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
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

    /** La cuenta con la que se inició sesión. Null si nunca se ha conectado o todavía no se sabe. */
    var direccion by mutableStateOf<String?>(null)
        private set

    val conectado get() = direccion != null && aviso != Aviso.Conectando && aviso?.conecta != true

    /** El correo con error que se está volviendo a leer. */
    var reintentando by mutableStateOf<String?>(null)
        private set

    /** Hay una sincronización en marcha. */
    var buscando by mutableStateOf(false)
        private set

    /** Cuándo empezó la última que pudo leer la bandeja, o supo que no hay sesión. */
    val ultima: LocalDateTime? get() = preferencias.getString(ULTIMA, null)?.let(LocalDateTime::parse)

    /** Lo último que se supo de la sesión, aunque se haya cerrado la app. No haber podido revisar no lo cambia. */
    val sesionCaducada get() = preferencias.getBoolean(SESION_CADUCADA, false)

    private val turno = Mutex()

    /**
     * [aMano]: se pidió jalando, así que la cinta avisa mientras trabaja. Devuelve el trabajo con todo lo que sigue después.
     * No depende de quien lo pide: si Android detiene al que lo espera, termina igual y no deja la cinta a medias.
     */
    fun actualiza(aMano: Boolean = false): Job = alcance.launch { sincroniza(aMano)?.join() }

    /** Algo de Config cambió lo que hay que traer: si ya hay una sincronización en marcha, va después. */
    fun actualizaDespues() {
        alcance.launch { sincroniza(espera = true) }
    }

    /** Vuelve a leer un correo con error, aunque ya se haya dejado de intentar. */
    fun reintenta(correo: String) {
        if (reintentando != null) return
        reintentando = correo
        alcance.launch {
            try {
                sincroniza(espera = true)
            } finally {
                reintentando = null
            }
        }
    }

    fun conecta(pantalla: Activity) {
        alcance.launch { iniciaSesion(pantalla) }
    }

    /** Devuelve lo que sigue en marcha después, o null si no le tocó sincronizar. */
    suspend fun sincroniza(aMano: Boolean = false, espera: Boolean = false): Job? {
        if (aviso == Aviso.Conectando || aMano && aviso?.conecta == true) return null
        if (aMano) aviso = Aviso.Actualizando
        // Si ya hay una en marcha, esa cambia la cinta al terminar
        if (espera) turno.lock() else if (!turno.tryLock()) return null
        val empieza = LocalDateTime.now()
        buscando = true
        try {
            aviso = withContext(Dispatchers.IO) { trae() }
            vueltas++
            // Tras una falla se vuelve a intentar pronto
            if (aviso != Aviso.SinInternet && aviso != Aviso.Falla) {
                preferencias.edit { putString(ULTIMA, "$empieza").putBoolean(SESION_CADUCADA, aviso == Aviso.Desconectado) }
            }
        } finally {
            buscando = false
            turno.unlock()
        }
        return alcance.launch { alTerminar() }
    }

    suspend fun iniciaSesion(pantalla: Activity) {
        if (aviso == Aviso.Conectando) return
        val antes = aviso
        aviso = Aviso.Conectando
        turno.withLock {
            aviso = Aviso.Conectando
            aviso = try {
                if (cuenta.conecta(pantalla)) {
                    preferencias.edit { putBoolean(SESION_CADUCADA, false) }
                    Aviso.Actualizando
                } else {
                    antes
                }
            } catch (e: IOException) {
                Log.w(TAG, "No se pudo conectar", e)
                if (e is FallaOutlook) Aviso.NoConecto else Aviso.ConectarSinInternet
            }
        }
        if (aviso == Aviso.Actualizando) sincroniza()
    }

    private fun trae(): Aviso? = try {
        direccion = cuenta.direccion()
        val token = cuenta.token()
        if (token == null) {
            Aviso.SinConectar
        } else {
            val desde = primerDia()
            // Por nombre, para que los newsletters nuevos queden en orden alfabético
            val correos = buzon.correos(token, desde.atStartOfDay(ZoneId.systemDefault()).toInstant()).sortedBy { it.remitente }
            almacen.olvidaErrores(correos.map { it.id })
            val avisos = correos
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
        val newsletter = newsletterDe(correo.remitente)
        if (almacen.estaApagado(newsletter)) return null
        val recibido = correo.recibido.atZone(ZoneId.systemDefault()).toLocalDate()
        val previo = almacen.correo(correo.id)
        if (previo?.seAbandono(hoy()) == true && correo.id != reintentando) {
            // Los que fallaron antes de que se anotara de quién eran
            if (previo.estado == EstadoCorreo.ConError && previo.newsletter == null) almacen.marcaError(correo.id, newsletter, recibido, hoy())
            return null
        }
        when (previo?.estado) {
            EstadoCorreo.Movido -> return null
            EstadoCorreo.Extraido -> Unit
            EstadoCorreo.ConDudas -> return Aviso.ConDudas
            EstadoCorreo.ConError, null -> {
                // Pasa al encender un newsletter que estuvo días apagado: moverlo perdería noticias que nunca se vieron
                if (recibido.yaCaduco(hoy())) return null
                val html = buzon.html(token, correo)
                val edicion = try {
                    extrae(correo.remitente, html, recibido)
                } catch (e: CorreoIlegible) {
                    Log.w(TAG, "Correo ilegible de ${correo.remitente}", e)
                    almacen.marcaError(correo.id, newsletter, recibido, hoy())
                    return Aviso.Ilegible
                }
                if (edicion.fecha < desde || edicion.fecha.yaCaduco(hoy())) return null
                // Se pudo apagar mientras se leía
                if (almacen.estaApagado(newsletter)) return null
                almacen.agrega(correo.id, edicion, hoy())
                if (edicion.dudas.isNotEmpty()) {
                    Log.w(TAG, "Dudas en ${correo.remitente}: ${edicion.dudas}")
                    return Aviso.ConDudas
                }
            }
        }
        if (!almacen.estaApagado(newsletter)) mueve(token, correo)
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
        const val ULTIMA = "ultima"
        const val SESION_CADUCADA = "sesionCaducada"
    }
}
