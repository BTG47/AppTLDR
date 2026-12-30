package com.btg47.tldr

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import com.btg47.tldr.avisos.programaElAviso
import com.btg47.tldr.avisos.programaElCambioDeDia
import com.btg47.tldr.avisos.programaLaSincronizacion
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.inicio.Inicio
import com.btg47.tldr.inicio.Paso
import com.btg47.tldr.inicio.Retenido
import com.btg47.tldr.prueba.EnEsperaDePrueba
import com.btg47.tldr.prueba.GuardadasDePrueba
import com.btg47.tldr.prueba.NoticiasConNewsletterNuevo
import com.btg47.tldr.prueba.NoticiasDeOchoNewsletters
import com.btg47.tldr.prueba.NoticiasDePrueba
import com.btg47.tldr.widget.CONECTA
import com.btg47.tldr.widget.NOTICIA
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val retenido by viewModels<Retenido>()

    /** La noticia que se tocó en el widget, hasta que se abre. */
    private var pedida by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val oscura = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(oscura, oscura)
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        // herramientas/telefono.sh pide noticias de prueba aparte, que no tocan lo decidido en la app
        val deMuestra = when {
            intent.getBooleanExtra("neutro", false) -> NoticiasConNewsletterNuevo
            intent.getBooleanExtra("muchos", false) -> NoticiasDeOchoNewsletters
            intent.getBooleanExtra("prueba", false) -> NoticiasDePrueba
            else -> null
        }
        if (deMuestra != null) {
            val ajustes = Ajustes().apply { pasos = if (intent.getBooleanExtra("primera", false)) 0 else Paso.entries.size }
            setContent { Inicio(deMuestra.copy(esperando = EnEsperaDePrueba, guardadas = GuardadasDePrueba), ajustes = ajustes) }
            return
        }
        val app = application as App
        val sincronizador = app.sincronizador
        programaLaSincronizacion()
        programaElCambioDeDia()
        // Al volver a crear la pantalla, o al abrirla desde las recientes, Android repite el último toque
        if (savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0) atiende(intent)
        lifecycleScope.launch { app.alDia.sigue(merge(app.almacen.cambios, snapshotFlow { app.ajustes.patrocinios })) }
        lifecycleScope.launch { snapshotFlow { app.ajustes.hora }.collect { programaElAviso(it) } }
        lifecycleScope.launch {
            // Para ordenarlos en la primera vez aunque todavía no llegue ningún correo
            if (app.ajustes.pasos < Paso.entries.size) app.almacen.conoce(listOf("AI", "Dev", "InfoSec"))
            app.almacen.borraCaducadas(sincronizador.hoy())
            val revision = app.almacen.lee(sincronizador.hoy())
            val preferencias = getSharedPreferences("inicio", MODE_PRIVATE)
            setContent {
                Inicio(
                    revision, app.almacen, sincronizador, app.preparador.vistas, preferencias, app.ajustes,
                    retenido.porDeshacer, pedida, alAbrirPedida = { pedida = null },
                ) { sincronizador.conecta(this@MainActivity) }
            }
            repeatOnLifecycle(Lifecycle.State.STARTED) { sincronizador.actualiza() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        atiende(intent)
    }

    /** Lo que se tocó en el widget, si se abrió desde ahí. */
    private fun atiende(intent: Intent) {
        if (intent.hasExtra(NOTICIA)) pedida = intent.getIntExtra(NOTICIA, 0)
        if (!intent.getBooleanExtra(CONECTA, false)) return
        val sincronizador = (application as App).sincronizador
        lifecycleScope.launch {
            // El widget pudo quedarse atrás: solo se inicia sesión si de verdad hace falta
            sincronizador.sincroniza(espera = true)
            // Si mientras tanto se salió de la app, espera a que se vuelva
            if (sincronizador.aviso == Aviso.Desconectado) withResumed { sincronizador.conecta(this@MainActivity) }
        }
    }
}
