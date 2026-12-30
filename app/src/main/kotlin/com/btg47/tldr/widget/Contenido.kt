package com.btg47.tldr.widget

import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision

/** Lo que muestra el widget. */
sealed interface Contenido {
    /** La siguiente noticia y cuántas faltan hoy en todos los mazos. */
    data class Nueva(val noticia: Noticia, val porVer: Int) : Contenido

    /** Ya no quedan Nuevas: la que caduca antes. */
    data class Esperando(val espera: EnEspera, val cuantas: Int) : Contenido

    data object Terminado : Contenido

    data object Desconectado : Contenido
}

/** [desconectado]: la sesión de Outlook caducó. Pedir que se vuelva a conectar va antes que las noticias que queden. */
fun contenido(revision: Revision, desconectado: Boolean): Contenido {
    if (desconectado) return Contenido.Desconectado
    revision.lista().firstOrNull()?.let { return Contenido.Nueva(it, revision.porVer) }
    return revision.enEspera.firstOrNull()?.let { Contenido.Esperando(it, revision.enEspera.size) } ?: Contenido.Terminado
}
