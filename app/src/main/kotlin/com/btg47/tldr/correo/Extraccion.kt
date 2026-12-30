package com.btg47.tldr.correo

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.net.URLDecoder
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** [dudas]: por qué pudo faltar una noticia. Si no hay, salieron todas. */
data class Edicion(val newsletter: String, val fecha: LocalDate, val noticias: List<NoticiaExtraida>, val dudas: List<String> = emptyList())

data class Seccion(val emoji: String, val titulo: String)

/** Una noticia como viene en el correo. El patrocinio principal va antes de cualquier sección, así que no tiene. */
data class NoticiaExtraida(
    val titulo: String,
    val etiqueta: String,
    val resumen: String,
    val url: String,
    val seccion: Seccion?,
) {
    val esPatrocinio get() = etiqueta == PATROCINIO
}

private const val PATROCINIO = "Sponsor"

/** No se encontró ninguna noticia en el correo. */
class CorreoIlegible(motivo: String) : Exception(motivo)

private val LineaDeEdicion = Regex("""TLDR.* (\d{4}-\d{2}-\d{2})""")
private val DireccionWeb = Regex("^https?://[^/?#]+")
private val TituloConEtiqueta = Regex("""(.+) \(([^()]+)\)""")

/** Lo que TLDR pone al final de cada correo. Basta una para saber que no llegó cortado. */
private val Pie = listOf("unsubscribe", "manage your subscriptions", "thanks for reading", "advertise in tldr")

/** El newsletter original se llama solo “TLDR”. */
fun newsletterDe(remitente: String) = remitente.removePrefix("TLDR").trim().ifEmpty { "TLDR" }

/**
 * Las noticias de un correo, según la estructura descrita en la spec. Busca los títulos e ignora lo que no conoce, porque
 * TLDR cambia seguido lo que hay alrededor. Solo si pudo faltar una noticia lo anota en [Edicion.dudas]; si no encuentra
 * ninguna lanza [CorreoIlegible]. [recibido] es la fecha de la edición cuando el correo no la dice.
 */
fun extrae(remitente: String, html: String, recibido: LocalDate): Edicion {
    if (!"$remitente ".startsWith("TLDR ")) falla("Remitente desconocido: $remitente")
    val newsletter = newsletterDe(remitente)
    val bloques = Jsoup.parse(html).bloques()
    val fecha = bloques.firstNotNullOfOrNull { fecha(it.text()) } ?: recibido

    val noticias = mutableListOf<NoticiaExtraida>()
    val dudas = mutableListOf<String>()
    var emoji = ""
    var seccion: Seccion? = null
    // Una sección que se vacía sin que nada más lo explique
    var linksSinNoticia = false
    fun cierraSeccion() {
        if (linksSinNoticia) dudas += "Sección sin noticias: ${seccion?.titulo}"
        linksSinNoticia = false
    }
    var ultima = -1
    var sinNada = false
    bloques.forEachIndexed { i, bloque ->
        val texto = bloque.text()
        if (bloque.selectFirst("h1")?.text() == texto && !LineaDeEdicion.matches(texto) && !bloque.esEncuesta()) {
            cierraSeccion()
            seccion = Seccion(emoji, texto)
            // Sin emoji puede ser el encabezado de cualquier otra cosa
            sinNada = emoji.isNotEmpty()
            emoji = ""
        } else {
            val leido = lee(bloque, seccion)
            noticias += leido.noticias
            dudas += leido.dudas
            if (leido.reconocido) {
                ultima = i
                sinNada = false
                linksSinNoticia = false
            } else if (sinNada && bloque.selectFirst("a") != null) {
                linksSinNoticia = true
            }
        }
        if (texto.isNotEmpty() && texto.none(Char::isLetterOrDigit)) emoji = texto
    }
    cierraSeccion()
    if (noticias.isEmpty()) falla("Sin noticias")
    val despues = bloques.drop(ultima + 1).joinToString(" ") { it.text() }
    if (Pie.none { despues.contains(it, ignoreCase = true) }) dudas += "Correo cortado"
    return Edicion(newsletter, fecha, noticias, dudas)
}

private fun falla(motivo: String): Nothing = throw CorreoIlegible(motivo)

private fun fecha(linea: String): LocalDate? = LineaDeEdicion.matchEntire(linea)?.let {
    try {
        LocalDate.parse(it.groupValues[1])
    } catch (_: DateTimeParseException) {
        null
    }
}

/**
 * Las celdas con texto o imagen, en orden: cada una es un emoji, el título de una sección o una noticia. El texto suelto
 * también sale como bloque, para que se note que no es ninguno de ellos.
 */
private fun Element.bloques(): List<Element> {
    val celdas = nodeStream().iterator().asSequence()
        .filter { if (it is TextNode) it.text().isNotBlank() else it.normalName() == "img" }
        .mapNotNull { nodo -> (nodo.parentNode() as? Element)?.let { it.closest("td") ?: it } }
        .toList()
    return celdas.filterIndexed { i, celda -> i == 0 || celda !== celdas[i - 1] }
}

/** TLDR marca así las encuestas a sus lectores. */
private fun Element.esEncuesta() = closest("#reader-survey") != null

