package com.btg47.tldr

import android.app.Application
import com.btg47.tldr.datos.Almacen

class App : Application() {
    /** Uno solo mientras viva la app, aunque Android vuelva a crear la pantalla. */
    val almacen by lazy { Almacen(this, "tldr.db") }
}
