package com.btg47.tldr.inicio

import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InicioTest {
    @get:Rule
    val compose = createComposeRule()

    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private var vibraciones = 0

    private fun noticia(id: Int, de: Newsletter, titulo: String) =
        Noticia(id, de, "Quick Links", "2 min", titulo, "Resumen de $titulo")

    private val revision = Revision(
        listOf(ai, dev),
        listOf(noticia(1, ai, "Alfa"), noticia(2, ai, "Beta"), noticia(3, ai, "Gama"), noticia(4, dev, "Delta")),
    )

    @Before
    fun relojControlado() {
        compose.mainClock.autoAdvance = false
    }

    private fun muestra(de: Revision = revision) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides cuenta) { Inicio(de) }
        }
        pasan(500)
    }

    private fun pasan(ms: Long) {
        // Publica lo que cambió el último toque antes de mover el reloj
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
    }

    private fun abreAI() {
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(1500)
    }

    /** Toca la pantalla como un dedo: baja, se mueve por pasos y suelta. */
    private fun dedo(gesto: TouchInjectionScope.() -> Unit) = compose.onRoot().performTouchInput(gesto)

    private fun TouchInjectionScope.baja() = down(Offset(190.dp.toPx(), 420.dp.toPx()))

    private fun TouchInjectionScope.mueve(x: Int, y: Int = 0, pasos: Int = 6, cada: Long = 16) =
        repeat(pasos) { moveBy(Offset(x.dp.toPx() / pasos, y.dp.toPx() / pasos), cada) }

    private fun TouchInjectionScope.detente() = advanceEventTime(200)

    private fun izquierdaDe(titulo: String) = compose.onNodeWithText(titulo).getUnclippedBoundsInRoot().left

    private fun quedan(cuantas: Int, enFrente: String) {
        compose.onNodeWithText("$cuantas").assertIsDisplayed()
        // La de enfrente es la que responde al dedo
        val antes = izquierdaDe(enFrente)
        dedo { baja(); mueve(30) }
        pasan(32)
        assertTrue("$enFrente no sigue al dedo", izquierdaDe(enFrente) - antes > 20.dp)
        dedo { detente(); up() }
        pasan(1000)
    }

    @Test
    fun `empieza en la mesa con un mazo por newsletter y lo que le falta a cada uno`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 3 por ver").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
        compose.onAllNodesWithText("Alfa").assertCountEquals(0)
    }

    @Test
    fun `tocar un mazo abre su primera noticia`() {
        muestra()
        abreAI()
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `la tarjeta sigue al dedo uno a uno y regresa si no pasa el punto`() {
        muestra()
        abreAI()
        val reposo = izquierdaDe("Alfa")
        dedo { baja(); mueve(80) }
        pasan(32)
        // La tarjeta gira un poco al moverse, así que se compara con holgura
        assertEquals(80f, (izquierdaDe("Alfa") - reposo).value, 12f)
        dedo { detente(); up() }
        pasan(1500)
        assertEquals(reposo.value, izquierdaDe("Alfa").value, 1f)
        assertEquals(0, vibraciones)
    }

    @Test
    fun `deslizar a los lados decide y trae la siguiente`() {
        muestra()
        abreAI()
        dedo { baja(); mueve(170); detente(); up() }
        pasan(1000)
        quedan(2, enFrente = "Beta")
        dedo { baja(); mueve(-170); detente(); up() }
        pasan(1000)
        quedan(1, enFrente = "Gama")
    }

    @Test
    fun `hacia arriba es Después y no descuenta`() {
        muestra()
        abreAI()
        dedo { baja(); mueve(0, -200); detente(); up() }
        pasan(1000)
        quedan(3, enFrente = "Beta")
    }

    @Test
    fun `un impulso corto decide por inercia`() {
        muestra()
        abreAI()
        dedo { baja(); mueve(90, pasos = 5, cada = 8); up() }
        pasan(1000)
        quedan(2, enFrente = "Beta")
        assertEquals(1, vibraciones)
    }

    @Test
    fun `si el dedo se detiene antes de soltar no sale por inercia`() {
        muestra()
        abreAI()
        dedo { baja(); mueve(90, pasos = 5, cada = 8); detente(); up() }
        pasan(1000)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `vibra una vez al pasar el punto de confirmación`() {
        muestra()
        abreAI()
        dedo { baja(); mueve(100) }
        assertEquals(0, vibraciones)
        dedo { mueve(60) }
        assertEquals(1, vibraciones)
        dedo { up() }
        pasan(1000)
        assertEquals(1, vibraciones)
    }

    @Test
    fun `si Android cancela el gesto la tarjeta regresa y se puede volver a usar`() {
        muestra()
        abreAI()
        val reposo = izquierdaDe("Alfa")
        dedo { baja(); mueve(150); cancel() }
        pasan(1500)
        assertEquals(reposo.value, izquierdaDe("Alfa").value, 1f)
        dedo { baja(); mueve(170); detente(); up() }
        pasan(1000)
        quedan(2, enFrente = "Beta")
    }

    @Test
    fun `la tarjeta siguiente se puede usar mientras sale la anterior`() {
        muestra()
        abreAI()
        dedo { baja(); mueve(170); up() }
        pasan(48)
        dedo { baja(); mueve(170); up() }
        pasan(1000)
        quedan(1, enFrente = "Gama")
    }

    @Test
    fun `cada gesto tiene su botón`() {
        muestra()
        abreAI()
        compose.onNodeWithContentDescription("Guardar Alfa").performClick()
        pasan(1000)
        compose.onNodeWithContentDescription("Eliminar Beta").performClick()
        pasan(1000)
        compose.onNodeWithText("Después").performClick()
        pasan(1000)
        quedan(1, enFrente = "Gama")
    }

    private fun acabaAI() = repeat(3) {
        dedo { baja(); mueve(170); up() }
        pasan(if (it < 2) 1000 else 100)
    }

    @Test
    fun `al acabar un mazo el relevo abre el siguiente`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(400)
        // A medio relevo su nombre cruza la pantalla y la tarjeta todavía no llega
        compose.onNodeWithText("1 por ver").assertIsDisplayed()
        assertTrue(compose.onNodeWithText("Delta").getUnclippedBoundsInRoot().top > 832.dp)
        pasan(1500)
        compose.onAllNodesWithText("1 por ver").assertCountEquals(0)
        quedan(1, enFrente = "Delta")
    }

    @Test
    fun `un toque salta el relevo`() {
        muestra()
        abreAI()
        acabaAI()
        dedo { baja(); up() }
        pasan(500)
        compose.onNodeWithText("Delta").assertIsDisplayed()
        quedan(1, enFrente = "Delta")
    }

    @Test
    fun `deslizar durante el relevo solo lo salta y no decide una noticia que no se ve`() {
        muestra()
        abreAI()
        acabaAI()
        dedo { baja(); mueve(170); detente(); up() }
        pasan(1000)
        quedan(1, enFrente = "Delta")
    }

    @Test
    fun `Inicio regresa a la mesa con un solo toque durante el relevo`() {
        muestra()
        abreAI()
        acabaAI()
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onAllNodesWithText("Delta").assertCountEquals(0)
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `una tarjeta atrapada en vuelo sigue al dedo sin brincar`() {
        muestra()
        abreAI()
        acabaAI()
        // Se reparte desde abajo a los 0.78 s; aquí todavía va subiendo
        pasan(740)
        val arriba = { compose.onNodeWithText("Delta").getUnclippedBoundsInRoot().top.value }
        dedo { baja() }
        pasan(16)
        val atrapada = arriba()
        assertTrue("ya había llegado", atrapada > 450)
        dedo { mueve(0, -20, pasos = 2) }
        pasan(16)
        assertEquals(atrapada - 20, arriba(), 6f)
    }

    @Test
    fun `hacia arriba la tarjeta sigue al dedo uno a uno`() {
        muestra()
        abreAI()
        val arriba = { compose.onNodeWithText("Alfa").getUnclippedBoundsInRoot().top.value }
        val reposo = arriba()
        dedo { baja(); mueve(0, -80) }
        pasan(32)
        assertEquals(reposo - 80, arriba(), 2f)
    }

    @Test
    fun `al acabar el último mazo regresa a la mesa`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(2000)
        dedo { baja(); mueve(-170); detente(); up() }
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 3 por ver").assertIsDisplayed()
    }

    @Test
    fun `Inicio regresa a la mesa aunque el mazo todavía se esté abriendo`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(120)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onAllNodesWithText("Alfa").assertCountEquals(0)
        compose.onNodeWithContentDescription("Dev, 1 por ver").performClick()
        pasan(1500)
        quedan(1, enFrente = "Delta")
    }

    @Test
    fun `con las animaciones de Android desactivadas todo cambia al momento`() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f,
        )
        muestra()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(32)
        val reposo = izquierdaDe("Alfa")
        dedo { baja(); mueve(80); detente(); up() }
        pasan(100)
        assertEquals(reposo.value, izquierdaDe("Alfa").value, .5f)
        repeat(3) {
            dedo { baja(); mueve(170); detente(); up() }
            pasan(100)
        }
        assertEquals(reposo.value, izquierdaDe("Delta").value, .5f)
        compose.onAllNodesWithText("1 por ver").assertCountEquals(0)
    }
}
