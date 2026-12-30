package com.btg47.tldr.avisos

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.MainActivity
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Decision
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class NotificadorTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val android = app.getSystemService(NotificationManager::class.java)
    private val ajustes = Ajustes()
    private val almacen = Almacen(app, archivo = null) { ajustes.patrocinios }
    private val lunes = LocalDate.of(2026, 12, 28)
    private var ahora = lunes.atTime(10, 0)

    /** Como si la app se acabara de abrir: solo recuerda lo que guardó. */
    private fun nuevo() = Notificador(app, almacen, ajustes, app.getSharedPreferences("avisos", 0)) { ahora }

    @Before
    fun conPermiso() = shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

    @After
    fun cierra() = almacen.cierra()

    private fun llega(newsletter: String, cuantas: Int, fecha: LocalDate = ahora.toLocalDate(), etiqueta: String = "Website") = almacen.agrega(
        "$newsletter $fecha $etiqueta",
        Edicion(newsletter, fecha, List(cuantas) { NoticiaExtraida("Noticia $it", etiqueta, "Resumen", "https://example.com/$it", null) }),
        fecha,
    )

    /** Lo que dice la notificación que salga en [momento], o null si no sale. */
    private fun sale(momento: LocalDateTime): String? {
        ahora = momento
        android.cancelAll()
        runBlocking { nuevo().revisaElDia() }
        return texto(Notificador.DIARIA)
    }

    private fun texto(id: Int) = shadowOf(android).getNotification(id)?.extras?.let { "${it.getString(Notification.EXTRA_TITLE)}: ${it.getString(Notification.EXTRA_TEXT)}" }

    @Test
    fun `sale a su hora, con cuántas hay de cada newsletter en el orden de la mesa, y una sola vez`() {
        llega("AI", 16)
        llega("Dev", 2)
        assertEquals(null, sale(lunes.atTime(9, 59)))
        assertEquals("18 noticias nuevas: 16 AI, 2 Dev", sale(lunes.atTime(10, 0)))
        llega("InfoSec", 15)
        assertEquals(null, sale(lunes.atTime(10, 30)))
        assertEquals(null, sale(lunes.atTime(23, 59)))
    }

    @Test
    fun `si a su hora no hay noticias sale con las primeras, y si no llegan no sale`() {
        llega("AI", 3, fecha = lunes.minusDays(1))
        assertEquals(null, sale(lunes.atTime(10, 0)))
        assertEquals(null, sale(lunes.atTime(23, 45)))
        val martes = lunes.plusDays(1)
        assertEquals(null, sale(martes.atTime(10, 0)))
        llega("Dev", 1)
        assertEquals("1 noticia nueva: 1 Dev", sale(martes.atTime(11, 30)))
        assertEquals(null, sale(martes.atTime(12, 0)))
    }

    @Test
    fun `cada día sale la suya`() {
        llega("AI", 1)
        assertEquals("1 noticia nueva: 1 AI", sale(lunes.atTime(10, 0)))
        assertEquals(null, sale(lunes.plusDays(1).atTime(10, 0)))
        llega("AI", 2)
        assertEquals("2 noticias nuevas: 2 AI", sale(lunes.plusDays(1).atTime(10, 5)))
    }

    @Test
    fun `si al viajar vuelve a ser ayer no sale otra vez`() {
        llega("AI", 1)
        assertEquals("1 noticia nueva: 1 AI", sale(lunes.atTime(10, 0)))
        llega("AI", 2, fecha = lunes.plusDays(1))
        assertEquals("2 noticias nuevas: 2 AI", sale(lunes.plusDays(1).atTime(10, 0)))
        assertEquals(null, sale(lunes.atTime(22, 0)))
    }

    @Test
    fun `respeta lo elegido en Config`() {
        llega("AI", 2)
        llega("Dev", 1)
        llega("AI", 1, etiqueta = "Sponsor")
        almacen.enciende(runBlocking { almacen.lee(lunes) }.todos.first { it.nombre == "Dev" }, false)
        ajustes.aviso = false
        assertEquals(null, sale(lunes.atTime(10, 0)))
        ajustes.aviso = true
        ajustes.hora = 11 * 60 + 15
        assertEquals(null, sale(lunes.atTime(11, 14)))
        assertEquals("2 noticias nuevas: 2 AI", sale(lunes.atTime(11, 15)))
    }

    @Test
    fun `lo que ya se revisó no se avisa`() {
        llega("AI", 2)
        runBlocking { almacen.lee(lunes) }.lista().forEach { almacen.decide(it, Decision.Eliminar) }
        assertEquals(null, sale(lunes.atTime(10, 0)))
        llega("Dev", 1)
        assertEquals("1 noticia nueva: 1 Dev", sale(lunes.atTime(10, 30)))
    }

    @Test
    fun `sin permiso de Android no cuenta como avisada`() {
        llega("AI", 1)
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(null, sale(lunes.atTime(10, 0)))
        conPermiso()
        assertEquals("1 noticia nueva: 1 AI", sale(lunes.atTime(10, 30)))
    }

    @Test
    fun `tocarla abre la app`() {
        llega("AI", 1)
        sale(lunes.atTime(10, 0))
        val abre = shadowOf(shadowOf(android).getNotification(Notificador.DIARIA).contentIntent).savedIntent
        assertEquals(MainActivity::class.java.name, abre.component?.className)
    }

    /** Si la de la sesión sale después de terminar con [aviso]. */
    private fun saleLaDeSesion(aviso: Aviso?): Boolean {
        android.cancelAll()
        nuevo().revisaLaSesion(aviso)
        return texto(Notificador.SESION) != null
    }

    @Test
    fun `la sesión caducada avisa una sola vez hasta que se vuelve a conectar`() {
        assertEquals(true, saleLaDeSesion(Aviso.Desconectado))
        assertEquals(false, saleLaDeSesion(Aviso.Desconectado))
        // No haber podido revisar no es haberse conectado
        for (falla in listOf(Aviso.SinInternet, Aviso.Falla, Aviso.NoConecto)) assertEquals(false, saleLaDeSesion(falla))
        assertEquals(false, saleLaDeSesion(Aviso.Desconectado))
        assertEquals(false, saleLaDeSesion(null))
        assertEquals(true, saleLaDeSesion(Aviso.Desconectado))
    }

    @Test
    fun `al volver a conectar se quita la notificación de la sesión`() {
        nuevo().revisaLaSesion(Aviso.Desconectado)
        nuevo().revisaLaSesion(null)
        assertEquals(null, texto(Notificador.SESION))
    }
}
