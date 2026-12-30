package com.btg47.tldr.datos

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.revision.CorreoConError
import com.btg47.tldr.revision.DIAS_EN_ESPERA
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.revision.diasQueQuedan
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Una noticia En espera se guarda como Nueva: lo que la distingue es la fecha de su edición. */
enum class Estado { Nueva, Guardada, Eliminada }

@Entity(tableName = "noticia", primaryKeys = ["id"])
data class FilaNoticia(
    @Embedded val noticia: Noticia,
    val posicion: Int,
    /** De la edición, como 2026-12-23. */
    val fecha: String,
    /** De la sección. */
    val emoji: String,
    /** El internetMessageId del que salió. */
    val correo: String,
    val estado: Estado = Estado.Nueva,
    /** Cuándo cambió de estado, en milisegundos. */
    val cambio: Long? = null,
    /** Ya se siguió su link y se buscó su imagen: no hay nada que reintentar. */
    val completa: Boolean = false,
    /** Cuándo se guardó, en milisegundos. Sigue aquí si después se elimina, para que Deshacer la regrese a su lugar. */
    val guardada: Long? = null,
)

@Entity(tableName = "newsletter", primaryKeys = ["id"])
data class FilaNewsletter(@Embedded val newsletter: Newsletter, val posicion: Int, @ColumnInfo(defaultValue = "1") val encendido: Boolean = true)

/** Cuánto se intenta leer un correo con error, o se avisa de uno con dudas, contando el primer día. */
private const val DIAS_DE_REINTENTO = 3L

/** [Movido]: ya pasó a Elementos eliminados; si está en la bandeja es porque se regresó a mano. */
enum class EstadoCorreo {
    Extraido,
    Movido,
    ConError,

    /** Se extrajo, pero pudo faltar una noticia: se queda en la bandeja para revisarlo ahí. */
    ConDudas,
}

/** Un correo procesado, por su internetMessageId. */
@Entity(tableName = "correo", primaryKeys = ["id"])
data class FilaCorreo(
    val id: String,
    val estado: EstadoCorreo = EstadoCorreo.Extraido,
    /** El día en que falló por primera vez o se extrajo con dudas, como 2026-12-23. */
    val primerError: String? = null,
    /** El nombre del newsletter y el día en que llegó, de uno con error. Nulos si falló antes de la versión 6 y no se ha vuelto a ver. */
    val newsletter: String? = null,
    val recibido: String? = null,
) {
    /** En [dia] ya no se intenta leer ni se avisa. */
    fun seAbandono(dia: LocalDate) = primerError != null && dia >= LocalDate.parse(primerError).plusDays(DIAS_DE_REINTENTO)
}

private val Duracion = Regex("""(\d+) (minute|hour) read""")

@Dao
interface Consultas {
    @Query("SELECT * FROM newsletter ORDER BY posicion")
    fun newsletters(): List<FilaNewsletter>

    /** Con los patrocinios y las de newsletters apagados, igual que [enEspera]: [Revision] sabe cuáles se ven. */
    @Query("SELECT * FROM noticia WHERE estado = 'Nueva' AND fecha >= :hoy ORDER BY posicion")
    fun nuevas(hoy: String): List<FilaNoticia>

    @Query("SELECT * FROM noticia WHERE estado = 'Nueva' AND fecha < :hoy AND fecha >= :desde ORDER BY fecha, id")
    fun enEspera(hoy: String, desde: String): List<FilaNoticia>

    /** Con las de newsletters apagados. */
    @Query("SELECT * FROM noticia WHERE estado = 'Guardada' ORDER BY guardada DESC, id DESC")
    fun guardadas(): List<FilaNoticia>

    /** Los ids de los newsletters con alguna noticia de hoy. */
    @Query("SELECT DISTINCT newsletter_id FROM noticia WHERE fecha >= :hoy AND NOT patrocinio")
    fun llegaron(hoy: String): List<String>

    /** Eliminar una que se guardó antes no cuenta: no era parte de lo que había por revisar. */
    @Query("SELECT EXISTS(SELECT 1 FROM noticia WHERE estado != 'Nueva' AND IFNULL(guardada, cambio) >= :desde)")
    fun seDecidio(desde: Long): Boolean

