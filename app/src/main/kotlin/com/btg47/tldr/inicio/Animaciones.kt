package com.btg47.tldr.inicio

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Sigue el ajuste de Android que quita las animaciones, también si cambia con la app abierta. */
@Composable
fun animacionesDesactivadas(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun lee() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    var desactivadas by remember { mutableStateOf(lee()) }
    DisposableEffect(resolver) {
        val observador = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                desactivadas = lee()
            }
        }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observador,
        )
        onDispose { resolver.unregisterContentObserver(observador) }
    }
    return desactivadas
}
