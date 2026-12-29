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
        assertEquals(EstadoCorreo.Extraido, almacen.correo("a")?.estado)
        assertEquals(null, almacen.correo("c"))
    }

    @Test
    fun `las noticias de la versión anterior se conservan, y les falta su imagen`() {
        app.openOrCreateDatabase("prueba.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE `noticia` (`posicion` INTEGER NOT NULL, `fecha` TEXT NOT NULL, `patrocinio` INTEGER NOT NULL, `emoji` TEXT NOT NULL, `correo` TEXT NOT NULL, `estado` TEXT NOT NULL, `cambio` INTEGER, `id` INTEGER NOT NULL, `seccion` TEXT NOT NULL, `etiqueta` TEXT NOT NULL, `titulo` TEXT NOT NULL, `resumen` TEXT NOT NULL, `url` TEXT NOT NULL, `imagen` TEXT, `newsletter_id` TEXT NOT NULL, `newsletter_nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `newsletter` (`posicion` INTEGER NOT NULL, `id` TEXT NOT NULL, `nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `correo` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("INSERT INTO noticia VALUES (1, '$hoy', 0, '⚡', 'a', 'Nueva', NULL, 1, 'Quick Links', '2 min', 'Vieja', 'Resumen', 'https://example.com', NULL, 'dev', 'Dev')")
            db.execSQL("INSERT INTO newsletter VALUES (1, 'dev', 'Dev')")
            db.execSQL("INSERT INTO correo VALUES ('a')")
            db.version = 2
        }
        assertEquals(listOf("Vieja"), lee().titulos())
        assertEquals(listOf("Vieja"), runBlocking { almacen.incompletas(hoy) }.map { it.titulo })
        // Su correo sigue en la bandeja: falta moverlo, no volver a extraerlo
        assertEquals(FilaCorreo("a", EstadoCorreo.Extraido), almacen.correo("a"))
    }

    private fun enEspera(dia: LocalDate) = lee(dia).enEspera.map { it.noticia.titulo to it.dias }

    @Test
    fun `al terminar su día una Nueva pasa a En espera, con siete días`() {
        almacen.agrega("a", edicion("Dev", "Hoy"))
        assertEquals(listOf("Hoy"), lee().titulos())
        assertEquals(emptyList<Any>(), enEspera(hoy))
        val manana = hoy.plusDays(1)
        assertEquals(emptyList<String>(), lee(manana).titulos())
        assertEquals(listOf("Hoy" to 7), enEspera(manana))
    }

    @Test
    fun `una edición de ayer procesada hoy entra directo a En espera`() {
        almacen.agrega("a", edicion("Dev", "Hoy"))
        almacen.agrega("b", edicion("Dev", "Ayer", fecha = hoy.minusDays(1)))
        assertEquals(listOf("Hoy"), lee().titulos())
        assertEquals(listOf("Ayer" to 7), enEspera(hoy))
    }

    @Test
    fun `el último día le queda uno y al siguiente ya no está`() {
        almacen.agrega("a", edicion("Dev", "Vieja"))
        assertEquals(listOf("Vieja" to 1), enEspera(hoy.plusDays(7)))
        assertEquals(emptyList<Any>(), enEspera(hoy.plusDays(8)))
    }

    @Test
    fun `las que caducan antes van primero aunque hayan llegado después`() {
        almacen.agrega("a", edicion("Dev", "Ayer 1", "Ayer 2", fecha = hoy.minusDays(1)))
        almacen.agrega("b", edicion("AI", "Vieja", fecha = hoy.minusDays(6)))
        assertEquals(listOf("Vieja" to 2, "Ayer 1" to 7, "Ayer 2" to 7), enEspera(hoy))
    }

    @Test
    fun `si al cambiar de zona horaria vuelve a ser ayer, las noticias siguen siendo Nuevas`() {
        almacen.agrega("a", edicion("Dev", "Hoy"))
        val alOeste = hoy.minusDays(1)
        assertEquals(listOf("Hoy"), lee(alOeste).titulos())
        // Al regresar al este ya es otro día, y al volver al oeste deja de estar En espera
        assertEquals(listOf("Hoy" to 7), enEspera(hoy.plusDays(1)))
        assertEquals(listOf("Hoy"), lee().titulos())
    }

    @Test
    fun `una En espera decidida sale de la pila, y al deshacer vuelve a su lugar`() {
        almacen.agrega("a", edicion("Dev", "1", "2", "3", fecha = hoy.minusDays(1)))
        val segunda = lee().enEspera[1].noticia
        almacen.decide(segunda, Decision.Guardar)
        assertEquals(listOf("1" to 7, "3" to 7), enEspera(hoy))
        almacen.deshace(segunda)
        assertEquals(listOf("1" to 7, "2" to 7, "3" to 7), enEspera(hoy))
    }

    @Test
    fun `las caducadas se borran, pero no las que se guardaron ni las que siguen En espera`() {
        almacen.agrega("a", edicion("Dev", "Caducada", "Guardada", fecha = hoy.minusDays(8)))
        almacen.agrega("b", edicion("Dev", "Último día", fecha = hoy.minusDays(7)))
        val (caducada, guardada) = lee(hoy.minusDays(8)).mazo(dev)
        listOf(caducada, guardada).forEach { runBlocking { almacen.completa(it, it.url, "${it.id}.webp", true) } }
        almacen.decide(guardada, Decision.Guardar)
        almacen.borraCaducadas(hoy)
        assertEquals(setOf("${guardada.id}.webp"), runBlocking { almacen.imagenes(0) })
        assertEquals(listOf("Último día" to 1), enEspera(hoy))
        // Su correo ya se procesó: no vuelve
        assertEquals(EstadoCorreo.Extraido, almacen.correo("a")?.estado)
    }

    @Test
    fun `borrar las caducadas no libera su id para otra noticia`() {
        almacen.agrega("a", edicion("Dev", "1", "2"))
        val usados = lee().mazo(dev).map { it.id }
        val despues = hoy.plusDays(30)
        almacen.borraCaducadas(despues)
        almacen.agrega("b", edicion("Dev", "Otra", fecha = despues))
        assertFalse(lee(despues).mazo(dev).single().id in usados)
        assertEquals(emptyList<Any>(), enEspera(despues))
    }

    @Test
    fun `se sabe si hoy llegó algo aunque ya se haya decidido todo`() {
        val noticias = llena()
        noticias.forEach { almacen.decide(it, Decision.Eliminar) }
        assertTrue(lee().llegaronHoy)
        assertFalse(lee(hoy.plusDays(1)).llegaronHoy)
    }

    @Test
    fun `el día sigue terminado al reabrir la app aunque solo se hayan decidido En espera`() {
        val deVerdad = LocalDate.now()
        almacen.agrega("a", edicion("Dev", "Ayer", fecha = deVerdad.minusDays(1)))
        almacen.decide(lee(deVerdad).enEspera.single().noticia, Decision.Guardar)
        reabre()
        assertTrue(lee(deVerdad).terminada)
        assertFalse(lee(deVerdad.plusDays(1)).terminada)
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

    private fun Revision.guardadas() = guardadas.map { it.titulo }

    @Test
    fun `las Guardadas se conservan sin caducar, la más reciente primero`() {
        val (uno, dos, tres) = llena()
        almacen.decide(dos, Decision.Guardar)
        espera()
        almacen.decide(uno, Decision.Guardar)
        almacen.decide(tres, Decision.Eliminar)
        assertEquals(listOf("1", "2"), reabre().guardadas())
        val enUnAno = hoy.plusYears(1)
        almacen.borraCaducadas(enUnAno)
        assertEquals(listOf("1", "2"), lee(enUnAno).guardadas())
    }

    @Test
    fun `deshacer una Guardada que se eliminó la regresa a su lugar`() {
        val (uno, dos, tres) = llena()
        for (noticia in listOf(uno, dos, tres)) {
            almacen.decide(noticia, Decision.Guardar)
            espera()
        }
        almacen.decide(dos, Decision.Eliminar)
        assertEquals(listOf("3", "1"), lee().guardadas())
        almacen.deshace(dos)
        assertEquals(listOf("3", "2", "1"), reabre().guardadas())
    }

    @Test
    fun `deshacer Guardar la regresa a su mazo, y eliminarla después no la vuelve Guardada`() {
        val uno = llena().first()
        almacen.decide(uno, Decision.Guardar)
        almacen.deshace(uno)
        assertEquals(emptyList<String>(), lee().guardadas())
        almacen.decide(uno, Decision.Eliminar)
        almacen.deshace(uno)
        assertEquals(emptyList<String>(), lee().guardadas())
        assertEquals(listOf("1", "2", "3"), lee().titulos())
    }

    /** Lo guardado se ordena por milisegundo. */
    private fun espera() {
        lee()
        Thread.sleep(2)
    }

    /** Una base de la versión 3, con lo que se decidió en 1970. */
    private fun versionAnterior() {
        app.openOrCreateDatabase("prueba.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE `noticia` (`posicion` INTEGER NOT NULL, `fecha` TEXT NOT NULL, `patrocinio` INTEGER NOT NULL, `emoji` TEXT NOT NULL, `correo` TEXT NOT NULL, `estado` TEXT NOT NULL, `cambio` INTEGER, `completa` INTEGER NOT NULL, `id` INTEGER NOT NULL, `seccion` TEXT NOT NULL, `etiqueta` TEXT NOT NULL, `titulo` TEXT NOT NULL, `resumen` TEXT NOT NULL, `url` TEXT NOT NULL, `imagen` TEXT, `newsletter_id` TEXT NOT NULL, `newsletter_nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `newsletter` (`posicion` INTEGER NOT NULL, `id` TEXT NOT NULL, `nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `correo` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
            for ((id, estado, cambio) in listOf(Triple(1, "Guardada", 200), Triple(2, "Guardada", 300), Triple(3, "Eliminada", 400), Triple(4, "Guardada", 100))) {
                db.execSQL("INSERT INTO noticia VALUES ($id, '2020-01-02', 0, '⚡', 'a', '$estado', $cambio, 1, $id, 'Quick Links', '2 min', '$id', 'Resumen', 'https://example.com', NULL, 'dev', 'Dev')")
            }
            db.execSQL("INSERT INTO newsletter VALUES (1, 'dev', 'Dev')")
            db.version = 3
        }
    }

    @Test
    fun `lo guardado con la versión anterior sigue en Guardado, en orden`() {
        versionAnterior()
        assertEquals(listOf("2", "1", "4"), lee().guardadas())
    }

    @Test
    fun `eliminar una Guardada de otro día no da este por terminado`() {
        versionAnterior()
        almacen.decide(lee().guardadas.first(), Decision.Eliminar)
        val leida = lee(LocalDate.now())
        assertEquals(listOf("1", "4"), leida.guardadas())
        assertFalse(leida.terminada)
    }

    // --- Config ---

    @Test
    fun `el orden y lo apagado se conservan, y un newsletter nuevo llega encendido y al final`() {
        llena()
        almacen.ordena(listOf(ai, dev))
        almacen.enciende(dev, false)
        almacen.agrega("c", edicion("Design", "5"))
        val leida = reabre()
        assertEquals(listOf("AI", "Dev", "Design"), leida.todos.map { it.nombre })
        assertEquals(listOf("AI", "Design"), leida.newsletters.map { it.nombre })
        assertTrue(almacen.estaApagado("DEV"))
        assertFalse(almacen.estaApagado("AI"))
    }

    @Test
    fun `las En espera de un newsletter apagado siguen caducando`() {
        almacen.agrega("a", edicion("Dev", "Vieja"))
        almacen.agrega("b", edicion("AI", "Nueva", fecha = hoy.plusDays(8)))
        almacen.enciende(dev, false)
        assertEquals(emptyList<Any>(), enEspera(hoy.plusDays(7)))
        almacen.borraCaducadas(hoy.plusDays(8))
        almacen.enciende(dev, true)
        assertEquals(emptyList<Any>(), enEspera(hoy.plusDays(7)))
    }

    @Test
    fun `con los patrocinios encendidos se muestran marcados, y también se preparan`() {
        almacen.cierra()
        var visibles = false
        almacen = Almacen(app, "prueba.db") { visibles }
        almacen.agrega("a", Edicion("Dev", hoy, listOf(extraida("Anuncio", etiqueta = "Sponsor"), extraida("1"))))
        assertEquals(listOf("1"), lee().titulos())
        assertEquals(1, runBlocking { almacen.incompletas(hoy) }.size)
        visibles = true
        assertEquals(listOf("Anuncio" to true, "1" to false), lee().mazo(dev).map { it.titulo to it.patrocinio })
        assertEquals(2, runBlocking { almacen.incompletas(hoy) }.size)
    }

    @Test
    fun `los newsletters que ya se conocen se pueden ordenar antes de que lleguen, sin repetirse`() {
        almacen.agrega("a", edicion("Dev", "1"))
        almacen.conoce(listOf("AI", "Dev", "InfoSec"))
        assertEquals(listOf("Dev", "AI", "InfoSec"), lee().todos.map { it.nombre })
    }

    @Test
    fun `una base de la versión 5 se conserva, con sus newsletters encendidos`() {
        app.openOrCreateDatabase("prueba.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE `noticia` (`posicion` INTEGER NOT NULL, `fecha` TEXT NOT NULL, `patrocinio` INTEGER NOT NULL, `emoji` TEXT NOT NULL, `correo` TEXT NOT NULL, `estado` TEXT NOT NULL, `cambio` INTEGER, `completa` INTEGER NOT NULL, `guardada` INTEGER, `id` INTEGER NOT NULL, `seccion` TEXT NOT NULL, `etiqueta` TEXT NOT NULL, `titulo` TEXT NOT NULL, `resumen` TEXT NOT NULL, `url` TEXT NOT NULL, `imagen` TEXT, `newsletter_id` TEXT NOT NULL, `newsletter_nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `newsletter` (`posicion` INTEGER NOT NULL, `id` TEXT NOT NULL, `nombre` TEXT NOT NULL, PRIMARY KEY(`id`))")
            db.execSQL("CREATE TABLE `correo` (`id` TEXT NOT NULL, `estado` TEXT NOT NULL, `primerError` TEXT, PRIMARY KEY(`id`))")
            db.execSQL("INSERT INTO noticia VALUES (1, '$hoy', 0, '⚡', 'a', 'Nueva', NULL, 0, NULL, 1, 'Quick Links', '2 min', 'Vieja', 'Resumen', 'https://example.com', NULL, 'dev', 'Dev')")
            db.execSQL("INSERT INTO newsletter VALUES (1, 'dev', 'Dev')")
            db.execSQL("INSERT INTO correo VALUES ('b', 'ConError', '$hoy')")
            db.version = 5
        }
        assertEquals(listOf("Vieja"), lee().titulos())
        // Sin newsletter ni fecha no hay qué mostrar en Config; sigue contando sus 3 días
        assertEquals(emptyList<Any>(), lee().conError)
        assertEquals("$hoy", almacen.correo("b")?.primerError)
    }
}
