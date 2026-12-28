package com.btg47.tldr.inicio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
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
    // Sin elegir el navegador, Android daría el link a la app dueña del sitio, como GitHub
    val navegador = packageManager.resolveActivity(
        Intent(Intent.ACTION_VIEW, Uri.fromParts("http", "", null)).addCategory(Intent.CATEGORY_BROWSABLE),
        PackageManager.MATCH_DEFAULT_ONLY,
    )?.activityInfo?.packageName
    // "android" es la pantalla para elegir: no hay uno predeterminado
    if (navegador != "android") pestana.setPackage(navegador)
    try {
        startActivity(pestana)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "No hay un navegador para abrir el artículo. Instala o activa uno.", Toast.LENGTH_LONG).show()
    }
}
