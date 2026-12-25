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
import com.btg47.tldr.prueba.NoticiasDePrueba

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val oscura = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(oscura, oscura)
        super.onCreate(savedInstanceState)
        window.isNavigationBarContrastEnforced = false
        // Lo pide herramientas/telefono.sh para capturar el tema neutro
        val noticias = if (intent.getBooleanExtra("neutro", false)) NoticiasConNewsletterNuevo else NoticiasDePrueba
        setContent { Inicio(noticias, EnEsperaDePrueba) }
    }
}
