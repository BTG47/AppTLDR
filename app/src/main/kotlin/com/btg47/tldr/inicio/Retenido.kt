package com.btg47.tldr.inicio

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel

/** Lo que sigue si Android vuelve a crear la pantalla, pero no al cerrar la app. */
class Retenido : ViewModel() {
    val porDeshacer = mutableStateOf<PorDeshacer?>(null)
}
