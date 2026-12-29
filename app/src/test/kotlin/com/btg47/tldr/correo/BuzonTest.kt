package com.btg47.tldr.correo

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URLDecoder
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class BuzonTest {
    private val pedidas = mutableListOf<String>()

    private val enviados = mutableListOf<String?>()

    private fun buzon(vararg respuestas: String) = BuzonDeOutlook { url, token, cuerpo ->
        assertEquals("token", token)
        pedidas += url
        enviados += cuerpo
        respuestas[pedidas.size - 1]
    }

    private fun mensaje(id: String) =
        """{"id":"g/$id=","internetMessageId":"<$id@example.com>","receivedDateTime":"2026-12-23T14:51:35Z","from":{"emailAddress":{"name":"TLDR AI","address":"dan@tldrnewsletter.com"}}}"""

    private val desde = Instant.parse("2026-12-23T06:00:00Z")

    @Test
    fun `pide solo los de TLDR en la bandeja de entrada, desde el primer día`() {
        assertEquals(emptyList<Correo>(), buzon("""{"value":[]}""").correos("token", desde))
        val url = URLDecoder.decode(pedidas.single(), Charsets.UTF_8)
        assertTrue(url, url.startsWith("https://graph.microsoft.com/v1.0/me/mailFolders/inbox/messages?"))
        assertTrue(url, url.endsWith("\$filter=receivedDateTime ge 2026-12-23T06:00:00Z and from/emailAddress/address eq 'dan@tldrnewsletter.com'"))
    }

    @Test
    fun `junta todas las páginas`() {
        val siguiente = "https://graph.microsoft.com/v1.0/me/mailFolders/inbox/messages?\$skip=50"
        val correos = buzon(
            """{"value":[${mensaje("1")}],"@odata.nextLink":"$siguiente"}""",
            """{"value":[${mensaje("2")}]}""",
        ).correos("token", desde)
        assertEquals(listOf(Correo("<1@example.com>", "g/1=", "TLDR AI", Instant.parse("2026-12-23T14:51:35Z")), Correo("<2@example.com>", "g/2=", "TLDR AI", Instant.parse("2026-12-23T14:51:35Z"))), correos)
        assertEquals(siguiente, pedidas[1])
    }

    @Test
    fun `el token no sale de Graph`() {
        val buzon = buzon("""{"value":[],"@odata.nextLink":"https://example.com/otra"}""")
        assertThrows(FallaOutlook::class.java) { buzon.correos("token", desde) }
        assertEquals(1, pedidas.size)
    }

    @Test
    fun `lee el contenido de un correo por su id de Outlook`() {
        val html = buzon("""{"body":{"contentType":"html","content":"<p>Hola</p>"}}""").html("token", Correo("1", "g/1=", "TLDR AI", Instant.EPOCH))
        assertEquals("<p>Hola</p>", html)
        assertTrue(pedidas.single(), "/messages/g%2F1%3D?" in pedidas.single())
    }

    @Test
    fun `mueve un correo a Elementos eliminados, sin borrarlo`() {
        buzon("""{"id":"g/9="}""").mueveAEliminados("token", Correo("1", "g/1=", "TLDR AI", Instant.EPOCH))
        assertEquals("https://graph.microsoft.com/v1.0/me/messages/g%2F1%3D/move", pedidas.single())
        assertEquals("""{"destinationId":"deleteditems"}""", enviados.single())
    }

    @Test
    fun `leer no envía nada`() {
        val buzon = buzon("""{"value":[]}""", """{"body":{"content":""}}""")
        buzon.correos("token", desde)
        buzon.html("token", Correo("1", "g/1=", "TLDR AI", Instant.EPOCH))
        assertEquals(listOf(null, null), enviados)
    }

    @Test
    fun `una respuesta que no se entiende es una falla`() {
        assertThrows(FallaOutlook::class.java) { buzon("<html>").correos("token", desde) }
    }
}
