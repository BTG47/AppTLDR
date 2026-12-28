package com.btg47.tldr.articulos

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.DIAS_EN_ESPERA
import com.btg47.tldr.revision.Noticia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** El link final de una noticia y el archivo de su imagen en [carpetaDeImagenes], si tiene. */
data class Vista(val url: String, val imagen: String?)

/** No es la caché de Android: el sistema no la vacía mientras sus noticias sigan en la app. */
val Context.carpetaDeImagenes get() = File(filesDir, "imagenes")

private const val A_LA_VEZ = 6

/** Las Eliminadas conservan su imagen este tiempo, por si se deshace. */
private const val POR_SI_SE_DESHACE_MS = 60_000L
private const val CALIDAD = 85

/**
 * Busca el link final y la imagen de las noticias que ya están en el [Almacen], sin que nadie lo espere.
 * Se usa desde el hilo principal.
 */
class Preparador(
    private val almacen: Almacen,
    private val carpeta: File,
    private val articulos: Articulos,
    private val conserva: Long = POR_SI_SE_DESHACE_MS,
) {
    private val listas = mutableStateMapOf<Int, Vista>()

    /** Lo que se averiguó desde que se abrió la app, por id de noticia. Es estado de Compose. */
    val vistas: Map<Int, Vista> get() = listas

    private val turno = Mutex()
    private val red = Dispatchers.IO.limitedParallelism(A_LA_VEZ)

    /** Las que ya caducaron no se reintentan. Si ya hay una en marcha, esa también se encarga de lo que haya llegado después. */
    suspend fun prepara(hoy: LocalDate) {
        if (!turno.tryLock()) return
        try {
            limpia()
            val intentadas = mutableSetOf<Int>()
            do {
                val faltan = almacen.incompletas(hoy.minusDays(DIAS_EN_ESPERA)).filter { intentadas.add(it.id) }
                coroutineScope { enOrdenDeUso(faltan).forEach { launch { completa(it) } } }
            } while (faltan.isNotEmpty())
        } finally {
            turno.unlock()
        }
    }

    /** Primero la de enfrente de cada mazo, luego la segunda de cada uno. */
    private fun enOrdenDeUso(noticias: List<Noticia>) =
        noticias.groupBy { it.newsletter }.values.flatMap { it.withIndex() }.sortedBy { it.index }.map { it.value }

    private suspend fun completa(noticia: Noticia) {
        try {
            val vista = withContext(red) {
                val hallazgo = articulos.investiga(noticia.url)
                val archivo = hallazgo.imagen?.let { guarda(it, "${noticia.id}.webp") }
                almacen.completa(noticia, hallazgo.url, archivo, hallazgo.completa)
                Vista(hallazgo.url, archivo)
            }
            listas[noticia.id] = vista
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Una noticia sin imagen no detiene a las demás: se reintenta en la siguiente sincronización
            Log.w("Preparador", "No se pudo preparar una noticia", e)
        }
    }

    private fun guarda(imagen: Bitmap, nombre: String): String {
        carpeta.mkdirs()
        File(carpeta, nombre).outputStream().use { imagen.compress(Bitmap.CompressFormat.WEBP_LOSSY, CALIDAD, it) }
        return nombre
    }

    /** Borra las imágenes de las noticias que ya no están. */
    private suspend fun limpia() {
        val enUso = almacen.imagenes(desde = System.currentTimeMillis() - conserva)
        withContext(Dispatchers.IO) { carpeta.listFiles()?.filter { it.name !in enUso }?.forEach(File::delete) }
    }
}
