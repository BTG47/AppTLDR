package com.btg47.tldr.inicio

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.btg47.tldr.articulos.carpetaDeImagenes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/** Las de la mano, las que van saliendo y alguna más: a tamaño de pantalla, cada una ocupa unos 3 MB. */
private val listas = LruCache<String, ImageBitmap>(8)

/** Las miniaturas de la Lista, de unos 0.6 MB: alcanzan para ir y venir unas tres pantallas. */
private val miniaturas = LruCache<String, ImageBitmap>(24)

private fun guardadas(mini: Boolean) = if (mini) miniaturas else listas

/** La imagen de una noticia, o null mientras carga o si no existe. [mini]: para una fila de la Lista. */
@Composable
internal fun imagenDeNoticia(nombre: String, mini: Boolean = false): ImageBitmap? {
    val contexto = LocalContext.current.applicationContext
    val imagen by produceState(guardadas(mini)[nombre], nombre) {
        if (value == null) value = withContext(Dispatchers.IO) { carga(contexto, nombre, mini) }
    }
    return imagen
}

/** La misma, sin esperar a Compose: para el widget. Fuera del hilo principal. */
internal fun miniatura(contexto: Context, nombre: String): ImageBitmap? = carga(contexto, nombre, mini = true)

private fun carga(contexto: Context, nombre: String, mini: Boolean): ImageBitmap? = guardadas(mini)[nombre] ?: try {
    // Las de las noticias de prueba vienen con la app
    val guardada = File(contexto.carpetaDeImagenes, nombre)
    fun abre() = if (guardada.exists()) guardada.inputStream() else contexto.assets.open(nombre)
    val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    abre().use { BitmapFactory.decodeStream(it, null, opciones) }
    // En el S24+ la tarjeta mide unos 1000 px de ancho, y la miniatura 400
    opciones.inSampleSize = Integer.highestOneBit((opciones.outWidth / if (mini) 400 else 1000).coerceAtLeast(1))
    opciones.inJustDecodeBounds = false
    abre().use { BitmapFactory.decodeStream(it, null, opciones) }
        ?.also { it.prepareToDraw() }?.asImageBitmap()?.also { guardadas(mini).put(nombre, it) }
} catch (_: IOException) {
    null
}

/** Grises con más contraste, multiplicados por el tinte del newsletter. */
internal fun dosTintas(tinte: Color): ColorFilter {
    // Del negro al blanco igual que el prototipo: contraste 1.15 recortado en los extremos y brillo .92
    val contraste = 1.075f
    val brillo = .92f
    val resta = -(contraste - 1) * 255 * brillo
    fun fila(canal: Float) = floatArrayOf(.2126f, .7152f, .0722f).map { it * contraste * brillo * canal } + 0f + resta * canal
    return ColorFilter.colorMatrix(
        ColorMatrix((fila(tinte.red) + fila(tinte.green) + fila(tinte.blue) + listOf(0f, 0f, 0f, 1f, 0f)).toFloatArray()),
    )
}
