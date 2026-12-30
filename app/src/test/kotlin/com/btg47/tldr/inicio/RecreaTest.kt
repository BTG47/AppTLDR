package com.btg47.tldr.inicio

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.BuzonDeOutlook
import com.btg47.tldr.correo.CuentaDeMicrosoft
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Almacen
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Android vuelve a crear la pantalla al cambiar el tamaño de letra o el modo oscuro. */
@RunWith(AndroidJUnit4::class)
class RecreaTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val almacen = Almacen(ApplicationProvider.getApplicationContext<Application>(), archivo = null)
    private var dia = LocalDate.of(2026, 12, 23)

    /** Solo dice qué día es: aquí nada sincroniza. */
    private val sincronizador by lazy {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Sincronizador(almacen, BuzonDeOutlook(), CuentaDeMicrosoft(app), app.getSharedPreferences("prueba", 0), MainScope()) { dia }
    }

    @Before
    fun prepara() {
        compose.mainClock.autoAdvance = false
        llega("AI", dia, "Una", "Otra")
        llega("Dev", dia.minusDays(1), "Espera")
    }

    @After
    fun cierra() = almacen.cierra()

    private fun llega(newsletter: String, fecha: LocalDate, vararg titulos: String) = almacen.agrega(
        "$newsletter $fecha",
        Edicion(newsletter, fecha, titulos.map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", null) }),
        dia,
    )

    private fun lee() = runBlocking { almacen.lee(dia) }

    /** Lo mismo que MainActivity: lee otra vez lo que hay y arma la pantalla. */
    private fun arma() {
        val revision = lee()
        compose.activityRule.scenario.onActivity {
            val retenido = ViewModelProvider(it)[Retenido::class.java]
            it.setContent { Inicio(revision, almacen, sincronizador, porDeshacer = retenido.porDeshacer) }
        }
        pasan(500)
    }

    private fun recrea() {
        compose.activityRule.scenario.recreate()
        arma()
    }

    private fun pasan(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }

    private fun toca(descripcion: String) {
        compose.onNodeWithContentDescription(descripcion).performClick()
        pasan(1000)
    }

    private fun deshace() {
        compose.onNodeWithText("Deshacer").performClick()
        pasan(1500)
    }

    private fun sinDeshacer() = compose.onAllNodesWithText("Deshacer").assertCountEquals(0)

    private fun alFrente(titulo: String) = compose.onNodeWithContentDescription("Eliminar $titulo").assertIsDisplayed()

    @Test
    fun `Deshacer sigue después de recrear la pantalla y regresa la tarjeta al frente`() {
        arma()
        toca("AI, 2 por ver")
        toca("Guardar Una")
        // Su imagen llega mientras tanto: ya no es igual a la que se decidió
        val una = lee().guardadas.single()
        runBlocking { almacen.completa(una, "https://example.com/final", "1.webp", completa = true) }
        recrea()
        deshace()
        alFrente("Una")
        compose.onNodeWithText("2").assertIsDisplayed()
        assertEquals(emptyList<Any>(), lee().guardadas)
        assertEquals(listOf("Una", "Otra"), lee().lista().map { it.titulo })
        // Tampoco se queda en Guardado
        compose.onNodeWithText("Guardado").performClick()
        pasan(1500)
        compose.onNodeWithText("Nada guardado").assertIsDisplayed()
    }

    @Test
    fun `solo dura lo que le quedaba, aunque se recree varias veces`() {
        arma()
        toca("AI, 2 por ver")
        toca("Eliminar Una")
        pasan(1500)
        recrea()
        pasan(500)
        recrea()
        compose.onNodeWithText("Deshacer").assertIsDisplayed()
        // Van unos 4 segundos
        pasan(1500)
        sinDeshacer()
        assertEquals(listOf("Otra"), lee().lista().map { it.titulo })
    }

    @Test
    fun `una En espera decidida como tarjeta también regresa`() {
        arma()
        compose.onNodeWithText("1 en espera").performClick()
        pasan(1200)
        toca("Espera, Dev. Caduca en 3 días")
        toca("Eliminar Espera")
        recrea()
        deshace()
        alFrente("Espera")
    }

    @Test
    fun `se puede recrear mientras la tarjeta sale y mientras regresa`() {
        arma()
        toca("AI, 2 por ver")
        compose.onNodeWithContentDescription("Eliminar Una").performClick()
        pasan(50)
        recrea()
        compose.onNodeWithText("Deshacer").performClick()
        pasan(50)
        recrea()
        sinDeshacer()
        toca("AI, 2 por ver")
        alFrente("Una")
    }

    @Test
    fun `si ya es otro día no se deshace, porque lo que era Nueva ya está En espera`() {
        arma()
        toca("AI, 2 por ver")
        toca("Eliminar Una")
        dia = dia.plusDays(1)
        recrea()
        sinDeshacer()
        compose.onNodeWithText("2 en espera").assertIsDisplayed()
    }

    @Test
    fun `si se cierra la app, la acción queda firme`() {
        arma()
        toca("AI, 2 por ver")
        toca("Eliminar Una")
        lateinit var retenido: Retenido
        compose.activityRule.scenario.onActivity { retenido = ViewModelProvider(it)[Retenido::class.java] }
        compose.activityRule.scenario.close()
        ActivityScenario.launch(ComponentActivity::class.java).use { otra ->
            otra.onActivity { assertEquals(null, ViewModelProvider(it)[Retenido::class.java].porDeshacer.value) }
        }
        assertEquals("Una", retenido.porDeshacer.value?.noticia?.titulo)
    }
}