    /** La última noticia se queda aunque haya caducado: de su id sale el de la siguiente, y no debe repetirse. */
    @Query("DELETE FROM noticia WHERE estado = 'Nueva' AND fecha < :desde AND id < (SELECT MAX(id) FROM noticia)")
    fun borraCaducadas(desde: String)

    @Query("SELECT * FROM correo WHERE id = :id")
    fun correo(id: String): FilaCorreo?

    @Query("UPDATE correo SET estado = 'Movido' WHERE id = :id")
    fun marcaMovido(id: String)

    /** Si ya había fallado, conserva el día de la primera vez. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun ponSiFalta(correo: FilaCorreo)

    @Query("UPDATE correo SET newsletter = :newsletter, recibido = :recibido WHERE id = :id")
    fun describe(id: String, newsletter: String, recibido: String)

    @Query("SELECT * FROM correo WHERE estado = 'ConError' AND newsletter IS NOT NULL AND recibido >= :desde ORDER BY recibido, newsletter")
    fun conError(desde: String): List<FilaCorreo>

    @Query("DELETE FROM correo WHERE estado = 'ConError' AND id NOT IN (:enBandeja)")
    fun olvidaErrores(enBandeja: List<String>)

    @Query("UPDATE newsletter SET encendido = :si WHERE id = :id")
    fun enciende(id: String, si: Boolean)

    @Query("UPDATE newsletter SET posicion = :posicion WHERE id = :id")
    fun coloca(id: String, posicion: Int)

    @Transaction
    fun ordena(ids: List<String>) = ids.forEachIndexed { i, id -> coloca(id, i + 1) }

    @Query("SELECT IFNULL(MAX(id), 0) FROM noticia")
    fun ultimoId(): Int

    @Query("SELECT IFNULL(MAX(posicion), 0) FROM noticia")
    fun ultimaPosicion(): Int

    /** Reemplaza al que tenía error. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun pon(correo: FilaCorreo)

    @Insert
    fun pon(newsletter: FilaNewsletter)

    @Insert
    fun pon(noticias: List<FilaNoticia>)

    /** El newsletter que se llama así. Si es nuevo, queda encendido y al final. */
    @Transaction
    fun conocido(nombre: String): Newsletter {
        val todos = newsletters()
        val id = nombre.lowercase()
        return todos.firstOrNull { it.newsletter.id == id }?.newsletter
            ?: Newsletter(id, nombre).also { pon(FilaNewsletter(it, (todos.lastOrNull()?.posicion ?: 0) + 1)) }
    }

    /** Todo o nada: si se interrumpe, el correo se vuelve a extraer completo. */
    @Transaction
    fun agrega(correo: String, edicion: Edicion, dia: LocalDate) {
        if (correo(correo).let { it != null && it.estado != EstadoCorreo.ConError }) return
        pon(if (edicion.dudas.isEmpty()) FilaCorreo(correo) else FilaCorreo(correo, EstadoCorreo.ConDudas, "$dia"))
        val newsletter = conocido(edicion.newsletter)
        val id = ultimoId() + 1
        val posicion = ultimaPosicion() + 1
        pon(
            edicion.noticias.mapIndexed { i, extraida ->
                val etiqueta = Duracion.replace(extraida.etiqueta) { "${it.groupValues[1]} ${if (it.groupValues[2] == "hour") "h" else "min"}" }
                val noticia = Noticia(id + i, newsletter, extraida.seccion?.titulo.orEmpty(), etiqueta, extraida.titulo, extraida.resumen, extraida.url, patrocinio = extraida.esPatrocinio)
                FilaNoticia(noticia, posicion + i, "${edicion.fecha}", extraida.seccion?.emoji.orEmpty(), correo)
            },
        )
    }

    @Query("UPDATE noticia SET estado = 'Guardada', cambio = :ahora, guardada = :ahora WHERE id = :id")
    fun guarda(id: Int, ahora: Long = System.currentTimeMillis())

    @Query("UPDATE noticia SET estado = 'Eliminada', cambio = :ahora WHERE id = :id")
    fun elimina(id: Int, ahora: Long = System.currentTimeMillis())

    /** Una Guardada que se eliminó vuelve a serlo; cualquier otra vuelve a ser Nueva. */
    @Query(
        """
        UPDATE noticia SET cambio = :ahora,
            estado = CASE WHEN estado = 'Eliminada' AND guardada IS NOT NULL THEN 'Guardada' ELSE 'Nueva' END,
            guardada = CASE WHEN estado = 'Eliminada' THEN guardada END
        WHERE id = :id
        """,
    )
    fun deshace(id: Int, ahora: Long = System.currentTimeMillis())

