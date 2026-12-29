package com.btg47.tldr

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.btg47.tldr.inicio.Inicio
import com.btg47.tldr.prueba.EnEsperaDePrueba
import com.btg47.tldr.prueba.GuardadasDePrueba
import com.btg47.tldr.prueba.NoticiasConNewsletterNuevo
import com.btg47.tldr.prueba.NoticiasDeOchoNewsletters
import com.btg47.tldr.prueba.NoticiasDePrueba
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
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
            setContent { Inicio(deMuestra.copy(esperando = EnEsperaDePrueba, guardadas = GuardadasDePrueba)) }
            return
        }
        val app = application as App
        val sincronizador = app.sincronizador
        lifecycleScope.launch {
            app.almacen.borraCaducadas(sincronizador.hoy())
            val revision = app.almacen.lee(sincronizador.hoy())
            val preferencias = getSharedPreferences("inicio", MODE_PRIVATE)
            setContent {
                Inicio(revision, app.almacen, sincronizador, app.preparador.vistas, preferencias) { sincronizador.conecta(this@MainActivity) }
            }
            repeatOnLifecycle(Lifecycle.State.STARTED) { sincronizador.actualiza() }
        }
    }
}
