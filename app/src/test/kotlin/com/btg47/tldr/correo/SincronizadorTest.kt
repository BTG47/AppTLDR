package com.btg47.tldr.correo

import android.app.Activity
import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class SincronizadorTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val almacen = Almacen(app, archivo = null)
    private var hoy = LocalDate.of(2026, 12, 23)

    private var token: () -> String? = { "token" }
    private var conecta: suspend () -> Boolean = { true }
    private var bandeja: () -> List<Correo> = { emptyList() }
    private var html: (Correo) -> String = { javaClass.getResource("/correos/${it.idGraph}.html")!!.readText() }
    private var mueve: (Correo) -> Unit = {}
    private val movidos = mutableListOf<String>()
    private val leidos = mutableListOf<String>()
    private var desde: Instant? = null

    private val cuenta = object : Cuenta {
        override fun direccion() = this@SincronizadorTest.token()?.let { "usuario@example.com" }
        override fun token() = this@SincronizadorTest.token()
        override suspend fun conecta(pantalla: Activity) = this@SincronizadorTest.conecta()
    }
    private val buzon = object : Buzon {
        override fun correos(token: String, desde: Instant) = bandeja().also { this@SincronizadorTest.desde = desde }
        override fun html(token: String, correo: Correo) = html(correo).also { leidos += correo.id }
        override fun mueveAEliminados(token: String, correo: Correo) = mueve(correo).also { movidos += correo.id }
    }

    private fun nuevo() = Sincronizador(almacen, buzon, cuenta, app.getSharedPreferences("prueba", 0), MainScope()) { hoy }
    private val sincronizador = nuevo()

    private val ai = Correo("1", "ai-2026-12-23", "TLDR AI", Instant.parse("2026-12-23T14:00:00Z"))
    private val dev = Correo("2", "dev-2026-12-23", "TLDR Dev", Instant.parse("2026-12-23T14:00:00Z"))
    private val deAyer = Correo("3", "infosec-2026-12-22", "TLDR InfoSec", Instant.parse("2026-12-22T14:00:00Z"))

    private fun lee(): Revision = runBlocking { almacen.lee(hoy) }
    private fun Revision.cuentas() = newsletters.associate { it.nombre to mazo(it).size }

    @After
    fun cierra() = almacen.cierra()

    @Test
    fun `trae las noticias de hoy, sin patrocinios y con la mesa en orden`() = runBlocking {
        bandeja = { listOf(dev, ai) }
        sincronizador.sincroniza()
        assertEquals(null, sincronizador.aviso)
        assertEquals(listOf("AI", "Dev"), lee().newsletters.map { it.nombre })
        assertEquals(mapOf("AI" to 16, "Dev" to 16), lee().cuentas())
    }

    @Test
    fun `la primera vez ignora las ediciones anteriores, y después cuenta desde ese día`() = runBlocking {
        bandeja = { listOf(ai, deAyer) }
        sincronizador.sincroniza()
        assertEquals(mapOf("AI" to 16), lee().cuentas())
        val primera = hoy.atStartOfDay(ZoneId.systemDefault()).toInstant()
        assertEquals(primera, desde)
        hoy = hoy.plusDays(2)
        nuevo().sincroniza()
        assertEquals(primera, desde)
    }

    @Test
    fun `la sesión caducada se recuerda al cerrar la app, hasta que se vuelve a leer la bandeja`() = runBlocking {
        assertEquals(false, sincronizador.sesionCaducada)
        token = { throw SesionCaducada() }
        sincronizador.sincroniza()
        assertEquals(true, nuevo().sesionCaducada)
        token = { throw IOException() }
        nuevo().sincroniza()
        assertEquals(true, nuevo().sesionCaducada)
        token = { "token" }
        nuevo().sincroniza()
        assertEquals(false, nuevo().sesionCaducada)
    }

    @Test
    fun `al volver a conectar la sesión ya no está caducada, aunque no se pueda leer la bandeja`() = runBlocking {
        token = { throw SesionCaducada() }
        sincronizador.sincroniza()
        token = { throw IOException() }
        sincronizador.iniciaSesion(Activity())
        assertEquals(false, sincronizador.sesionCaducada)
    }

    @Test
    fun `un correo no se lee ni se extrae dos veces, aunque se cierre la app`() = runBlocking {
        bandeja = { listOf(ai) }
        sincronizador.sincroniza()
        nuevo().sincroniza()
        assertEquals(listOf("1"), leidos)
        assertEquals(mapOf("AI" to 16), lee().cuentas())
    }

    @Test
    fun `un correo ilegible no detiene a los demás y se vuelve a intentar`() = runBlocking {
        val bueno = html
        bandeja = { listOf(ai, dev) }
        html = { if (it == ai) "<p>Otra cosa</p>" else bueno(it) }
        sincronizador.sincroniza()
        assertEquals(mapOf("Dev" to 16), lee().cuentas())
        assertEquals(Aviso.Ilegible, sincronizador.aviso)
        html = bueno
        sincronizador.sincroniza()
        assertEquals(null, sincronizador.aviso)
        assertEquals(mapOf("Dev" to 16, "AI" to 16), lee().cuentas())
    }

    @Test
    fun `un correo extraído pasa a Eliminados cuando sus noticias ya están guardadas`() = runBlocking {
        val alMover = mutableListOf<Map<String, Int>>()
        mueve = { alMover += lee().cuentas() }
        bandeja = { listOf(ai) }
        sincronizador.sincroniza()
        assertEquals(listOf("1"), movidos)
        assertEquals(listOf(mapOf("AI" to 16)), alMover)
    }

    @Test
    fun `un correo ilegible y uno anterior al primer día se quedan en la bandeja`() = runBlocking {
        val bueno = html
        bandeja = { listOf(ai, dev, deAyer) }
        html = { if (it == ai) "<p>Otra cosa</p>" else bueno(it) }
        sincronizador.sincroniza()
        assertEquals(listOf("2"), movidos)
    }

    @Test
    fun `si se corta entre guardar y mover, después solo se mueve`() = runBlocking {
        bandeja = { listOf(ai) }
        mueve = { throw IOException() }
        sincronizador.sincroniza()
        assertEquals(Aviso.SinInternet, sincronizador.aviso)
        assertEquals(mapOf("AI" to 16), lee().cuentas())
        mueve = {}
        nuevo().sincroniza()
        assertEquals(listOf("1"), movidos)
        assertEquals(listOf("1"), leidos)
        assertEquals(mapOf("AI" to 16), lee().cuentas())
    }

    @Test
    fun `que Outlook no deje mover un correo no detiene a los demás, y se vuelve a intentar`() = runBlocking {
        bandeja = { listOf(ai, dev) }
        mueve = { if (it == ai) throw FallaOutlook("404") }
        sincronizador.sincroniza()
        assertEquals(null, sincronizador.aviso)
        assertEquals(listOf("2"), movidos)
        assertEquals(mapOf("AI" to 16, "Dev" to 16), lee().cuentas())
        mueve = {}
        bandeja = { listOf(ai) }
        sincronizador.sincroniza()
        assertEquals(listOf("2", "1"), movidos)
    }

    @Test
    fun `un correo que se regresa a la bandeja a mano se queda ahí`() = runBlocking {
        bandeja = { listOf(ai) }
        sincronizador.sincroniza()
        nuevo().sincroniza()
        assertEquals(listOf("1"), movidos)
    }

    @Test
    fun `un correo ilegible se intenta durante 3 días, y después ni se lee ni se avisa`() = runBlocking {
        bandeja = { listOf(ai) }
        html = { "<p>Otra cosa</p>" }
        repeat(3) {
            sincronizador.sincroniza()
            assertEquals(Aviso.Ilegible, sincronizador.aviso)
            hoy = hoy.plusDays(1)
        }
        nuevo().let {
            it.sincroniza()
            assertEquals(null, it.aviso)
        }
        assertEquals(3, leidos.size)
        assertEquals(emptyList<String>(), movidos)
    }

    @Test
    fun `un correo que se entiende al tercer día se guarda una vez y se mueve`() = runBlocking {
        val bueno = html
        bandeja = { listOf(ai) }
        html = { "<p>Otra cosa</p>" }
        sincronizador.sincroniza()
        val llegada = hoy
        hoy = hoy.plusDays(2)
        html = bueno
        repeat(2) { sincronizador.sincroniza() }
        assertEquals(null, sincronizador.aviso)
        assertEquals(listOf("1"), movidos)
        assertEquals(mapOf("AI" to 16), runBlocking { almacen.lee(llegada) }.cuentas())
    }

    /** El correo de AI con una noticia sin etiqueta. */
    private fun conDudas() {
        val bueno = html
        html = { bueno(it).replace("11 months later (2 minute read)", "11 months later") }
    }

    @Test
    fun `si pudo faltar una noticia se muestran las demás una vez, y el correo se queda con su aviso`() = runBlocking {
        conDudas()
        bandeja = { listOf(ai, dev) }
        sincronizador.sincroniza()
        nuevo().let {
            it.sincroniza()
            assertEquals(Aviso.ConDudas, it.aviso)
        }
        assertEquals(mapOf("AI" to 15, "Dev" to 16), lee().cuentas())
        assertEquals(listOf("1", "2"), leidos)
        assertEquals(listOf("2"), movidos)
    }

    @Test
    fun `el aviso de duda se quita al sacar el correo de la bandeja, o a los 3 días`() = runBlocking {
        conDudas()
        bandeja = { listOf(ai) }
        repeat(3) {
            sincronizador.sincroniza()
            assertEquals(Aviso.ConDudas, sincronizador.aviso)
            hoy = hoy.plusDays(1)
        }
        sincronizador.sincroniza()
        assertEquals(null, sincronizador.aviso)
        assertEquals(emptyList<String>(), movidos)
        hoy = hoy.minusDays(2)
        bandeja = { emptyList() }
        sincronizador.sincroniza()
        assertEquals(null, sincronizador.aviso)
    }

    @Test
    fun `si se va el internet a la mitad se conserva lo que ya llegó y se retoma`() = runBlocking {
        val bueno = html
        bandeja = { listOf(ai, dev) }
        html = { if (it == dev) throw IOException() else bueno(it) }
        sincronizador.sincroniza()
        assertEquals(Aviso.SinInternet, sincronizador.aviso)
        assertEquals(1, sincronizador.vueltas)
        assertEquals(mapOf("AI" to 16), lee().cuentas())
        html = bueno
        sincronizador.sincroniza(aMano = true)
        assertEquals(null, sincronizador.aviso)
        assertEquals(mapOf("AI" to 16, "Dev" to 16), lee().cuentas())
    }

    @Test
    fun `la cinta dice qué pasó`() = runBlocking {
        token = { null }
        sincronizador.sincroniza()
        assertEquals(Aviso.SinConectar, sincronizador.aviso)
        token = { throw SesionCaducada() }
        sincronizador.sincroniza()
        assertEquals(Aviso.Desconectado, sincronizador.aviso)
        token = { "token" }
        bandeja = { throw FallaOutlook("500") }
        sincronizador.sincroniza()
        assertEquals(Aviso.Falla, sincronizador.aviso)
    }

    @Test
    fun `lo que sigue después de sincronizar no la retrasa, y se repite cada vez`() = runBlocking {
        var veces = 0
        val sincronizador = Sincronizador(almacen, buzon, cuenta, app.getSharedPreferences("prueba", 0), MainScope(), { veces++; awaitCancellation() }) { hoy }
        bandeja = { listOf(ai) }
        sincronizador.sincroniza()
        bandeja = { throw IOException() }
        sincronizador.sincroniza()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(2, sincronizador.vueltas)
        assertEquals(2, veces)
    }

    private val pantalla by lazy { Robolectric.buildActivity(Activity::class.java).get() }

    @Test
    fun `al conectar trae las noticias, y al cancelar vuelve a pedirlo`() = runBlocking {
        token = { null }
        sincronizador.sincroniza()
        conecta = { false }
        sincronizador.iniciaSesion(pantalla)
        assertEquals(Aviso.SinConectar, sincronizador.aviso)
        conecta = { throw IOException() }
        sincronizador.iniciaSesion(pantalla)
        assertEquals(Aviso.ConectarSinInternet, sincronizador.aviso)
        conecta = { throw FallaOutlook("server_error") }
        sincronizador.iniciaSesion(pantalla)
        assertEquals(Aviso.NoConecto, sincronizador.aviso)
        conecta = { token = { "token" }; true }
        bandeja = { listOf(ai) }
        sincronizador.iniciaSesion(pantalla)
        assertEquals(null, sincronizador.aviso)
        assertEquals(mapOf("AI" to 16), lee().cuentas())
    }

    @Test
    fun `volver a la app a medio inicio de sesión no lo interrumpe ni abre otro`() = runBlocking {
        val respuesta = CompletableDeferred<Boolean>()
        var abiertas = 0
        conecta = { abiertas++; respuesta.await() }
        val conectando = async(start = CoroutineStart.UNDISPATCHED) { sincronizador.iniciaSesion(pantalla) }
        sincronizador.sincroniza()
        sincronizador.iniciaSesion(pantalla)
        assertEquals(Aviso.Conectando, sincronizador.aviso)
        respuesta.complete(true)
        conectando.await()
        assertEquals(1, abiertas)
        assertEquals(null, sincronizador.aviso)
        shadowOf(Looper.getMainLooper()).idle()
    }

    // --- Config ---

    private fun enciende(nombre: String, si: Boolean) = almacen.enciende(lee().todos.first { it.nombre == nombre }, si)

    @Test
    fun `los correos de un newsletter apagado no se leen ni se mueven, y al encenderlo llegan`() = runBlocking {
        almacen.conoce(listOf("AI", "Dev"))
        enciende("Dev", false)
        bandeja = { listOf(ai, dev) }
        sincronizador.sincroniza()
        assertEquals(listOf("1"), leidos)
        assertEquals(listOf("1"), movidos)
        enciende("Dev", true)
        sincronizador.sincroniza()
        assertEquals(mapOf("AI" to 16, "Dev" to 16), lee().cuentas())
        assertEquals(listOf("1", "2"), movidos)
    }

    @Test
    fun `apagar un newsletter antes de mover su correo lo deja en la bandeja, sin avisar`() = runBlocking {
        bandeja = { listOf(ai) }
        mueve = { throw FallaOutlook("404") }
        sincronizador.sincroniza()
        enciende("AI", false)
        mueve = {}
        sincronizador.sincroniza()
        assertEquals(emptyList<String>(), movidos)
        assertEquals(null, sincronizador.aviso)
    }

    private fun errores() = lee().conError.map { it.newsletter.nombre to it.fecha }

    private fun reintenta(correo: String) {
        sincronizador.reintenta(correo)
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (sincronizador.reintentando == null) return
            Thread.sleep(10)
        }
        throw AssertionError("No terminó de reintentar")
    }

    @Test
    fun `un correo con error se puede reintentar aunque ya se haya dejado de leer`() {
        val bueno = html
        val llegada = hoy
        val deHoy = ai.copy(recibido = hoy.atTime(8, 0).atZone(ZoneId.systemDefault()).toInstant())
        bandeja = { listOf(deHoy) }
        html = { "<p>Otra cosa</p>" }
        runBlocking { sincronizador.sincroniza() }
        assertEquals(listOf("AI" to llegada), errores())
        hoy = hoy.plusDays(5)
        runBlocking { sincronizador.sincroniza() }
        assertEquals(1, leidos.size)
        reintenta("1")
        assertEquals(2, leidos.size)
        assertEquals(listOf("AI" to llegada), errores())
        html = bueno
        reintenta("1")
        assertEquals(emptyList<Any>(), errores())
        assertEquals(listOf("1"), movidos)
        assertEquals(16, runBlocking { almacen.lee(llegada) }.porVer)
    }

    @Test
    fun `un correo con error que se saca de la bandeja deja de mostrarse`() = runBlocking {
        bandeja = { listOf(ai) }
        html = { "<p>Otra cosa</p>" }
        sincronizador.sincroniza()
        assertEquals(1, errores().size)
        bandeja = { throw IOException() }
        sincronizador.sincroniza()
        assertEquals(1, errores().size)
        bandeja = { emptyList() }
        sincronizador.sincroniza()
        assertEquals(0, errores().size)
    }

    @Test
    fun `se sabe qué cuenta está conectada, también cuando caduca la sesión`() = runBlocking {
        token = { null }
        sincronizador.sincroniza()
        assertEquals(false, sincronizador.conectado)
        token = { "token" }
        sincronizador.sincroniza()
        assertEquals("usuario@example.com", sincronizador.direccion)
        assertEquals(true, sincronizador.conectado)
        bandeja = { throw IOException() }
        sincronizador.sincroniza()
        assertEquals(true, sincronizador.conectado)
        bandeja = { throw SesionCaducada() }
        sincronizador.sincroniza()
        assertEquals(false, sincronizador.conectado)
        assertEquals("usuario@example.com", sincronizador.direccion)
    }

    @Test
    fun `al encender un newsletter tras más de una semana, sus correos ya caducados se quedan en la bandeja`() = runBlocking {
        almacen.conoce(listOf("Dev"))
        enciende("Dev", false)
        bandeja = { listOf(dev) }
        sincronizador.sincroniza()
        hoy = hoy.plusDays(8)
        enciende("Dev", true)
        sincronizador.sincroniza()
        assertEquals(emptyList<String>(), movidos)
        assertEquals(emptyList<String>(), leidos)
        hoy = hoy.minusDays(1)
        sincronizador.sincroniza()
        assertEquals(listOf("2"), movidos)
        assertEquals(16, lee().enEspera.size)
    }

    @Test
    fun `apagar un newsletter mientras se lee su correo lo deja en la bandeja, sin sus noticias`() = runBlocking {
        almacen.conoce(listOf("AI"))
        val bueno = html
        html = { enciende("AI", false); bueno(it) }
        bandeja = { listOf(ai) }
        sincronizador.sincroniza()
        assertEquals(emptyList<String>(), movidos)
        html = bueno
        enciende("AI", true)
        assertEquals(0, lee().porVer)
        sincronizador.sincroniza()
        assertEquals(mapOf("AI" to 16), lee().cuentas())
    }

    @Test
    fun `un correo con error deja de mostrarse cuando sus noticias ya habrían caducado`() = runBlocking {
        bandeja = { listOf(ai) }
        html = { "<p>Otra cosa</p>" }
        sincronizador.sincroniza()
        hoy = hoy.plusDays(7)
        assertEquals(1, errores().size)
        hoy = hoy.plusDays(1)
        assertEquals(0, errores().size)
    }

    // --- En segundo plano ---

    @Test
    fun `se puede esperar lo que sigue después de sincronizar`() = runBlocking {
        val sigue = CompletableDeferred<Unit>()
        val sincronizador = Sincronizador(almacen, buzon, cuenta, app.getSharedPreferences("prueba", 0), MainScope(), { sigue.await() }) { hoy }
        val trabajo = sincronizador.sincroniza()!!
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(false, trabajo.isCompleted)
        sigue.complete(Unit)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(true, trabajo.isCompleted)
    }

    @Test
    fun `solo cuenta como sincronizado si se pudo leer la bandeja`() = runBlocking {
        for (falla in listOf(IOException(), FallaOutlook("500"))) {
            bandeja = { throw falla }
            sincronizador.sincroniza()
            assertEquals(null, sincronizador.ultima)
        }
        bandeja = { emptyList() }
        sincronizador.sincroniza()
        assertEquals(true, nuevo().ultima != null)
    }

    @Test
    fun `si se cancela a quien la espera, la sincronización termina y quita su aviso`() {
        bandeja = { Thread.sleep(200); listOf(ai) }
        val trabajo = sincronizador.actualiza()
        val espera = MainScope().launch { trabajo.join() }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(true, sincronizador.buscando)
        // Mientras tanto se jala en la app
        sincronizador.actualiza(aMano = true)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Aviso.Actualizando, sincronizador.aviso)
        espera.cancel()
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (!trabajo.isCompleted) Thread.sleep(10)
        }
        assertEquals(listOf(null, false, 1), listOf(sincronizador.aviso, sincronizador.buscando, sincronizador.vueltas))
        assertEquals(mapOf("AI" to 16), lee().cuentas())
    }
}
