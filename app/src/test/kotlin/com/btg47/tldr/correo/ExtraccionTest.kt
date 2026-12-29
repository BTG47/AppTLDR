package com.btg47.tldr.correo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate

class ExtraccionTest {
    private fun correo(archivo: String) = javaClass.getResource("/correos/$archivo.html")!!.readText()

    private fun lee(remitente: String, html: String) = extrae(remitente, html, recibido = LocalDate.of(2027, 1, 2))

    /** Cuántas noticias y cuántos patrocinios trae una edición. */
    private fun Edicion.cuentas() = noticias.count { !it.esPatrocinio } to noticias.count { it.esPatrocinio }

    @Test
    fun `salen todas las noticias y patrocinios del 23 de diciembre`() {
        assertEquals(16 to 2, lee("TLDR AI", correo("ai-2026-12-23")).cuentas())
        assertEquals(16 to 3, lee("TLDR Dev", correo("dev-2026-12-23")).cuentas())
        assertEquals(15 to 1, lee("TLDR InfoSec", correo("infosec-2026-12-23")).cuentas())
    }

    @Test
    fun `una noticia trae título, etiqueta, resumen, link y sección`() {
        val noticias = lee("TLDR AI", correo("ai-2026-12-23")).noticias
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
        val patrocinio = lee("TLDR Dev", correo("dev-2026-12-23")).noticias.first()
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
        assertEquals(15 to 4, lee("TLDR AI", correo("ai-2026-12-22")).cuentas())
        assertEquals(16 to 3, lee("TLDR Dev", correo("dev-2026-12-22")).cuentas())
        assertEquals(16 to 2, lee("TLDR InfoSec", correo("infosec-2026-12-22")).cuentas())
    }

    @Test
    fun `lo que TLDR agrega o quita alrededor no afecta a las noticias`() {
        // Con una encuesta a los lectores
        val dia28 = lee("TLDR AI", correo("ai-2026-12-28"))
        assertEquals(16 to 1, dia28.cuentas())
        assertEquals(emptyList<String>(), dia28.noticias.filter { "Help us improve" in it.titulo + it.resumen }.map { it.titulo })
        // Sin el bloque de referidos
        val dia29 = lee("TLDR AI", correo("ai-2026-12-29"))
        assertEquals(LocalDate.of(2026, 12, 29), dia29.fecha)
        assertEquals(14 to 2, dia29.cuentas())
    }

    @Test
    fun `ningún correo real deja dudas`() {
        val reales = listOf("ai-2026-12-22", "ai-2026-12-23", "ai-2026-12-28", "ai-2026-12-29", "dev-2026-12-22", "dev-2026-12-23", "infosec-2026-12-22", "infosec-2026-12-23")
        for (real in reales) assertEquals(real, emptyList<String>(), lee("TLDR AI", correo(real)).dudas)
    }

