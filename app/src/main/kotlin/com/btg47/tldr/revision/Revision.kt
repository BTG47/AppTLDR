package com.btg47.tldr.revision

import java.time.LocalDate

/** Un correo que no se entendió y sigue en la bandeja. [fecha]: el día en que llegó. */
data class CorreoConError(val id: String, val newsletter: Newsletter, val fecha: LocalDate)

/**
 * Lo que falta por revisar: las Nuevas, repartidas en un mazo por newsletter en el orden de la mesa, y las En espera. Y las Guardadas.
 * Guarda también lo que Config oculta, para que encenderlo lo regrese a su lugar.
 */
data class Revision(
    /** Con los apagados, en el orden de Config. */
    val todos: List<Newsletter>,
    private val porRevisar: List<Noticia>,
    /** La que caduca antes va primero. */
    private val esperando: List<EnEspera> = emptyList(),
    /** De cuáles llegó alguna noticia de hoy, aunque ya se haya decidido. */
    private val llegaron: Set<Newsletter> = todos.toSet(),
    /** Hoy se guardó o eliminó alguna, aunque fuera de otro día. */
    private val seDecidio: Boolean = false,
    /** La más reciente primero. */
    val guardadas: List<Noticia> = emptyList(),
    val apagados: Set<Newsletter> = emptySet(),
    val conPatrocinios: Boolean = false,
    private val errores: List<CorreoConError> = emptyList(),
) {
    /** Los que tienen mazo en la mesa. */
    val newsletters = todos.filter { it !in apagados }
    private val nuevas = porRevisar.filter(::seVe)
    val enEspera = esperando.filter { seVe(it.noticia) }
    val llegaronHoy get() = newsletters.any { it in llegaron }
    val conError get() = errores.filter { it.newsletter !in apagados }

    private fun seVe(noticia: Noticia) = noticia.newsletter !in apagados && (conPatrocinios || !noticia.patrocinio)

    fun enciende(newsletter: Newsletter, si: Boolean) = copy(apagados = if (si) apagados - newsletter else apagados + newsletter)

    /** Cambia de lugar con el de arriba, aunque esté apagado. */
    fun sube(newsletter: Newsletter): Revision {
        val lugar = todos.indexOf(newsletter)
        return if (lugar < 1) this else copy(todos = todos.take(lugar - 1) + newsletter + todos[lugar - 1] + todos.drop(lugar + 1))
    }

    /** Noticias sin decidir de todos los mazos. */
    val porVer: Int get() = nuevas.size

    /** Ya no queda nada, y sí hubo algo que revisar. */
    val terminada: Boolean get() = nuevas.isEmpty() && enEspera.isEmpty() && (llegaronHoy || seDecidio) && newsletters.isNotEmpty()

    fun mazo(newsletter: Newsletter): List<Noticia> = nuevas.filter { it.newsletter == newsletter }

    /** Las Nuevas de todos los mazos, en el orden de la mesa. [newsletter] y [seccion] las filtran. */
    fun lista(newsletter: Newsletter? = null, seccion: String? = null): List<Noticia> =
        newsletters.flatMap(::mazo).de(newsletter, seccion)

    /** Si es Nueva o está En espera, y no está oculta. */
    fun faltaDecidir(id: Int) = nuevas.any { it.id == id } || enEspera.any { it.noticia.id == id }

    /** Los que se pueden filtrar en Guardado: también uno apagado, si tiene guardadas. */
    val newslettersConGuardadas: List<Newsletter> get() = guardadas.map { it.newsletter }.let { suyos ->
        (todos.filter { it !in apagados || it in suyos } + suyos).distinct()
    }

    /** Una noticia que ya no está por revisar se ignora: un doble toque no decide dos veces. Una Guardada solo se puede eliminar. */
    fun decidir(noticia: Noticia, decision: Decision): Revision {
        if (noticia in guardadas) return if (decision == Decision.Eliminar) copy(guardadas = guardadas - noticia) else this
        val conEsta = if (decision == Decision.Guardar) listOf(noticia) + guardadas else guardadas
        if (noticia !in porRevisar) {
            if (decision == Decision.Despues || esperando.none { it.noticia == noticia }) return this
            return copy(esperando = esperando.filter { it.noticia != noticia }, seDecidio = true, guardadas = conEsta)
        }
        val resto = porRevisar - noticia
        return if (decision == Decision.Despues) copy(porRevisar = resto + noticia) else copy(porRevisar = resto, seDecidio = true, guardadas = conEsta)
    }

    /** Dónde está una Nueva o una Guardada, para que [deshacer] o [deshacerGuardada] la regrese ahí. */
    fun lugar(noticia: Noticia): Int = (if (noticia in guardadas) guardadas else porRevisar).indexOf(noticia)

    /** Deshace Guardar o Eliminar: la noticia vuelve al [lugar] que tenía. Las que hayan llegado mientras tanto van después. */
    fun deshacer(noticia: Noticia, lugar: Int = 0) = copy(porRevisar = porRevisar.con(noticia, lugar), guardadas = guardadas.sin(noticia))

    /** Lo mismo con una En espera, que vuelve a su lugar en la pila. */
    fun deshacer(espera: EnEspera) = copy(esperando = (esperando + espera).sortedWith(porCaducar), guardadas = guardadas.sin(espera.noticia))

    /** Lo mismo con una Guardada que se eliminó. */
    fun deshacerGuardada(noticia: Noticia, lugar: Int) = copy(guardadas = guardadas.con(noticia, lugar))

    /** Agrega las de [otra] con id mayor que [id]: las demás ya estaban, o ya se decidieron. Lo elegido en Config se queda. */
    fun conPosteriores(otra: Revision, id: Int) = copy(
        todos = todos + (otra.todos - todos.toSet()),
        porRevisar = porRevisar + otra.porRevisar.filter { it.id > id },
        esperando = (esperando + otra.esperando.filter { it.noticia.id > id }).sortedWith(porCaducar),
        llegaron = llegaron + otra.llegaron,
        errores = otra.errores,
    )

    val ultimoId: Int get() = maxOf(porRevisar.maxOfOrNull { it.id } ?: 0, esperando.maxOfOrNull { it.noticia.id } ?: 0)

    /** El mazo que sigue después de [terminado]; al llegar al último, vuelve a empezar por el primero. */
    fun relevo(terminado: Newsletter): Newsletter? {
        val lugar = newsletters.indexOf(terminado)
        return (newsletters.drop(lugar + 1) + newsletters.take(lugar)).firstOrNull { mazo(it).isNotEmpty() }
    }
}

/** Por id: su link o su imagen pudieron llegar después de decidirla. */
private fun List<Noticia>.sin(noticia: Noticia) = filter { it.id != noticia.id }

private fun List<Noticia>.con(noticia: Noticia, lugar: Int) = take(lugar) + noticia + drop(lugar)

/** Las de [newsletter] y [seccion]; sin ellos, todas. */
fun List<Noticia>.de(newsletter: Newsletter?, seccion: String?): List<Noticia> =
    filter { (newsletter == null || it.newsletter == newsletter) && (seccion == null || it.seccion == seccion) }

/** Las secciones que hay, en el orden en que aparecen. */
fun List<Noticia>.secciones(): List<String> = map { it.seccion }.filter { it.isNotEmpty() }.distinct()

/** Los ids crecen conforme llegan las noticias. */
private val porCaducar = compareBy<EnEspera>({ it.dias }, { it.noticia.id })
