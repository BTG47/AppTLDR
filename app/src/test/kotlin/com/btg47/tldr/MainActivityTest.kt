package com.btg47.tldr

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.inicio.Paso
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<App>()

    private fun espera(descripcion: String) {
        repeat(200) {
            compose.mainClock.advanceTimeBy(32)
            compose.waitForIdle()
            if (compose.onAllNodesWithContentDescription(descripcion).fetchSemanticsNodes().isNotEmpty()) return
            Thread.sleep(5)
        }
        throw AssertionError("No apareció $descripcion")
    }

    @Test
    fun `Deshacer sigue si Android vuelve a crear la pantalla`() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        compose.mainClock.autoAdvance = false
        app.ajustes.pasos = Paso.entries.size
        val hoy = LocalDate.now()
        app.almacen.agrega("1", Edicion("AI", hoy, listOf("Una", "Otra").map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", null) }), hoy)
        ActivityScenario.launch(MainActivity::class.java).use { pantalla ->
            espera("AI, 2 por ver")
            compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
            espera("Eliminar Una")
            compose.mainClock.advanceTimeBy(1500)
            compose.onNodeWithContentDescription("Eliminar Una").performClick()
            espera("Eliminar Otra")
            pantalla.recreate()
            espera("AI, 1 por ver")
            compose.onNodeWithText("Deshacer").performClick()
            espera("Eliminar Una")
            compose.onNodeWithContentDescription("Eliminar Una").assertIsDisplayed()
        }
    }
}