/** [reconocido]: aquí hay al menos una noticia o un patrocinio, aunque esté incompleto. */
private class Leido(val noticias: List<NoticiaExtraida>, val dudas: List<String>, val reconocido: Boolean)

/** Casi siempre hay una noticia por bloque, pero si vienen varias salen todas. */
private fun lee(bloque: Element, seccion: Seccion?): Leido {
    val (titulos, otros) = bloque.select("a").partition { TituloConEtiqueta.matches(it.text()) }
    val sinEtiqueta = if (seccion == null || bloque.esEncuesta()) emptyList() else otros.filter { it.pareceTitulo(bloque) }.map { it.text() }
    titulos.forEach {
        it.before(TextNode("$ABRE"))
        it.after(TextNode("$CIERRA"))
    }
    val noticias = mutableListOf<NoticiaExtraida>()
    val dudas = mutableListOf<String>()
    var link = -1
    var titulo: Element? = null
    var esPatrocinio = false
    val resumen = mutableListOf<String>()
    fun cierraNoticia() {
        val actual = titulo ?: return
        val (nombre, etiqueta) = TituloConEtiqueta.matchEntire(actual.text())!!.destructured
        val url = destino(actual.attr("href"))
        when {
            url != null && resumen.isNotEmpty() -> noticias += NoticiaExtraida(nombre, etiqueta, resumen.joinToString("\n"), url, seccion)
            // Un patrocinio que falta no es una noticia perdida
            etiqueta != PATROCINIO -> dudas += "Noticia sin ${if (url == null) "link" else "resumen"}: $nombre"
        }
        resumen.clear()
    }
    bloque.parrafos().forEachIndexed { i, renglon ->
        // Un link del resumen también puede terminar en paréntesis: el título abre el bloque o va solo en su renglón
        val esTitulo = renglon.startsWith(ABRE) && (i == 0 || renglon.indexOf(CIERRA) == renglon.lastIndex)
        if (esTitulo) {
            cierraNoticia()
            titulo = titulos[link + 1]
            if (titulos[link + 1].text().endsWith("($PATROCINIO)")) esPatrocinio = true
        }
        link += renglon.count { it == ABRE }
        val texto = (if (esTitulo) renglon.substringAfter(CIERRA) else renglon).filterNot { it == ABRE || it == CIERRA }.trim()
        if (texto.isNotEmpty()) resumen += texto
    }
    cierraNoticia()
    // Los links de un patrocinio también pueden ir en negrita y en su propio renglón
    if (!esPatrocinio) dudas += sinEtiqueta.map { "Título sin etiqueta: $it" }
    return Leido(noticias, dudas, reconocido = titulo != null || dudas.isNotEmpty())
}

private val Negrita = setOf("strong", "b")

/**
 * Un link en negrita seguido de dos saltos de línea, como todos los títulos. En los 6 correos de prueba ningún otro link
 * viene así, de modo que delata una segunda noticia aunque no traiga etiqueta.
 */
private fun Element.pareceTitulo(bloque: Element): Boolean {
    val enNegrita = selectFirst("strong, b") != null || parents().takeWhile { it !== bloque }.any { it.normalName() in Negrita }
    val nodos = bloque.nodeStream().iterator().asSequence().toList()
    val siguientes = nodos.drop(nodos.indexOfFirst { it === this } + nodeStream().count().toInt())
        .filterNot { if (it is TextNode) it.isBlank else it.normalName() == "span" || it.normalName() in Negrita }
    return enNegrita && siguientes.size >= 2 && siguientes.take(2).all { it.normalName() == "br" }
}

/** Un renglón por párrafo, con los puntos de las listas marcados con •. */
private fun Element.parrafos(): List<String> {
    select("br, p, ul, ol, li").forEach {
        it.before(TextNode(CORTE + if (it.normalName() == "li") "• " else ""))
        it.after(TextNode(CORTE))
    }
    return text().split(CORTE).map(String::trim).filter(String::isNotEmpty)
}

/** Separador de párrafos de Unicode: jsoup lo respeta al juntar los espacios. */
private const val CORTE = "\u2029"

/** Dónde empieza y termina un título dentro del texto de su bloque. Son de uso privado: ningún correo los trae. */
private const val ABRE = '\uE000'
private const val CIERRA = '\uE001'

private const val RASTREO = "https://tracking.tldrnewsletter.com/CL0/"

/** El link de rastreo lleva dentro el destino, codificado y sin diagonales, así que no hace falta abrirlo. */
private fun destino(link: String): String? {
    if (!link.startsWith(RASTREO)) return null
    val url = try {
        // URLDecoder cambia los + por espacios, y en un link pueden ser parte de la dirección
        URLDecoder.decode(link.removePrefix(RASTREO).substringBefore('/').replace("+", "%2B"), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        return null
    }
    return if (DireccionWeb.containsMatchIn(url)) sinUtm(url) else null
}

internal fun sinUtm(url: String): String {
    val base = url.substringBefore('#')
    val ancla = url.removePrefix(base)
    val parametros = base.substringAfter('?', "").split('&').filter { it.isNotEmpty() && !it.startsWith("utm_") }
    return base.substringBefore('?') + (if (parametros.isEmpty()) "" else parametros.joinToString("&", "?")) + ancla
}
