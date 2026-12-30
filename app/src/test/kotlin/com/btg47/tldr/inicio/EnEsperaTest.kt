package com.btg47.tldr.inicio

import android.app.Activity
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
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Buzon
import com.btg47.tldr.correo.Correo
import com.btg47.tldr.correo.Cuenta
import com.btg47.tldr.correo.Edicion
import com.btg47.tldr.correo.NoticiaExtraida
import com.btg47.tldr.correo.Seccion
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate

/** La pila de En espera, "Terminaste por hoy" y el cambio de día. */
@RunWith(AndroidJUnit4::class)
class EnEsperaTest {
    @get:Rule
    val compose = createComposeRule()

    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private var vibraciones = 0
    private lateinit var regresar: OnBackPressedDispatcher
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    private fun noticia(id: Int, de: Newsletter, titulo: String) =
        Noticia(id, de, "Quick Links", "2 min", titulo, "Resumen de $titulo", "https://example.com/$id")

    private val revision = Revision(
        listOf(ai, dev),
        listOf(noticia(9, ai, "Nueva")),
        listOf(EnEspera(noticia(1, dev, "Urge"), 1), EnEspera(noticia(2, ai, "Pronto"), 3), EnEspera(noticia(3, dev, "Calma"), 6)),
    )

    @Before
    fun relojControlado() {
        compose.mainClock.autoAdvance = false
    }

