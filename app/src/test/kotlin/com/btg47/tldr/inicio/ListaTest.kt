package com.btg47.tldr.inicio

import android.app.Activity
import android.app.Application
import android.provider.Settings
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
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
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** La Lista: las Nuevas de todos los newsletters en filas, con sus filtros. */
@RunWith(AndroidJUnit4::class)
class ListaTest {
    @get:Rule
    val compose = createComposeRule()

    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private var vibraciones = 0
    private lateinit var regresar: OnBackPressedDispatcher
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private val preferencias get() = app.getSharedPreferences("inicio", 0)

    private fun noticia(id: Int, de: Newsletter, titulo: String, seccion: String = "Quick Links", resumen: String = "Resumen de $titulo") =
        Noticia(id, de, seccion, "2 min", titulo, resumen, "https://example.com/$id")

    // El correo de Dev llegó antes, pero la mesa va en orden
    private val revision = Revision(
        listOf(ai, dev),
        listOf(noticia(1, dev, "Ruby"), noticia(2, ai, "Modelo"), noticia(3, ai, "Análisis", "Deep Dives"), noticia(4, ai, "Chips")),
    )
    private val enEspera = listOf(EnEspera(noticia(9, dev, "Vieja"), 1))

    @Before
    fun relojControlado() {
        compose.mainClock.autoAdvance = false
    }

    private val pantalla = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    /** Al cambiar, la app se vuelve a abrir. */
    private var vez by mutableIntStateOf(0)

