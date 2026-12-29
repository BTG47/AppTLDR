package com.btg47.tldr.ui

import androidx.compose.ui.graphics.Color
import com.btg47.tldr.revision.Newsletter

enum class Atmosfera { Agua, Noche, Malla, Arcos, Meteoros, Caratula, Listones, Engranes }

/** Colores comunes a todos los mundos (guía visual, "Colores"). */
object Colores {
    val Fondo = Color.Black
    val Tarjeta = Color(0xFF15161C)
    val Texto = Color(0xFFF4F4F6)
    val Resumen = Color(0xFFDEDFE5)
    val Secundario = Color(0xFFB4B5BF)
    val Tinta = Color(0xFF0A0A0A)
    val Hoja = Color(0xFF3A3C46)
    val Icono = Color(0xFFD5D6DD)
    val Gris = Color(0xFF8C8E9A)
    val Tenue = Color(0xFF6A6D7B)
    val Navegacion = Color(0xFFD0D1DA)
}

/** Lo único que cambia entre newsletters: color y atmósfera. */
class Mundo(
    val nombre: String,
    val acento: Color,
    val sobreAcento: Color,
    val textoAcento: Color,
    val tinte: Color,
    val hondo: Color,
    val horizonteArriba: Color,
    val horizonteAbajo: Color,
    val luz: Color,
    val adorno: Color,
    val adornoHondo: Color,
    val atmosfera: Atmosfera,
    val cinta: Color = acento,
)

private val AI = Mundo(
    nombre = "AI",
    acento = Color(0xFF1F35FF), sobreAcento = Color.White, textoAcento = Color(0xFF6FCBF7),
    tinte = Color(0xFF4C6BFF), hondo = Color(0xFF0A1268),
    horizonteArriba = Color(0xFF1322A6), horizonteAbajo = Color(0xFF060A38), luz = Color(0xFF59C8FF),
    adorno = Color(0xFF1A33D6), adornoHondo = Color(0xFF2A62EE), atmosfera = Atmosfera.Agua,
)

private val Dev = Mundo(
    nombre = "Dev",
    acento = Color(0xFFFFD21F), sobreAcento = Colores.Tinta, textoAcento = Color(0xFFFFD21F),
    tinte = Color(0xFFE0B81A), hondo = Color(0xFF0B3A44),
    horizonteArriba = Color(0xFF0E4652), horizonteAbajo = Color(0xFF03141A), luz = Color(0xFFCFF5C4),
    adorno = Color(0xFFFFD21F), adornoHondo = Color(0xFFB8860B), atmosfera = Atmosfera.Noche,
)

private val InfoSec = Mundo(
    nombre = "InfoSec",
    acento = Color(0xFFE80626), sobreAcento = Color.White, textoAcento = Color(0xFFFF7083),
    tinte = Color(0xFFE8354B), hondo = Color(0xFF4A0410),
    horizonteArriba = Color(0xFF6E0314), horizonteAbajo = Color(0xFF1A0207), luz = Color(0xFFFF4A5E),
    adorno = Color(0xFFE80626), adornoHondo = Color(0xFF8E0A1D), atmosfera = Atmosfera.Malla,
)

private fun neutro(nombre: String, atmosfera: Atmosfera, adorno: Color = Color(0xFF565967)) = Mundo(
    nombre = nombre,
    acento = Color(0xFFF1F1F4), sobreAcento = Colores.Tinta, textoAcento = Color(0xFFF1F1F4),
    tinte = Color(0xFFA9ABB5), hondo = Color(0xFF2A2C34),
    horizonteArriba = Color(0xFF363842), horizonteAbajo = Color(0xFF0B0C0F), luz = Color(0xFFF1F1F4),
    adorno = adorno, adornoHondo = Color(0xFF565967), atmosfera = atmosfera,
    cinta = Color(0xFFE9E9ED),
)

val MundoMesa = neutro("TLDR", Atmosfera.Meteoros)
val MundoLista = neutro("Lista", Atmosfera.Arcos)
val MundoEnEspera = neutro("En espera", Atmosfera.Caratula, adorno = Colores.Gris)
val MundoGuardado = neutro("Guardado", Atmosfera.Listones)

val MundoConfig = Mundo(
    nombre = "Config",
    acento = Color(0xFFF1F1F4), sobreAcento = Colores.Tinta, textoAcento = Color(0xFFF1F1F4),
    tinte = Color(0xFFA9ABB5), hondo = Color(0xFF2A2C34),
    horizonteArriba = Color(0xFF2A2C34), horizonteAbajo = Color.Black, luz = Color.White,
    adorno = Color(0xFF33353E), adornoHondo = Color(0xFF08090B), atmosfera = Atmosfera.Engranes,
    cinta = Color.White,
)

/** Lo que dice la cinta al terminar por hoy, y un mazo terminado. */
const val LISTO = "Listo"

/** Un mazo sin noticias por ver: gris, en la mesa. */
val MundoTerminado = Mundo(
    nombre = LISTO,
    acento = Color(0xFF565967), sobreAcento = Color.White, textoAcento = Color(0xFFF1F1F4),
    tinte = Color(0xFFA9ABB5), hondo = Color(0xFF2A2C34),
    horizonteArriba = Color(0xFF22232A), horizonteAbajo = Color(0xFF0B0C0F), luz = Colores.Gris,
    adorno = Color(0xFF3A3C46), adornoHondo = Color(0xFF3A3C46), atmosfera = Atmosfera.Arcos,
)

private val neutros = mutableMapOf<String, Mundo>()

/** Un newsletter que la app no conoce usa el tema neutro. */
val Newsletter.mundo: Mundo
    get() = when (id) {
        "ai" -> AI
        "dev" -> Dev
        "infosec" -> InfoSec
        else -> neutros.getOrPut(nombre) { neutro(nombre, Atmosfera.Arcos) }
    }
