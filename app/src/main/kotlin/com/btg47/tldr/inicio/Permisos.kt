package com.btg47.tldr.inicio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.net.toUri

internal fun Context.puedeAvisar() = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

internal fun Context.sinLimiteDeBateria() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

/** Android pregunta si se quita la restricción de batería. Si ya no la tiene, no hace nada. */
@SuppressLint("BatteryLife") // Google Play lo limita, y la app no se publica ahí
internal fun Context.pideQuitarElLimiteDeBateria() {
    if (sinLimiteDeBateria()) return
    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri()))
}
