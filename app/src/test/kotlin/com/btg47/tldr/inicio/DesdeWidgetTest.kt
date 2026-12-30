package com.btg47.tldr.inicio

import android.app.Activity
import android.app.Application
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Buzon
import com.btg47.tldr.correo.Correo
import com.btg47.tldr.correo.Cuenta
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.correo.Seccion
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** Tocar el widget abre la app en la noticia que mostraba. */
@RunWith(AndroidJUnit4::class)
class DesdeWidgetTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val almacen = Almacen(app, archivo = null)
    private var dia = LocalDate.of(2026, 12, 23)
    private val preferencias = app.getSharedPreferences("inicio", 0)
    private var pedida by mutableStateOf<Int?>(null)

    @Before
    fun prepara() {
        compose.mainClock.autoAdvance = false
        llega("Dev", dia.minusDays(1), "Espera", "Espera más")
        llega("AI", dia, "Primera", "Segunda")
        llega("Dev", dia, "De Dev")
    }

    private fun llega(newsletter: String, fecha: LocalDate, vararg titulos: String) = almacen.agrega(
        "$newsletter $fecha ${titulos.first()}",
        Edicion(newsletter, fecha, titulos.map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")) }),
        dia,
    )

    private fun id(titulo: String) = runBlocking { almacen.lee(dia) }.let { it.lista() + it.enEspera.map { una -> una.noticia } }.first { it.titulo == titulo }.id

    private fun abre(ajustes: Ajustes = Ajustes().apply { pasos = Paso.entries.size }) {
        val buzon = object : Buzon {
            override fun correos(token: String, desde: Instant) = emptyList<Correo>()
            override fun html(token: String, correo: Correo) = ""
            override fun mueveAEliminados(token: String, correo: Correo) = Unit
        }
        val cuenta = object : Cuenta {
            override fun direccion() = "usuario@example.com"
            override fun token() = "token"
            override suspend fun conecta(pantalla: Activity) = true
        }
        val sincronizador = Sincronizador(almacen, buzon, cuenta, app.getSharedPreferences("prueba", 0), MainScope()) { dia }
        val revision = runBlocking { almacen.lee(dia) }
        compose.setContent { Inicio(revision, almacen, sincronizador, preferencias = preferencias, ajustes = ajustes, pedida = pedida, alAbrirPedida = { pedida = null }) }
        pasan(500)
    }

    private fun pasan(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
    }

    /** Se toca el widget y se espera a que la app atienda. */
    private fun pide(titulo: String, despues: Long = 2000) {
        val id = id(titulo)
        compose.runOnUiThread { pedida = id }
        atiende(despues)
    }

    private fun atiende(despues: Long = 2000) {
        repeat(200) {
            pasan(32)
            if (pedida == null) return pasan(despues)
            Thread.sleep(5)
        }
        throw AssertionError("No se abrió")
    }

    /** Hay una sola tarjeta al frente, con [titulo]. */
    private fun seVe(titulo: String) {
        compose.onNodeWithText(titulo).assertIsDisplayed()
        compose.onNodeWithContentDescription("Eliminar $titulo").assertIsDisplayed()
    }

    private fun toca(texto: String) {
        compose.onNodeWithText(texto).performClick()
        pasan(1500)
    }

    private fun tocaDibujo(descripcion: String) {
        compose.onNodeWithContentDescription(descripcion).performClick()
        pasan(1500)
    }

    @Test
    fun `con la app cerrada se abre en esa tarjeta, y después se usa igual`() {
        pedida = id("Primera")
        abre()
        atiende()
        seVe("Primera")
        tocaDibujo("Eliminar Primera")
        seVe("Segunda")
        toca("Inicio")
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `sin animaciones también se abre`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        pedida = id("Primera")
        abre()
        atiende()
        seVe("Primera")
    }

    @Test
    fun `desde cualquier pantalla, y de una a otra sin regresar a la mesa`() {
        abre()
        pide("Primera")
        // Ya está al frente
        pide("Primera")
        seVe("Primera")
        // De un mazo a la pila, y a otro mazo
        pide("Espera")
        seVe("Espera")
        compose.onNodeWithText("Caduca en 7 días").assertIsDisplayed()
        pide("Espera más")
        seVe("Espera más")
        pide("De Dev")
        seVe("De Dev")
        toca("Guardado")
        pide("Primera")
        seVe("Primera")
        toca("Inicio")
        tocaDibujo("Ver como lista")
        pide("Primera")
        seVe("Primera")
        toca("Inicio")
        // La mesa vuelve a ser la última vista usada
        assertEquals(false, preferencias.getBoolean("enLista", true))
        tocaDibujo("Config")
        pide("Espera")
        seVe("Espera")
        toca("Inicio")
        compose.onNodeWithContentDescription("AI, 2 por ver").assertIsDisplayed()
    }

    @Test
    fun `a medio regreso a la mesa o a medio abrir otro mazo`() {
        abre()
        pide("De Dev")
        compose.onNodeWithText("Inicio").performClick()
        pasan(100)
        pide("Primera")
        seVe("Primera")
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(100)
        pide("De Dev")
        seVe("De Dev")
    }

    @Test
    fun `mientras se abre se puede tocar otra vez, pedir otra o regresar`() {
        abre()
        pide("Espera", despues = 80)
        pide("Espera", despues = 80)
        pide("Primera", despues = 80)
        pide("Espera más", despues = 80)
        pide("De Dev")
        seVe("De Dev")
        pide("Espera", despues = 80)
        compose.onNodeWithText("Inicio").performClick()
        pasan(80)
        pide("De Dev", despues = 80)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
        compose.onNodeWithText("2 en espera").assertIsDisplayed()
    }

    @Test
    fun `con el dedo en una tarjeta se abre la otra, y soltarlo no decide nada`() {
        abre()
        pide("Primera")
        compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 420.dp.toPx())); repeat(5) { moveBy(Offset(30.dp.toPx(), 0f)) } }
        pide("De Dev", despues = 80)
        compose.onRoot().performTouchInput { advanceEventTime(200); up() }
        pasan(2000)
        seVe("De Dev")
        toca("Inicio")
        compose.onNodeWithContentDescription("AI, 2 por ver").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `una que llegó después de lo que se ve, o que cambió con el día, también se abre`() {
        abre()
        pide("Primera")
        llega("InfoSec", dia, "Recién llegada")
        pide("Recién llegada")
        seVe("Recién llegada")
        dia = dia.plusDays(1)
        pide("Primera")
        seVe("Primera")
        compose.onNodeWithText("Caduca en 7 días").assertIsDisplayed()
    }

    @Test
    fun `si ya se decidió, la app se queda como estaba`() {
        val primera = runBlocking { almacen.lee(dia) }.lista().first { it.titulo == "Primera" }
        abre()
        pide("Primera")
        tocaDibujo("Eliminar Primera")
        toca("Inicio")
        compose.runOnUiThread { pedida = primera.id }
        atiende()
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `la primera vez no se interrumpe`() {
        pedida = id("Primera")
        abre(Ajustes())
        atiende()
        assertEquals(0, compose.onAllNodesWithContentDescription("Eliminar Primera").fetchSemanticsNodes().size)
        assertEquals(0, compose.onAllNodesWithText("Primera").fetchSemanticsNodes().size)
    }
}
