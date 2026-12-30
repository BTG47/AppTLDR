package com.btg47.tldr.widget

import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import org.junit.Assert.assertEquals
import org.junit.Test

class ContenidoTest {
    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private fun noticia(id: Int, de: Newsletter) = Noticia(id, de, "Quick Links", "2 min", "Noticia $id", "Resumen", "https://example.com/$id")

    private val deDev = noticia(1, dev)
    private val deAi = noticia(2, ai)
    private val otraDeAi = noticia(3, ai)
    private val urge = EnEspera(noticia(4, dev), 1)
    private val calma = EnEspera(noticia(5, ai), 6)
    private val revision = Revision(listOf(ai, dev), listOf(deDev, deAi, otraDeAi), listOf(urge, calma))

    private fun muestra(revision: Revision, desconectado: Boolean = false) = contenido(revision, desconectado)

    @Test
    fun `la siguiente es la primera del primer mazo de la mesa, con las que faltan de todos`() {
        assertEquals(Contenido.Nueva(deAi, porVer = 3), muestra(revision))
        assertEquals(Contenido.Nueva(otraDeAi, porVer = 3), muestra(revision.decidir(deAi, Decision.Despues)))
        assertEquals(Contenido.Nueva(deDev, porVer = 1), muestra(revision.decidir(deAi, Decision.Guardar).decidir(otraDeAi, Decision.Eliminar)))
    }

    @Test
    fun `sin Nuevas muestra la que caduca antes y cuántas esperan, y sin nada termina`() {
        val sinNuevas = revision.copy(porRevisar = emptyList())
        assertEquals(Contenido.Esperando(urge, cuantas = 2), muestra(sinNuevas))
        assertEquals(Contenido.Terminado, muestra(sinNuevas.copy(esperando = emptyList())))
    }

    @Test
    fun `lo que Config oculta no se muestra`() {
        assertEquals(Contenido.Nueva(deDev, porVer = 1), muestra(revision.enciende(ai, false)))
        assertEquals(Contenido.Terminado, muestra(Revision(listOf(ai), listOf(deAi.copy(patrocinio = true)))))
    }

    @Test
    fun `con la sesión caducada pide volver a conectar aunque falten noticias`() {
        assertEquals(Contenido.Desconectado, muestra(revision, desconectado = true))
    }
}
