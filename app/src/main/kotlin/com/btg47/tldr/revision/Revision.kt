package com.btg47.tldr.revision

/** Lo que falta por revisar: las Nuevas, repartidas en un mazo por newsletter en el orden de la mesa, y las En espera. */
data class Revision(
    val newsletters: List<Newsletter>,
    private val porRevisar: List<Noticia>,
    /** La que caduca antes va primero. */
    val enEspera: List<EnEspera> = emptyList(),
    /** Llegó alguna noticia de hoy, aunque ya se haya decidido. */
    val llegaronHoy: Boolean = true,
    /** Hoy se guardó o eliminó alguna, aunque fuera de otro día. */
    private val seDecidio: Boolean = false,
) {
    /** Noticias sin decidir de todos los mazos. */
    val porVer: Int get() = porRevisar.size

    /** Ya no queda nada, y sí hubo algo que revisar. */
    val terminada: Boolean get() = porRevisar.isEmpty() && enEspera.isEmpty() && (llegaronHoy || seDecidio) && newsletters.isNotEmpty()

    fun mazo(newsletter: Newsletter): List<Noticia> = porRevisar.filter { it.newsletter == newsletter }

    /** Una noticia que ya no está por revisar se ignora: un doble toque no decide dos veces. */
    fun decidir(noticia: Noticia, decision: Decision): Revision {
        if (noticia !in porRevisar) {
            if (decision == Decision.Despues || enEspera.none { it.noticia == noticia }) return this
            return copy(enEspera = enEspera.filter { it.noticia != noticia }, seDecidio = true)
        }
        val resto = porRevisar - noticia
        return if (decision == Decision.Despues) copy(porRevisar = resto + noticia) else copy(porRevisar = resto, seDecidio = true)
    }

    /** Deshace Guardar o Eliminar: la noticia vuelve al frente de su mazo. */
    fun deshacer(noticia: Noticia) = copy(porRevisar = listOf(noticia) + porRevisar)

    /** Lo mismo con una En espera, que vuelve a su lugar en la pila. */
    fun deshacer(espera: EnEspera) = copy(enEspera = (enEspera + espera).sortedWith(porCaducar))

    /** Agrega las de [otra] con id mayor que [id]: las demás ya estaban, o ya se decidieron. */
    fun conPosteriores(otra: Revision, id: Int) = copy(
        porRevisar = porRevisar + otra.porRevisar.filter { it.id > id },
        enEspera = (enEspera + otra.enEspera.filter { it.noticia.id > id }).sortedWith(porCaducar),
        llegaronHoy = llegaronHoy || otra.llegaronHoy,
    )

    val ultimoId: Int get() = maxOf(porRevisar.maxOfOrNull { it.id } ?: 0, enEspera.maxOfOrNull { it.noticia.id } ?: 0)

    /** El mazo que sigue después de [terminado]; al llegar al último, vuelve a empezar por el primero. */
    fun relevo(terminado: Newsletter): Newsletter? {
        val lugar = newsletters.indexOf(terminado)
        return (newsletters.drop(lugar + 1) + newsletters.take(lugar)).firstOrNull { mazo(it).isNotEmpty() }
    }
}

/** Los ids crecen conforme llegan las noticias. */
private val porCaducar = compareBy<EnEspera>({ it.dias }, { it.noticia.id })
