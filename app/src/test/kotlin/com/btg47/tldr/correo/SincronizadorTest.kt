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
    private val leidos = mutableListOf<String>()
    private var desde: Instant? = null

    private val cuenta = object : Cuenta {
        override fun token() = this@SincronizadorTest.token()
        override suspend fun conecta(pantalla: Activity) = this@SincronizadorTest.conecta()
    }
    private val buzon = object : Buzon {
        override fun correos(token: String, desde: Instant) = bandeja().also { this@SincronizadorTest.desde = desde }
        override fun html(token: String, correo: Correo) = html(correo).also { leidos += correo.id }
    }

    private fun nuevo() = Sincronizador(almacen, buzon, cuenta, app.getSharedPreferences("prueba", 0), MainScope()) { hoy }
    private val sincronizador = nuevo()

    private val ai = Correo("1", "ai-2026-12-23", "TLDR AI")
    private val dev = Correo("2", "dev-2026-12-23", "TLDR Dev")
    private val deAyer = Correo("3", "infosec-2026-12-22", "TLDR InfoSec")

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
}
