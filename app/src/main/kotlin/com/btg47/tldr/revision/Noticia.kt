package com.btg47.tldr.revision

import androidx.room.Embedded

data class Newsletter(val id: String, val nombre: String)

data class Noticia(
    val id: Int,
    @Embedded(prefix = "newsletter_") val newsletter: Newsletter,
    val seccion: String,
    val etiqueta: String,
    val titulo: String,
    val resumen: String,
    val url: String,
    val imagen: String? = null,
    val patrocinio: Boolean = false,
)

enum class Decision { Guardar, Eliminar, Despues }
