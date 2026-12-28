package com.btg47.tldr.datos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class Estado { Nueva, Guardada, Eliminada }

@Entity(tableName = "noticia", primaryKeys = ["id"])
data class FilaNoticia(
    @Embedded val noticia: Noticia,
    val posicion: Int,
    /** De la edición, como 2026-12-23. */
    val fecha: String,
    val patrocinio: Boolean,
    /** De la sección. */
    val emoji: String,
    /** El internetMessageId del que salió. */
    val correo: String,
    val estado: Estado = Estado.Nueva,
    /** Cuándo cambió de estado, en milisegundos. */
    val cambio: Long? = null,
)

@Entity(tableName = "newsletter", primaryKeys = ["id"])
data class FilaNewsletter(@Embedded val newsletter: Newsletter, val posicion: Int)

/** Un correo ya extraído, por su internetMessageId. */
@Entity(tableName = "correo", primaryKeys = ["id"])
data class FilaCorreo(val id: String)

private val Duracion = Regex("""(\d+) (minute|hour) read""")

@Dao
interface Consultas {
    @Query("SELECT * FROM newsletter ORDER BY posicion")
    fun newsletters(): List<FilaNewsletter>

    // shortcut: los patrocinios se guardan pero no se muestran, hasta que Config (#15) deje encenderlos
    @Query("SELECT * FROM noticia WHERE estado = 'Nueva' AND fecha = :fecha AND NOT patrocinio ORDER BY posicion")
    fun nuevas(fecha: String): List<FilaNoticia>

    @Query("SELECT EXISTS(SELECT 1 FROM correo WHERE id = :id)")
    fun yaExtraido(id: String): Boolean

    @Query("SELECT IFNULL(MAX(id), 0) FROM noticia")
    fun ultimoId(): Int

    @Query("SELECT IFNULL(MAX(posicion), 0) FROM noticia")
    fun ultimaPosicion(): Int

    @Insert
    fun pon(correo: FilaCorreo)

    @Insert
    fun pon(newsletter: FilaNewsletter)

    @Insert
    fun pon(noticias: List<FilaNoticia>)

    /** Todo o nada: si se interrumpe, el correo se vuelve a extraer completo. */
    @Transaction
    fun agrega(correo: String, edicion: Edicion) {
        if (yaExtraido(correo)) return
        pon(FilaCorreo(correo))
        val conocidos = newsletters()
        val idNewsletter = edicion.newsletter.lowercase()
        val newsletter = conocidos.firstOrNull { it.newsletter.id == idNewsletter }?.newsletter
            ?: Newsletter(idNewsletter, edicion.newsletter).also { pon(FilaNewsletter(it, (conocidos.lastOrNull()?.posicion ?: 0) + 1)) }
        val id = ultimoId() + 1
        val posicion = ultimaPosicion() + 1
        pon(
            edicion.noticias.mapIndexed { i, extraida ->
                val etiqueta = Duracion.replace(extraida.etiqueta) { "${it.groupValues[1]} ${if (it.groupValues[2] == "hour") "h" else "min"}" }
                val noticia = Noticia(id + i, newsletter, extraida.seccion?.titulo.orEmpty(), etiqueta, extraida.titulo, extraida.resumen, extraida.url)
                FilaNoticia(noticia, posicion + i, "${edicion.fecha}", extraida.esPatrocinio, extraida.seccion?.emoji.orEmpty(), correo)
            },
        )
    }

    @Query("UPDATE noticia SET estado = :estado, cambio = :cambio WHERE id = :id")
    fun cambia(id: Int, estado: Estado, cambio: Long = System.currentTimeMillis())

    @Query("UPDATE noticia SET posicion = (SELECT MAX(posicion) + 1 FROM noticia) WHERE id = :id")
    fun mandaAlFinal(id: Int)
}

@Database(entities = [FilaNoticia::class, FilaNewsletter::class, FilaCorreo::class], version = 2, exportSchema = false)
abstract class Base : RoomDatabase() {
    abstract fun consultas(): Consultas
}

/** Lo que se conserva al cerrar la app. Sin [archivo], vive solo en memoria. */
class Almacen(context: Context, archivo: String?) {
    private val base = when (archivo) {
        null -> Room.inMemoryDatabaseBuilder(context, Base::class.java)
        // La versión 1 solo tuvo noticias de prueba
        else -> Room.databaseBuilder(context, Base::class.java, archivo).fallbackToDestructiveMigrationFrom(true, 1)
    }.build()
    private val consultas by lazy { base.consultas() }

    /** Un solo hilo: Guardar y su Deshacer se escriben en ese orden, y se lee después de lo que falte por escribir. */
    private val enOrden = Executors.newSingleThreadExecutor()

    /** Las Nuevas por revisar de [dia], con todos los newsletters que han llegado. */
    suspend fun lee(dia: LocalDate): Revision = withContext(enOrden.asCoroutineDispatcher()) {
        Revision(consultas.newsletters().map { it.newsletter }, consultas.nuevas("$dia").map { it.noticia })
    }

    fun yaExtraido(correo: String): Boolean = enOrden.submit(Callable { consultas.yaExtraido(correo) }).get()

    /** Guarda las noticias de un correo, una sola vez. Vuelve cuando ya están escritas. */
    fun agrega(correo: String, edicion: Edicion) {
        enOrden.submit { consultas.agrega(correo, edicion) }.get()
    }

    fun decide(noticia: Noticia, decision: Decision) = enOrden.execute {
        when (decision) {
            Decision.Guardar -> consultas.cambia(noticia.id, Estado.Guardada)
            Decision.Eliminar -> consultas.cambia(noticia.id, Estado.Eliminada)
            Decision.Despues -> consultas.mandaAlFinal(noticia.id)
        }
    }

    /** Conserva la posición que tenía, que era la primera de su mazo. */
    fun deshace(noticia: Noticia) = enOrden.execute { consultas.cambia(noticia.id, Estado.Nueva) }

    fun cierra() {
        enOrden.shutdown()
        enOrden.awaitTermination(5, TimeUnit.SECONDS)
        base.close()
    }
}
