package com.btg47.tldr.inicio

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val listas = ConcurrentHashMap<String, ImageBitmap>()

/** Imagen local de prueba, o null mientras carga o si no existe. Las reales llegan con #10. */
@Composable
internal fun imagenDePrueba(nombre: String): ImageBitmap? {
    val archivos = LocalContext.current.applicationContext.assets
    val imagen by produceState(listas[nombre], nombre) {
        if (value == null) value = withContext(Dispatchers.IO) { carga(archivos, nombre) }
    }
    return imagen
}

private fun carga(archivos: AssetManager, nombre: String): ImageBitmap? = listas[nombre] ?: try {
    val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    archivos.open(nombre).use { BitmapFactory.decodeStream(it, null, opciones) }
    // La tarjeta mide unos 1000 px de ancho en el S24+
    opciones.inSampleSize = Integer.highestOneBit((opciones.outWidth / 1000).coerceAtLeast(1))
    opciones.inJustDecodeBounds = false
    archivos.open(nombre).use { BitmapFactory.decodeStream(it, null, opciones) }
        ?.also { it.prepareToDraw() }?.asImageBitmap()?.also { listas[nombre] = it }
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
