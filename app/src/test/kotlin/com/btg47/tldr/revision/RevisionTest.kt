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

    // --- En espera ---

    private val conEspera = Revision(listOf(ai, dev), listOf(noticia(9, ai)), listOf(EnEspera(noticia(5, dev), 2), EnEspera(noticia(1, ai), 6), EnEspera(noticia(2, ai), 6)))

    private fun Revision.enPila() = enEspera.map { it.noticia.id }

    @Test
    fun `una En espera se decide sin tocar las Nuevas`() {
        val decidida = conEspera.decidir(noticia(5, dev), Eliminar)
        assertEquals(listOf(1, 2), decidida.enPila())
        assertEquals(1, decidida.porVer)
    }

    @Test
    fun `una En espera no se puede mandar a Después`() {
        assertEquals(conEspera, conEspera.decidir(noticia(5, dev), Despues))
    }

    @Test
    fun `una En espera que se deshace vuelve a su lugar en la pila`() {
        for (espera in conEspera.enEspera) {
            assertEquals(listOf(5, 1, 2), conEspera.decidir(espera.noticia, Guardar).deshacer(espera).enPila())
        }
    }

    @Test
    fun `una edición atrasada que llega entra a la pila según lo que le queda`() {
        val leida = conEspera.copy(enEspera = listOf(EnEspera(noticia(10, dev), 1), EnEspera(noticia(5, dev), 2), EnEspera(noticia(11, dev), 6)))
        // La 5 ya se decidió: no regresa
        assertEquals(listOf(10, 1, 2, 11), conEspera.decidir(noticia(5, dev), Guardar).conPosteriores(leida, 9).enPila())
    }

    @Test
    fun `solo termina el día sin Nuevas, sin En espera y si hubo algo que revisar`() {
        val nada = Revision(listOf(ai), emptyList(), llegaronHoy = false)
        assertEquals(false, nada.terminada)
        assertEquals(true, nada.copy(llegaronHoy = true).terminada)
        assertEquals(false, conEspera.decidir(noticia(9, ai), Guardar).terminada)
        val soloEspera = nada.copy(enEspera = listOf(EnEspera(noticia(1, ai), 6)))
        assertEquals(true, soloEspera.decidir(noticia(1, ai), Guardar).terminada)
    }

    @Test
    fun `la lista reúne los mazos en el orden de la mesa y se filtra por newsletter y sección`() {
        fun con(id: Int, de: Newsletter, seccion: String) = noticia(id, de).copy(seccion = seccion)
        val mezcladas = Revision(listOf(ai, dev), listOf(con(1, dev, "Links"), con(2, ai, "Links"), con(3, ai, "Análisis"), con(4, dev, "")))
        assertEquals(listOf(2, 3, 1, 4), mezcladas.lista().map { it.id })
        assertEquals(listOf(2, 3), mezcladas.lista(ai).map { it.id })
        assertEquals(listOf(3), mezcladas.lista(ai, "Análisis").map { it.id })
        assertEquals(listOf("Links", "Análisis"), mezcladas.lista(ai).secciones())
        assertEquals("el patrocinio principal va sin sección", listOf("Links"), mezcladas.lista(dev).secciones())
    }

    @Test
    fun `deshacer una de en medio la regresa a su lugar`() {
        val tres = Revision(listOf(ai), listOf(noticia(1, ai), noticia(2, ai), noticia(3, ai)))
        val lugar = tres.lugar(noticia(2, ai))
        assertEquals(listOf(1, 2, 3), tres.decidir(noticia(2, ai), Guardar).deshacer(noticia(2, ai), lugar).lista().map { it.id })
    }

    @Test
    fun `la última que se guarda va primero, y no cuenta como por ver`() {
        val guardadas = revision.decidir(1, Guardar).decidir(4, Eliminar).decidir(5, Guardar)
        assertEquals(listOf(5, 1), guardadas.guardadas.map { it.id })
        assertEquals(2, guardadas.porVer)
        assertEquals(listOf(5), guardadas.deshacer(noticia(1, ai)).guardadas.map { it.id })
    }

    @Test
    fun `una Guardada solo se elimina, y al deshacer vuelve a su lugar`() {
        val tres = Revision(listOf(ai), emptyList(), llegaronHoy = false, guardadas = listOf(noticia(3, ai), noticia(2, dev), noticia(1, ai)))
        val dos = noticia(2, dev)
        assertEquals(tres, tres.decidir(dos, Guardar).decidir(dos, Despues))
        val sinDos = tres.decidir(dos, Eliminar)
        assertEquals(listOf(3, 1), sinDos.guardadas.map { it.id })
        assertEquals("eliminar una Guardada no termina el día", false, sinDos.terminada)
        assertEquals(tres, sinDos.deshacerGuardada(dos, tres.lugar(dos)))
    }

    @Test
    fun `en Guardado se puede filtrar por un newsletter apagado que tiene guardadas`() {
        val apagado = Revision(listOf(ai), emptyList(), guardadas = listOf(noticia(2, dev), noticia(1, ai)))
        assertEquals(listOf(ai, dev), apagado.newslettersConGuardadas)
    }
}
