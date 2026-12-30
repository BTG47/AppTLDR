package com.btg47.tldr

import android.app.Application
import com.btg47.tldr.articulos.Articulos
import com.btg47.tldr.articulos.Preparador
import com.btg47.tldr.articulos.carpetaDeImagenes
import com.btg47.tldr.avisos.Notificador
import com.btg47.tldr.correo.BuzonDeOutlook
import com.btg47.tldr.correo.CuentaDeMicrosoft
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import kotlinx.coroutines.MainScope
import java.time.LocalDate

class App : Application() {
    /** Uno solo mientras viva la app, aunque Android vuelva a crear la pantalla. */
    val almacen by lazy { Almacen(this, "tldr.db") { ajustes.patrocinios } }

    val ajustes by lazy { Ajustes(getSharedPreferences("ajustes", MODE_PRIVATE)) }

    val sincronizador by lazy {
        val preferencias = getSharedPreferences("sincronizador", MODE_PRIVATE)
        Sincronizador(almacen, BuzonDeOutlook(), CuentaDeMicrosoft(this), preferencias, MainScope(), alTerminar = ::alSincronizar)
    }

    val notificador by lazy { Notificador(this, almacen, ajustes, getSharedPreferences("avisos", MODE_PRIVATE)) }

    private suspend fun alSincronizar() {
        notificador.revisaLaSesion(sincronizador.aviso)
        notificador.revisaElDia()
        preparador.prepara(LocalDate.now())
    }

    val preparador by lazy {
        Preparador(almacen, carpetaDeImagenes, Articulos(ancho = resources.displayMetrics.widthPixels))
    }
}