    private fun muestra(de: Revision = revision, almacen: Almacen? = null, sincronizador: Sincronizador? = null) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            regresar = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CompositionLocalProvider(LocalHapticFeedback provides cuenta, LocalLifecycleOwner provides pantalla) {
                key(vez) { Inicio(de, almacen, sincronizador, preferencias = preferencias) }
            }
        }
        pasan(500)
    }

    private fun vuelveAAbrir() {
        compose.runOnUiThread { vez++ }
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

    private val ruby = "Ruby, Dev. Quick Links, 2 min"
    private val modelo = "Modelo, AI. Quick Links, 2 min"
    private val analisis = "Análisis, AI. Deep Dives, 2 min"
    private val chips = "Chips, AI. Quick Links, 2 min"

    /** Los títulos que se ven, de arriba a abajo. */
    private fun titulos() = compose.onAllNodes(hasContentDescription(", 2 min", substring = true)).fetchSemanticsNodes()
        .sortedBy { it.positionInRoot.y }.map { it.config[SemanticsProperties.ContentDescription].single().substringBefore(",") }

    private fun porVer(cuantas: Int) = compose.onNodeWithText("$cuantas").assertIsDisplayed()

    private fun abreLista() {
        compose.onNodeWithContentDescription("Ver como lista").performClick()
        pasan(1000)
    }

    private fun estaEnLaMesa() = compose.onNodeWithText("¿Por dónde empiezas?").assertIsDisplayed()

    private fun enFila(descripcion: String, gesto: TouchInjectionScope.() -> Unit) =
        compose.onNodeWithContentDescription(descripcion).performTouchInput(gesto)

    private fun TouchInjectionScope.mueve(x: Int, y: Int = 0, pasos: Int = 6, cada: Long = 16) =
        repeat(pasos) { moveBy(Offset(x.dp.toPx() / pasos, y.dp.toPx() / pasos), cada) }

    private fun TouchInjectionScope.detente() = advanceEventTime(200)

    private fun desliza(descripcion: String, x: Int) = enFila(descripcion) { down(center); mueve(x); detente(); up() }

    private fun enTarjeta(gesto: TouchInjectionScope.() -> Unit) =
        compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 420.dp.toPx())); gesto() }

    private fun deshace() = toca("Deshacer")

    private fun atras() = compose.runOnUiThread { regresar.onBackPressed() }

    // --- Cambiar de vista ---

    @Test
    fun `la Lista reúne las de todos los newsletters en el orden de la mesa, sin Después`() {
        muestra()
        estaEnLaMesa()
        abreLista()
        assertEquals(listOf("Modelo", "Análisis", "Chips", "Ruby"), titulos())
        porVer(4)
        compose.onAllNodesWithText("Después").assertCountEquals(0)
        // La mesa ya no se puede usar por debajo
        compose.onAllNodesWithContentDescription("AI, 3 por ver").assertCountEquals(0)
    }

    @Test
    fun `la app recuerda la última vista`() {
        muestra()
        abreLista()
        vuelveAAbrir()
        assertEquals(4, titulos().size)
        toca("Inicio")
        pasan(1000)
        estaEnLaMesa()
        vuelveAAbrir()
        estaEnLaMesa()
    }

    @Test
    fun `se puede cambiar de vista a medio camino, y Android también regresa a la mesa`() {
        muestra()
        compose.onNodeWithContentDescription("Ver como lista").performClick()
        pasan(80)
        toca("Inicio")
        pasan(80)
        abreLista()
        assertEquals(4, titulos().size)
        atras()
        pasan(1000)
        estaEnLaMesa()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(1500)
        compose.onNodeWithText("Después").assertIsDisplayed()
    }

    // --- Filtros ---

    @Test
    fun `al elegir un newsletter aparecen sus secciones, y Todo quita el filtro`() {
        muestra()
        abreLista()
        compose.onAllNodesWithText("Deep Dives").assertCountEquals(0)
        toca("AI")
        pasan(600)
        assertEquals(listOf("Modelo", "Análisis", "Chips"), titulos())
        porVer(3)
        toca("Quick Links")
        pasan(600)
        assertEquals(listOf("Modelo", "Chips"), titulos())
        compose.onNodeWithText("Quick Links").assertIsSelected()
        // Tocarla otra vez la quita
        toca("Quick Links")
        pasan(600)
        assertEquals(3, titulos().size)
        toca("Todo")
        pasan(600)
        assertEquals(4, titulos().size)
        compose.onAllNodesWithText("Deep Dives").assertCountEquals(0)
    }

    @Test
    fun `cambiar de filtro sin esperar deja el último`() {
        muestra()
        abreLista()
        for (filtro in listOf("AI", "Dev", "Todo", "Dev", "AI", "Dev")) {
            toca(filtro)
            pasan(48)
        }
        pasan(1000)
        assertEquals(listOf("Ruby"), titulos())
        compose.onNodeWithText("Dev").assertIsSelected()
    }

    @Test
    fun `los filtros siguen al volver de la mesa y se quitan al cerrar la app`() {
        muestra()
        abreLista()
        toca("Dev")
        toca("Inicio")
        pasan(1000)
        abreLista()
        assertEquals(listOf("Ruby"), titulos())
        vuelveAAbrir()
        assertEquals(4, titulos().size)
    }

    @Test
    fun `al acabar una sección se quita su filtro, y al acabar un newsletter lo dice`() {
        muestra()
        abreLista()
        toca("AI")
        pasan(100)
        toca("Deep Dives")
        pasan(600)
        desliza(analisis, 150)
        pasan(1000)
        assertEquals(listOf("Modelo", "Chips"), titulos())
        desliza(modelo, 150)
        desliza(chips, 150)
        pasan(1000)
        compose.onNodeWithText("Terminaste AI").assertIsDisplayed()
        compose.onNodeWithText("Te queda 1 noticia en los otros newsletters.").assertIsDisplayed()
        toca("Todo")
        pasan(600)
        assertEquals(listOf("Ruby"), titulos())
    }

    @Test
    fun `una sección que se acabó en su mazo ya no filtra la Lista`() {
        muestra()
        abreLista()
        toca("AI")
        pasan(100)
        toca("Deep Dives")
        toca("Inicio")
        pasan(1000)
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(1500)
        enTarjeta { mueve(0, -170); detente(); up() }
        pasan(1000)
        enTarjeta { mueve(170); detente(); up() }
        pasan(1000)
        toca("Inicio")
        pasan(1500)
        abreLista()
        assertEquals(listOf("Chips", "Modelo"), titulos())
    }

    @Test
    fun `cambiar de filtro mientras sale la última no detiene la Lista`() {
        muestra(Revision(listOf(ai, dev), listOf(noticia(1, dev, "Ruby")), enEspera))
        abreLista()
        desliza(ruby, 150)
        pasan(32)
        toca("AI")
        pasan(1500)
        assertTrue(hay("Vieja, Dev. Caduca en 1 día"))
    }

    @Test
    fun `los filtros siguen si Android recrea la pantalla`() {
        // Sin animaciones el reloj puede correr solo, y hace falta para que la pantalla se vuelva a armar
        sinAnimaciones()
        compose.mainClock.autoAdvance = true
        val recrea = StateRestorationTester(compose)
        recrea.setContent { Inicio(revision, preferencias = preferencias) }
        pasan(500)
        abreLista()
        toca("AI")
        pasan(100)
        toca("Deep Dives")
        recrea.emulateSavedInstanceStateRestore()
        assertEquals(listOf("Análisis"), titulos())
    }

    // --- Decidir ---

    @Test
    fun `deslizar una fila la decide, y Deshacer la regresa a su lugar, también mientras sale`() {
        muestra()
        abreLista()
        for ((x, espera) in listOf(150 to 50L, -150 to 1000L)) {
            desliza(analisis, x)
            pasan(espera)
            porVer(3)
            deshace()
            pasan(1000)
            assertEquals(listOf("Modelo", "Análisis", "Chips", "Ruby"), titulos())
        }
        assertEquals(2, vibraciones)
    }

    @Test
    fun `una fila que no pasa el punto, o cuyo gesto se cancela, regresa`() {
        muestra()
        abreLista()
        desliza(modelo, 70)
        pasan(100)
        enFila(modelo) { down(center); mueve(150); cancel() }
        pasan(1000)
        assertEquals(4, titulos().size)
        porVer(4)
    }

    @Test
    fun `cada fila se decide sin gestos`() {
        muestra()
        abreLista()
        val acciones = compose.onNodeWithContentDescription(ruby).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(listOf("Guardar", "Eliminar"), acciones.map { it.label })
        compose.runOnUiThread { acciones[1].action() }
        pasan(1000)
        assertTrue(!hay(ruby))
    }

    @Test
    fun `deshacer con otro filtro o desde la mesa vuelve a mostrarla en la Lista`() {
        muestra()
        abreLista()
        desliza(analisis, 150)
        toca("Dev")
        pasan(300)
        deshace()
        pasan(1000)
        assertEquals(listOf("Modelo", "Análisis", "Chips", "Ruby"), titulos())
        desliza(analisis, 150)
        toca("Inicio")
        pasan(1000)
        deshace()
        pasan(1000)
        assertEquals(listOf("Modelo", "Análisis", "Chips", "Ruby"), titulos())
    }

    @Test
    fun `lo decidido en un mazo se deshace en la Lista si es lo que se ve`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(1500)
        enTarjeta { mueve(170); detente(); up() }
        pasan(300)
        toca("Inicio")
        pasan(300)
        abreLista()
        assertEquals(listOf("Análisis", "Chips", "Ruby"), titulos())
        deshace()
        pasan(1000)
        assertEquals(listOf("Modelo", "Análisis", "Chips", "Ruby"), titulos())
        compose.onAllNodesWithText("Abrir artículo").assertCountEquals(0)
    }

    // --- Una fila abierta ---

    private val larga = Revision(listOf(ai), listOf(noticia(1, ai, "Larga", resumen = "Una frase que se repite mucho. ".repeat(60)), noticia(2, ai, "Corta")))

    @Test
    fun `tocar una fila la abre expandida, y se cierra bajándola desde el principio del texto`() {
        muestra(larga)
        abreLista()
        compose.onNodeWithContentDescription("Larga, AI. Quick Links, 2 min").performClick()
        pasan(1000)
        compose.onAllNodesWithText("Leer más").assertCountEquals(0)
        compose.onNodeWithText("Leer menos").assertExists()
        compose.onAllNodesWithText("Después").assertCountEquals(0)
        // Primero recorre el texto; hasta que vuelve arriba, bajar no la cierra
        enTarjeta { mueve(0, -170); detente(); up() }
        pasan(500)
        enTarjeta { mueve(0, 170); detente(); up() }
        pasan(1000)
        compose.onNodeWithText("Abrir artículo").assertIsDisplayed()
        // Cancelar no la cierra, y a medio regreso se vuelve a tomar
        enTarjeta { mueve(0, 170); cancel() }
        pasan(100)
        enTarjeta { mueve(0, 60); detente(); up() }
        pasan(1000)
        compose.onNodeWithText("Abrir artículo").assertIsDisplayed()
        enTarjeta { mueve(0, 170); detente(); up() }
        pasan(1000)
        compose.onAllNodesWithText("Abrir artículo").assertCountEquals(0)
        porVer(2)
        assertEquals(2, vibraciones)
    }

    @Test
    fun `una corta no ofrece leer menos, se decide con sus botones y vuelve la Lista`() {
        muestra(larga)
        abreLista()
        compose.onNodeWithContentDescription("Corta, AI. Quick Links, 2 min").performClick()
        pasan(100)
        // A medio abrir se cierra y se vuelve a abrir
        toca("Cerrar")
        pasan(100)
        compose.onNodeWithContentDescription("Corta, AI. Quick Links, 2 min").performClick()
        pasan(1000)
        compose.onAllNodesWithText("Leer menos").assertCountEquals(0)
        compose.onNodeWithContentDescription("Eliminar Corta").performClick()
        pasan(1000)
        assertEquals(listOf("Larga"), titulos())
    }

    // --- Al acabar ---

    @Test
    fun `al acabar las Nuevas sigue En espera, luego termina el día, y se puede deshacer`() {
        muestra(Revision(listOf(ai, dev), listOf(noticia(1, dev, "Ruby")), enEspera))
        abreLista()
        desliza(ruby, 150)
        pasan(1500)
        assertTrue(hay("Vieja, Dev. Caduca en 1 día"))
        deshace()
        pasan(1000)
        assertEquals(listOf("Ruby"), titulos())
        desliza(ruby, 150)
        pasan(1500)
        desliza("Vieja, Dev. Caduca en 1 día", 150)
        pasan(1500)
        compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()
    }

    @Test
    fun `sin animaciones la Lista, los filtros y la tarjeta cambian al momento`() {
        sinAnimaciones()
        muestra()
        compose.onNodeWithContentDescription("Ver como lista").performClick()
        pasan(64)
        toca("AI")
        pasan(64)
        assertEquals(3, titulos().size)
        compose.onNodeWithContentDescription(modelo).performClick()
        pasan(64)
        enTarjeta { mueve(170); detente(); up() }
        pasan(64)
        assertEquals(listOf("Análisis", "Chips"), titulos())
        deshace()
        pasan(64)
        assertEquals(listOf("Modelo", "Análisis", "Chips"), titulos())
    }

    // --- El correo y el cambio de día ---

    private var dia = LocalDate.of(2026, 12, 23)
    private val almacen by lazy { Almacen(app, archivo = null) }
    private var correos = emptyList<Correo>()

    private fun edicion(fecha: LocalDate, vararg titulos: String) = almacen.agrega(
        "$fecha",
        Edicion("AI", fecha, titulos.map { NoticiaExtraida(it, "2 minute read", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")) }),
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
    fun `si la app abre en la Lista sin noticias, se jala para buscarlas y aparecen ahí`() {
        preferencias.edit().putBoolean("enLista", true).commit()
        val sincronizador = conCorreo()
        compose.onNodeWithText("Buscando noticias…").assertIsDisplayed()
        correos = listOf(Correo("1", "ai-2026-12-23", "TLDR AI", Instant.parse("2026-12-23T14:00:00Z")))
        fun jala(suelta: TouchInjectionScope.() -> Unit) =
            compose.onRoot().performTouchInput { down(Offset(190.dp.toPx(), 600.dp.toPx())); mueve(0, 200); suelta() }
        // Cancelado no actualiza, y a medio regreso se vuelve a jalar
        jala { cancel() }
        pasan(100)
        assertEquals(0, sincronizador.vueltas)
        jala { up() }
        esperaA { sincronizador.vueltas == 1 }
        esperaA { compose.onAllNodesWithText("16").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithText("¿Por dónde empiezas?").assertCountEquals(0)
        compose.onNodeWithText("Todo").assertIsSelected()
    }

    @Test
    fun `a medianoche la Lista no se interrumpe, y al volver a la app se pone al día`() {
        preferencias.edit().putBoolean("enLista", true).commit()
        edicion(dia, "Una", "Otra")
        conCorreo()
        dia = dia.plusDays(1)
        pasan(6000)
        assertEquals(listOf("Una", "Otra"), titulos())
        compose.runOnUiThread { pantalla.lifecycle.currentState = Lifecycle.State.CREATED }
        pasan(500)
        compose.runOnUiThread { pantalla.lifecycle.currentState = Lifecycle.State.RESUMED }
        esperaA { titulos().isEmpty() }
        compose.onNodeWithText("2 en espera").assertIsDisplayed()
    }
}
