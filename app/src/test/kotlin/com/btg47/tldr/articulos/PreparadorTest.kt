package com.btg47.tldr.articulos

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.correo.Seccion
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Noticia
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.util.Collections

@RunWith(AndroidJUnit4::class)
class PreparadorTest {
    @get:Rule
    val temporal = TemporaryFolder()

    private val almacen = Almacen(ApplicationProvider.getApplicationContext<Application>(), archivo = null)
    private val hoy = LocalDate.of(2026, 12, 23)
    private val pedidas: MutableList<String> = Collections.synchronizedList(mutableListOf())

    /** Cada artículo tiene de imagen la suya: /a lleva a /a.png. */
    private var sitio: (String) -> Respuesta = { url ->
        if (url.endsWith(".png")) Respuesta(200, cuerpo = png(40, 20))
        else Respuesta(200, cuerpo = """<meta property="og:image" content="$url.png">""".toByteArray())
    }

    private fun nuevo(conserva: Long = 60_000) =
        Preparador(almacen, temporal.root, Articulos(ancho = 1000) { pedidas += it; sitio(it) }, conserva)

    private val preparador by lazy { nuevo() }

    private fun llega(newsletter: String, vararg titulos: String, fecha: LocalDate = hoy, etiqueta: String = "Website") = almacen.agrega(
        "$newsletter $fecha $etiqueta",
        Edicion(newsletter, fecha, titulos.map { NoticiaExtraida(it, etiqueta, "Resumen", "https://example.com/$it", Seccion("⚡", "Quick Links")) }),
    )

    private fun noticias(dia: LocalDate = hoy): Map<String, Noticia> = runBlocking { almacen.lee(dia) }.let { r -> r.newsletters.flatMap(r::mazo) }.associateBy { it.titulo }

    private fun prepara(con: Preparador = preparador) = runBlocking { con.prepara(hoy) }

    private fun archivo(noticia: Noticia?) = File(temporal.root, noticia!!.imagen!!)

    @After
    fun cierra() = almacen.cierra()

    @Test
    fun `cada noticia queda con su imagen, y se avisa a la pantalla`() {
        llega("AI", "a", "b")
        prepara()
        noticias().values.forEach {
            assertTrue(archivo(it).length() > 0)
            assertEquals(Vista(it.url, it.imagen), preparador.vistas[it.id])
        }
        assertEquals(2, noticias().size)
    }

    @Test
    fun `lo que ya está completo no se vuelve a pedir`() {
        llega("AI", "a")
        prepara()
        pedidas.clear()
        prepara()
        assertEquals(emptyList<String>(), pedidas)
    }

    @Test
    fun `el link resuelto se guarda aunque falle la imagen, y se reintenta desde ahí`() {
        val bueno = sitio
        llega("AI", "corto")
        sitio = { if (it.endsWith("/corto")) Respuesta(302, destino = "https://example.org/2026/nota") else throw IOException() }
        prepara()
        assertEquals("https://example.org/2026/nota", noticias()["corto"]!!.url)
        assertEquals("https://example.org/2026/nota", preparador.vistas[noticias()["corto"]!!.id]!!.url)
        sitio = bueno
        pedidas.clear()
        prepara()
        assertEquals(listOf("https://example.org/2026/nota", "https://example.org/2026/nota.png"), pedidas)
        assertTrue(archivo(noticias()["corto"]).exists())
    }

    @Test
    fun `una que falla de forma inesperada no detiene a las demás`() {
        val bueno = sitio
        llega("AI", "a", "b")
        sitio = { if (it.endsWith("/a")) throw IllegalArgumentException() else bueno(it) }
        prepara()
        assertEquals(null, noticias()["a"]!!.imagen)
        assertTrue(archivo(noticias()["b"]).exists())
    }

    @Test
    fun `lo que llega a medio camino también se prepara`() {
        val bueno = sitio
        llega("AI", "a")
        sitio = { if (it.endsWith("/a")) llega("Dev", "b"); bueno(it) }
        prepara()
        assertTrue(archivo(noticias()["b"]).exists())
    }

    @Test
    fun `no se piden los patrocinios, lo eliminado ni lo de hace más de una semana`() {
        llega("AI", "a", "b")
        llega("AI", "anuncio", etiqueta = "Sponsor")
        llega("AI", "vieja", fecha = hoy.minusDays(4))
        llega("AI", "enEspera", fecha = hoy.minusDays(3))
        almacen.decide(noticias()["b"]!!, Decision.Eliminar)
        prepara()
        assertEquals(setOf("https://example.com/a", "https://example.com/enEspera"), pedidas.filterNot { it.endsWith(".png") }.toSet())
    }

    @Test
    fun `la imagen se borra con su noticia, cuando ya no se puede deshacer`() {
        llega("AI", "a", "b", "c")
        prepara()
        val (a, b, c) = noticias().values.toList()
        almacen.decide(a, Decision.Eliminar)
        almacen.decide(b, Decision.Guardar)
        prepara()
        assertTrue(archivo(a).exists())
        prepara(nuevo(conserva = 0))
        assertEquals(setOf(b.imagen, c.imagen), temporal.root.list()!!.toSet())
    }
}
