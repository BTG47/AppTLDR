package com.btg47.tldr.correo

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import java.net.URLDecoder
import java.time.LocalDate
import java.time.format.DateTimeParseException

data class Edicion(val newsletter: String, val fecha: LocalDate, val noticias: List<NoticiaExtraida>)

data class Seccion(val emoji: String, val titulo: String)

/** Una noticia como viene en el correo. El patrocinio principal va antes de cualquier sección, así que no tiene. */
data class NoticiaExtraida(
    val titulo: String,
    val etiqueta: String,
    val resumen: String,
    val url: String,
    val seccion: Seccion?,
) {
    val esPatrocinio get() = etiqueta == "Sponsor"
}

/** El correo no tiene la estructura esperada o le falta algo a una noticia. */
class CorreoIlegible(motivo: String) : Exception(motivo)

private val LineaDeEdicion = Regex("""TLDR.* (\d{4}-\d{2}-\d{2})""")
private val DireccionWeb = Regex("^https?://[^/?#]+")
private val TituloConEtiqueta = Regex("""(.+) \(([^()]+)\)""")

/**
 * Las noticias de un correo, según la estructura descrita en la spec. Todo lo que hay entre la línea de edición y el
 * pie tiene que reconocerse: si algo no se entiende lanza [CorreoIlegible], para no perder una noticia sin avisar.
 */
fun extrae(remitente: String, html: String): Edicion {
    if (!"$remitente ".startsWith("TLDR ")) falla("Remitente desconocido: $remitente")
    // El newsletter original se llama solo “TLDR”
    val newsletter = remitente.removePrefix("TLDR").trim().ifEmpty { "TLDR" }
    val bloques = Jsoup.parse(html).bloques()
    val inicio = bloques.indexOfFirst { LineaDeEdicion.matches(it.text()) }
    val fin = bloques.indexOfFirst { it.text().startsWith("Love TLDR? Tell your friends") }
    if (inicio < 0) falla("Sin línea de edición")
    if (fin < inicio) falla("Sin pie")

    val noticias = mutableListOf<NoticiaExtraida>()
    var emoji: String? = null
    var seccion: Seccion? = null
    for (bloque in bloques.subList(inicio + 1, fin)) {
        val texto = bloque.text()
        when {
            bloque.esEncuesta() -> Unit
            bloque.selectFirst("h1")?.text() == texto -> {
                seccion = Seccion(emoji ?: falla("Sección sin emoji: $texto"), texto)
                emoji = null
            }
            emoji != null -> falla("Sección sin título: $emoji")
            texto.isNotEmpty() && texto.none(Char::isLetterOrDigit) -> emoji = texto
            else -> noticias += noticia(bloque, seccion)
        }
    }
    if (emoji != null) falla("Sección sin título: $emoji")
    if (noticias.isEmpty()) falla("Sin noticias")
    return Edicion(newsletter, fecha(bloques[inicio].text()), noticias)
}

private fun falla(motivo: String): Nothing = throw CorreoIlegible(motivo)

private fun fecha(linea: String) = try {
    LocalDate.parse(linea.takeLast(10))
} catch (_: DateTimeParseException) {
    falla("Fecha inválida: $linea")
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

/** TLDR marca así las encuestas a sus lectores. Con un título de noticia adentro ya no es solo una encuesta. */
private fun Element.esEncuesta() =
    closest("#reader-survey") != null && select("a").none { TituloConEtiqueta.matches(it.text()) }

private fun noticia(bloque: Element, seccion: Seccion?): NoticiaExtraida {
    val texto = bloque.text()
    // El resumen también puede traer links; con dos títulos, uno se perdería en el resumen del otro
    val link = bloque.select("a").singleOrNull { TituloConEtiqueta.matches(it.text()) }
    if (link == null || !texto.startsWith(link.text())) falla("Bloque sin un título reconocible: $texto")
    bloque.select("a").firstOrNull { it !== link && it.pareceTitulo(bloque) }?.let { falla("Otra noticia en el mismo bloque: ${it.text()}") }
    val (titulo, etiqueta) = TituloConEtiqueta.matchEntire(link.text())!!.destructured
    link.remove()
    val noticia = NoticiaExtraida(titulo, etiqueta, bloque.parrafos(), destino(link.attr("href")), seccion)
    if (noticia.resumen.isEmpty()) falla("Noticia sin resumen: $titulo")
    if (seccion == null && !noticia.esPatrocinio) falla("Noticia sin sección: $titulo")
    return noticia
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

/** El texto con un renglón por párrafo, y los puntos de las listas marcados con •. */
private fun Element.parrafos(): String {
    select("br, p, ul, ol, li").forEach {
        it.before(TextNode(CORTE + if (it.normalName() == "li") "• " else ""))
        it.after(TextNode(CORTE))
    }
    return text().split(CORTE).map(String::trim).filter(String::isNotEmpty).joinToString("\n")
}

/** Separador de párrafos de Unicode: jsoup lo respeta al juntar los espacios. */
private const val CORTE = "\u2029"

private const val RASTREO = "https://tracking.tldrnewsletter.com/CL0/"

/** El link de rastreo lleva dentro el destino, codificado y sin diagonales, así que no hace falta abrirlo. */
private fun destino(link: String): String {
    if (!link.startsWith(RASTREO)) falla("Link desconocido: $link")
    val codificado = link.removePrefix(RASTREO).substringBefore('/')
    val url = try {
        // URLDecoder cambia los + por espacios, y en un link pueden ser parte de la dirección
        URLDecoder.decode(codificado.replace("+", "%2B"), Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        falla("Link mal codificado: $link")
    }
    if (!DireccionWeb.containsMatchIn(url)) falla("El link no lleva a una página: $url")
    return sinUtm(url)
}

internal fun sinUtm(url: String): String {
    val base = url.substringBefore('#')
    val ancla = url.removePrefix(base)
    val parametros = base.substringAfter('?', "").split('&').filter { it.isNotEmpty() && !it.startsWith("utm_") }
    return base.substringBefore('?') + (if (parametros.isEmpty()) "" else parametros.joinToString("&", "?")) + ancla
}
