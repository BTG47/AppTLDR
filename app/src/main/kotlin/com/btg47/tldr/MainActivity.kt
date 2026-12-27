package com.btg47.tldr

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.btg47.tldr.inicio.Inicio
import com.btg47.tldr.prueba.EnEsperaDePrueba
import com.btg47.tldr.prueba.NoticiasConNewsletterNuevo
import com.btg47.tldr.prueba.NoticiasDeOchoNewsletters
import com.btg47.tldr.prueba.NoticiasDePrueba

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val oscura = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(oscura, oscura)
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        // Los pide herramientas/telefono.sh para revisar el tema neutro y más newsletters de los que caben
        val noticias = when {
            intent.getBooleanExtra("neutro", false) -> NoticiasConNewsletterNuevo
            intent.getBooleanExtra("muchos", false) -> NoticiasDeOchoNewsletters
            else -> NoticiasDePrueba
        }
        setContent { Inicio(noticias, EnEsperaDePrueba) }
    }
}
