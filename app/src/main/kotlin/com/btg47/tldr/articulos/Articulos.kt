package com.btg47.tldr.articulos

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import com.btg47.tldr.correo.sinUtm
import org.jsoup.Jsoup
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLDecoder
import java.nio.ByteBuffer

/** Lo que contestó un sitio. [destino] es la dirección a la que redirige, si lo hace. */
class Respuesta(val codigo: Int, val destino: String? = null, val cuerpo: ByteArray = ByteArray(0))

/** Lo que se averiguó del artículo de una noticia. Si algo falló y puede salir bien después, no está [completa]. */
class Hallazgo(val url: String, val imagen: Bitmap?, val completa: Boolean)

private const val ESPERA_MS = 15_000
private const val ESPERA_TOTAL_MS = 30_000L
private const val MAXIMO_IMAGEN = 10_000_000

/** La imagen se anuncia al principio de la página: lo demás no hace falta. */
private const val MAXIMO_PAGINA = 1_000_000
private const val SALTOS = 10
private const val DEMASIADO_PRONTO = 425
private const val DEMASIADAS_PETICIONES = 429

/** Los sitios de los artículos: su link final y su imagen de vista previa, reducida a [ancho] pixeles. */
class Articulos(private val ancho: Int, private val pide: (String) -> Respuesta = ::pideALaWeb) {
    fun investiga(url: String): Hallazgo {
        var link = url
        return try {
            val imagen = sigue(url) { link = sinUtm(it) }?.let { (lugar, pagina) -> primeraQueBaje(vistasPrevias(lugar, pagina)) }
            Hallazgo(link, imagen, completa = true)
        } catch (_: IOException) {
            Hallazgo(link, null, completa = false)
        }
    }

    /** Si ninguna sirve y alguna falló por la red, lanza esa falla: vale la pena reintentar. */
    private fun primeraQueBaje(direcciones: List<String>): Bitmap? {
        var falla: IOException? = null
        for (direccion in direcciones) {
            try {
                sigue(direccion)?.let { reduce(it.second, ancho) }?.let { return it }
            } catch (e: IOException) {
                falla = e
            }
        }
        falla?.let { throw it }
        return null
    }

    /**
     * Dónde termina [url] y lo que hay ahí, o null si no se puede ver. [alAcortar] recibe a dónde lleva cada acortador;
     * los demás redireccionamientos no cambian el link, porque pueden ser la entrada a una cuenta.
     */
    private fun sigue(url: String, alAcortar: (String) -> Unit = {}): Pair<String, ByteArray>? {
        var lugar = url
        var acortado = true
        repeat(SALTOS) {
            val respuesta = pide(lugar)
            when (respuesta.codigo) {
                HttpURLConnection.HTTP_CLIENT_TIMEOUT, DEMASIADO_PRONTO, DEMASIADAS_PETICIONES, in 500..599 ->
                    throw IOException("Respondió ${respuesta.codigo}")
            }
            if (respuesta.destino == null) {
                if (respuesta.codigo == HttpURLConnection.HTTP_OK) return lugar to respuesta.cuerpo
                // Puede ser un acortador que no quiso contestar, y su link todavía no es el final
                if (acortado && pareceCodigo(lugar)) throw IOException("Respondió ${respuesta.codigo}")
                return null
            }
            val siguiente = direccion(lugar, respuesta.destino) ?: return null
            acortado = acortado && esAcortador(lugar, siguiente)
            if (acortado) alAcortar(siguiente)
            lugar = siguiente
        }
        return null
    }
}

/** La dirección es un sitio y una sola palabra, como https://fandf.co/3VE2iuy. */
private fun pareceCodigo(url: String) = URL(url).path.trim('/').let { it.isNotEmpty() && '/' !in it && '.' !in it }

/** Un acortador es un código corto que lleva a otro sitio. Si [destino] menciona el sitio de origen es para volver a él, como al iniciar sesión. */
private fun esAcortador(url: String, destino: String): Boolean {
    val sitio = URL(url).host.removePrefix("www.")
    val enPlano = try {
        URLDecoder.decode(destino, Charsets.UTF_8)
    } catch (_: IllegalArgumentException) {
        destino
    }
    return pareceCodigo(url) && !Regex("://(www\\.)?${Regex.escape(sitio)}([/:?#&]|$)").containsMatchIn(enPlano)
}

/** [link] puede ser relativo a [base]. Null si no lleva a una página. */
private fun direccion(base: String, link: String): String? = try {
    URL(URL(base), link).takeIf { it.protocol in setOf("http", "https") && it.host.isNotEmpty() }?.toString()
} catch (_: MalformedURLException) {
    null
}

private fun vistasPrevias(lugar: String, pagina: ByteArray): List<String> {
    val html = Jsoup.parse(pagina.decodeToString())
    return listOf("og:image", "twitter:image").mapNotNull { nombre ->
        html.select("meta[property=$nombre], meta[name=$nombre]").map { it.attr("content").trim() }.firstOrNull(String::isNotEmpty)
    }.mapNotNull { direccion(lugar, it) }
}

/** Null si no es una imagen que Android entienda. La tarjeta es más ancha que alta: de una muy alta solo se ve el centro. */
private fun reduce(bytes: ByteArray, ancho: Int): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decodificador, info, _ ->
        // Fuera de la memoria gráfica, para poder guardarla
        decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val w = info.size.width.coerceAtMost(ancho)
        val h = (info.size.height.toLong() * w / info.size.width).toInt().coerceAtLeast(1)
        decodificador.setTargetSize(w, h)
        if (h > w) decodificador.crop = Rect(0, (h - w) / 2, w, (h - w) / 2 + w)
    }
} catch (_: IOException) {
    null
}

private fun pideALaWeb(url: String): Respuesta {
    // Android no permite conexiones sin cifrar, y casi todos los sitios aceptan la cifrada
    val conexion = URL(if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url).openConnection() as HttpURLConnection
    try {
        conexion.connectTimeout = ESPERA_MS
        conexion.readTimeout = ESPERA_MS
        // Se siguen a mano: Android no pasa de un sitio sin cifrar a uno cifrado, y hay que ver cada paso
        conexion.instanceFollowRedirects = false
        // Muchos sitios rechazan la identificación que pone Android
        conexion.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) TLDR/0.1")
        val codigo = conexion.responseCode
        return when (codigo) {
            HttpURLConnection.HTTP_OK -> Respuesta(codigo, cuerpo = conexion.inputStream.lee(if ("html" in conexion.contentType.orEmpty()) MAXIMO_PAGINA else MAXIMO_IMAGEN))
            in 300..399 -> Respuesta(codigo, destino = conexion.getHeaderField("Location"))
            else -> Respuesta(codigo)
        }
    } finally {
        conexion.disconnect()
    }
}

/** Con un límite de tamaño y de tiempo: un sitio que manda de a poco no ocupa la conexión para siempre. */
private fun InputStream.lee(maximo: Int): ByteArray {
    val limite = System.nanoTime() + ESPERA_TOTAL_MS * 1_000_000
    val leido = ByteArrayOutputStream()
    val trozo = ByteArray(16 * 1024)
    while (leido.size() < maximo) {
        val cuantos = read(trozo)
        if (cuantos < 0) break
        leido.write(trozo, 0, cuantos)
        if (System.nanoTime() > limite) throw SocketTimeoutException("Tardó demasiado")
    }
    return leido.toByteArray()
}