    @Test
    fun `el newsletter sale del remitente y la fecha, de la línea de edición`() {
        val infosec = correo("infosec-2026-12-22")
        assertEquals("InfoSec", lee("TLDR InfoSec", infosec).newsletter)
        assertEquals("Web Dev", lee("TLDR Web Dev", infosec).newsletter)
        assertEquals("TLDR", lee("TLDR", infosec).newsletter)
        assertEquals(LocalDate.of(2026, 12, 22), lee("TLDR InfoSec", infosec).fecha)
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
            lee("TLDR InfoSec", correo("infosec-2026-12-23")).noticias.map { it.seccion }.distinct(),
        )
    }

    @Test
    fun `las etiquetas que no son de tiempo se conservan, también las desconocidas`() {
        fun etiqueta(archivo: String, titulo: String) =
            lee("TLDR Dev", correo(archivo)).noticias.single { it.titulo == titulo }.etiqueta
        assertEquals("GitHub Repo", etiqueta("dev-2026-12-22", "Knolo"))
        assertEquals("Website", etiqueta("dev-2026-12-22", "Bun 1.5"))
        assertEquals("TLDR Survey", etiqueta("infosec-2026-12-22", "Get $20 for 2 minutes of your time"))
    }

    @Test
    fun `al link se le quitan solo los utm`() {
        fun link(archivo: String, titulo: String) =
            lee("TLDR AI", correo(archivo)).noticias.single { titulo in it.titulo }.url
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
        assertEquals("https://example.com/a+b%20c?q=1#parte", lee("TLDR AI", correo).noticias.single { "Laptop" in it.titulo }.url)
    }

    @Test
    fun `si a una noticia le falta algo salen las demás y queda la duda`() {
        val sinLaptop = 15 to 2
        listOf(
            cambia("Laptop-sized open models match frontier 11 months later (2 minute read)", "(2 minute read)"),
            cambia("11 months later (2 minute read)", "11 months later"),
            cambia(Regex("Open models that fit on a 48GB.*"), ""),
            cambia(Regex("""href="[^"]*eci-gap[^"]*""""), ""),
            cambia(LINK, ""),
            cambia(LINK, "https:%2F%2Fexample.com%2F%ZZ"),
            cambia(LINK, "mailto:alguien@example.com"),
            cambia(Regex("""https://tracking[^"]*eci-gap"""), "https://tracking.tldrnewsletter.com/OTRO/abc"),
        ).forEach {
            val edicion = lee("TLDR AI", it)
            assertEquals(sinLaptop, edicion.cuentas())
            assertEquals("${edicion.dudas}", 1, edicion.dudas.size)
        }
    }

    @Test
    fun `sin fecha se usa la de llegada`() {
        for (roto in listOf(cambia("2026-12-23</span>", "2026-13-45</span>"), cambia("2026-12-23</span>", "</span>"))) {
            val edicion = lee("TLDR AI", roto)
            assertEquals(LocalDate.of(2027, 1, 2), edicion.fecha)
            assertEquals(16 to 2, edicion.cuentas())
            assertEquals(emptyList<String>(), edicion.dudas)
        }
    }

    @Test
    fun `una sección sin emoji conserva su nombre, y sin título sus noticias siguen en la anterior`() {
        fun seccion(html: String) = lee("TLDR AI", html).also { assertEquals(emptyList<String>(), it.dudas) }.noticias.single { "Laptop" in it.titulo }.seccion
        assertEquals(Seccion("", "Deep Dives & Analysis"), seccion(cambia("🧠</span>", "</span>")))
        assertEquals(Seccion("🚀", "Headlines & Launches"), seccion(cambia(TITULO, "<p>Deep Dives</p>")))
    }

    @Test
    fun `lo que no es una noticia no deja dudas`() {
        val href = """href="https://tracking.tldrnewsletter.com/CL0/https:%2F%2Fexample.com/1/0/0=0""""
        val tabla = """<table align="center" bgcolor="" border="0""""
        val seccion = ai23.substringBefore("🧠").lastIndexOf(tabla)
        val promocion = "<a $href><strong>Responde la encuesta</strong></a><br><br>Son dos minutos."
        listOf(
            ai23.replaceRange(seccion, seccion, "Texto suelto entre dos tablas"),
            cambia(TITULO, "$TITULO<p>Un aviso junto al título</p>"),
            cambia(TITULO, "$TITULO</td></tr><tr><td><img src='adorno.png'>"),
            // Una promoción antes de la primera sección
            ai23.replaceFirst(tabla, "<table><tr><td>$promocion</td></tr></table>$tabla"),
            // Un apartado que no trae nada adentro
            cambia(TITULO, "$TITULO</td></tr><tr><td>🎄</td></tr><tr><td><h1>Felices fiestas</h1></td></tr><tr><td>🧠</td></tr><tr><td>$TITULO"),
            // El resumen puede traer links en negrita, o terminados en paréntesis
            cambia(FINAL, "$FINAL <p><a $href><strong>Empieza ya →</strong></a></p>"),
            cambia(FINAL, "$FINAL <a $href><strong>Empieza ya →</strong></a><br>Más texto."),
            cambia(FINAL, "$FINAL Lee <a $href><strong>el informe</strong></a> completo.<br><br>Más texto."),
            cambia(FINAL, "$FINAL Lee <a $href>el informe (PDF)</a><br><br>Más texto."),
            cambia(FINAL, "$FINAL<br><br><a $href>El informe (PDF)</a> trae más."),
        ).forEach {
            val edicion = lee("TLDR AI", it)
            assertEquals(16 to 2, edicion.cuentas())
            assertEquals(emptyList<String>(), edicion.dudas)
        }
    }

    @Test
    fun `un patrocinio incompleto no deja dudas`() {
        val sinLink = Regex("""href="[^"]*"([^>]*>\s*(?:<[^>]+>\s*)*[^<]*\(Sponsor\))""").replace(ai23) { "href=\"\"" + it.groupValues[1] }
        assertEquals(16 to 0, lee("TLDR AI", sinLink).cuentas())
        assertEquals(emptyList<String>(), lee("TLDR AI", sinLink).dudas)
    }

    @Test
    fun `una sección con links y sin noticias, o un correo cortado, dejan la duda`() {
        val desde = ai23.indexOf(TITULO) + TITULO.length
        val hasta = ai23.lastIndexOf("<table", ai23.indexOf("🧑‍💻"))
        val vacia = lee("TLDR AI", ai23.replaceRange(desde, hasta, "</td></tr><tr><td><a href='https://example.com'>Otra forma de noticia</a>"))
        assertEquals(listOf("Sección sin noticias: Deep Dives & Analysis"), vacia.dudas)
        assertEquals(listOf("Correo cortado"), lee("TLDR AI", ai23.substringBefore("Love TLDR?")).dudas)
    }

    @Test
    fun `sin ninguna noticia es error`() {
        listOf("", "<p>Confirma tu suscripción</p>", ai23.replace(Regex("""\(([^()]+)\)"""), "$1")).forEach {
            assertThrows(CorreoIlegible::class.java) { lee("TLDR AI", it) }
        }
    }

    @Test
    fun `dos noticias en el mismo bloque salen por separado`() {
        val href = """href="https://tracking.tldrnewsletter.com/CL0/https:%2F%2Fexample.com/1/0/0=0""""
        listOf(
            "<a $href><strong>Otra (1 minute read)</strong></a>",
            "<strong><a $href>Otra (1 minute read)</a></strong>",
            "<a $href><b>Otra (1 minute read)</b></a>",
        ).forEach {
            val edicion = lee("TLDR AI", cambia(FINAL, "$FINAL<br>$it<br>Texto"))
            assertEquals(17 to 2, edicion.cuentas())
            assertEquals("Texto", edicion.noticias.single { it.titulo == "Otra" }.resumen)
            assertEquals(true, edicion.noticias.single { "Laptop" in it.titulo }.resumen.endsWith(FINAL))
            assertEquals(emptyList<String>(), edicion.dudas)
        }
    }

    @Test
    fun `una segunda noticia sin etiqueta en el mismo bloque deja la duda`() {
        val href = """href="https://tracking.tldrnewsletter.com/CL0/https:%2F%2Fexample.com/1/0/0=0""""
        listOf(
            "<a $href> <span> <strong>Otra noticia</strong> </span> </a> <br><br> <span>Su resumen.</span>",
            "<strong><a $href>Otra noticia</a></strong><br> <br>Su resumen.",
            "<span><b><a $href>Otra noticia</a></b></span><br/><br/>Su resumen.",
        ).forEach { assertEquals(listOf("Título sin etiqueta: Otra noticia"), lee("TLDR AI", cambia(FINAL, "$FINAL<br><br>$it")).dudas) }
    }

    @Test
    fun `una noticia que empieza como el pie no corta la edición`() {
        val correo = cambia("Laptop-sized open models match", "Love TLDR? Open models match")
        assertEquals(16 to 2, lee("TLDR AI", correo).cuentas())
    }

    @Test
    fun `un remitente que no es un newsletter de TLDR es error`() {
        assertThrows(CorreoIlegible::class.java) { lee("", ai23) }
        assertThrows(CorreoIlegible::class.java) { lee("Otra persona", ai23) }
    }

    private val ai23 = correo("ai-2026-12-23")

    /** El correo de AI con un solo cambio; falla si el cambio no toca nada. */
    private fun cambia(antes: Regex, despues: String): String {
        assertEquals("Coincidencias de $antes", 1, antes.findAll(ai23).count())
        return ai23.replace(antes, Regex.escapeReplacement(despues))
    }

    private fun cambia(antes: String, despues: String) = cambia(Regex(Regex.escape(antes)), despues)

    private companion object {
        const val TITULO = "<h1><strong>Deep Dives &amp; Analysis</strong></h1>"
        const val FINAL = "lag furthest on recalling facts."
        const val LINK = "https:%2F%2Fepoch.ai%2Fdata-insights%2Flaptop-open-models-eci-gap%3Futm_source=tldrai"
    }
}
