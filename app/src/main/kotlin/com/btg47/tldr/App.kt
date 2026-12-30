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
import com.btg47.tldr.widget.AlDia
import com.btg47.tldr.widget.contenido
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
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

    /** Lo que muestra el widget. */
    val alDia by lazy { AlDia(this) { contenido(almacen.lee(LocalDate.now()), sincronizador.sesionCaducada) } }

    private suspend fun alSincronizar() {
        alDia.actualiza()
        notificador.revisaLaSesion(sincronizador.aviso)
        notificador.revisaElDia()
        coroutineScope {
            // La imagen de la que se ve suele llegar antes que las demás
            val sigue = launch { alDia.sigue(almacen.cambios) }
            preparador.prepara(LocalDate.now())
            sigue.cancel()
        }
        alDia.actualiza()
    }

    val preparador by lazy {
        Preparador(almacen, carpetaDeImagenes, Articulos(ancho = resources.displayMetrics.widthPixels))
    }
}
