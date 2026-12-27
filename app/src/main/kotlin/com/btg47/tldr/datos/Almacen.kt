package com.btg47.tldr.datos

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class Estado { Nueva, Guardada, Eliminada }

@Entity(tableName = "noticia", primaryKeys = ["id"])
data class FilaNoticia(@Embedded val noticia: Noticia, val posicion: Int, val estado: Estado = Estado.Nueva)

@Entity(tableName = "newsletter", primaryKeys = ["id"])
data class FilaNewsletter(@Embedded val newsletter: Newsletter, val posicion: Int)

@Dao
interface Consultas {
    @Query("SELECT * FROM newsletter ORDER BY posicion")
    fun newsletters(): List<FilaNewsletter>

    @Query("SELECT * FROM noticia WHERE estado = 'Nueva' ORDER BY posicion")
    fun nuevas(): List<FilaNoticia>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun pon(newsletters: List<FilaNewsletter>, noticias: List<FilaNoticia>)

    @Query("UPDATE noticia SET estado = :estado WHERE id = :id")
    fun cambia(id: Int, estado: Estado)

    @Query("UPDATE noticia SET posicion = (SELECT MAX(posicion) + 1 FROM noticia) WHERE id = :id")
    fun mandaAlFinal(id: Int)
}

@Database(entities = [FilaNoticia::class, FilaNewsletter::class], version = 1, exportSchema = false)
abstract class Base : RoomDatabase() {
    abstract fun consultas(): Consultas
}

/** Lo que se conserva al cerrar la app. Sin [archivo], vive solo en memoria. */
class Almacen(context: Context, archivo: String?) {
    private val base = when (archivo) {
        null -> Room.inMemoryDatabaseBuilder(context, Base::class.java)
        else -> Room.databaseBuilder(context, Base::class.java, archivo)
    }.build()
    private val consultas by lazy { base.consultas() }

    /** Un solo hilo: Guardar y su Deshacer se escriben en ese orden, y se lee después de lo que falte por escribir. */
    private val enOrden = Executors.newSingleThreadExecutor()

    /** Las Nuevas por revisar; si no queda ninguna, empieza con las de [siVacio]. */
    suspend fun lee(siVacio: Revision): Revision = withContext(enOrden.asCoroutineDispatcher()) {
        if (consultas.nuevas().isEmpty()) {
            consultas.pon(
                siVacio.newsletters.mapIndexed { i, newsletter -> FilaNewsletter(newsletter, i) },
                siVacio.newsletters.flatMap(siVacio::mazo).mapIndexed { i, noticia -> FilaNoticia(noticia, i) },
            )
        }
        Revision(consultas.newsletters().map { it.newsletter }, consultas.nuevas().map { it.noticia })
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
