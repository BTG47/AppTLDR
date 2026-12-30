package com.btg47.tldr.inicio

import android.Manifest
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
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Buzon
import com.btg47.tldr.correo.Correo
import com.btg47.tldr.correo.Cuenta
import com.btg47.tldr.correo.SesionCaducada
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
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
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ConfigTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private val sec = Newsletter("infosec", "InfoSec")
    private var vibraciones = 0

    private fun noticia(id: Int, de: Newsletter, titulo: String) =
        Noticia(id, de, "Quick Links", "2 min", titulo, "Resumen de $titulo", "https://example.com/$id")

    private val revision = Revision(
        listOf(ai, dev, sec),
        listOf(noticia(1, ai, "Alfa"), noticia(2, ai, "Beta").copy(patrocinio = true, seccion = "", etiqueta = "Sponsor"), noticia(3, dev, "Gama"), noticia(4, sec, "Delta")),
    )

    @Before
    fun relojControlado() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        compose.mainClock.autoAdvance = false
    }

    private fun muestra(de: Revision = revision, ajustes: Ajustes, almacen: Almacen? = null, sincronizador: Sincronizador? = null, alConectar: () -> Unit = {}) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            regresar = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CompositionLocalProvider(LocalHapticFeedback provides cuenta) {
                Inicio(de, almacen, sincronizador, ajustes = ajustes, alConectar = alConectar)
            }
        }
        pasan(500)
    }

    private lateinit var regresar: OnBackPressedDispatcher
    private fun atras() = compose.runOnUiThread { regresar.onBackPressed() }

    private fun pasan(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
    }

    private fun toca(descripcion: String) {
        compose.onNodeWithContentDescription(descripcion).performClick()
        pasan(600)
    }

    private fun sinAnimaciones() = Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)

    private fun TouchInjectionScope.mueve(x: Int, pasos: Int = 8, cada: Long = 16) = repeat(pasos) { moveBy(Offset(x.dp.toPx() / pasos, 0f), cada) }

    private fun TouchInjectionScope.detente() = advanceEventTime(200)

    /** Outlook de mentiras, con la sesión y la bandeja que se le pidan. */
    private inner class Outlook : Buzon, Cuenta {
        @Volatile var sesion: () -> String? = { "token" }

        @Volatile var correos = emptyList<Correo>()

        @Volatile var html: String? = null
        override fun direccion() = "usuario@example.com"
        override fun token() = sesion()
        override suspend fun conecta(pantalla: Activity) = true
        override fun correos(token: String, desde: Instant) = correos
        override fun html(token: String, correo: Correo) = html ?: javaClass.getResource("/correos/${correo.idGraph}.html")!!.readText()
        override fun mueveAEliminados(token: String, correo: Correo) = Unit
    }

    private val hoy = LocalDate.of(2026, 12, 23)
    private val almacen by lazy { Almacen(app, archivo = null) }
    private fun lee() = runBlocking { almacen.lee(hoy) }
    private fun sincronizador(outlook: Outlook) = Sincronizador(almacen, outlook, outlook, app.getSharedPreferences("prueba", 0), MainScope()) { hoy }

    private fun esperaA(que: () -> Boolean) {
        repeat(300) {
            pasan(32)
            if (que()) return
            Thread.sleep(10)
        }
        throw AssertionError("No pasó lo que se esperaba")
    }

    private fun hay(texto: String) = compose.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty()

    private val ajustes = Ajustes().apply { pasos = Paso.entries.size }

    private fun abreConfig(de: Revision = revision, almacen: Almacen? = null, sincronizador: Sincronizador? = null) {
        muestra(de, ajustes, almacen, sincronizador)
        toca("Config")
    }

    private fun inicio() {
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
    }

    private fun interruptor(nombre: String) = compose.onNode(hasContentDescription(nombre) and isToggleable())

    private fun cambia(nombre: String) {
        interruptor(nombre).performScrollTo().performClick()
        pasan(400)
    }

    private fun arriba(nombre: String) = compose.onNodeWithContentDescription(nombre).getUnclippedBoundsInRoot().top.value

    @Test
    fun `la mesa sigue el orden y lo encendido en Config`() {
        abreConfig()
        interruptor("AI").assertIsOn()
        toca("Subir InfoSec")
        cambia("AI")
        interruptor("AI").assertIsOff()
        inicio()
        compose.onAllNodesWithText("Todo está apagado").assertCountEquals(0)
        assertTrue(arriba("InfoSec, 1 por ver") < arriba("Dev, 1 por ver"))
        assertEquals(0, compose.onAllNodes(hasContentDescription("AI, 1 por ver")).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("InfoSec, 1 por ver").performClick()
        pasan(1500)
        compose.onNodeWithText("Delta").assertIsDisplayed()
    }

    @Test
    fun `las etiquetas cambian de tamaño y separación con cuántos newsletters hay, y desde la sexta se gira el globo`() {
        val seis = (1..6).map { Newsletter("n$it", "N$it") }
        val de = Revision(seis, seis.mapIndexed { i, suyo -> noticia(i + 1, suyo, "Titular $i") })
        abreConfig(de)
        inicio()
        fun alto() = compose.onNodeWithContentDescription("N1, 1 por ver").getUnclippedBoundsInRoot().let { it.bottom - it.top }.value
        fun gira() = compose.onAllNodes(androidx.compose.ui.test.hasScrollAction()).fetchSemanticsNodes().isNotEmpty()
        assertEquals(80f, alto(), 1f)
        assertTrue(gira())
        toca("Config")
        cambia("N6")
        inicio()
        assertEquals(80f, alto(), 1f)
        assertTrue(!gira())
        // Sobre el globo, que es curvo, quedan un poco más separadas que en la guía
        assertEquals(92f, arriba("N2, 1 por ver") - arriba("N1, 1 por ver"), 12f)
        toca("Config")
        cambia("N5")
        inicio()
        assertEquals(98f, alto(), 1f)
        toca("Config")
        cambia("N4")
        inicio()
        assertEquals(116f, alto(), 1f)
        assertEquals(146f, arriba("N2, 1 por ver") - arriba("N1, 1 por ver"), 20f)
    }

    @Test
    fun `los patrocinios empiezan ocultos y, visibles, se cuentan y llevan su marca`() {
        abreConfig()
        interruptor("Mostrar patrocinios").assertIsOff()
        cambia("Mostrar patrocinios")
        inicio()
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("Guardar Alfa").performClick()
        pasan(1000)
        compose.onNodeWithText("Beta").assertIsDisplayed()
        // La marca, y su palabra en lugar de la imagen que no se lee en voz alta
        compose.onNodeWithText("Patrocinio").assertIsDisplayed()
        compose.onAllNodesWithText("Sponsor").assertCountEquals(0)
    }

    @Test
    fun `lo elegido se guarda, también si se sale a media animación`() {
        almacen.conoce(listOf("AI", "Dev", "InfoSec"))
        abreConfig(lee(), almacen)
        compose.onNodeWithContentDescription("Subir Dev").performClick()
        pasan(32)
        compose.onNodeWithContentDescription("Subir InfoSec").performClick()
        pasan(32)
        interruptor("Dev").performClick()
        pasan(32)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        assertEquals(listOf("Dev", "InfoSec", "AI"), lee().todos.map { it.nombre })
        assertEquals(listOf("InfoSec", "AI"), lee().newsletters.map { it.nombre })
    }

    @Test
    fun `con todo apagado la mesa lo dice, y se puede volver a encender`() {
        abreConfig()
        listOf("AI", "Dev", "InfoSec").forEach(::cambia)
        inicio()
        compose.onNodeWithText("Todo está apagado").assertIsDisplayed()
        toca("Config")
        cambia("Dev")
        inicio()
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `si apagar un newsletter termina el día, Config sigue a la mano`() {
        abreConfig(Revision(listOf(ai, dev), listOf(noticia(1, ai, "Alfa"))))
        cambia("AI")
        inicio()
        compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()
        toca("Config")
        cambia("AI")
        inicio()
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `apagar un newsletter oculta sus En espera`() {
        abreConfig(revision.copy(esperando = listOf(EnEspera(noticia(8, ai, "Vieja"), 1), EnEspera(noticia(9, dev, "Otra"), 3))))
        cambia("AI")
        inicio()
        compose.onNodeWithText("1 en espera").assertIsDisplayed()
    }

    // --- La hora del aviso ---

    private fun gira(gesto: TouchInjectionScope.() -> Unit) = compose.onNodeWithTag(ENGRANAJE).performTouchInput(gesto)

    private fun eligeHora() {
        abreConfig()
        toca("Cambiar la hora del aviso, 10:00")
        vibraciones = 0
    }

    @Test
    fun `cada diente son 15 minutos, hacia la derecha es más tarde`() {
        eligeHora()
        toca("15 minutos después")
        toca("15 minutos después")
        compose.onNodeWithText("10:30").assertIsDisplayed()
        assertEquals(2, vibraciones)
        // Un diente mide 44 dp en la orilla
        gira { down(center); mueve(-44 * 4); detente(); up() }
        pasan(700)
        compose.onNodeWithText("9:30").assertIsDisplayed()
        assertEquals(6, vibraciones)
        compose.onNodeWithText("Listo").performClick()
        pasan(500)
        compose.onNodeWithContentDescription("Cambiar la hora del aviso, 9:30").assertIsDisplayed()
        assertEquals(570, ajustes.hora)
    }

    @Test
    fun `el engranaje descansa en un diente aunque se suelte entre dos o Android cancele, y se puede retomar`() {
        eligeHora()
        gira { down(center); mueve(30); detente(); up() }
        pasan(60)
        gira { down(center); mueve(44); cancel() }
        pasan(800)
        val hora = ajustes.hora
        assertTrue("quedó en $hora", hora == 615 || hora == 630)
        pasan(1000)
        assertEquals(hora, ajustes.hora)
        toca("15 minutos antes")
        assertEquals(hora - 15, ajustes.hora)
    }

    @Test
    fun `antes de la medianoche sigue el día anterior`() {
        ajustes.hora = 0
        abreConfig()
        toca("Cambiar la hora del aviso, 0:00")
        toca("15 minutos antes")
        compose.onNodeWithText("23:45").assertIsDisplayed()
    }

    @Test
    fun `sin animaciones la hora también se elige, con botones y con el dedo`() {
        sinAnimaciones()
        eligeHora()
        toca("15 minutos después")
        gira { down(center); mueve(44 * 2 + 10); up() }
        pasan(100)
        assertEquals(645, ajustes.hora)
    }

    @Test
    fun `regresar deja primero la hora y luego Config, e Inicio deja las dos`() {
        eligeHora()
        atras()
        pasan(500)
        compose.onNodeWithContentDescription("Subir Dev").assertIsDisplayed()
        atras()
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
        toca("Config")
        toca("Cambiar la hora del aviso, 10:00")
        inicio()
        toca("Config")
        compose.onNodeWithContentDescription("Subir Dev").assertIsDisplayed()
    }

    @Test
    fun `el aviso se apaga, y encenderlo pide permiso a Android`() {
        abreConfig()
        cambia("Aviso diario")
        assertEquals(false, ajustes.aviso)
        compose.onAllNodesWithText("10:00").assertCountEquals(0)
        cambia("Aviso diario")
        assertEquals(true, ajustes.aviso)
    }

    // --- Outlook ---

    @Test
    fun `dice qué cuenta está conectada, y con la sesión caducada se vuelve a conectar`() {
        val outlook = Outlook()
        val sincronizador = sincronizador(outlook)
        almacen.conoce(listOf("AI", "Dev"))
        abreConfig(lee(), almacen, sincronizador)
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 1 && hay("Conectado como usuario@example.com") }
        outlook.sesion = { throw SesionCaducada() }
        sincronizador.actualiza()
        esperaA { hay("Volver a conectar") }
    }

    @Test
    fun `un correo con error dice su newsletter y su fecha, y se va si al reintentar se entiende`() {
        val outlook = Outlook()
        outlook.html = "<p>Otra cosa</p>"
        outlook.correos = listOf(Correo("1", "dev-2026-12-23", "TLDR Dev", hoy.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()))
        almacen.conoce(listOf("Dev"))
        val sincronizador = sincronizador(outlook)
        abreConfig(lee(), almacen, sincronizador)
        sincronizador.actualiza()
        esperaA { hay("Dev, 23 de diciembre") }
        val reintenta = compose.onNodeWithContentDescription("Reintentar Dev, 23 de diciembre")
        reintenta.performScrollTo().performClick()
        esperaA { sincronizador.vueltas == 2 && sincronizador.reintentando == null }
        reintenta.assertIsDisplayed()
        outlook.html = null
        reintenta.performClick()
        esperaA { !hay("Dev, 23 de diciembre") }
        inicio()
        compose.onNodeWithContentDescription("Dev, 16 por ver").assertIsDisplayed()
    }

    @Test
    fun `lo que llega con Config a la vista no deshace lo que se acaba de cambiar`() {
        val outlook = Outlook()
        outlook.correos = listOf(Correo("1", "ai-2026-12-23", "TLDR AI", hoy.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant()))
        almacen.conoce(listOf("AI", "Dev"))
        val sincronizador = sincronizador(outlook)
        abreConfig(lee(), almacen, sincronizador)
        sincronizador.actualiza()
        toca("Subir Dev")
        cambia("Dev")
        esperaA { sincronizador.vueltas == 1 }
        pasan(500)
        interruptor("Dev").assertIsOff()
        inicio()
        compose.onNodeWithContentDescription("AI, 16 por ver").assertIsDisplayed()
        assertEquals(listOf("Dev", "AI"), lee().todos.map { it.nombre })
    }

    @Test
    fun `los ajustes se conservan al cerrar la app`() {
        val preferencias = app.getSharedPreferences("ajustes", 0)
        Ajustes(preferencias).apply {
            assertEquals(listOf(false, true, 600, 0), listOf(patrocinios, aviso, hora, pasos))
            patrocinios = true
            aviso = false
            hora = 615
            pasos = 2
        }
        Ajustes(preferencias).apply { assertEquals(listOf(true, false, 615, 2), listOf(patrocinios, aviso, hora, pasos)) }
    }

    @Test
    fun `sin permiso de Android el aviso se ve apagado`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        abreConfig()
        interruptor("Aviso diario").assertIsOff()
    }

    // --- Interrumpir ---

    @Test
    fun `entrar y salir de Config sin esperar deja la última pantalla`() {
        muestra(ajustes = ajustes)
        repeat(2) {
            compose.onNodeWithContentDescription("Config").performClick()
            pasan(80)
            compose.onNodeWithText("Inicio").performClick()
            pasan(80)
        }
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
        compose.onNodeWithContentDescription("Config").performClick()
        pasan(80)
        compose.onNodeWithText("Guardado").performClick()
        pasan(1500)
        compose.onNodeWithText("Nada guardado").assertIsDisplayed()
    }

    @Test
    fun `un interruptor tocado a medio camino queda como el último toque`() {
        abreConfig()
        repeat(3) {
            interruptor("Dev").performClick()
            pasan(60)
        }
        pasan(500)
        interruptor("Dev").assertIsOff()
        inicio()
        assertEquals(0, compose.onAllNodes(hasContentDescription("Dev, 1 por ver")).fetchSemanticsNodes().size)
    }

    @Test
    fun `la hora se puede abrir y dejar a medio camino`() {
        abreConfig()
        repeat(2) {
            compose.onNodeWithContentDescription("Cambiar la hora del aviso, 10:00").performClick()
            pasan(80)
            atras()
            pasan(80)
        }
        pasan(500)
        interruptor("Dev").assertIsDisplayed()
        assertEquals(600, ajustes.hora)
    }
}
