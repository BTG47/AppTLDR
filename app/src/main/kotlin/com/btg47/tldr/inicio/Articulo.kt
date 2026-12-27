package com.btg47.tldr.inicio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.core.net.toUri

/** Abre el artículo en una pestaña del navegador dentro de la app: la sesión vacía es lo que la distingue de un link normal. */
internal fun Context.abreArticulo(url: String) {
    val pestana = Intent(Intent.ACTION_VIEW, url.toUri()).putExtras(
        Bundle().apply {
            putBinder("android.support.customtabs.extra.SESSION", null)
            putInt("androidx.browser.customtabs.extra.COLOR_SCHEME", 2) // Oscuro, como la app
        },
    )
    try {
        startActivity(pestana)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No hay navegador para abrir el artículo", Toast.LENGTH_LONG).show()
    }
}
