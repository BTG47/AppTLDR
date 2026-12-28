package com.btg47.tldr

import android.app.Application
import com.btg47.tldr.correo.BuzonDeOutlook
import com.btg47.tldr.correo.CuentaDeMicrosoft
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Almacen
import kotlinx.coroutines.MainScope

class App : Application() {
    /** Uno solo mientras viva la app, aunque Android vuelva a crear la pantalla. */
    val almacen by lazy { Almacen(this, "tldr.db") }

    val sincronizador by lazy {
        val preferencias = getSharedPreferences("sincronizador", MODE_PRIVATE)
        Sincronizador(almacen, BuzonDeOutlook(), CuentaDeMicrosoft(this), preferencias, MainScope())
    }
}
