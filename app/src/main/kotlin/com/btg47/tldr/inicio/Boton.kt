package com.btg47.tldr.inicio

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Botón sin onda de Material: se encoge un poco al presionarlo. */
internal fun Modifier.boton(
    descripcion: String?,
    alTocar: () -> Unit,
    activo: Boolean = true,
    encoge: Float = .94f,
) = composed {
    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(if (presionado) encoge else 1f, label = "presión")
    clickable(interaccion, indication = null, enabled = activo, role = Role.Button, onClick = alTocar)
        .then(if (descripcion != null) Modifier.semantics { contentDescription = descripcion } else Modifier)
        .graphicsLayer { scaleX = escala; scaleY = escala }
}