    @Query("UPDATE noticia SET posicion = (SELECT MAX(posicion) + 1 FROM noticia) WHERE id = :id")
    fun mandaAlFinal(id: Int)

    /** Los patrocinios ocultos no se preparan. */
    @Query("SELECT * FROM noticia WHERE NOT completa AND estado != 'Eliminada' AND (:conPatrocinios OR NOT patrocinio) AND fecha >= :desde ORDER BY posicion")
    fun incompletas(desde: String, conPatrocinios: Boolean): List<FilaNoticia>

    @Query("UPDATE noticia SET url = :url, imagen = :imagen, completa = :completa WHERE id = :id")
    fun completa(id: Int, url: String, imagen: String?, completa: Boolean)

    @Query("SELECT imagen FROM noticia WHERE imagen IS NOT NULL AND (estado != 'Eliminada' OR cambio > :desde)")
    fun imagenes(desde: Long): List<String>
}

/** Las noticias de la versión 2 son reales y se conservan. */
private val De2A3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE noticia ADD COLUMN completa INTEGER NOT NULL DEFAULT 0")
}

private val De3A4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE noticia ADD COLUMN guardada INTEGER")
        db.execSQL("UPDATE noticia SET guardada = cambio WHERE estado = 'Guardada'")
    }
}

/** Todos los correos de la versión 4 están extraídos y siguen en la bandeja. */
private val De4A5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE correo ADD COLUMN estado TEXT NOT NULL DEFAULT 'Extraido'")
        db.execSQL("ALTER TABLE correo ADD COLUMN primerError TEXT")
    }
}

private val De5A6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE newsletter ADD COLUMN encendido INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE correo ADD COLUMN newsletter TEXT")
        db.execSQL("ALTER TABLE correo ADD COLUMN recibido TEXT")
    }
}

@Database(entities = [FilaNoticia::class, FilaNewsletter::class, FilaCorreo::class], version = 6, exportSchema = false)
abstract class Base : RoomDatabase() {
    abstract fun consultas(): Consultas
}

/** Lo que se conserva al cerrar la app. Sin [archivo], vive solo en memoria. [conPatrocinios]: lo elegido en Config. */
class Almacen(context: Context, archivo: String?, private val conPatrocinios: () -> Boolean = { false }) {
    private val base = when (archivo) {
        null -> Room.inMemoryDatabaseBuilder(context, Base::class.java)
        // La versión 1 solo tuvo noticias de prueba
        else -> Room.databaseBuilder(context, Base::class.java, archivo).addMigrations(De2A3, De3A4, De4A5, De5A6).fallbackToDestructiveMigrationFrom(true, 1)
    }.build()
    private val consultas by lazy { base.consultas() }

    /** Avisa al empezar y cada vez que se escribe algo que puede cambiar lo que devuelve [lee]. */
    val cambios: Flow<*> get() = base.invalidationTracker.createFlow("noticia", "newsletter")

    /** Un solo hilo: Guardar y su Deshacer se escriben en ese orden, y se lee después de lo que falte por escribir. */
    private val enOrden = Executors.newSingleThreadExecutor()

    /**
     * Lo que hay por revisar en [dia] y lo elegido en Config, con todos los newsletters que han llegado. Si al cambiar de zona horaria
     * vuelve a ser ayer, las de una edición "de mañana" siguen siendo Nuevas.
     */
    suspend fun lee(dia: LocalDate): Revision = withContext(enOrden.asCoroutineDispatcher()) {
        val newsletters = consultas.newsletters()
        Revision(
            newsletters.map { it.newsletter },
            consultas.nuevas("$dia").map { it.noticia },
            consultas.enEspera("$dia", desde = "${dia.minusDays(DIAS_EN_ESPERA)}")
                .map { EnEspera(it.noticia, diasQueQuedan(LocalDate.parse(it.fecha), dia)) },
            consultas.llegaron("$dia").let { ids -> newsletters.map { it.newsletter }.filter { it.id in ids }.toSet() },
            consultas.seDecidio(desde = dia.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()),
            consultas.guardadas().map { it.noticia },
            newsletters.filter { !it.encendido }.map { it.newsletter }.toSet(),
            conPatrocinios(),
            // Reintentar uno más viejo no serviría: sus noticias ya caducaron
            consultas.conError(desde = "${dia.minusDays(DIAS_EN_ESPERA)}").map { fila ->
                val nombre = fila.newsletter.orEmpty()
                val newsletter = newsletters.firstOrNull { it.newsletter.id == nombre.lowercase() }?.newsletter ?: Newsletter(nombre.lowercase(), nombre)
                CorreoConError(fila.id, newsletter, LocalDate.parse(fila.recibido))
            },
        )
    }

