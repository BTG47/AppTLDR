package com.btg47.tldr.revision

import com.btg47.tldr.revision.Decision.Despues
import com.btg47.tldr.revision.Decision.Eliminar
import com.btg47.tldr.revision.Decision.Guardar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RevisionTest {
    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private val sec = Newsletter("sec", "InfoSec")

    private fun noticia(id: Int, de: Newsletter) = Noticia(id, de, "Quick Links", "2 min", "Noticia $id", "Resumen", "https://example.com/$id")

    private val revision = Revision(
        listOf(ai, dev, sec),
        listOf(noticia(1, ai), noticia(4, dev), noticia(2, ai), noticia(3, ai), noticia(5, sec)),
    )

    private fun Revision.ids(de: Newsletter) = mazo(de).map { it.id }
    private fun Revision.decidir(id: Int, decision: Decision): Revision =
        decidir(newsletters.flatMap(::mazo).first { it.id == id }, decision)

    @Test
    fun `cada mazo tiene solo las noticias de su newsletter en el orden del correo`() {
        assertEquals(listOf(1, 2, 3), revision.ids(ai))
        assertEquals(listOf(4), revision.ids(dev))
    }

    @Test
    fun `guardar o eliminar saca la noticia y sigue la siguiente`() {
        assertEquals(listOf(2, 3), revision.decidir(1, Guardar).ids(ai))
        assertEquals(listOf(2, 3), revision.decidir(1, Eliminar).ids(ai))
    }

    @Test
    fun `Después manda la noticia al final de las de su newsletter sin descontarla`() {
        val despues = revision.decidir(1, Despues)
        assertEquals(listOf(2, 3, 1), despues.ids(ai))
        assertEquals(5, despues.porVer)
    }

    @Test
    fun `si solo queda una mandada a Después vuelve a salir`() {
        assertEquals(listOf(4), revision.decidir(4, Despues).ids(dev))
    }

    @Test
    fun `decidir dos veces la misma noticia no cambia nada`() {
        val una = noticia(1, ai)
        assertEquals(4, revision.decidir(una, Guardar).decidir(una, Guardar).porVer)
        assertEquals(listOf(2, 3), revision.decidir(una, Guardar).decidir(una, Despues).ids(ai))
    }

    @Test
    fun `una noticia que regresa queda al frente de su mazo`() {
        val otroOrden = revision.decidir(1, Despues)
        assertEquals(listOf(2, 3, 1), otroOrden.decidir(2, Guardar).deshacer(noticia(2, ai)).ids(ai))
    }

    @Test
    fun `el relevo sigue el orden de la mesa y se salta los mazos vacíos`() {
        assertEquals(dev, revision.relevo(ai))
        assertEquals(sec, revision.decidir(4, Guardar).relevo(ai))
        assertEquals(ai, revision.relevo(sec))
    }

    @Test
    fun `sin noticias en otro mazo no hay relevo`() {
        val soloDev = Revision(listOf(ai, dev, sec), listOf(noticia(4, dev)))
        assertNull(soloDev.relevo(dev))
    }
}
