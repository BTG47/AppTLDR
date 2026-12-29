package com.btg47.tldr.inicio

import android.app.Application
import android.provider.Settings
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.correo.Seccion
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Guardado: las Guardadas en filas, con los filtros de la Lista. Solo se pueden eliminar. */
@RunWith(AndroidJUnit4::class)
class GuardadoTest {
    @get:Rule
    val compose = createComposeRule()

    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private var vibraciones = 0
    private lateinit var regresar: OnBackPressedDispatcher
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun noticia(id: Int, de: Newsletter, titulo: String, seccion: String = "Quick Links", resumen: String = "Resumen de $titulo") =
        Noticia(id, de, seccion, "2 min", titulo, resumen, "https://example.com/$id")

    private val guardadas = listOf(noticia(11, dev, "Ruby"), noticia(12, ai, "Modelo"), noticia(13, ai, "Chips", "Deep Dives"))
    private val revision = Revision(listOf(ai, dev), listOf(noticia(1, ai, "Nueva")), guardadas = guardadas)

    @Before
    fun relojControlado() {
        compose.mainClock.autoAdvance = false
    }

    private fun muestra(de: Revision = revision, almacen: Almacen? = null) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            regresar = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CompositionLocalProvider(LocalHapticFeedback provides cuenta) { Inicio(de, almacen) }
        }
        pasan(500)
    }

    private fun pasan(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
    }

    private fun toca(texto: String) = compose.onNodeWithText(texto).performClick()

    private fun abreGuardado() {
        toca("Guardado")
        pasan(1000)
    }

    /** Los títulos que se ven, de arriba a abajo. */
    private fun titulos() = compose.onAllNodes(hasContentDescription(", 2 min", substring = true)).fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }.map { it.config[SemanticsProperties.ContentDescription].single().substringBefore(",") }

    private val todas = listOf("Ruby", "Modelo", "Chips")
    private val ruby = "Ruby, Dev. Quick Links, 2 min"
    private val modelo = "Modelo, AI. Quick Links, 2 min"
    private val chips = "Chips, AI. Deep Dives, 2 min"

    private fun enFila(descripcion: String, gesto: TouchInjectionScope.() -> Unit) =
        compose.onNodeWithContentDescription(descripcion).performTouchInput(gesto)

    private fun TouchInjectionScope.mueve(x: Int, y: Int = 0, pasos: Int = 6, cada: Long = 16) =
        repeat(pasos) { moveBy(Offset(x.dp.toPx() / pasos, y.dp.toPx() / pasos), cada) }

    private fun TouchInjectionScope.detente() = advanceEventTime(200)

    private fun desliza(descripcion: String, x: Int) = enFila(descripcion) { down(center); mueve(x); detente(); up() }

    private fun enTarjeta(gesto: TouchInjectionScope.() -> Unit) =
        compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 420.dp.toPx())); gesto() }

    private fun nadie(texto: String) = compose.onAllNodesWithText(texto).assertCountEquals(0)

    // --- Verlas ---

    @Test
    fun `Guardado muestra las Guardadas, la más reciente primero, y se regresa con Inicio o con Android`() {
        muestra()
        abreGuardado()
        assertEquals(todas, titulos())
        compose.onNodeWithText("guardadas").assertIsDisplayed()
        toca("Inicio")
        pasan(1000)
        compose.onNodeWithText("¿Por dónde empiezas?").assertIsDisplayed()
        // También a medio camino
        toca("Guardado")
        pasan(80)
        toca("Inicio")
        pasan(80)
        abreGuardado()
        assertEquals(todas, titulos())
        compose.runOnUiThread { regresar.onBackPressed() }
        pasan(1000)
        compose.onNodeWithText("¿Por dónde empiezas?").assertIsDisplayed()
    }

    @Test
    fun `lo que se guarda en un mazo queda hasta arriba, y desde ahí se puede deshacer`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        enTarjeta { mueve(170); detente(); up() }
        pasan(300)
        abreGuardado()
        assertEquals(listOf("Nueva") + todas, titulos())
        toca("Deshacer")
        pasan(1500)
        compose.onNodeWithContentDescription("Guardar Nueva").assertIsDisplayed()
        abreGuardado()
        assertEquals(todas, titulos())
    }

    @Test
    fun `se abre desde un mazo, En espera y la Lista`() {
        muestra(Revision(listOf(ai), listOf(noticia(1, ai, "Nueva")), listOf(EnEspera(noticia(2, ai, "Vieja"), 1)), guardadas = guardadas))
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(200)
        abreGuardado()
        assertEquals(todas, titulos())
        toca("Inicio")
        pasan(1000)
        compose.onNodeWithContentDescription("Ver como lista").performClick()
        pasan(1000)
        assertEquals(listOf("Nueva"), titulos())
        abreGuardado()
        assertEquals(todas, titulos())
        toca("Inicio")
        pasan(1000)
        toca("1 en espera")
        pasan(1000)
        abreGuardado()
        assertEquals(todas, titulos())
    }

    @Test
    fun `desde Terminaste por hoy, Inicio regresa ahí`() {
        muestra(Revision(listOf(ai), emptyList(), guardadas = guardadas))
        compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()
        abreGuardado()
        for (fila in listOf(ruby, modelo, chips)) desliza(fila, -150)
        pasan(1000)
        // Acabar las Guardadas no lleva a otra pantalla
        compose.onNodeWithText("Nada guardado").assertIsDisplayed()
        toca("Inicio")
        pasan(1000)
        compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()
    }

    @Test
    fun `sin guardadas lo dice y explica cómo guardar`() {
        muestra(Revision(listOf(ai, dev), listOf(noticia(1, ai, "Nueva"))))
        abreGuardado()
        compose.onNodeWithText("Nada guardado").assertIsDisplayed()
        compose.onNodeWithText("Desliza una noticia a la derecha y se queda aquí hasta que la borres.").assertIsDisplayed()
    }

    @Test
    fun `al guardar salta el ícono de Guardado, también si se guarda otra a medio salto, y al eliminar no`() {
        muestra(Revision(listOf(ai), (1..4).map { noticia(it, ai, "Noticia $it") }))
        fun icono() = compose.onNodeWithTag(ICONO_GUARDADO, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val quieto = icono()
        compose.onNodeWithContentDescription("AI, 4 por ver").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("Eliminar Noticia 1").performClick()
        pasan(170)
        assertEquals(quieto, icono())
        compose.onNodeWithContentDescription("Guardar Noticia 2").performClick()
        pasan(170)
        assertTrue("no subió", icono().center.y < quieto.center.y - 5)
        assertTrue("no creció", icono().height > quieto.height * 1.15f)
        // A medio regreso se guarda otra
        pasan(60)
        compose.onNodeWithContentDescription("Guardar Noticia 3").performClick()
        pasan(170)
        assertTrue("no volvió a subir", icono().center.y < quieto.center.y - 5)
        pasan(1000)
        assertEquals(quieto, icono())
    }

    // --- Filtros ---

    @Test
    fun `se filtra por newsletter y sección, aparte de la Lista, y el filtro sigue al volver`() {
        muestra()
        abreGuardado()
        toca("AI")
        pasan(100)
        toca("Deep Dives")
        pasan(600)
        assertEquals(listOf("Chips"), titulos())
        compose.onNodeWithText("guardada").assertIsDisplayed()
        toca("Inicio")
        pasan(1000)
        compose.onNodeWithContentDescription("Ver como lista").performClick()
        pasan(1000)
        assertEquals(listOf("Nueva"), titulos())
        nadie("Deep Dives")
        abreGuardado()
        assertEquals(listOf("Chips"), titulos())
        // Al acabar la sección se quita su filtro
        desliza(chips, -150)
        pasan(1000)
        assertEquals(listOf("Modelo"), titulos())
    }

    @Test
    fun `las de un newsletter apagado siguen visibles, y su filtro se va con la última`() {
        muestra(revision.copy(newsletters = listOf(ai)))
        abreGuardado()
        assertEquals(todas, titulos())
        toca("Dev")
        pasan(600)
        assertEquals(listOf("Ruby"), titulos())
        desliza(ruby, -150)
        pasan(1000)
        assertEquals(listOf("Modelo", "Chips"), titulos())
        nadie("Dev")
        toca("Deshacer")
        pasan(1000)
        assertEquals(todas, titulos())
    }

    // --- Eliminar ---

    @Test
    fun `hacia la izquierda elimina, y Deshacer la regresa a su lugar, también mientras sale o desde la mesa`() {
        muestra()
        abreGuardado()
        for (espera in listOf(50L, 1000L)) {
            desliza(modelo, -150)
            pasan(espera)
            compose.onNodeWithText("2").assertIsDisplayed()
            toca("Deshacer")
            pasan(1000)
            assertEquals(todas, titulos())
        }
        desliza(modelo, -150)
        toca("Inicio")
        pasan(1000)
        toca("Deshacer")
        pasan(1000)
        assertEquals(todas, titulos())
        assertEquals(3, vibraciones)
    }

    @Test
    fun `se deja de poder deshacer a los cinco segundos`() {
        muestra()
        abreGuardado()
        desliza(modelo, -150)
        pasan(4500)
        compose.onNodeWithText("Deshacer").assertIsDisplayed()
        pasan(1000)
        nadie("Deshacer")
        assertEquals(listOf("Ruby", "Chips"), titulos())
    }

    @Test
    fun `hacia la derecha se resiste y no hace nada, ni con impulso`() {
        muestra()
        abreGuardado()
        desliza(modelo, 170)
        pasan(100)
        // Atrapada de regreso, y cancelada a medio camino
        enFila(modelo) { down(center); mueve(170, cada = 4); up() }
        pasan(50)
        enFila(modelo) { down(center); mueve(-190); cancel() }
        pasan(1000)
        assertEquals(todas, titulos())
        nadie("Deshacer")
        assertEquals("solo vibró la que pasó el punto hacia la izquierda", 1, vibraciones)
    }

    @Test
    fun `sin gestos solo se ofrece Eliminar`() {
        muestra()
        abreGuardado()
        val acciones = compose.onNodeWithContentDescription(ruby).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Eliminar"), acciones.map { it.label })
        compose.runOnUiThread { acciones.single().action() }
        pasan(1000)
        assertEquals(listOf("Modelo", "Chips"), titulos())
    }

    // --- Una abierta ---

    @Test
    fun `al tocar una se expande con el artículo y Eliminar, sin Guardar ni Después`() {
        muestra(revision.copy(guardadas = listOf(noticia(11, dev, "Ruby", resumen = "Una frase que se repite mucho. ".repeat(60)))))
        abreGuardado()
        compose.onNodeWithContentDescription(ruby).performClick()
        pasan(1000)
        compose.onNodeWithText("Leer menos").assertExists()
        compose.onNodeWithText("Abrir artículo").assertIsDisplayed()
        nadie("Guardar →")
        nadie("Después")
        // Hacia la derecha no hace nada, ni con impulso, y a medio regreso se vuelve a tomar
        enTarjeta { mueve(180, cada = 4); up() }
        pasan(50)
        enTarjeta { mueve(180); cancel() }
        pasan(1000)
        compose.onNodeWithText("Abrir artículo").assertIsDisplayed()
        assertEquals(0, vibraciones)
        compose.onNodeWithContentDescription("Eliminar Ruby").performClick()
        pasan(1000)
        compose.onNodeWithText("Nada guardado").assertIsDisplayed()
        toca("Deshacer")
        pasan(1000)
        assertEquals(listOf("Ruby"), titulos())
    }

    @Test
    fun `la tarjeta se elimina hacia la izquierda, y se cierra hacia abajo, con Cerrar o con Guardado`() {
        muestra()
        abreGuardado()
        val cierres = listOf({ enTarjeta { mueve(0, 170); detente(); up() }; Unit }, { toca("Cerrar"); Unit }, { toca("Guardado"); Unit })
        for (cierra in cierres) {
            compose.onNodeWithContentDescription(modelo).performClick()
            pasan(400)
            cierra()
            pasan(1000)
            nadie("Abrir artículo")
            assertEquals(todas, titulos())
        }
        compose.onNodeWithContentDescription(modelo).performClick()
        pasan(1000)
        enTarjeta { mueve(-170); detente(); up() }
        pasan(1000)
        assertEquals(listOf("Ruby", "Chips"), titulos())
    }

    // --- Los listones ---

    @Test
    fun `mecer los listones no elimina la fila que pasa por debajo, y la lista se sigue recorriendo desde ahí`() {
        val muchas = (1..14).map { noticia(it, ai, "Noticia $it") }
        muestra(Revision(listOf(ai), emptyList(), guardadas = muchas))
        abreGuardado()
        val arriba = titulos().first()
        fun desdeLosListones(gesto: TouchInjectionScope.() -> Unit) =
            compose.onRoot().performTouchInput { down(Offset(300.dp.toPx(), height - 170.dp.toPx())); gesto() }
        desdeLosListones { mueve(-250); up() }
        pasan(100)
        desdeLosListones { mueve(-250); cancel() }
        pasan(1000)
        nadie("Deshacer")
        nadie("Abrir artículo")
        compose.onNodeWithText("14").assertIsDisplayed()
        desdeLosListones { mueve(0, -400); detente(); up() }
        pasan(500)
        assertTrue(titulos().first() != arriba)
    }

    @Test
    fun `Deshacer funciona aunque el dedo se mueva un poco al tocarlo`() {
        muestra()
        abreGuardado()
        desliza(modelo, -150)
        pasan(1000)
        compose.onNodeWithText("Deshacer").performTouchInput {
            down(Offset(centerX, 6.dp.toPx()))
            moveBy(Offset(12.dp.toPx(), 0f))
            up()
        }
        pasan(1000)
        assertEquals(todas, titulos())
    }

    @Test
    fun `deshacer con otra abierta la cierra, y la fila regresa por donde salió`() {
        muestra()
        abreGuardado()
        desliza(modelo, -150)
        pasan(1000)
        compose.onNodeWithContentDescription(chips).performClick()
        pasan(500)
        toca("Deshacer")
        pasan(48)
        // Todavía viene en camino: tocarla la atrapa en lugar de abrirla
        enFila(modelo) { down(center); mueve(-20); detente(); up() }
        pasan(1000)
        nadie("Abrir artículo")
        assertEquals(todas, titulos())
    }

    // --- Conservarlo ---

    @Test
    fun `lo que se elimina y se deshace en Guardado se conserva`() {
        val almacen = Almacen(app, archivo = null)
        val dia = LocalDate.of(2026, 12, 23)
        val seccion = Seccion("⚡", "Quick Links")
        almacen.agrega("a", Edicion("AI", dia, listOf("Una", "Otra").map { NoticiaExtraida(it, "2 minute read", "Resumen", "https://example.com", seccion) }))
        runBlocking { almacen.lee(dia) }.mazo(ai).forEach { almacen.decide(it, Decision.Guardar) }
        fun lee() = runBlocking { almacen.lee(dia.plusYears(1)) }
        muestra(lee(), almacen)
        abreGuardado()
        desliza("Una, AI. Quick Links, 2 min", -150)
        pasan(100)
        assertEquals(listOf("Otra"), lee().guardadas.map { it.titulo })
        toca("Deshacer")
        pasan(100)
        assertEquals(listOf("Otra", "Una"), lee().guardadas.map { it.titulo })
    }

    @Test
    fun `sin animaciones todo cambia al momento`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        muestra()
        val icono = { compose.onNodeWithTag(ICONO_GUARDADO, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot }
        val quieto = icono()
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(64)
        compose.onNodeWithContentDescription("Guardar Nueva").performClick()
        pasan(170)
        assertEquals("sin animaciones no salta", quieto, icono())
        toca("Deshacer")
        pasan(64)
        toca("Guardado")
        pasan(64)
        assertEquals(todas, titulos())
        toca("AI")
        pasan(64)
        compose.onNodeWithContentDescription(modelo).performClick()
        pasan(64)
        enTarjeta { mueve(-170); detente(); up() }
        pasan(64)
        assertEquals(listOf("Chips"), titulos())
        toca("Deshacer")
        pasan(64)
        assertEquals(listOf("Modelo", "Chips"), titulos())
        assertTrue(compose.onAllNodesWithContentDescription("Eliminar Modelo").fetchSemanticsNodes().isEmpty())
    }
}
