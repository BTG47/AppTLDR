package com.btg47.tldr.widget

import android.app.Application
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.App
import com.btg47.tldr.MainActivity
import com.btg47.tldr.R
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class WidgetTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val noticia = Noticia(7, Newsletter("ai", "AI"), "Quick Links", "2 min", "Una noticia", "Resumen", "https://example.com")

    private fun armado(contenido: Contenido): View = vista(app, contenido, null).apply(app, FrameLayout(app))

    /** Con qué se abre la app al tocarlo. */
    private fun toca(contenido: Contenido): Intent {
        armado(contenido).performClick()
        return shadowOf(app).nextStartedActivity.also { assertEquals(MainActivity::class.java.name, it.component?.className) }
    }

    @Test
    fun `el lector de pantalla dice lo que muestra`() {
        fun dice(contenido: Contenido) = armado(contenido).contentDescription
        assertEquals("Una noticia, AI. 47 por ver", dice(Contenido.Nueva(noticia, 47)))
        assertEquals("Una noticia, AI. Caduca en 1 día. 5 en espera", dice(Contenido.Esperando(EnEspera(noticia, 1), 5)))
        assertEquals("Terminaste por hoy", dice(Contenido.Terminado))
        assertEquals("Outlook se desconectó. Volver a conectar", dice(Contenido.Desconectado))
    }

    @Test
    fun `tocarlo abre la app en lo que muestra`() {
        assertEquals(7, toca(Contenido.Nueva(noticia, 1)).getIntExtra(NOTICIA, 0))
        assertEquals(8, toca(Contenido.Esperando(EnEspera(noticia.copy(id = 8), 1), 1)).getIntExtra(NOTICIA, 0))
    }

    @Test
    fun `sin nada por revisar solo abre la app`() {
        val termino = toca(Contenido.Terminado)
        assertEquals(listOf(false, false), listOf(termino.hasExtra(NOTICIA), termino.hasExtra(CONECTA)))
    }

    @Test
    fun `con la sesión caducada pide conectar`() {
        val conecta = toca(Contenido.Desconectado)
        assertEquals(listOf(false, true), listOf(conecta.hasExtra(NOTICIA), conecta.getBooleanExtra(CONECTA, false)))
    }

    @Test
    fun `Glance lo arma con lo que hay en la app`() {
        val almacen = (app as App).almacen
        val hoy = LocalDate.now()
        almacen.agrega("1", Edicion("AI", hoy, listOf(NoticiaExtraida("De hoy", "Website", "Resumen", "https://example.com", null))), hoy)
        val armado = runBlocking { Widget().compose(app, size = DpSize(372.dp, 186.dp)) }.apply(app, FrameLayout(app))
        val imagen = armado.findViewById<ImageView>(R.id.imagen_del_widget)
        assertEquals("De hoy, AI. 1 por ver", imagen.contentDescription)
        assertNotNull(imagen.drawable)
    }

    @Test
    fun `cambia con cada decisión, al deshacerla, con lo que llega y con lo que se elige en Config`() {
        val hoy = LocalDate.of(2026, 12, 28)
        val almacen = Almacen(app, archivo = null) { Ajustes().patrocinios }
        val alDia = AlDia(app) { contenido(almacen.lee(hoy), desconectado = false) }
        val alcance = MainScope()
        alcance.launch { alDia.sigue(almacen.cambios) }
        fun dira(que: String) {
            repeat(300) {
                shadowOf(Looper.getMainLooper()).idle()
                if (alDia.contenido.value.descripcion == que) return
                Thread.sleep(10)
            }
            assertEquals(que, alDia.contenido.value.descripcion)
        }
        fun llega(newsletter: String, vararg titulos: String) = almacen.agrega(
            newsletter, Edicion(newsletter, hoy, titulos.map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", null) }), hoy,
        )
        llega("AI", "Una", "Otra")
        dira("Una, AI. 2 por ver")
        val (una, otra) = runBlocking { almacen.lee(hoy) }.lista()
        almacen.decide(una, Decision.Guardar)
        dira("Otra, AI. 1 por ver")
        almacen.deshace(una)
        dira("Una, AI. 2 por ver")
        almacen.decide(una, Decision.Despues)
        dira("Otra, AI. 2 por ver")
        runBlocking { almacen.completa(otra, otra.url, "2.webp", completa = true) }
        repeat(300) {
            shadowOf(Looper.getMainLooper()).idle()
            if ((alDia.contenido.value as Contenido.Nueva).noticia.imagen == null) Thread.sleep(10)
        }
        assertEquals("2.webp", (alDia.contenido.value as Contenido.Nueva).noticia.imagen)
        llega("Dev", "De Dev")
        dira("Otra, AI. 3 por ver")
        almacen.enciende(otra.newsletter, false)
        dira("De Dev, Dev. 1 por ver")
        alcance.cancel()
        almacen.cierra()
    }
}
