package com.btg47.tldr.inicio

import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia

/**
 * Los pasos de la primera vez. Cada uno es una tarjeta con los gestos del mazo: a la derecha se acepta y a la izquierda,
 * si [seSalta], es "Ahora no". [boton] pide lo que falta sin pasar la tarjeta, que al tenerlo dice [hecho]. Toma el mundo de un newsletter.
 */
enum class Paso(id: String, palabra: String, titulo: String, explica: String, val boton: String, val acepta: String, val seSalta: Boolean, val hecho: String = "") {
    Outlook(
        "ai", "Hola", "Conecta tu Outlook",
        "La app lee solo los correos de TLDR. Cuando ya sacó sus noticias, los mueve a Elementos eliminados.",
        "Conectar Outlook", "Seguir", seSalta = false, hecho = "Outlook conectado",
    ),
    Avisos(
        "dev", "Avisos", "Un aviso al día", "Te dice cuántas noticias nuevas hay. Sale a las 10:00 y puedes cambiar la hora en Config.",
        "Permitir avisos", "Permitir", seSalta = true, hecho = "Avisos permitidos",
    ),
    Bateria(
        "infosec", "Batería", "Que no se duerma",
        "Samsung puede pausar la app para ahorrar batería. Sin ese límite, tus noticias están listas al despertar.",
        "Quitar el límite", "Quitar", seSalta = true, hecho = "Sin límite de batería",
    ),
    Orden("orden", "Orden", "¿Qué lees primero?", "", "Empezar", "Empezar", seSalta = false),
    ;

    /** La tarjeta se dibuja como la de una noticia: su palabra va en el lugar de la sección. */
    val noticia = Noticia(-1 - ordinal, Newsletter(id, palabra), palabra, "", titulo, explica, "")

    val letrero get() = "Paso ${ordinal + 1} de ${entries.size}"
}
