package com.btg47.tldr.articulos

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Un PNG de verdad, de esas medidas. */
internal fun png(ancho: Int, alto: Int): ByteArray = ByteArrayOutputStream().also {
    Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
}.toByteArray()

@RunWith(AndroidJUnit4::class)
class ArticulosTest {
    private val sitios = mutableMapOf<String, () -> Respuesta>()
    private val articulos = Articulos(ancho = 1000) { sitios[it]?.invoke() ?: Respuesta(404) }

    private fun redirige(de: String, a: String, codigo: Int = 302) {
        sitios[de] = { Respuesta(codigo, destino = a) }
    }

    private fun pagina(url: String, vararg etiquetas: String) {
        sitios[url] = { Respuesta(200, cuerpo = "<html><head>${etiquetas.joinToString("")}</head></html>".toByteArray()) }
    }

    private fun imagen(url: String, ancho: Int = 600, alto: Int = 300) {
        sitios[url] = { Respuesta(200, cuerpo = png(ancho, alto)) }
    }

    private fun og(url: String) = """<meta property="og:image" content="$url">"""
    private fun twitter(url: String) = """<meta name="twitter:image" content="$url">"""

    private fun Hallazgo.medidas() = imagen?.let { it.width to it.height }

    @Test
    fun `un acortador se sigue hasta el artículo, sin utm`() {
        redirige("https://links.tldrnewsletter.com/CJYvaC", "https://openai.com/index/voyager/?utm_source=tldrai&a=1")
        pagina("https://openai.com/index/voyager/?utm_source=tldrai&a=1")
        assertEquals("https://openai.com/index/voyager/?a=1", articulos.investiga("https://links.tldrnewsletter.com/CJYvaC").url)
    }

    @Test
    fun `un acortador puede llevar a otro`() {
        redirige("https://links.tldrnewsletter.com/CJYvaC", "https://fandf.co/3VE2iuy")
        redirige("https://fandf.co/3VE2iuy", "https://www.beams.run/")
        assertEquals("https://www.beams.run/", articulos.investiga("https://links.tldrnewsletter.com/CJYvaC").url)
    }

    @Test
    fun `un acortador se reconoce aunque su nombre aparezca en el destino`() {
        val casos = mapOf(
            "https://t.co/abc" to "https://www.reddit.com/r/android",
            "https://fandf.co/abc" to "https://example.com/nota?ref=fandf.co",
        )
        casos.forEach { (corto, destino) ->
            redirige(corto, destino)
            assertEquals(destino, articulos.investiga(corto).url)
        }
    }

    @Test
    fun `el link de un artículo no se cambia aunque su sitio redirija`() {
        redirige("https://example.com/2026/12/nota", "https://login.example.org/entrar?sesion=1")
        redirige("https://example.com/nota", "https://www.example.com/nota/")
        redirige("https://blog.example.com/nota", "https://medium.example/m/id?vuelve=https%3A%2F%2Fblog.example.com%2Fnota")
        listOf("https://example.com/2026/12/nota", "https://example.com/nota", "https://blog.example.com/nota")
            .forEach { assertEquals(it, articulos.investiga(it).url) }
    }

    @Test
    fun `si el acortador falla se queda el link que había, para reintentar`() {
        val corto = "https://links.tldrnewsletter.com/CJYvaC"
        listOf<() -> Respuesta>({ throw IOException() }, { Respuesta(503) }, { Respuesta(429) }, { Respuesta(403) }, { Respuesta(302) }).forEach { falla ->
            sitios[corto] = falla
            val hallazgo = articulos.investiga(corto)
            assertEquals(corto, hallazgo.url)
            assertFalse(hallazgo.completa)
        }
    }

    @Test
    fun `si falla el artículo se conserva el link ya resuelto, para reintentar`() {
        redirige("https://links.tldrnewsletter.com/CJYvaC", "https://openai.com/index/voyager/")
        sitios["https://openai.com/index/voyager/"] = { throw IOException() }
        val hallazgo = articulos.investiga("https://links.tldrnewsletter.com/CJYvaC")
        assertEquals("https://openai.com/index/voyager/", hallazgo.url)
        assertFalse(hallazgo.completa)
    }

    @Test
    fun `usa og image antes que twitter image`() {
        pagina("https://example.com/a", twitter("https://example.com/t.png"), og("https://example.com/o.png"))
        imagen("https://example.com/o.png", 600, 300)
        imagen("https://example.com/t.png", 400, 200)
        assertEquals(600 to 300, articulos.investiga("https://example.com/a").medidas())
    }

    @Test
    fun `sin og image, o si está rota, usa twitter image`() {
        imagen("https://example.com/t.png", 400, 200)
        sitios["https://example.com/rota.png"] = { Respuesta(200, cuerpo = "no es una imagen".toByteArray()) }
        pagina("https://example.com/a", twitter("https://example.com/t.png"))
        pagina("https://example.com/b", og("https://example.com/rota.png"), twitter("https://example.com/t.png"))
        assertEquals(400 to 200, articulos.investiga("https://example.com/a").medidas())
        assertEquals(400 to 200, articulos.investiga("https://example.com/b").medidas())
    }

    @Test
    fun `entiende direcciones relativas y sigue los redireccionamientos de la página y de la imagen`() {
        redirige("https://example.com/2026/a", "/b/", codigo = 301)
        pagina("https://example.com/b/", og("/static/logo.png"))
        redirige("https://example.com/static/logo.png", "https://cdn.example.com/logo.png", codigo = 308)
        imagen("https://cdn.example.com/logo.png")
        assertNotNull(articulos.investiga("https://example.com/2026/a").imagen)
    }

    @Test
    fun `sin imagen o sin permiso para verla, no hay nada que reintentar`() {
        pagina("https://example.com/sin")
        pagina("https://example.com/vacia", og(""))
        pagina("https://example.com/404", og("https://example.com/no-existe.png"))
        sitios["https://example.com/2026/403"] = { Respuesta(403) }
        redirige("https://example.com/vueltas", "https://example.com/vueltas")
        redirige("https://example.com/app", "intent://example.com")
        listOf("sin", "vacia", "404", "2026/403", "2026/borrada", "vueltas", "app").forEach {
            val hallazgo = articulos.investiga("https://example.com/$it")
            assertNull(it, hallazgo.imagen)
            assertTrue(it, hallazgo.completa)
        }
    }

    @Test
    fun `si og image no baja se usa twitter image`() {
        pagina("https://example.com/a", og("https://example.com/o.png"), twitter("https://example.com/t.png"))
        sitios["https://example.com/o.png"] = { throw IOException() }
        imagen("https://example.com/t.png", 400, 200)
        val hallazgo = articulos.investiga("https://example.com/a")
        assertEquals(400 to 200, hallazgo.medidas())
        assertTrue(hallazgo.completa)
    }

    @Test
    fun `una imagen que no baja se reintenta`() {
        pagina("https://example.com/a", og("https://example.com/o.png"))
        sitios["https://example.com/o.png"] = { throw IOException() }
        assertFalse(articulos.investiga("https://example.com/a").completa)
    }

    @Test
    fun `las imágenes se reducen al ancho de la pantalla, y las muy altas se recortan`() {
        pagina("https://example.com/a", og("https://example.com/o.png"))
        imagen("https://example.com/o.png", 2000, 1000)
        assertEquals(1000 to 500, articulos.investiga("https://example.com/a").medidas())
        imagen("https://example.com/o.png", 500, 3000)
        assertEquals(500 to 500, articulos.investiga("https://example.com/a").medidas())
    }
}
