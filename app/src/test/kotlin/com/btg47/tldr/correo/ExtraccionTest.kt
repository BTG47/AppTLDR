package com.btg47.tldr.correo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class ExtraccionTest {
    private fun correo(archivo: String) = javaClass.getResource("/correos/$archivo.html")!!.readText()

    /** Cuántas noticias y cuántos patrocinios trae una edición. */
    private fun Edicion.cuentas() = noticias.count { !it.esPatrocinio } to noticias.count { it.esPatrocinio }

    @Test
    fun `salen todas las noticias y patrocinios del 23 de diciembre`() {
        assertEquals(16 to 2, extrae("TLDR AI", correo("ai-2026-12-23")).cuentas())
        assertEquals(16 to 3, extrae("TLDR Dev", correo("dev-2026-12-23")).cuentas())
        assertEquals(15 to 1, extrae("TLDR InfoSec", correo("infosec-2026-12-23")).cuentas())
    }

    @Test
    fun `una noticia trae título, etiqueta, resumen, link y sección`() {
        val noticias = extrae("TLDR AI", correo("ai-2026-12-23")).noticias
        assertEquals(
            NoticiaExtraida(
                titulo = "Laptop-sized open models match frontier 11 months later",
                etiqueta = "2 minute read",
                resumen = "Open models that fit on a 48GB MacBook Pro catch up with leading AI systems in about 11 months on average. They come closest in coding and science reasoning and lag furthest on recalling facts.",
                url = "https://epoch.ai/data-insights/laptop-open-models-eci-gap",
                seccion = Seccion("🧠", "Deep Dives & Analysis"),
            ),
            noticias.single { "Laptop-sized" in it.titulo },
        )
    }

    @Test
    fun `el patrocinio principal va sin sección y conserva sus párrafos y su lista`() {
        val patrocinio = extrae("TLDR Dev", correo("dev-2026-12-23")).noticias.first()
        assertEquals(null, patrocinio.seccion)
        assertEquals(
            """
            Nexus by Fireworks brings the best open models to the coding tools you already use, starting at ${'$'}8 / month.
            Some highlights include:
            • Nexus Auto, which picks the best model at the best cost
            • DeepSeek 1214, Ultra-fast up to 1500 tokens per second
            • MiniMax M4, quality vetted by MiniMax
            • Ember-1, which is Kimi K3 fine-tuned for 40% more efficient tokens
            Start coding with Nexus →
            """.trimIndent(),
            patrocinio.resumen,
        )
    }

    @Test
    fun `también salen completas las del 22 de diciembre`() {
        assertEquals(15 to 4, extrae("TLDR AI", correo("ai-2026-12-22")).cuentas())
        assertEquals(16 to 3, extrae("TLDR Dev", correo("dev-2026-12-22")).cuentas())
        assertEquals(16 to 2, extrae("TLDR InfoSec", correo("infosec-2026-12-22")).cuentas())
    }

    @Test
    fun `la encuesta de TLDR a sus lectores se salta sin perder ninguna noticia`() {
        val edicion = extrae("TLDR AI", correo("ai-2026-12-28"))
        assertEquals(LocalDate.of(2026, 12, 28), edicion.fecha)
        assertEquals(emptyList<String>(), edicion.noticias.filter { "Help us improve" in it.titulo + it.resumen }.map { it.titulo })
        assertEquals(16 to 1, edicion.cuentas())
        // Una noticia ahí dentro no se pierde sin avisar
        val conNoticia = correo("ai-2026-12-28").replace("<strong>Help us improve TLDR in 2027!</strong>", "<strong>Otra noticia (2 minute read)</strong>")
        assertThrows(CorreoIlegible::class.java) { extrae("TLDR AI", conNoticia) }
    }

    @Test
    fun `el newsletter sale del remitente y la fecha, de la línea de edición`() {
        val infosec = correo("infosec-2026-12-22")
        assertEquals("InfoSec", extrae("TLDR InfoSec", infosec).newsletter)
        assertEquals("Web Dev", extrae("TLDR Web Dev", infosec).newsletter)
        assertEquals("TLDR", extrae("TLDR", infosec).newsletter)
        assertEquals(LocalDate.of(2026, 12, 22), extrae("TLDR InfoSec", infosec).fecha)
    }

    @Test
    fun `las secciones siguen el orden del correo`() {
        assertEquals(
            listOf(
                null,
                Seccion("🔓", "Attacks & Vulnerabilities"),
                Seccion("🧠", "Strategies & Tactics"),
                Seccion("🧑‍💻", "Launches & Tools"),
                Seccion("🎁", "Miscellaneous"),
                Seccion("⚡", "Quick Links"),
            ),
            extrae("TLDR InfoSec", correo("infosec-2026-12-23")).noticias.map { it.seccion }.distinct(),
        )
    }

    @Test
    fun `las etiquetas que no son de tiempo se conservan, también las desconocidas`() {
        fun etiqueta(archivo: String, titulo: String) =
            extrae("TLDR Dev", correo(archivo)).noticias.single { it.titulo == titulo }.etiqueta
        assertEquals("GitHub Repo", etiqueta("dev-2026-12-22", "Knolo"))
        assertEquals("Website", etiqueta("dev-2026-12-22", "Bun 1.5"))
        assertEquals("TLDR Survey", etiqueta("infosec-2026-12-22", "Get $20 for 2 minutes of your time"))
    }

    @Test
    fun `al link se le quitan solo los utm`() {
        fun link(archivo: String, titulo: String) =
            extrae("TLDR AI", correo(archivo)).noticias.single { titulo in it.titulo }.url
        assertEquals("https://percivalhq.dev", link("infosec-2026-12-23", "Percival"))
        assertEquals("https://links.tldrnewsletter.com/CJYvaC", link("ai-2026-12-22", "OpenAI Voyager"))
        assertEquals(
            "https://www.harness.io/event/security-summit-2027?campaign_id=00000000#register",
            link("infosec-2026-12-23", "attackers become autonomous"),
        )
        assertEquals(
            "https://www.bloomberg.com/news/articles/2026-12-22/china-s-scrappy-ai-industry-rewires-for-a-world-without-nvidia-chips?accessToken=00000000",
            link("ai-2026-12-23", "China's Scrappy"),
        )
    }

    @Test
    fun `el link conserva sus caracteres especiales y su ancla`() {
        val correo = cambia(LINK, "https:%2F%2Fexample.com%2Fa+b%2520c%3Futm_source=tldr%26q=1%23parte")
        assertEquals("https://example.com/a+b%20c?q=1#parte", extrae("TLDR AI", correo).noticias.single { "Laptop" in it.titulo }.url)
    }

    @Test
    fun `una noticia incompleta es error`() {
        esError(cambia("Laptop-sized open models match frontier 11 months later (2 minute read)", "(2 minute read)"))
        esError(cambia("11 months later (2 minute read)", "11 months later"))
        esError(cambia(Regex("Open models that fit on a 48GB.*"), ""))
        esError(cambia(Regex("""href="[^"]*eci-gap[^"]*""""), ""))
        esError(cambia(LINK, ""))
        esError(cambia(LINK, "https:%2F%2Fexample.com%2F%ZZ"))
        esError(cambia(LINK, "mailto:alguien@example.com"))
        esError(cambia(Regex("""https://tracking[^"]*eci-gap"""), "https://tracking.tldrnewsletter.com/OTRO/abc"))
    }

    @Test
    fun `una estructura desconocida es error`() {
        esError("")
        esError("<p>Confirma tu suscripción</p>")
        esError(cambia("2026-12-23</span>", "2026-13-45</span>"))
        esError(cambia("2026-12-23</span>", "</span>"))
        // Cortado a la mitad
        esError(ai23.substringBefore("Love TLDR?"))
        esError(ai23.replace(Regex("""(?s)(<tr id="sponsy-copy">).*(Love TLDR\?)"""), "<tr><td>$2"))
        // Secciones a medias
        esError(cambia("🧠</span>", "</span>"))
        esError(cambia("<h1><strong>Deep Dives &amp; Analysis</strong></h1>", ""))
        // Una noticia normal antes de cualquier sección
        esError(cambia("into production (Sponsor)", "into production (3 minute read)"))
        // Texto que no es de ninguna noticia
        esError(cambia("<h1><strong>Quick Links</strong></h1>", "<p>Quick Links</p>"))
    }

    @Test
    fun `dos noticias en el mismo bloque son error, no una con el resumen de ambas`() {
        val href = """href="https://tracking.tldrnewsletter.com/CL0/https:%2F%2Fexample.com/1/0/0=0""""
        listOf(
            "<a $href><strong>Otra (1 minute read)</strong></a>",
            "<strong><a $href>Otra (1 minute read)</a></strong>",
            "<a $href><b>Otra (1 minute read)</b></a>",
        ).forEach { esError(cambia("lag furthest on recalling facts.", "lag furthest on recalling facts.<br>$it<br>Texto")) }
    }

    @Test
    fun `una segunda noticia sin etiqueta en el mismo bloque también es error`() {
        val href = """href="https://tracking.tldrnewsletter.com/CL0/https:%2F%2Fexample.com/1/0/0=0""""
        val final = "lag furthest on recalling facts."
        listOf(
            "<a $href> <span> <strong>Otra noticia</strong> </span> </a> <br><br> <span>Su resumen.</span>",
            "<strong><a $href>Otra noticia</a></strong><br> <br>Su resumen.",
            "<span><b><a $href>Otra noticia</a></b></span><br/><br/>Su resumen.",
        ).forEach { esError(cambia(final, "$final<br><br>$it")) }
        // Los links del resumen no lo son, aunque lleven negrita o terminen un párrafo
        listOf(
            "<p><a $href><strong>Empieza ya →</strong></a></p>",
            "<a $href><strong>Empieza ya →</strong></a><br>Más texto.",
            "Lee <a $href><strong>el informe</strong></a> completo.<br><br>Más texto.",
            "Lee <a $href>el informe</a><br><br>Más texto.",
        ).forEach { assertEquals(16 to 2, extrae("TLDR AI", cambia(final, "$final $it")).cuentas()) }
    }

    @Test
    fun `lo que queda fuera de los bloques conocidos es error y no se pierde`() {
        val titulo = "<h1><strong>Deep Dives &amp; Analysis</strong></h1>"
        esError(cambia(titulo, "$titulo<p>Una noticia junto al título</p>"))
        esError(cambia(titulo, "$titulo</td></tr><tr><td><img src='noticia.png'>"))
        val tabla = """<table align="center" bgcolor="" border="0""""
        val seccion = ai23.substringBefore("🧠").lastIndexOf(tabla)
        esError(ai23.replaceRange(seccion, seccion, "Texto suelto entre dos tablas"))
    }

    @Test
    fun `una noticia que empieza como el pie no corta la edición`() {
        val correo = cambia("Laptop-sized open models match", "Love TLDR? Open models match")
        assertEquals(16 to 2, extrae("TLDR AI", correo).cuentas())
    }

    @Test
    fun `un remitente que no es un newsletter de TLDR es error`() {
        assertThrows(CorreoIlegible::class.java) { extrae("", ai23) }
        assertThrows(CorreoIlegible::class.java) { extrae("Otra persona", ai23) }
    }

    private val ai23 = correo("ai-2026-12-23")

    /** El correo de AI con un solo cambio; falla si el cambio no toca nada. */
    private fun cambia(antes: Regex, despues: String): String {
        assertEquals("Coincidencias de $antes", 1, antes.findAll(ai23).count())
        return ai23.replace(antes, Regex.escapeReplacement(despues))
    }

    private fun cambia(antes: String, despues: String) = cambia(Regex(Regex.escape(antes)), despues)

    private fun esError(html: String) {
        assertThrows(CorreoIlegible::class.java) { extrae("TLDR AI", html) }
    }

    private companion object {
        const val LINK = "https:%2F%2Fepoch.ai%2Fdata-insights%2Flaptop-open-models-eci-gap%3Futm_source=tldrai"
    }
}
