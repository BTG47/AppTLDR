package com.btg47.tldr.revision

/** Lo que falta por revisar: las Nuevas, repartidas en un mazo por newsletter en el orden de la mesa, y las En espera. Y las Guardadas. */
data class Revision(
    val newsletters: List<Newsletter>,
    private val porRevisar: List<Noticia>,
    /** La que caduca antes va primero. */
    val enEspera: List<EnEspera> = emptyList(),
    /** Llegó alguna noticia de hoy, aunque ya se haya decidido. */
    val llegaronHoy: Boolean = true,
    /** Hoy se guardó o eliminó alguna, aunque fuera de otro día. */
    private val seDecidio: Boolean = false,
    /** La más reciente primero. */
    val guardadas: List<Noticia> = emptyList(),
) {
    /** Noticias sin decidir de todos los mazos. */
    val porVer: Int get() = porRevisar.size

    /** Ya no queda nada, y sí hubo algo que revisar. */
    val terminada: Boolean get() = porRevisar.isEmpty() && enEspera.isEmpty() && (llegaronHoy || seDecidio) && newsletters.isNotEmpty()

    fun mazo(newsletter: Newsletter): List<Noticia> = porRevisar.filter { it.newsletter == newsletter }

    /** Las Nuevas de todos los mazos, en el orden de la mesa. [newsletter] y [seccion] las filtran. */
    fun lista(newsletter: Newsletter? = null, seccion: String? = null): List<Noticia> =
        newsletters.flatMap(::mazo).de(newsletter, seccion)

    /** Los que se pueden filtrar en Guardado: también uno apagado, si tiene guardadas. */
    val newslettersConGuardadas: List<Newsletter> get() = (newsletters + guardadas.map { it.newsletter }).distinct()

    /** Una noticia que ya no está por revisar se ignora: un doble toque no decide dos veces. Una Guardada solo se puede eliminar. */
    fun decidir(noticia: Noticia, decision: Decision): Revision {
        if (noticia in guardadas) return if (decision == Decision.Eliminar) copy(guardadas = guardadas - noticia) else this
        val conEsta = if (decision == Decision.Guardar) listOf(noticia) + guardadas else guardadas
        if (noticia !in porRevisar) {
            if (decision == Decision.Despues || enEspera.none { it.noticia == noticia }) return this
            return copy(enEspera = enEspera.filter { it.noticia != noticia }, seDecidio = true, guardadas = conEsta)
        }
        val resto = porRevisar - noticia
        return if (decision == Decision.Despues) copy(porRevisar = resto + noticia) else copy(porRevisar = resto, seDecidio = true, guardadas = conEsta)
    }

    /** Dónde está una Nueva o una Guardada, para que [deshacer] o [deshacerGuardada] la regrese ahí. */
    fun lugar(noticia: Noticia): Int = (if (noticia in guardadas) guardadas else porRevisar).indexOf(noticia)

    /** Deshace Guardar o Eliminar: la noticia vuelve al [lugar] que tenía. Las que hayan llegado mientras tanto van después. */
    fun deshacer(noticia: Noticia, lugar: Int = 0) = copy(porRevisar = porRevisar.con(noticia, lugar), guardadas = guardadas - noticia)

    /** Lo mismo con una En espera, que vuelve a su lugar en la pila. */
    fun deshacer(espera: EnEspera) = copy(enEspera = (enEspera + espera).sortedWith(porCaducar), guardadas = guardadas - espera.noticia)

    /** Lo mismo con una Guardada que se eliminó. */
    fun deshacerGuardada(noticia: Noticia, lugar: Int) = copy(guardadas = guardadas.con(noticia, lugar))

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

private fun List<Noticia>.con(noticia: Noticia, lugar: Int) = take(lugar) + noticia + drop(lugar)

/** Las de [newsletter] y [seccion]; sin ellos, todas. */
fun List<Noticia>.de(newsletter: Newsletter?, seccion: String?): List<Noticia> =
    filter { (newsletter == null || it.newsletter == newsletter) && (seccion == null || it.seccion == seccion) }

/** Las secciones que hay, en el orden en que aparecen. */
fun List<Noticia>.secciones(): List<String> = map { it.seccion }.filter { it.isNotEmpty() }.distinct()

/** Los ids crecen conforme llegan las noticias. */
private val porCaducar = compareBy<EnEspera>({ it.dias }, { it.noticia.id })
