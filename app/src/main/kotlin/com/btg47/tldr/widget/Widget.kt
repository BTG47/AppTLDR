package com.btg47.tldr.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.DpSize
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import com.btg47.tldr.App
import com.btg47.tldr.MainActivity
import com.btg47.tldr.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** La siguiente noticia en la pantalla de inicio del teléfono. */
class Widget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val pinta = PintaWidget(context)
        val alDia = (context.applicationContext as App).alDia
        alDia.lee()
        val alEmpezar = alDia.contenido.value
        // Las primeras se dibujan antes de mostrarlo, para que no aparezca vacío
        val listas = withContext(Dispatchers.Default) {
            GlanceAppWidgetManager(context).getAppWidgetSizes(id).associateWith { pinta.imagen(alEmpezar, it) }
        }
        provideContent {
            // Glance no vuelve a llamar a provideGlance mientras sigue despierto: los cambios llegan por aquí
            val contenido by alDia.contenido.collectAsState()
            val tamano = LocalSize.current
            val dibujado by produceState(Dibujado(alEmpezar, tamano, listas[tamano]), contenido, tamano) {
                val yaEsta = value.contenido == contenido && value.tamano == tamano && value.imagen != null
                if (!yaEsta) value = Dibujado(contenido, tamano, withContext(Dispatchers.Default) { pinta.imagen(contenido, tamano) })
            }
            Box(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(android.R.dimen.system_app_widget_background_radius)) {
                AndroidRemoteViews(vista(context, dibujado.contenido, dibujado.imagen), GlanceModifier.fillMaxSize())
            }
        }
    }

    /** La imagen y a dónde lleva el toque cambian juntas. */
    private data class Dibujado(val contenido: Contenido, val tamano: DpSize, val imagen: Bitmap?)
}

class RecibeWidget : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = Widget()
}

/** Lo que el widget debe mostrar ahora. [consulta] lo averigua. Se usa desde el hilo principal. */
class AlDia(private val contexto: Context, private val consulta: suspend () -> Contenido) {
    private val ultimo = MutableStateFlow<Contenido>(Contenido.Terminado)
    val contenido: StateFlow<Contenido> get() = ultimo
    private var enviado: Contenido? = null
    private val turno = Mutex()

    suspend fun lee() {
        ultimo.value = consulta()
    }

    /** Después de cada cambio en lo que hay por revisar. Si el widget ya lo muestra, no lo despierta. */
    suspend fun actualiza() = turno.withLock {
        lee()
        val nuevo = ultimo.value
        if (nuevo != enviado) {
            Widget().updateAll(contexto)
            enviado = nuevo
        }
    }

    /** [cambios]: avisos de que algo cambió. No termina. */
    suspend fun sigue(cambios: Flow<*>) = cambios.conflate().collect { actualiza() }
}

/** El id de la noticia que mostraba el widget al tocarlo. */
const val NOTICIA = "noticia"

/** Se tocó "Volver a conectar". */
const val CONECTA = "conecta"

internal fun vista(contexto: Context, contenido: Contenido, imagen: Bitmap?) = RemoteViews(contexto.packageName, R.layout.widget).apply {
    setImageViewBitmap(R.id.imagen_del_widget, imagen)
    setContentDescription(R.id.imagen_del_widget, contenido.descripcion)
    // Igual que tocar el ícono, para que Android no abra la app dos veces. Si había un artículo encima, se cierra
    val abre = Intent(contexto, MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    when (contenido) {
        is Contenido.Nueva -> abre.putExtra(NOTICIA, contenido.noticia.id)
        is Contenido.Esperando -> abre.putExtra(NOTICIA, contenido.espera.noticia.id)
        Contenido.Desconectado -> abre.putExtra(CONECTA, true)
        Contenido.Terminado -> Unit
    }
    // Distinto del de las notificaciones, que se diferencia solo por este número
    val toque = PendingIntent.getActivity(contexto, TOQUE, abre, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    setOnClickPendingIntent(R.id.imagen_del_widget, toque)
}

private const val TOQUE = 1
