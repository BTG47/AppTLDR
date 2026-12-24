package com.btg47.tldr.revision

data class Newsletter(val id: String, val nombre: String)

data class Noticia(
    val id: Int,
    val newsletter: Newsletter,
    val seccion: String,
    val etiqueta: String,
    val titulo: String,
    val resumen: String,
    val imagen: String? = null,
)

enum class Decision { Guardar, Eliminar, Despues }
