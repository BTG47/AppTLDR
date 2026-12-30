package com.btg47.tldr.inicio

import android.Manifest
import android.app.Activity
import android.app.Application
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.TouchInjectionScope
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.correo.Buzon
import com.btg47.tldr.correo.Correo
import com.btg47.tldr.correo.Cuenta
import com.btg47.tldr.correo.FallaOutlook
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.MainScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PrimeraVezTest {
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
        compose.mainClock.autoAdvance = false
    }

    private fun muestra(de: Revision = revision, ajustes: Ajustes, almacen: Almacen? = null, sincronizador: Sincronizador? = null, alConectar: () -> Unit = {}) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides cuenta, LocalLifecycleOwner provides dueno) {
                Inicio(de, almacen, sincronizador, ajustes = ajustes, alConectar = alConectar)
            }
        }
        pasan(500)
    }

    /** Para salir de la app y volver a ella. */
    private val dueno = object : LifecycleOwner {
        override val lifecycle get() = ciclo
    }
    private val ciclo: LifecycleRegistry by lazy { LifecycleRegistry(dueno).apply { currentState = Lifecycle.State.RESUMED } }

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

    private val ajustes = Ajustes()

    private fun dedo(gesto: TouchInjectionScope.() -> Unit) = compose.onRoot().performTouchInput(gesto)

    private fun desliza(x: Int) {
        dedo { down(Offset(190.dp.toPx(), 420.dp.toPx())); mueve(x); detente(); up() }
        pasan(1000)
    }

    private fun enPaso(titulo: String) = compose.onNodeWithText(titulo).assertIsDisplayed()

    /** Los permisos que se pidieron a Android. */
    private fun pedidos() = generateSequence { shadowOf(app).nextStartedActivity }.map { it.action }.toList()

    @Test
    fun `sin conectar Outlook no se avanza, y conectado se desliza para seguir`() {
        val outlook = Outlook()
        outlook.sesion = { null }
        val sincronizador = sincronizador(outlook)
        var conexiones = 0
        muestra(Revision(emptyList(), emptyList()), ajustes, almacen, sincronizador = sincronizador, alConectar = { conexiones++ })
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 1 }
        desliza(180)
        enPaso("Conecta tu Outlook")
        desliza(-180)
        enPaso("Conecta tu Outlook")
        assertEquals(0, ajustes.pasos)
        compose.onNodeWithText("Conectar Outlook").performClick()
        pasan(100)
        assertEquals(1, conexiones)
        outlook.sesion = { "token" }
        sincronizador.actualiza()
        esperaA { hay("Outlook conectado") }
        pasan(1000)
        // La izquierda no salta el único paso obligatorio
        desliza(-180)
        enPaso("Outlook conectado")
        desliza(180)
        enPaso("Un aviso al día")
        assertEquals(1, ajustes.pasos)
    }

    @Test
    fun `si no se pudo conectar lo dice, y se puede volver a intentar`() {
        val outlook = object : Buzon, Cuenta {
            override fun direccion() = null
            override fun token() = null
            override suspend fun conecta(pantalla: Activity): Boolean = throw FallaOutlook("server_error")
            override fun correos(token: String, desde: Instant) = emptyList<Correo>()
            override fun html(token: String, correo: Correo) = ""
            override fun mueveAEliminados(token: String, correo: Correo) = Unit
        }
        val sincronizador = Sincronizador(almacen, outlook, outlook, app.getSharedPreferences("prueba", 0), MainScope()) { hoy }
        val pantalla = org.robolectric.Robolectric.buildActivity(Activity::class.java).get()
        muestra(Revision(emptyList(), emptyList()), ajustes, almacen, sincronizador = sincronizador, alConectar = { sincronizador.conecta(pantalla) })
        compose.onNodeWithText("Conectar Outlook").performClick()
        esperaA { hay("No se pudo conectar Outlook. Vuelve a intentarlo.") }
        compose.onNodeWithText("Conectar Outlook").assertIsDisplayed()
    }

    @Test
    fun `los demás pasos se pueden dejar, y al final la mesa queda con mi orden`() {
        muestra(ajustes = ajustes)
        desliza(180)
        desliza(-180)
        assertEquals(false, ajustes.aviso)
        enPaso("Que no se duerma")
        compose.onNodeWithContentDescription("Ahora no").performClick()
        pasan(1000)
        enPaso("¿Qué lees primero?")
        assertEquals(emptyList<String?>(), pedidos())
        compose.onNodeWithContentDescription("Subir InfoSec").performClick()
        pasan(100)
        compose.onNodeWithContentDescription("Subir InfoSec").performClick()
        pasan(500)
        // Aquí la izquierda no es "Ahora no"
        desliza(-180)
        enPaso("¿Qué lees primero?")
        compose.onNodeWithText("Empezar").performClick()
        pasan(1500)
        val arriba = { que: String -> compose.onNodeWithContentDescription("$que, 1 por ver").getUnclippedBoundsInRoot().top }
        assertTrue(arriba("InfoSec") < arriba("AI") && arriba("AI") < arriba("Dev"))
        assertEquals(4, ajustes.pasos)
        // Las cuñas vuelven a ser las de siempre
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        desliza(170)
        compose.onNodeWithContentDescription("Deshacer guardar").assertIsDisplayed()
    }

    private fun quitaElLimite() = shadowOf(app.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(app.packageName, true)

    private fun vuelveALaApp() {
        compose.runOnUiThread {
            ciclo.currentState = Lifecycle.State.STARTED
            ciclo.currentState = Lifecycle.State.RESUMED
        }
        pasan(1000)
    }

    @Test
    fun `el botón pide el permiso y la tarjeta espera, y al tenerlo tampoco se pasa sola`() {
        ajustes.pasos = 2
        muestra(ajustes = ajustes)
        compose.onNodeWithText("Quitar el límite").performClick()
        pasan(1000)
        assertEquals(listOf(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS), pedidos())
        enPaso("Que no se duerma")
        // Volver sin darlo la deja igual
        vuelveALaApp()
        enPaso("Que no se duerma")
        quitaElLimite()
        vuelveALaApp()
        enPaso("Sin límite de batería")
        // Tocar el botón solo enseña hacia dónde se desliza
        compose.onNodeWithText("Listo, desliza").performClick()
        pasan(1500)
        enPaso("Sin límite de batería")
        assertEquals(2, ajustes.pasos)
        desliza(180)
        enPaso("¿Qué lees primero?")
        assertEquals(emptyList<String?>(), pedidos())
    }

    @Test
    fun `deslizar a la derecha sin el permiso lo pide y la tarjeta regresa, y se puede repetir`() {
        ajustes.pasos = 2
        muestra(ajustes = ajustes)
        repeat(2) {
            desliza(180)
            enPaso("Que no se duerma")
            assertEquals(1, pedidos().size)
        }
        desliza(-180)
        enPaso("¿Qué lees primero?")
    }

    @Test
    fun `con los avisos permitidos se sigue deslizando o con Seguir`() {
        ajustes.pasos = 1
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        muestra(ajustes = ajustes)
        enPaso("Avisos permitidos")
        compose.onNodeWithContentDescription("Seguir").performClick()
        pasan(1000)
        enPaso("Que no se duerma")
        assertEquals(true, ajustes.aviso)
    }

    @Test
    fun `una tarjeta que no pasa el punto, o cuyo gesto se cancela, regresa y se puede volver a usar`() {
        ajustes.pasos = 1
        muestra(ajustes = ajustes)
        val izquierda = { compose.onNodeWithText("Un aviso al día").getUnclippedBoundsInRoot().left.value }
        val reposo = izquierda()
        desliza(80)
        assertEquals(reposo, izquierda(), 1f)
        dedo { down(Offset(190.dp.toPx(), 420.dp.toPx())); mueve(160); cancel() }
        pasan(60)
        assertTrue("ya había llegado", izquierda() - reposo > 5)
        // Se atrapa a medio regreso
        desliza(-300)
        enPaso("Que no se duerma")
    }

    @Test
    fun `arriba y abajo no deciden ni mueven la tarjeta`() {
        ajustes.pasos = 1
        muestra(ajustes = ajustes)
        dedo { down(Offset(190.dp.toPx(), 420.dp.toPx())); repeat(6) { moveBy(Offset(0f, -40.dp.toPx())) }; up() }
        pasan(1000)
        enPaso("Un aviso al día")
        assertEquals(1, ajustes.pasos)
    }

    @Test
    fun `los pasos siguientes responden aunque el anterior vaya saliendo`() {
        ajustes.pasos = 1
        muestra(ajustes = ajustes)
        repeat(2) {
            dedo { down(Offset(190.dp.toPx(), 420.dp.toPx())); mueve(-180); up() }
            pasan(48)
        }
        pasan(1000)
        enPaso("¿Qué lees primero?")
    }

    @Test
    fun `sin animaciones los pasos avanzan igual`() {
        sinAnimaciones()
        muestra(ajustes = ajustes)
        compose.onNodeWithContentDescription("Seguir").performClick()
        pasan(100)
        repeat(2) {
            compose.onNodeWithContentDescription("Ahora no").performClick()
            pasan(100)
        }
        compose.onNodeWithText("Empezar").performClick()
        pasan(100)
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `la tarjeta se puede atrapar mientras se asoma al conectar`() {
        val outlook = Outlook()
        val sincronizador = sincronizador(outlook)
        muestra(Revision(emptyList(), emptyList()), ajustes, almacen, sincronizador = sincronizador)
        sincronizador.actualiza()
        esperaA { hay("Outlook conectado") }
        pasan(48)
        desliza(180)
        enPaso("Un aviso al día")
    }

    @Test
    fun `al terminar, un mazo se puede abrir aunque la mesa vaya llegando`() {
        ajustes.pasos = 3
        muestra(ajustes = ajustes)
        compose.onNodeWithText("Empezar").performClick()
        pasan(80)
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        compose.onNodeWithText("Alfa").assertIsDisplayed()
    }
}
