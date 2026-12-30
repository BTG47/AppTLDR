package com.btg47.tldr.inicio

import android.app.Activity
import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.articulos.Vista
import com.btg47.tldr.articulos.carpetaDeImagenes
import com.btg47.tldr.correo.Aviso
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
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class InicioTest {
    @get:Rule
    val compose = createComposeRule()

    private val ai = Newsletter("ai", "AI")
    private val dev = Newsletter("dev", "Dev")
    private var vibraciones = 0
    private var conexiones = 0

    private fun noticia(id: Int, de: Newsletter, titulo: String) =
        Noticia(id, de, "Quick Links", "2 min", titulo, "Resumen de $titulo", "https://example.com/$id")

    private val revision = Revision(
        listOf(ai, dev),
        listOf(noticia(1, ai, "Alfa"), noticia(2, ai, "Beta"), noticia(3, ai, "Gama"), noticia(4, dev, "Delta")),
    )

    @Before
    fun relojControlado() {
        compose.mainClock.autoAdvance = false
    }

    private fun muestra(de: Revision = revision, almacen: Almacen? = null, sincronizador: Sincronizador? = null, vistas: Map<Int, Vista> = emptyMap()) {
        val cuenta = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                vibraciones++
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides cuenta) {
                Inicio(de, almacen = almacen, sincronizador = sincronizador, vistas = vistas, alConectar = { conexiones++ })
            }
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
    fun `al acabar el último mazo termina el día`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(2000)
        dedo { baja(); mueve(-170); detente(); up() }
        pasan(1500)
        compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("AI, listo").assertCountEquals(0)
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

    // --- El llavero ---

    private fun centro(descripcion: String) =
        compose.onNodeWithContentDescription(descripcion).getUnclippedBoundsInRoot().let { DpOffset((it.left + it.right) / 2, (it.top + it.bottom) / 2) }

    private fun TouchInjectionScope.en(lugar: DpOffset) = Offset(lugar.x.toPx(), lugar.y.toPx())

    private fun enLaMesa() {
        compose.onNodeWithText("¿Por dónde empiezas?").assertIsDisplayed()
        compose.onAllNodesWithText("Alfa").assertCountEquals(0)
        compose.onAllNodesWithText("Delta").assertCountEquals(0)
    }

    @Test
    fun `una etiqueta presionada no abre hasta soltarla`() {
        muestra()
        val enAI = centro("AI, 3 por ver")
        dedo { down(en(enAI)) }
        pasan(800)
        enLaMesa()
        dedo { up() }
        pasan(1500)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `sin soltar se puede pasar a otra etiqueta y se abre la última`() {
        muestra()
        val enAI = centro("AI, 3 por ver")
        val enDev = centro("Dev, 1 por ver")
        dedo { down(en(enAI)); advanceEventTime(250) }
        pasan(250)
        dedo { moveTo(en(enDev)) }
        pasan(400)
        enLaMesa()
        assertEquals("cambiar de etiqueta se siente", 1, vibraciones)
        dedo { up() }
        pasan(1500)
        quedan(1, enFrente = "Delta")
    }

    @Test
    fun `soltar fuera de las etiquetas cancela y la mesa se puede volver a usar`() {
        muestra()
        val enAI = centro("AI, 3 por ver")
        dedo { down(en(enAI)); advanceEventTime(250) }
        pasan(250)
        dedo { moveTo(Offset(200.dp.toPx(), 660.dp.toPx())); up() }
        pasan(1500)
        enLaMesa()
        dedo { down(en(enAI)); cancel() }
        pasan(1500)
        enLaMesa()
        abreAI()
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `un mazo que va de regreso se puede volver a abrir a medio camino`() {
        muestra()
        abreAI()
        compose.onNodeWithText("Inicio").performClick()
        pasan(200)
        // La etiqueta todavía ocupa el lugar de la tarjeta
        dedo { down(Offset(190.dp.toPx(), 420.dp.toPx())); up() }
        pasan(1500)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `una etiqueta que se toca mientras otra regresa se abre al terminar`() {
        muestra()
        val enDev = centro("Dev, 1 por ver")
        abreAI()
        compose.onNodeWithText("Inicio").performClick()
        // Casi llega: Dev ya se ve, a un paso de su lugar
        pasan(760)
        dedo { down(en(enDev)); up() }
        pasan(2000)
        quedan(1, enFrente = "Delta")
    }

    @Test
    fun `la tarjeta no responde al dedo hasta que su etiqueta llega a su lugar`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(150)
        dedo { baja(); mueve(170); detente(); up() }
        pasan(1500)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `un mazo terminado dice Listo y no se abre`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(1500)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("AI, listo").assertIsNotEnabled()
        val enAI = centro("AI, listo")
        dedo { down(en(enAI)); up() }
        pasan(1500)
        enLaMesa()
    }

    @Test
    fun `las etiquetas se abren sin gestos`() {
        muestra()
        compose.onNodeWithContentDescription("Dev, 1 por ver").performSemanticsAction(SemanticsActions.OnClick)
        pasan(1500)
        quedan(1, enFrente = "Delta")
    }

    private val ocho = (1..8).map { Newsletter("n$it", "N$it") }.let { todos ->
        Revision(todos, todos.mapIndexed { i, suyo -> noticia(i, suyo, "Titular ${i + 1}") })
    }

    @Test
    fun `con más de cinco se gira el globo y la última se alcanza`() {
        muestra(ocho)
        assertTrue("la octava ya se veía", centro("N8, 1 por ver").y > 832.dp)
        repeat(2) {
            dedo { down(Offset(200.dp.toPx(), 500.dp.toPx())); mueve(0, -300, pasos = 6, cada = 8); up() }
            pasan(1500)
            enLaMesa()
        }
        val enN8 = centro("N8, 1 por ver")
        assertEquals(402f + 2 * 92, enN8.y.value, 30f)
        dedo { down(en(enN8)); up() }
        pasan(1500)
        quedan(1, enFrente = "Titular 8")
    }

    @Test
    fun `el globo no se gira de más y regresa con resorte`() {
        muestra(ocho)
        val antes = centro("N1, 1 por ver").y.value
        dedo { down(Offset(200.dp.toPx(), 300.dp.toPx())); mueve(0, 200, pasos = 6, cada = 8) }
        pasan(32)
        assertTrue(centro("N1, 1 por ver").y.value - antes in 20f..90f)
        dedo { detente(); up() }
        pasan(1500)
        assertEquals(antes, centro("N1, 1 por ver").y.value, 1f)
    }

    @Test
    fun `sin animaciones enfocar y regresar también cambian al momento`() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f,
        )
        muestra()
        val enDev = centro("Dev, 1 por ver")
        dedo { down(en(centro("AI, 3 por ver"))); advanceEventTime(250); moveTo(en(enDev)); up() }
        pasan(32)
        compose.onNodeWithText("Delta").assertIsDisplayed()
        compose.onNodeWithText("Inicio").performClick()
        pasan(32)
        enLaMesa()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(32)
        compose.onNodeWithText("Alfa").assertIsDisplayed()
    }

    @Test
    fun `volver a la primera etiqueta sin soltar la abre, y cancelar después de cambiar no abre ninguna`() {
        muestra()
        val enAI = centro("AI, 3 por ver")
        val enDev = centro("Dev, 1 por ver")
        dedo { down(en(enAI)); advanceEventTime(250) }
        dedo { moveTo(en(enDev)) }
        pasan(120)
        dedo { cancel() }
        pasan(1500)
        enLaMesa()
        dedo { down(en(enAI)); advanceEventTime(250) }
        dedo { moveTo(en(enDev)) }
        pasan(120)
        dedo { moveTo(en(enAI)); up() }
        pasan(1500)
        quedan(3, enFrente = "Alfa")
    }

    private fun alturaDeN1() = centro("N1, 1 por ver").y.value

    @Test
    fun `el dedo detiene el globo que venía girando y lo sigue desde ahí`() {
        muestra(ocho)
        dedo { down(Offset(200.dp.toPx(), 500.dp.toPx())); mueve(0, -60, pasos = 4, cada = 8); up() }
        pasan(64)
        dedo { down(Offset(200.dp.toPx(), 400.dp.toPx())) }
        pasan(16)
        val detenido = alturaDeN1()
        pasan(400)
        assertEquals("siguió girando", detenido, alturaDeN1(), .5f)
        dedo { cancel() }
        pasan(1500)
        enLaMesa()
    }

    @Test
    fun `el globo atrapado mientras regresa del límite no brinca`() {
        muestra(ocho)
        dedo { down(Offset(200.dp.toPx(), 300.dp.toPx())); mueve(0, 200, pasos = 6, cada = 8); detente(); up() }
        pasan(32)
        dedo { down(Offset(200.dp.toPx(), 400.dp.toPx())) }
        pasan(16)
        val atrapado = alturaDeN1()
        dedo { mueve(0, 20, pasos = 1) }
        pasan(16)
        assertEquals(atrapado + 6, alturaDeN1(), 2f)
        dedo { cancel() }
        pasan(1500)
        assertEquals("regresa a su límite", 218f, alturaDeN1(), 30f)
    }

    @Test
    fun `tocar el globo no abre ni enfoca nada`() {
        muestra()
        dedo { down(Offset(10.dp.toPx(), 330.dp.toPx())); up() }
        pasan(3000)
        enLaMesa()
        abreAI()
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `los botones de la tarjeta no deciden mientras no se ve`() {
        muestra()
        compose.onNodeWithContentDescription("AI, 3 por ver").performClick()
        pasan(150)
        compose.onNodeWithContentDescription("Guardar Alfa").performClick()
        compose.onNodeWithText("Después").performClick()
        pasan(1500)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `se puede regresar mientras se reparte la tarjeta y volver a abrir su mazo`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(740)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        enLaMesa()
        compose.onNodeWithContentDescription("Dev, 1 por ver").performClick()
        pasan(1500)
        quedan(1, enFrente = "Delta")
    }

    // --- Deshacer ---

    private fun guarda() = dedo { baja(); mueve(170); detente(); up() }

    private fun elimina() = dedo { baja(); mueve(-170); detente(); up() }

    private fun deshace(que: String) = compose.onNodeWithContentDescription("Deshacer $que").performClick()

    private fun sinDeshacer() = compose.onAllNodesWithText("Deshacer").assertCountEquals(0)

    @Test
    fun `deshacer regresa la tarjeta al frente y vuelve a contarla`() {
        muestra()
        abreAI()
        sinDeshacer()
        guarda()
        pasan(1000)
        quedan(2, enFrente = "Beta")
        deshace("guardar")
        pasan(1000)
        quedan(3, enFrente = "Alfa")
        sinDeshacer()
        elimina()
        pasan(1000)
        deshace("eliminar")
        pasan(1000)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `deshacer dura cinco segundos`() {
        muestra()
        abreAI()
        guarda()
        pasan(4700)
        compose.onNodeWithText("Deshacer").assertIsDisplayed()
        pasan(500)
        sinDeshacer()
        quedan(2, enFrente = "Beta")
    }

    @Test
    fun `solo se deshace la última acción y cada una tiene sus cinco segundos`() {
        muestra()
        abreAI()
        guarda()
        pasan(4000)
        elimina()
        pasan(4000)
        deshace("eliminar")
        pasan(1000)
        quedan(2, enFrente = "Beta")
        sinDeshacer()
    }

    @Test
    fun `Después no se deshace y deja firme lo anterior`() {
        muestra()
        abreAI()
        guarda()
        pasan(1000)
        dedo { baja(); mueve(0, -200); detente(); up() }
        pasan(1000)
        sinDeshacer()
        quedan(2, enFrente = "Gama")
    }

    @Test
    fun `una tarjeta que todavía va saliendo regresa desde donde está`() {
        muestra()
        abreAI()
        val reposo = izquierdaDe("Alfa")
        guarda()
        pasan(100)
        deshace("guardar")
        pasan(16)
        // Ni en su lugar ni desde fuera de la pantalla, a 420 dp
        assertTrue("brincó", izquierdaDe("Alfa") - reposo in 100.dp..400.dp)
        pasan(1000)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `se puede deshacer a medio relevo`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(300)
        deshace("guardar")
        pasan(1500)
        compose.onAllNodesWithText("Delta").assertCountEquals(0)
        quedan(1, enFrente = "Gama")
    }

    @Test
    fun `deshacer con el mazo siguiente ya abierto regresa al anterior`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(2000)
        deshace("guardar")
        pasan(1500)
        quedan(1, enFrente = "Gama")
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("AI, 1 por ver").assertIsDisplayed()
        compose.onNodeWithContentDescription("Dev, 1 por ver").assertIsDisplayed()
    }

    @Test
    fun `deshacer desde la mesa vuelve a abrir su mazo`() {
        muestra()
        abreAI()
        guarda()
        pasan(500)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        deshace("guardar")
        pasan(1500)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `deshacer a medio regreso a la mesa trae la tarjeta correcta`() {
        muestra()
        abreAI()
        guarda()
        pasan(500)
        compose.onNodeWithText("Inicio").performClick()
        pasan(100)
        deshace("guardar")
        pasan(1500)
        quedan(3, enFrente = "Alfa")
        guarda()
        pasan(1000)
        quedan(2, enFrente = "Beta")
    }

    @Test
    fun `deshacer mientras se abre otro mazo regresa al suyo`() {
        muestra()
        abreAI()
        guarda()
        pasan(500)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        compose.onNodeWithContentDescription("Dev, 1 por ver").performClick()
        pasan(150)
        deshace("guardar")
        pasan(3000)
        compose.onAllNodesWithText("Delta").assertCountEquals(0)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `la última de todas también se puede deshacer`() {
        muestra(Revision(listOf(ai), listOf(noticia(1, ai, "Alfa"))))
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        elimina()
        pasan(1500)
        compose.onNodeWithText("Terminaste\npor hoy").assertIsDisplayed()
        deshace("eliminar")
        pasan(1500)
        quedan(1, enFrente = "Alfa")
    }

    @Test
    fun `sin animaciones deshacer también funciona y también vence`() {
        Settings.Global.putFloat(
            ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f,
        )
        muestra()
        abreAI()
        guarda()
        pasan(100)
        deshace("guardar")
        pasan(100)
        quedan(3, enFrente = "Alfa")
        guarda()
        pasan(4500)
        compose.onNodeWithText("Deshacer").assertIsDisplayed()
        pasan(600)
        sinDeshacer()
    }

    @Test
    fun `la tarjeta que regresa se puede atrapar, soltar y volver a decidir a medio camino`() {
        muestra()
        abreAI()
        val reposo = izquierdaDe("Alfa")
        guarda()
        pasan(1000)
        deshace("guardar")
        pasan(100)
        dedo { baja() }
        pasan(16)
        val atrapada = izquierdaDe("Alfa")
        assertTrue("ya había llegado", atrapada - reposo > 20.dp)
        pasan(200)
        assertEquals(atrapada.value, izquierdaDe("Alfa").value, 1f)
        dedo { cancel() }
        pasan(1000)
        assertEquals(reposo.value, izquierdaDe("Alfa").value, 1f)
        guarda()
        pasan(100)
        deshace("guardar")
        pasan(100)
        compose.onNodeWithContentDescription("Eliminar Alfa").performClick()
        pasan(100)
        deshace("eliminar")
        pasan(1000)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `Inicio interrumpe el regreso al mazo anterior`() {
        muestra()
        abreAI()
        acabaAI()
        pasan(2000)
        deshace("guardar")
        pasan(100)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        enLaMesa()
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        quedan(1, enFrente = "Gama")
    }

    @Test
    fun `deshacer con un dedo sobre la tarjeta siguiente no la expande ni la mueve`() {
        muestra(Revision(listOf(ai), larga.mazo(ai).reversed()))
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(1500)
        guarda()
        pasan(1000)
        dedo { baja() }
        pasan(100)
        compose.onNodeWithContentDescription("Deshacer guardar").performSemanticsAction(SemanticsActions.OnClick)
        pasan(100)
        dedo { up() }
        pasan(1000)
        quedan(2, enFrente = "Corta")
        guarda()
        pasan(1000)
        compose.onNodeWithText("Leer más").assertIsDisplayed()
        quedan(1, enFrente = "Larga")
    }

    // --- Lo que se conserva, el artículo y el resumen largo ---

    @Test
    fun `lo decidido y lo deshecho en el mazo se conservan`() {
        val almacen = Almacen(ApplicationProvider.getApplicationContext(), archivo = null)
        val hoy = LocalDate.now()
        val extraidas = listOf("Alfa", "Beta", "Gama").map { NoticiaExtraida(it, "2 minute read", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")) }
        almacen.agrega("correo", Edicion("AI", hoy, extraidas))
        fun lee() = runBlocking { almacen.lee(hoy) }
        muestra(lee(), almacen)
        abreAI()
        guarda()
        pasan(1000)
        elimina()
        pasan(1000)
        deshace("eliminar")
        pasan(1000)
        dedo { baja(); mueve(0, -200); detente(); up() }
        pasan(1000)
        assertEquals(listOf("Gama", "Beta"), lee().mazo(ai).map { it.titulo })
        almacen.cierra()
    }

    @Test
    fun `abrir el artículo usa una pestaña del navegador y no decide`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val web = IntentFilter(Intent.ACTION_VIEW).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addCategory(Intent.CATEGORY_BROWSABLE)
            addDataScheme("http")
        }
        val navegador = ComponentName("navegador.de.prueba", "Pestana")
        shadowOf(app.packageManager).run {
            addActivityIfNotPresent(navegador)
            addIntentFilterForActivity(navegador, web)
        }
        muestra()
        abreAI()
        compose.onAllNodesWithText("Abrir artículo")[0].performClick()
        pasan(500)
        val abierta = shadowOf(app).nextStartedActivity
        assertEquals("https://example.com/1", abierta.dataString)
        assertEquals("se la puede quedar otra app", "navegador.de.prueba", abierta.`package`)
        assertTrue("no es una pestaña dentro de la app", abierta.hasExtra("android.support.customtabs.extra.SESSION"))
        quedan(3, enFrente = "Alfa")
        sinDeshacer()
    }

    /** El color de un punto de la imagen de la tarjeta de enfrente, lejos de la palabra que hace de respaldo. */
    private fun colorDeLaImagen(): Color {
        val pixeles = compose.onRoot().captureToImage().toPixelMap()
        val densidad = compose.density.density
        return pixeles[(330 * densidad).toInt(), (altoDeLaImagen().value * densidad).toInt()]
    }

    /** La imagen de la noticia 1, toda blanca. */
    private fun guardaImagen() {
        val carpeta = ApplicationProvider.getApplicationContext<Application>().carpetaDeImagenes.apply { mkdirs() }
        File(carpeta, "1.webp").outputStream().use {
            Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
                .compress(Bitmap.CompressFormat.WEBP_LOSSY, 90, it)
        }
    }

    /** Poco abajo de la orilla de arriba de la tarjeta. */
    private fun altoDeLaImagen() = compose.onNodeWithText("Alfa").getUnclippedBoundsInRoot().top - 200.dp

    @Test
    fun `la imagen y el link final llegan con la tarjeta ya abierta, sin moverla`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        guardaImagen()
        val vistas = mutableStateMapOf<Int, Vista>()
        muestra(vistas = vistas)
        abreAI()
        val sinImagen = colorDeLaImagen()
        vistas[1] = Vista("https://example.org/final", "1.webp")
        esperaA { colorDeLaImagen().luminance() > sinImagen.luminance() + .1f }
        pasan(500)
        compose.onAllNodesWithText("Abrir artículo")[0].performClick()
        pasan(500)
        assertEquals("https://example.org/final", shadowOf(app).nextStartedActivity.dataString)
        quedan(3, enFrente = "Alfa")
    }

    @Test
    fun `mientras aparece la imagen se puede arrastrar, decidir, deshacer y regresar a la mesa`() {
        guardaImagen()
        val vistas = mutableStateMapOf<Int, Vista>()
        muestra(vistas = vistas)
        abreAI()
        val sinImagen = colorDeLaImagen()
        // Llega con el dedo en la tarjeta, que no se suelta
        dedo { baja(); mueve(60) }
        pasan(32)
        val arrastrada = izquierdaDe("Alfa")
        vistas[1] = Vista("https://example.org/final", "1.webp")
        esperaA { colorDeLaImagen().luminance() > sinImagen.luminance() + .02f }
        assertEquals(arrastrada.value, izquierdaDe("Alfa").value, 1f)
        // Se decide y se deshace a medio aparecer
        dedo { mueve(110); detente(); up() }
        pasan(100)
        deshace("guardar")
        pasan(1000)
        assertTrue("al deshacer perdió su imagen", colorDeLaImagen().luminance() > sinImagen.luminance() + .1f)
        // Se quita y vuelve a llegar mientras se regresa a la mesa
        vistas -= 1
        pasan(100)
        vistas[1] = Vista("https://example.org/final", "1.webp")
        pasan(50)
        compose.onNodeWithText("Inicio").performClick()
        pasan(1500)
        abreAI()
        quedan(3, enFrente = "Alfa")
        assertTrue("al volver perdió su imagen", colorDeLaImagen().luminance() > sinImagen.luminance() + .1f)
    }

    @Test
    fun `una imagen que ya no existe deja el respaldo y la tarjeta se puede decidir`() {
        muestra(vistas = mapOf(1 to Vista("https://example.org/final", "no-existe.webp")))
        abreAI()
        guarda()
        pasan(1000)
        quedan(2, enFrente = "Beta")
    }

    private val larga = Revision(
        listOf(ai),
        listOf(noticia(1, ai, "Larga").copy(resumen = "Un resumen que no cabe en la tarjeta. ".repeat(40)), noticia(2, ai, "Corta")),
    )

    private fun abreLarga() {
        muestra(larga)
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(1500)
        compose.onNodeWithText("Leer más").performClick()
        pasan(500)
    }

    @Test
    fun `Leer más solo aparece si el resumen no cabe`() {
        muestra(larga)
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(1500)
        compose.onNodeWithText("Leer más").assertIsDisplayed()
        guarda()
        pasan(1000)
        compose.onAllNodesWithText("Leer más").assertCountEquals(0)
    }

    @Test
    fun `expandida, arriba y abajo recorren el texto y no deciden`() {
        abreLarga()
        val arriba = { compose.onNodeWithText("Larga").getUnclippedBoundsInRoot().top }
        val antes = arriba()
        dedo { baja(); mueve(0, -200); detente(); up() }
        pasan(1000)
        assertTrue("no se recorrió", antes - arriba() > 100.dp)
        compose.onNodeWithText("2").assertIsDisplayed()
    }

    @Test
    fun `expandida, deslizar a los lados y los botones deciden`() {
        abreLarga()
        guarda()
        pasan(1000)
        quedan(1, enFrente = "Corta")
        deshace("guardar")
        pasan(1000)
        compose.onNodeWithContentDescription("Eliminar Larga").performClick()
        pasan(1000)
        quedan(1, enFrente = "Corta")
    }

    // --- El correo ---

    /** Bandeja de mentiras: cuenta cuántas veces se consulta. */
    private inner class Bandeja(val token: String? = "token") : Buzon, Cuenta {
        @Volatile var consultas = 0

        @Volatile var correos = emptyList<Correo>()
        override fun direccion() = token?.let { "usuario@example.com" }
        override fun token() = token
        override suspend fun conecta(pantalla: Activity) = true
        override fun correos(token: String, desde: Instant) = correos.also { consultas++ }
        var html: String? = null
        override fun html(token: String, correo: Correo) = html ?: javaClass.getResource("/correos/${correo.idGraph}.html")!!.readText()
        override fun mueveAEliminados(token: String, correo: Correo) = Unit
    }

    private var dia = LocalDate.of(2026, 12, 23)
    private val almacen by lazy { Almacen(ApplicationProvider.getApplicationContext(), archivo = null) }

    private fun conBandeja(bandeja: Bandeja, de: Revision = revision): Sincronizador {
        val preferencias = ApplicationProvider.getApplicationContext<Application>().getSharedPreferences("prueba", 0)
        val sincronizador = Sincronizador(almacen, bandeja, bandeja, preferencias, MainScope()) { dia }
        muestra(de, almacen, sincronizador)
        return sincronizador
    }

    private fun esperaA(que: () -> Boolean) {
        repeat(200) {
            pasan(32)
            if (que()) return
            Thread.sleep(10)
        }
        throw AssertionError("No pasó lo que se esperaba")
    }

    /** Desde el encabezado, donde no hay etiquetas. */
    private fun TouchInjectionScope.bajaFuera() = down(Offset(190.dp.toPx(), 130.dp.toPx()))

    private val vacia = Revision(emptyList(), emptyList())

    @Test
    fun `jalar fuera de las etiquetas actualiza una vez, y solo al soltar pasado el punto`() {
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, vacia)
        dedo { bajaFuera(); mueve(0, 80); detente(); up() }
        pasan(500)
        assertEquals(0, vibraciones)
        dedo { bajaFuera(); mueve(0, 200) }
        pasan(100)
        assertEquals(1, vibraciones)
        assertEquals(0, bandeja.consultas)
        dedo { up() }
        esperaA { sincronizador.vueltas == 1 }
        assertEquals(1, bandeja.consultas)
    }

    @Test
    fun `jalar y regresar, o que Android cancele, no actualiza, y se puede volver a jalar`() {
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, vacia)
        dedo { bajaFuera(); mueve(0, 200); mueve(0, -180); up() }
        pasan(50)
        // A medio regreso de la cinta
        dedo { bajaFuera(); mueve(0, 200); cancel() }
        pasan(50)
        assertEquals(null, sincronizador.aviso)
        dedo { bajaFuera(); mueve(0, 200); up() }
        esperaA { sincronizador.vueltas == 1 }
        assertEquals(1, bandeja.consultas)
    }

    @Test
    fun `mover el dedo hacia abajo desde una etiqueta la enfoca y no actualiza`() {
        val bandeja = Bandeja()
        // Con la base vacía, la mesa se volvería a armar sin etiquetas en cuanto se leyera
        for (newsletter in listOf("AI", "Dev")) {
            val noticia = NoticiaExtraida("Una de $newsletter", "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links"))
            almacen.agrega(newsletter, Edicion(newsletter, dia, listOf(noticia)))
        }
        conBandeja(bandeja, runBlocking { almacen.lee(dia) })
        // Sobre la etiqueta de AI
        dedo { down(Offset(190.dp.toPx(), 330.dp.toPx())); mueve(0, 200); mueve(150, 200); up() }
        pasan(500)
        // La vibración es la de pasar a la etiqueta de Dev
        assertEquals(1, vibraciones)
        assertEquals(0, bandeja.consultas)
    }

    @Test
    fun `sin conectar, la cinta pide conectar Outlook y se toca`() {
        val sincronizador = conBandeja(Bandeja(token = null), vacia)
        sincronizador.actualiza()
        esperaA { sincronizador.aviso == Aviso.SinConectar }
        compose.onNodeWithText("Aún no hay noticias").assertIsDisplayed()
        compose.onNodeWithContentDescription("Conectar Outlook").performClick()
        assertEquals(1, conexiones)
    }

    @Test
    fun `las noticias que llegan aparecen en la mesa`() {
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, vacia)
        bandeja.correos = listOf(Correo("1", "ai-2026-12-23", "TLDR AI", Instant.parse("2026-12-23T14:00:00Z")))
        sincronizador.actualiza()
        esperaA { compose.onAllNodesWithContentDescription("AI, 16 por ver").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `un newsletter nuevo no interrumpe el mazo abierto y aparece al regresar a la mesa`() {
        val bandeja = Bandeja()
        almacen.agrega("0", Edicion("AI", dia, listOf(NoticiaExtraida("Alfa", "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")))))
        val sincronizador = conBandeja(bandeja, runBlocking { almacen.lee(dia) })
        compose.onNodeWithContentDescription("AI, 1 por ver").performClick()
        pasan(1500)
        bandeja.correos = listOf(Correo("1", "dev-2026-12-23", "TLDR Dev", Instant.parse("2026-12-23T14:00:00Z")))
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 1 }
        pasan(1000)
        quedan(1, enFrente = "Alfa")
        compose.onNodeWithText("Inicio").performClick()
        esperaA { compose.onAllNodesWithContentDescription("Dev, 16 por ver").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `lo que llega a un mazo abierto va al final y no regresa lo decidido`() {
        almacen.agrega("0", Edicion("AI", dia, listOf("Alfa", "Beta").map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")) }))
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, runBlocking { almacen.lee(dia) })
        compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
        pasan(1500)
        dedo { baja(); mueve(170); detente(); up() }
        pasan(1000)
        bandeja.correos = listOf(Correo("1", "ai-2026-12-23", "TLDR AI", Instant.parse("2026-12-23T14:00:00Z")))
        sincronizador.actualiza()
        esperaA { compose.onAllNodesWithText("17").fetchSemanticsNodes().isNotEmpty() }
        pasan(1000)
        quedan(17, enFrente = "Beta")
    }

    private fun esperaEtiqueta(descripcion: String) =
        esperaA { compose.onAllNodesWithContentDescription(descripcion).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `al día siguiente ya no están las de ayer, aunque la app siga abierta y no haya correos nuevos`() {
        almacen.agrega("0", Edicion("AI", dia.minusDays(1), listOf(NoticiaExtraida("Vieja", "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")))))
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, runBlocking { almacen.lee(dia) })
        bandeja.correos = listOf(Correo("1", "ai-2026-12-23", "TLDR AI", Instant.parse("2026-12-23T14:00:00Z")))
        sincronizador.actualiza()
        esperaEtiqueta("AI, 16 por ver")
        dia = dia.plusDays(1)
        sincronizador.actualiza()
        esperaEtiqueta("AI, listo")
    }

    /** Llega un newsletter nuevo mientras se hace [algo] en la mesa; no aparece hasta que [termina]. */
    private fun llegaDevMientras(algo: () -> Unit, termina: () -> Unit) {
        almacen.agrega("0", Edicion("AI", dia, listOf("Alfa", "Beta").map { NoticiaExtraida(it, "Website", "Resumen", "https://example.com", Seccion("⚡", "Quick Links")) }))
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, runBlocking { almacen.lee(dia) })
        bandeja.correos = listOf(Correo("1", "dev-2026-12-23", "TLDR Dev", Instant.parse("2026-12-23T14:00:00Z")))
        algo()
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 1 }
        repeat(10) {
            pasan(32)
            Thread.sleep(10)
        }
        compose.onAllNodesWithContentDescription("Dev, 16 por ver").assertCountEquals(0)
        termina()
        esperaEtiqueta("Dev, 16 por ver")
    }

    @Test
    fun `un newsletter nuevo espera a que se suelte la mesa`() =
        llegaDevMientras({ dedo { bajaFuera(); mueve(0, 90) } }, { dedo { cancel() } })

    @Test
    fun `un newsletter nuevo espera a que se suelte la etiqueta`() =
        llegaDevMientras({ dedo { down(Offset(190.dp.toPx(), 402.dp.toPx())) } }, { dedo { cancel() } })

    @Test
    fun `un newsletter nuevo espera a que venza Deshacer`() = llegaDevMientras(
        {
            compose.onNodeWithContentDescription("AI, 2 por ver").performClick()
            pasan(1500)
            guarda()
            pasan(300)
            compose.onNodeWithText("Inicio").performClick()
            pasan(1200)
        },
        { pasan(5000) },
    )

    @Test
    fun `sin noticias, la mesa distingue si todavía busca, si no llegó nada y si algo falló`() {
        val bandeja = Bandeja()
        val sincronizador = conBandeja(bandeja, vacia)
        compose.onNodeWithText("Buscando noticias…").assertIsDisplayed()
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 1 }
        compose.onNodeWithText("Hoy no han llegado noticias").assertIsDisplayed()
        bandeja.correos = listOf(Correo("1", "no-existe", "Otro remitente", Instant.parse("2026-12-23T14:00:00Z")))
        bandeja.html = "<p>Otra cosa</p>"
        sincronizador.actualiza()
        esperaA { sincronizador.vueltas == 2 }
        compose.onAllNodesWithText("Hoy no han llegado noticias").assertCountEquals(0)
        compose.onNodeWithText("Llegó un correo de TLDR que la app no entiende. Puedes leerlo en Outlook.").assertIsDisplayed()
    }

    @Test
    fun `un aviso de duda no hace pensar que falta conectar Outlook`() {
        assertEquals("Hoy no han llegado noticias", vacia(vacia, Aviso.ConDudas, buscando = false).first)
    }

    @Test
    fun `con newsletters pero nada por ver, la mesa no pregunta por dónde empezar`() {
        muestra(Revision(listOf(ai, dev), emptyList(), listOf(EnEspera(noticia(9, ai, "Vieja"), 3))))
        compose.onNodeWithText("No hay noticias por ver").assertIsDisplayed()
    }
}
