package com.btg47.tldr.datos

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.correo.Seccion
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AlmacenTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dev = Newsletter("dev", "Dev")
    private val ai = Newsletter("ai", "AI")
    private val hoy = LocalDate.of(2026, 12, 23)

    private var almacen = Almacen(app, "prueba.db")

    private fun extraida(titulo: String, etiqueta: String = "2 minute read") =
        NoticiaExtraida(titulo, etiqueta, "Resumen", "https://example.com", Seccion("⚡", "Quick Links"))

    private fun edicion(newsletter: String, vararg titulos: String, fecha: LocalDate = hoy) =
        Edicion(newsletter, fecha, titulos.map { extraida(it) })

    /** Tres noticias de Dev y una de AI. */
    private fun llena(): List<Noticia> {
        almacen.agrega("a", edicion("Dev", "1", "2", "3"))
        almacen.agrega("b", edicion("AI", "4"))
        return lee().let { it.mazo(dev) + it.mazo(ai) }
    }

    private fun lee(dia: LocalDate = hoy) = runBlocking { almacen.lee(dia) }

    /** Cierra la app y la vuelve a abrir. */
    private fun reabre(): Revision {
        almacen.cierra()
        almacen = Almacen(app, "prueba.db")
        return lee()
    }

    private fun Revision.titulos() = mazo(dev).map { it.titulo }

    @After
    fun borra() {
        almacen.cierra()
        app.deleteDatabase("prueba.db")
    }

    @Test
    fun `las noticias y el orden de la mesa se conservan al cerrar la app`() {
        llena()
        val antes = lee()
        assertEquals(listOf(dev, ai), antes.newsletters)
        assertEquals(listOf("1", "2", "3"), antes.titulos())
        assertEquals(antes, reabre())
    }

    @Test
    fun `lo decidido no vuelve a salir al abrir la app`() {
        val noticias = llena()
        almacen.decide(noticias[0], Decision.Guardar)
        almacen.decide(noticias[1], Decision.Eliminar)
        assertEquals(listOf("3"), reabre().titulos())
    }

    @Test
    fun `Después conserva su lugar al final`() {
        val noticias = llena()
        almacen.decide(noticias[0], Decision.Despues)
        almacen.decide(noticias[1], Decision.Despues)
        assertEquals(listOf("3", "1", "2"), reabre().titulos())
    }

    @Test
    fun `lo que se deshace vuelve al frente aunque las demás hayan cambiado de lugar`() {
        val noticias = llena()
        almacen.decide(noticias[0], Decision.Despues)
        almacen.decide(noticias[1], Decision.Guardar)
        almacen.deshace(noticias[1])
        assertEquals(listOf("2", "3", "1"), reabre().titulos())
    }

    @Test
    fun `un mazo terminado sigue en la mesa`() {
        val noticias = llena()
        almacen.decide(noticias[3], Decision.Guardar)
        assertEquals(listOf(dev, ai), reabre().newsletters)
    }

    @Test
    fun `un correo repetido no duplica sus noticias`() {
        llena()
        almacen.agrega("a", edicion("Dev", "1", "2", "3"))
        assertEquals(listOf("1", "2", "3"), lee().titulos())
        assertTrue(almacen.yaExtraido("a"))
        assertFalse(almacen.yaExtraido("c"))
    }

    @Test
    fun `las noticias de la versión anterior se conservan, y les falta su imagen`() {
        app.openOrCreateDatabase("prueba.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE `noticia` (`posicion` INTEGER NOT NULL, `fecha` TEXT NOT NULL, `patrocinio` INTEGER NOT NULL, `emoji` TEXT NOT NULL, `correo` TEXT NOT NULL, `estado` TEXT NOT NULL, `cambio` INTEGER, `id` INTEGER NOT NULL, `seccion` TEXT NOT NULL, `etiqueta` TEXT NOT NULL, `titulo` TEXT NOT NULL, `resumen` TEXT NOT NULL, `url` TEXT NOT NULL, `imagen` TEXT, `newsletter_id` TEXT NOT NULL, `newsletter_nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `newsletter` (`posicion` INTEGER NOT NULL, `id` TEXT NOT NULL, `nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `correo` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("INSERT INTO noticia VALUES (1, '$hoy', 0, '⚡', 'a', 'Nueva', NULL, 1, 'Quick Links', '2 min', 'Vieja', 'Resumen', 'https://example.com', NULL, 'dev', 'Dev')")
            db.execSQL("INSERT INTO newsletter VALUES (1, 'dev', 'Dev')")
            db.version = 2
        }
        assertEquals(listOf("Vieja"), lee().titulos())
        assertEquals(listOf("Vieja"), runBlocking { almacen.incompletas(hoy) }.map { it.titulo })
    }

    @Test
    fun `solo son Nuevas las de la edición de ese día`() {
        almacen.agrega("a", edicion("Dev", "Ayer", fecha = hoy.minusDays(1)))
        almacen.agrega("b", edicion("Dev", "Hoy"))
        assertEquals(listOf("Hoy"), lee().titulos())
        assertEquals(listOf("Ayer"), lee(hoy.minusDays(1)).titulos())
    }

    @Test
    fun `los patrocinios no se muestran y el tiempo de lectura se abrevia`() {
        val noticias = listOf("Sponsor", "5 minute read", "1 hour read", "GitHub Repo").map { extraida(it, etiqueta = it) }
        almacen.agrega("a", Edicion("Dev", hoy, noticias))
        assertEquals(listOf("5 min", "1 h", "GitHub Repo"), lee().mazo(dev).map { it.etiqueta })
    }

    @Test
    fun `un remitente que cambia mayúsculas sigue siendo el mismo newsletter`() {
        almacen.agrega("a", edicion("Dev", "1"))
        almacen.agrega("b", edicion("DEV", "2"))
        assertEquals(listOf(dev), lee().newsletters)
        assertEquals(listOf("1", "2"), lee().titulos())
    }
}
