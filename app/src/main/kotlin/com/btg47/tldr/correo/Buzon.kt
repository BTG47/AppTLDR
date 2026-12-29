package com.btg47.tldr.correo

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.format.DateTimeParseException

/** Un correo de la bandeja, todavía sin leer su contenido. [id] es el que trae el mensaje; [idGraph], el de Outlook. */
data class Correo(val id: String, val idGraph: String, val remitente: String, val recibido: Instant)

/** Hay que volver a iniciar sesión. */
class SesionCaducada : Exception()

/** Outlook respondió algo que no se esperaba. Sin internet es cualquier otra [IOException]. */
class FallaOutlook(motivo: String, causa: Throwable? = null) : IOException(motivo, causa)

interface Buzon {
    /** Los correos de TLDR en la bandeja de entrada que llegaron a partir de [desde]. */
    fun correos(token: String, desde: Instant): List<Correo>

    fun html(token: String, correo: Correo): String

    /** Pasa el correo a Elementos eliminados, donde todavía se puede recuperar. */
    fun mueveAEliminados(token: String, correo: Correo)
}

private const val GRAPH = "https://graph.microsoft.com/v1.0/me/"
private const val REMITENTE = "dan@tldrnewsletter.com"
private const val ESPERA_MS = 15_000

/**
 * La bandeja en Microsoft Graph. [pide] recibe una dirección, el token y lo que se envía, y devuelve la respuesta.
 * Sin nada que enviar, solo lee.
 */
class BuzonDeOutlook(private val pide: (String, String, String?) -> String = ::pideAGraph) : Buzon {
    override fun correos(token: String, desde: Instant): List<Correo> = entiende {
        val filtro = "receivedDateTime ge $desde and from/emailAddress/address eq '$REMITENTE'"
        var pagina = GRAPH + "mailFolders/inbox/messages?\$select=id,internetMessageId,from,receivedDateTime&\$top=50&\$filter=" + codifica(filtro)
        val correos = mutableListOf<Correo>()
        while (pagina.isNotEmpty()) {
            // El token solo viaja a Graph
            if (!pagina.startsWith(GRAPH)) throw FallaOutlook("Página siguiente fuera de Graph")
            val respuesta = JSONObject(pide(pagina, token, null))
            val mensajes = respuesta.getJSONArray("value")
            for (i in 0 until mensajes.length()) {
                val mensaje = mensajes.getJSONObject(i)
                val nombre = mensaje.getJSONObject("from").getJSONObject("emailAddress").getString("name")
                val recibido = Instant.parse(mensaje.getString("receivedDateTime"))
                correos += Correo(mensaje.getString("internetMessageId"), mensaje.getString("id"), nombre, recibido)
            }
            pagina = respuesta.optString("@odata.nextLink")
        }
        correos
    }

    override fun html(token: String, correo: Correo): String = entiende {
        JSONObject(pide(GRAPH + "messages/${codifica(correo.idGraph)}?\$select=body", token, null)).getJSONObject("body").getString("content")
    }

    override fun mueveAEliminados(token: String, correo: Correo) {
        pide(GRAPH + "messages/${codifica(correo.idGraph)}/move", token, """{"destinationId":"deleteditems"}""")
    }

    private fun codifica(texto: String) = URLEncoder.encode(texto, Charsets.UTF_8).replace("+", "%20")

    private fun <T> entiende(lee: () -> T): T = try {
        lee()
    } catch (e: JSONException) {
        throw FallaOutlook("Respuesta ilegible", e)
    } catch (e: DateTimeParseException) {
        throw FallaOutlook("Fecha ilegible", e)
    }
}

private fun pideAGraph(url: String, token: String, cuerpo: String?): String {
    val conexion = URL(url).openConnection() as HttpURLConnection
    try {
        conexion.connectTimeout = ESPERA_MS
        conexion.readTimeout = ESPERA_MS
        conexion.instanceFollowRedirects = false
        conexion.setRequestProperty("Authorization", "Bearer $token")
        conexion.setRequestProperty("Prefer", "outlook.body-content-type=\"html\"")
        if (cuerpo != null) {
            // Enviar algo lo convierte en POST
            conexion.doOutput = true
            conexion.setRequestProperty("Content-Type", "application/json")
            conexion.outputStream.use { it.write(cuerpo.toByteArray()) }
        }
        return when (val codigo = conexion.responseCode) {
            HttpURLConnection.HTTP_OK, HttpURLConnection.HTTP_CREATED -> conexion.inputStream.bufferedReader().readText()
            HttpURLConnection.HTTP_UNAUTHORIZED -> throw SesionCaducada()
            else -> throw FallaOutlook("Graph respondió $codigo")
        }
    } finally {
        conexion.disconnect()
    }
}
