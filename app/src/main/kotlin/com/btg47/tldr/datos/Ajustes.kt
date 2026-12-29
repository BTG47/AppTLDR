package com.btg47.tldr.datos

import android.content.SharedPreferences
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/** 10:00, en minutos desde la medianoche. */
private const val HORA_DEL_AVISO = 600

/** Lo que se elige en Config y no es de un newsletter. Es estado de Compose. Sin [preferencias], vive solo en memoria. */
@Stable
class Ajustes(private val preferencias: SharedPreferences? = null) {
    private val patrociniosVisibles = mutableStateOf(preferencias?.getBoolean(PATROCINIOS, false) ?: false)
    private val avisoEncendido = mutableStateOf(preferencias?.getBoolean(AVISO, true) ?: true)
    private val horaElegida = mutableStateOf(preferencias?.getInt(HORA, HORA_DEL_AVISO) ?: HORA_DEL_AVISO)

    var patrocinios: Boolean
        get() = patrociniosVisibles.value
        set(valor) {
            patrociniosVisibles.value = valor
            preferencias?.edit { putBoolean(PATROCINIOS, valor) }
        }

    /** La notificación diaria. */
    var aviso: Boolean
        get() = avisoEncendido.value
        set(valor) {
            avisoEncendido.value = valor
            preferencias?.edit { putBoolean(AVISO, valor) }
        }

    /** A qué hora sale, en minutos desde la medianoche. */
    var hora: Int
        get() = horaElegida.value
        set(valor) {
            horaElegida.value = valor
            preferencias?.edit { putInt(HORA, valor) }
        }

    /** Cuántos pasos de la primera vez ya se contestaron, para seguir ahí si se cierra la app a la mitad. */
    var pasos: Int = preferencias?.getInt(PASOS, 0) ?: 0
        set(valor) {
            field = valor
            preferencias?.edit { putInt(PASOS, valor) }
        }

    private companion object {
        const val PATROCINIOS = "patrocinios"
        const val AVISO = "aviso"
        const val HORA = "hora"
        const val PASOS = "pasos"
    }
}
