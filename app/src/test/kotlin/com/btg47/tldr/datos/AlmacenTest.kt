package com.btg47.tldr.datos

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlmacenTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dev = Newsletter("dev", "Dev")
    private val ai = Newsletter("ai", "AI")
    private val noticias = (1..4).map { Noticia(it, if (it < 4) dev else ai, "Quick Links", "2 min", "Noticia $it", "Resumen", "https://example.com/$it") }
    private val dePrueba = Revision(listOf(dev, ai), noticias)

    private var almacen = Almacen(app, "prueba.db")

    private fun lee() = runBlocking { almacen.lee(siVacio = dePrueba) }

    /** Cierra la app y la vuelve a abrir. */
    private fun reabre(): Revision {
        almacen.cierra()
        almacen = Almacen(app, "prueba.db")
        return lee()
    }

    private fun Revision.ids() = mazo(dev).map { it.id }

    @After
    fun borra() {
        almacen.cierra()
        app.deleteDatabase("prueba.db")
    }

    @Test
    fun `las noticias y el orden de la mesa se conservan al cerrar la app`() {
        assertEquals(dePrueba, lee())
        assertEquals(dePrueba, reabre())
    }

    @Test
    fun `lo decidido no vuelve a salir al abrir la app`() {
        lee()
        almacen.decide(noticias[0], Decision.Guardar)
        almacen.decide(noticias[1], Decision.Eliminar)
        assertEquals(listOf(3), reabre().ids())
    }

    @Test
    fun `Después conserva su lugar al final`() {
        lee()
        almacen.decide(noticias[0], Decision.Despues)
        almacen.decide(noticias[1], Decision.Despues)
        assertEquals(listOf(3, 1, 2), reabre().ids())
    }

    @Test
    fun `lo que se deshace vuelve al frente aunque las demás hayan cambiado de lugar`() {
        lee()
        almacen.decide(noticias[0], Decision.Despues)
        almacen.decide(noticias[1], Decision.Guardar)
        almacen.deshace(noticias[1])
        assertEquals(listOf(2, 3, 1), reabre().ids())
    }

    @Test
    fun `un mazo terminado sigue en la mesa`() {
        lee()
        almacen.decide(noticias[3], Decision.Guardar)
        assertEquals(listOf(dev, ai), reabre().newsletters)
    }
}