    /** La pantalla en la que vive la app: se puede ocultar y volver a mostrar. */
    private val pantalla = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private fun muestra(de: Revision = revision, almacen: Almacen? = null, sincronizador: Sincronizador? = null) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            regresar = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CompositionLocalProvider(LocalHapticFeedback provides cuenta, LocalLifecycleOwner provides pantalla) {
                Inicio(de, almacen = almacen, sincronizador = sincronizador)
            }
        }
        pasan(500)
    }

    private fun sinAnimaciones() = Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

    private fun pasan(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
    }

    private fun esperaA(que: () -> Boolean) {
        repeat(200) {
            pasan(32)
            if (que()) return
            Thread.sleep(5)
        }
        throw AssertionError("No pasó lo que se esperaba")
    }

    private fun toca(texto: String) = compose.onNodeWithText(texto).performClick()

    private fun hay(descripcion: String) = compose.onAllNodesWithContentDescription(descripcion).fetchSemanticsNodes().isNotEmpty()

    private val urge = "Urge, Dev. Caduca en 1 día"
    private val pronto = "Pronto, AI. Caduca en 3 días"
    private val calma = "Calma, Dev. Caduca en 6 días"

    private fun abrePila(cuantas: Int = 3) {
        toca("$cuantas en espera")
        pasan(1200)
    }

    private fun abreUrge() {
        abrePila()
        compose.onNodeWithContentDescription(urge).performClick()
        pasan(1000)
    }

    private fun arribaDe(descripcion: String) = compose.onNodeWithContentDescription(descripcion).getUnclippedBoundsInRoot().top

    private fun enFila(descripcion: String, gesto: TouchInjectionScope.() -> Unit) =
        compose.onNodeWithContentDescription(descripcion).performTouchInput(gesto)

    private fun TouchInjectionScope.mueve(x: Int, y: Int = 0, pasos: Int = 6, cada: Long = 16) =
        repeat(pasos) { moveBy(Offset(x.dp.toPx() / pasos, y.dp.toPx() / pasos), cada) }

    private fun TouchInjectionScope.detente() = advanceEventTime(200)

    private fun desliza(descripcion: String, x: Int) = enFila(descripcion) { down(center); mueve(x); detente(); up() }

    private fun enTarjeta(gesto: TouchInjectionScope.() -> Unit) =
        compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 420.dp.toPx())); gesto() }

    private fun terminoElDia() = compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()

    // --- La pila ---

    @Test
    fun `la mesa dice cuántas hay y cuántas urgen, y al tocar se abre la pila en orden`() {
        muestra()
        compose.onNodeWithText("1 caduca en 1 día").assertIsDisplayed()
        abrePila()
        assertTrue(arribaDe(urge) < arribaDe(pronto) && arribaDe(pronto) < arribaDe(calma))
        compose.onNodeWithText("en espera").assertIsDisplayed()
        // La mesa ya no se puede usar por debajo
        compose.onAllNodesWithContentDescription("AI, 1 por ver").assertCountEquals(0)
    }

    @Test
    fun `sin nada en espera la mesa no ofrece la pila`() {
        muestra(revision.copy(esperando = emptyList()))
        compose.onAllNodesWithText("0 en espera").assertCountEquals(0)
    }

    @Test
    fun `deslizar una fila a los lados la decide y no abre su tarjeta`() {
        muestra()
        abrePila()
        desliza(urge, 150)
        // Se descuenta al momento, aunque la fila todavía vaya saliendo
        pasan(32)
        compose.onNodeWithText("2").assertIsDisplayed()
        pasan(1000)
        assertTrue(!hay(urge) && hay(pronto) && hay(calma))
        desliza(calma, -150)
        pasan(1000)
        assertTrue(hay(pronto) && !hay(calma))
        assertEquals(2, vibraciones)
        compose.onAllNodesWithText("Abrir artículo").assertCountEquals(0)
    }

    @Test
    fun `una fila que no pasa el punto, o cuyo gesto se cancela, regresa y se puede volver a usar`() {
        muestra()
        abrePila()
        desliza(urge, 70)
        pasan(100)
        // A medio regreso se vuelve a tomar
        enFila(urge) { down(center); mueve(150); cancel() }
        pasan(1000)
        compose.onNodeWithText("3").assertIsDisplayed()
        assertTrue(hay(urge))
        desliza(urge, 150)
        pasan(1000)
        assertTrue(!hay(urge))
    }

    @Test
    fun `una fila se decide por inercia, pero no si el dedo se detiene antes de soltar`() {
        muestra()
        abrePila()
        enFila(urge) { down(center); mueve(85, pasos = 5, cada = 8); detente(); up() }
        pasan(1000)
        assertTrue(hay(urge))
        enFila(urge) { down(center); mueve(85, pasos = 5, cada = 8); up() }
        pasan(1000)
        assertTrue(!hay(urge))
        assertEquals(1, vibraciones)
    }

    @Test
    fun `mover el dedo hacia arriba o abajo no decide`() {
        muestra()
        abrePila()
        enFila(pronto) { down(center); mueve(0, -150); mueve(200); detente(); up() }
        pasan(1000)
        compose.onNodeWithText("3").assertIsDisplayed()
    }

    @Test
    fun `cada fila se decide sin gestos`() {
        muestra()
        abrePila()
        fun acciones(de: String) = compose.onNodeWithContentDescription(de).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions)!!
        assertEquals(listOf("Guardar", "Eliminar"), acciones(urge).map { it.label })
        compose.runOnUiThread { acciones(urge)[0].action() }
        pasan(1000)
        assertTrue(!hay(urge))
    }

    @Test
    fun `Inicio regresa a la mesa y la pila se puede volver a abrir a medio camino`() {
        muestra()
        abrePila()
        toca("Inicio")
        pasan(100)
        toca("3 en espera")
        pasan(100)
        toca("Inicio")
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        compose.onNodeWithText("Nueva").assertIsDisplayed()
    }

    @Test
    fun `con muchas, la pila se recorre`() {
        muestra(revision.copy(esperando = (1..40).map { EnEspera(noticia(it, dev, "N$it"), 1 + it / 6) }))
        abrePila(40)
        repeat(12) {
            compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 600.dp.toPx())); mueve(0, -450); detente(); up() }
            pasan(300)
        }
        assertTrue(hay("N40, Dev. Caduca en 7 días"))
        compose.onNodeWithText("40").assertIsDisplayed()
    }

    // --- Una noticia de la pila, abierta ---

    @Test
    fun `tocar una fila la abre como tarjeta, con lo que le queda y sin Después`() {
        muestra()
        abreUrge()
        compose.onNodeWithText("Urge").assertIsDisplayed()
        compose.onNodeWithText("Caduca en 1 día").assertIsDisplayed()
        compose.onAllNodesWithText("Después").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        enTarjeta { mueve(0, -300); detente(); up() }
        pasan(1000)
        compose.onNodeWithText("Urge").assertIsDisplayed()
        compose.onNodeWithText("3").assertIsDisplayed()
        assertEquals(0, vibraciones)
    }

    private fun alFrente(titulo: String) = compose.onNodeWithContentDescription("Eliminar $titulo").assertIsDisplayed()

    @Test
    fun `al decidir una tarjeta sigue la siguiente, hasta acabar la pila`() {
        muestra()
        abreUrge()
        enTarjeta { mueve(170); detente(); up() }
        pasan(1000)
        alFrente("Pronto")
        compose.onNodeWithText("Caduca en 3 días").assertIsDisplayed()
        compose.onNodeWithContentDescription("Eliminar Pronto").performClick()
        pasan(1000)
        alFrente("Calma")
        enTarjeta { mueve(-170); detente(); up() }
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
        compose.onAllNodesWithText("1 en espera").assertCountEquals(0)
    }

    @Test
    fun `si se empezó a la mitad, después de la última siguen las de arriba, y Cerrar vuelve a la pila`() {
        muestra()
        abrePila()
        compose.onNodeWithContentDescription(pronto).performClick()
        pasan(1000)
        enTarjeta { mueve(170); detente(); up() }
        pasan(1000)
        alFrente("Calma")
        enTarjeta { mueve(170); detente(); up() }
        pasan(1000)
        alFrente("Urge")
        toca("Cerrar")
        pasan(1000)
        assertTrue(hay(urge) && !hay(pronto) && !hay(calma))
    }

    @Test
    fun `se pueden decidir varias seguidas sin esperar a que entren, y soltar antes del punto no decide`() {
        muestra()
        abreUrge()
        compose.onNodeWithContentDescription("Eliminar Urge").performClick()
        pasan(80)
        enTarjeta { mueve(60); cancel() }
        pasan(80)
        alFrente("Pronto")
        compose.onNodeWithContentDescription("Eliminar Pronto").performClick()
        pasan(80)
        toca("Cerrar")
        pasan(1000)
        assertTrue(!hay(urge) && !hay(pronto) && hay(calma))
    }

    @Test
    fun `la tarjeta se cierra deslizando hacia abajo o con Cerrar, sin decidir`() {
        muestra()
        abreUrge()
        enTarjeta { mueve(0, 60); detente(); up() }
        pasan(500)
        compose.onNodeWithText("Urge").assertIsDisplayed()
        enTarjeta { mueve(0, 170); detente(); up() }
        pasan(100)
        // Todavía va saliendo y la pila ya responde
        compose.onNodeWithContentDescription(urge).performClick()
        pasan(1000)
        toca("Cerrar")
        pasan(1000)
        assertTrue(hay(urge))
        compose.onNodeWithText("3").assertIsDisplayed()
        compose.onAllNodesWithText("Abrir artículo").assertCountEquals(0)
    }

    @Test
    fun `Inicio con una tarjeta abierta regresa a la mesa`() {
        muestra()
        abreUrge()
        toca("Inicio")
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
        compose.onNodeWithText("3 en espera").assertIsDisplayed()
    }

    private fun atras() = compose.runOnUiThread { regresar.onBackPressed() }

    @Test
    fun `una tarjeta que se está abriendo se puede cerrar, volver a abrir y tomar a medio camino`() {
        muestra()
        abrePila()
        compose.onNodeWithContentDescription(urge).performClick()
        pasan(80)
        toca("Cerrar")
        pasan(80)
        compose.onNodeWithContentDescription(urge).performClick()
        pasan(80)
        enTarjeta { mueve(0, 170); cancel() }
        pasan(1000)
        // Cancelar no la cierra
        compose.onNodeWithText("Caduca en 1 día").assertIsDisplayed()
        enTarjeta { mueve(170); detente(); up() }
        pasan(1000)
        alFrente("Pronto")
    }

    @Test
    fun `el regreso de Android cierra la tarjeta y luego la pila`() {
        muestra()
        abreUrge()
        atras()
        pasan(1000)
        assertTrue(hay(urge))
        compose.onAllNodesWithText("Abrir artículo").assertCountEquals(0)
        atras()
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
    }

    // --- Deshacer ---

    private fun deshace() = toca("Deshacer")

    @Test
    fun `deshacer regresa la fila a su lugar, también mientras sale`() {
        muestra()
        abrePila()
        for (espera in listOf(50L, 1000L)) {
            desliza(urge, 150)
            pasan(espera)
            deshace()
            pasan(1000)
            assertTrue(arribaDe(urge) < arribaDe(pronto))
            assertTrue(arribaDe(urge) >= 92.dp)
            compose.onNodeWithText("3").assertIsDisplayed()
        }
    }

    @Test
    fun `deshacer lo decidido en la tarjeta la regresa al frente, también mientras sale o desde la pila y la mesa`() {
        muestra()
        abreUrge()
        for (espera in listOf(50L, 1000L)) {
            enTarjeta { mueve(-170); detente(); up() }
            pasan(espera)
            deshace()
            pasan(1000)
            alFrente("Urge")
            compose.onNodeWithText("Caduca en 1 día").assertIsDisplayed()
        }
        for (salida in listOf("Cerrar", "Inicio")) {
            enTarjeta { mueve(-170); detente(); up() }
            pasan(500)
            toca(salida)
            pasan(1000)
            deshace()
            pasan(1000)
            alFrente("Urge")
        }
        toca("Cerrar")
        pasan(1000)
        assertTrue(hay(urge) && hay(pronto) && hay(calma))
        compose.onNodeWithText("3").assertIsDisplayed()
    }

    @Test
    fun `deshacer una En espera desde la mesa, un mazo o el final vuelve a la pila`() {
        muestra(revision.copy(esperando = revision.enEspera.take(1)))
        abrePila(1)
        desliza(urge, 150)
        // Al acabarse la pila, como queda una Nueva, sigue la mesa
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
        deshace()
        pasan(1000)
        desliza(urge, 150)
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1200)
        deshace()
        pasan(1000)
        assertTrue(hay(urge))
        compose.onAllNodesWithText("Nueva").assertCountEquals(0)
    }

    @Test
    fun `deshacer una Nueva desde la pila vuelve a abrir su mazo`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        enTarjeta { mueve(170); detente(); up() }
        pasan(1000)
        // Sin Nuevas, la pila se abrió sola
        assertTrue(hay(urge))
        deshace()
        pasan(1000)
        compose.onNodeWithText("Nueva").assertIsDisplayed()
        compose.onNodeWithText("Después").assertIsDisplayed()
        toca("Inicio")
        pasan(1500)
        compose.onNodeWithText("3 en espera").assertIsDisplayed()
    }

    @Test
    fun `deshacer con otra tarjeta abierta la cierra para que se vea la que regresa`() {
        muestra()
        abrePila()
        desliza(urge, 150)
        pasan(500)
        compose.onNodeWithContentDescription(pronto).performClick()
        pasan(500)
        deshace()
        pasan(1000)
        assertTrue(hay(urge) && hay(pronto))
        compose.onAllNodesWithText("Abrir artículo").assertCountEquals(0)
    }

    // --- Terminaste por hoy ---

    @Test
    fun `se puede deshacer la última mientras sale y a medio terminar el día`() {
        muestra(Revision(listOf(ai, dev), emptyList(), revision.enEspera.take(1)))
        abrePila(1)
        for (espera in listOf(40L, 350L)) {
            desliza(urge, 150)
            pasan(espera)
            deshace()
            pasan(1000)
            assertTrue(hay(urge))
            compose.onAllNodesWithText("Terminaste\npor hoy").assertCountEquals(0)
        }
    }

    @Test
    fun `al acabar las Nuevas y luego la pila termina el día, y se puede deshacer`() {
        muestra(revision.copy(esperando = revision.enEspera.take(1)))
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        enTarjeta { mueve(170); detente(); up() }
        pasan(1500)
        compose.onNodeWithContentDescription(urge).performClick()
        pasan(1000)
        enTarjeta { mueve(170); detente(); up() }
        pasan(1500)
        terminoElDia()
        toca("Inicio")
        pasan(500)
        terminoElDia()
        deshace()
        pasan(1000)
        alFrente("Urge")
    }

    @Test
    fun `sin animaciones la pila, la tarjeta y el final cambian al momento`() {
        sinAnimaciones()
        muestra(revision.copy(esperando = revision.enEspera.take(2)))
        toca("2 en espera")
        pasan(64)
        desliza(urge, 150)
        pasan(64)
        assertTrue(!hay(urge))
        deshace()
        pasan(64)
        desliza(urge, -150)
        pasan(64)
        compose.onNodeWithContentDescription(pronto).performClick()
        pasan(64)
        compose.onNodeWithText("Caduca en 3 días").assertIsDisplayed()
        enTarjeta { mueve(170); detente(); up() }
        pasan(64)
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(64)
        enTarjeta { mueve(170); detente(); up() }
        pasan(64)
        terminoElDia()
    }

    @Test
    fun `si no llegó nada hoy, la mesa lo dice y no da el día por terminado`() {
        muestra(Revision(listOf(ai), emptyList(), llegaron = emptySet()))
        compose.onNodeWithText("Hoy no han llegado noticias").assertIsDisplayed()
        compose.onAllNodesWithText("Terminaste\npor hoy").assertCountEquals(0)
    }

    // --- El cambio de día ---

    private var dia = LocalDate.of(2026, 12, 23)
    private val almacen by lazy { Almacen(app, archivo = null) }
    private var correos = emptyList<Correo>()

    private fun edicion(fecha: LocalDate, vararg titulos: String) = almacen.agrega(
        "$fecha",
        Edicion("AI", fecha, titulos.map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")) }),
    )

    private fun conCorreo(): Sincronizador {
        val buzon = object : Buzon {
            override fun correos(token: String, desde: Instant) = correos
            override fun html(token: String, correo: Correo) = javaClass.getResource("/correos/${correo.idGraph}.html")!!.readText()
            override fun mueveAEliminados(token: String, correo: Correo) = Unit
        }
        val cuenta = object : Cuenta {
            override fun direccion() = "usuario@example.com"
            override fun token() = "token"
            override suspend fun conecta(pantalla: Activity) = true
        }
        val sincronizador = Sincronizador(almacen, buzon, cuenta, app.getSharedPreferences("prueba", 0), MainScope()) { dia }
        muestra(runBlocking { almacen.lee(dia) }, almacen, sincronizador)
        return sincronizador
    }

    @Test
    fun `a medianoche las Nuevas de la mesa pasan a En espera sin tocar nada`() {
        edicion(dia, "Una", "Otra")
        conCorreo()
        compose.onNodeWithContentDescription("AI, 2 por ver").assertIsDisplayed()
        dia = dia.plusDays(1)
        pasan(5000)
        esperaA { hay("AI, listo") }
        compose.onNodeWithText("2 en espera").assertIsDisplayed()
        compose.onNodeWithText("Buscando noticias…").assertIsDisplayed()
    }

    @Test
    fun `si la zona horaria regresa al día anterior, vuelven a ser Nuevas`() {
        edicion(dia, "Una")
        dia = dia.plusDays(1)
        conCorreo()
        compose.onNodeWithText("1 en espera").assertIsDisplayed()
        dia = dia.minusDays(1)
        pasan(5000)
        esperaA { hay("AI, 1 por ver") }
    }

    @Test
    fun `a medianoche un mazo abierto no se interrumpe hasta regresar a la mesa`() {
        edicion(dia, "Una", "Otra")
        conCorreo()
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(1500)
        dia = dia.plusDays(1)
        pasan(6000)
        compose.onNodeWithText("Una").assertIsDisplayed()
        toca("Inicio")
        esperaA { hay("AI, listo") }
        compose.onNodeWithText("2 en espera").assertIsDisplayed()
    }

    @Test
    fun `una que caduca con la pila abierta todavía se puede guardar`() {
        edicion(dia.minusDays(3), "Última hora")
        edicion(dia, "Hoy")
        val sincronizador = conCorreo()
        abrePila(1)
        dia = dia.plusDays(1)
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 1 }
        pasan(6000)
        desliza("Última hora, AI. Caduca en 1 día", 150)
        pasan(1000)
        assertEquals("se borró lo guardado", 1, guardadas())
    }

    /** Las que ya se decidieron conservar siguen pidiendo su imagen, aunque hayan caducado. */
    private fun guardadas() = runBlocking { almacen.incompletas(LocalDate.MIN.withYear(2000)) }.count { it.titulo == "Última hora" }

    @Test
    fun `al volver a la app otro día se empieza en la mesa, aunque hubiera un mazo abierto`() {
        edicion(dia, "Una")
        conCorreo()
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        compose.runOnUiThread { pantalla.lifecycle.currentState = Lifecycle.State.CREATED }
        dia = dia.plusDays(1)
        pasan(500)
        compose.runOnUiThread { pantalla.lifecycle.currentState = Lifecycle.State.RESUMED }
        esperaA { hay("AI, listo") }
        compose.onNodeWithText("1 en espera").assertIsDisplayed()
    }

    @Test
    fun `salir a leer un artículo después de medianoche no cierra el mazo`() {
        edicion(dia, "Una")
        conCorreo()
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        dia = dia.plusDays(1)
        pasan(6000)
        compose.runOnUiThread { pantalla.lifecycle.currentState = Lifecycle.State.CREATED }
        pasan(500)
        compose.runOnUiThread { pantalla.lifecycle.currentState = Lifecycle.State.RESUMED }
        repeat(10) {
            pasan(100)
            Thread.sleep(10)
        }
        compose.onNodeWithText("Una").assertIsDisplayed()
        toca("Inicio")
        esperaA { hay("AI, listo") }
    }

    @Test
    fun `si llegan noticias después de terminar, vuelve la mesa`() {
        edicion(dia, "Una")
        almacen.decide(runBlocking { almacen.lee(dia) }.mazo(ai).single(), Decision.Guardar)
        val sincronizador = conCorreo()
        terminoElDia()
        correos = listOf(Correo("1", "ai-2026-12-23", "TLDR AI", Instant.parse("2026-12-23T14:00:00Z")))
        // También se jala desde aquí
        compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 130.dp.toPx())); mueve(0, 200); up() }
        esperaA { sincronizador.vueltas == 1 }
        esperaA { hay("AI, 16 por ver") }
    }

    @Test
    fun `una edición atrasada que llega con la pila abierta entra en su lugar`() {
        edicion(dia.minusDays(3), "Vieja")
        val sincronizador = conCorreo()
        abrePila(1)
        app.getSharedPreferences("prueba", 0).edit().putString("desde", "2026-12-20").commit()
        correos = listOf(Correo("1", "ai-2026-12-22", "TLDR AI", Instant.parse("2026-12-22T14:00:00Z")))
        sincronizador.actualiza()
        // La base se lee en otro hilo: se espera a que cambie la cuenta, no un tiempo fijo
        esperaA { compose.onAllNodesWithText("1").fetchSemanticsNodes().isEmpty() }
        assertTrue(hay("Vieja, AI. Caduca en 1 día"))
    }
}