    /** Aparte de [lee], para que nada se borre mientras todavía se ve en la pantalla. */
    fun borraCaducadas(dia: LocalDate) = enOrden.execute { consultas.borraCaducadas("${dia.minusDays(DIAS_EN_ESPERA)}") }

    /** Lo que se sabe de un correo por su internetMessageId, o nada si no se ha procesado. */
    fun correo(id: String): FilaCorreo? = enOrden.submit(Callable { consultas.correo(id) }).get()

    fun marcaMovido(correo: String) = enOrden.execute { consultas.marcaMovido(correo) }

    /** El correo no se entendió en [dia]. */
    fun marcaError(correo: String, newsletter: String, recibido: LocalDate, dia: LocalDate) = enOrden.execute {
        consultas.ponSiFalta(FilaCorreo(correo, EstadoCorreo.ConError, "$dia"))
        consultas.describe(correo, newsletter, "$recibido")
    }

    /** Los correos con error que ya no están en la bandeja se sacaron a mano: no hay nada que reintentar. */
    fun olvidaErrores(enBandeja: List<String>) = enOrden.execute { consultas.olvidaErrores(enBandeja) }

    fun estaApagado(newsletter: String): Boolean =
        enOrden.submit(Callable { consultas.newsletters().any { it.newsletter.id == newsletter.lowercase() && !it.encendido } }).get()

    fun enciende(newsletter: Newsletter, si: Boolean) = enOrden.execute { consultas.enciende(newsletter.id, si) }

    /** [newsletters]: todos, en su nuevo orden. */
    fun ordena(newsletters: List<Newsletter>) = enOrden.execute { consultas.ordena(newsletters.map { it.id }) }

    /** Los que se pueden ordenar desde la primera vez, antes de que llegue su primer correo. */
    fun conoce(nombres: List<String>) = enOrden.execute { nombres.forEach { consultas.conocido(it) } }

    /** Guarda las noticias de un correo que se leyó en [dia], una sola vez. Vuelve cuando ya están escritas. */
    fun agrega(correo: String, edicion: Edicion, dia: LocalDate = LocalDate.now()) {
        enOrden.submit { consultas.agrega(correo, edicion, dia) }.get()
    }

    fun decide(noticia: Noticia, decision: Decision) = enOrden.execute {
        when (decision) {
            Decision.Guardar -> consultas.guarda(noticia.id)
            Decision.Eliminar -> consultas.elimina(noticia.id)
            Decision.Despues -> consultas.mandaAlFinal(noticia.id)
        }
    }

    /** Conserva la posición que tenía en su mazo o en Guardado. */
    fun deshace(noticia: Noticia) = enOrden.execute { consultas.deshace(noticia.id) }

    /** Las que siguen sin link final o sin imagen, de las ediciones a partir de [desde]. */
    suspend fun incompletas(desde: LocalDate): List<Noticia> = withContext(enOrden.asCoroutineDispatcher()) {
        consultas.incompletas("$desde", conPatrocinios()).map { it.noticia }
    }

    /** [completa]: si no, se vuelve a intentar después. */
    suspend fun completa(noticia: Noticia, url: String, imagen: String?, completa: Boolean) = withContext(enOrden.asCoroutineDispatcher()) {
        consultas.completa(noticia.id, url, imagen, completa)
    }

    /** Los archivos de imagen que siguen en uso, con los de las Eliminadas después de [desde], en milisegundos. */
    suspend fun imagenes(desde: Long): Set<String> = withContext(enOrden.asCoroutineDispatcher()) { consultas.imagenes(desde).toSet() }

    fun cierra() {
        enOrden.shutdown()
        enOrden.awaitTermination(5, TimeUnit.SECONDS)
        base.close()
    }
}
