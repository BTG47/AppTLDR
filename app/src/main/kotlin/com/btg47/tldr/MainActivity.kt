package com.btg47.tldr

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.btg47.tldr.inicio.Inicio
import com.btg47.tldr.prueba.EnEsperaDePrueba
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
        val deRevision = when {
            intent.getBooleanExtra("neutro", false) -> NoticiasConNewsletterNuevo
            intent.getBooleanExtra("muchos", false) -> NoticiasDeOchoNewsletters
            intent.getBooleanExtra("prueba", false) -> NoticiasDePrueba
            else -> null
        }
        if (deRevision != null) {
            setContent { Inicio(deRevision, EnEsperaDePrueba) }
            return
        }
        val almacen = (application as App).almacen
        lifecycleScope.launch {
            // shortcut: sin Nuevas vuelven las de prueba, hasta que #8 traiga las reales
            val revision = almacen.lee(siVacio = NoticiasDePrueba)
            setContent { Inicio(revision, EnEsperaDePrueba, almacen) }
        }
    }
}
