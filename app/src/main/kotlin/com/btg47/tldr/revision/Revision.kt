package com.btg47.tldr.revision

/** Las Nuevas por revisar, repartidas en un mazo por newsletter, en el orden de la mesa. */
data class Revision(val newsletters: List<Newsletter>, private val porRevisar: List<Noticia>) {
    /** Noticias sin decidir de todos los mazos. */
    val porVer: Int get() = porRevisar.size

    fun mazo(newsletter: Newsletter): List<Noticia> = porRevisar.filter { it.newsletter == newsletter }

    /** Una noticia que ya no está por revisar se ignora: un doble toque no decide dos veces. */
    fun decidir(noticia: Noticia, decision: Decision): Revision {
        if (noticia !in porRevisar) return this
        val resto = porRevisar - noticia
        return copy(porRevisar = if (decision == Decision.Despues) resto + noticia else resto)
    }

    /** Deshace Guardar o Eliminar: la noticia vuelve al frente de su mazo. */
    fun deshacer(noticia: Noticia) = copy(porRevisar = listOf(noticia) + porRevisar)

    /** Agrega al final las de [otra] con id mayor que [id]: las demás ya estaban, o ya se decidieron. */
    fun conPosteriores(otra: Revision, id: Int) = copy(porRevisar = porRevisar + otra.porRevisar.filter { it.id > id })

    val ultimoId: Int get() = porRevisar.maxOfOrNull { it.id } ?: 0

    /** El mazo que sigue después de [terminado]; al llegar al último, vuelve a empezar por el primero. */
    fun relevo(terminado: Newsletter): Newsletter? {
        val lugar = newsletters.indexOf(terminado)
        return (newsletters.drop(lugar + 1) + newsletters.take(lugar)).firstOrNull { mazo(it).isNotEmpty() }
    }
}
