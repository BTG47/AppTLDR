package com.btg47.tldr.inicio

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.articulos.Vista
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.fondo.Fondo
import com.btg47.tldr.fondo.Fondo.Companion.ANCHO
import com.btg47.tldr.fondo.Globo
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.mundo
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Al proyectar más de esto, en dp, la tarjeta se decide. */
const val PUNTO = 110f

/** Al abrir desde la mesa, el mundo espera a que el globo ruede con su luna llena. */
private const val ESPERA_MUNDO = .34f
private const val ESPERA_REPARTO = .78f
private const val ENTRE_TARJETAS = .04f
private const val DURA_RELEVO = 1.35f
internal const val FUERA_ABAJO = 760f

/** Lo más que baja la cinta al jalar la mesa. */
private const val BAJA_LA_CINTA = 46f

/** Desde dónde regresa a los lados una tarjeta que ya había salido. */
private const val FUERA_AL_LADO = 420f

/** Lo último que se guardó o eliminó, mientras se puede deshacer. */
class PorDeshacer(val noticia: Noticia, val decision: Decision)

/**
 * Lo que pasa en Inicio: la mesa, el mazo abierto y sus tarjetas en movimiento.
 *
 * La física vive en variables normales y [cuadro] avisa que cambió: quien dibuja lo lee y se repinta,
 * sin recomponer. Solo lo que cambia la estructura de la pantalla es estado de Compose.
 */
@Stable
class EstadoInicio(
    inicial: Revision,
    val fondo: Fondo,
    quieto: Boolean,
    private val almacen: Almacen? = null,
    private val vistas: Map<Int, Vista> = emptyMap(),
    private val vibra: () -> Unit,
) {
    var cuadro by mutableIntStateOf(0)
        private set
    var revision by mutableStateOf(inicial)
        private set
    var abierto by mutableStateOf<Newsletter?>(null)
        private set

    /** Tarjetas del mazo abierto: la de enfrente, la que asoma y una tercera ya preparada fuera de la vista. */
    val mano = mutableStateListOf<TarjetaViva>()
    val salientes = mutableStateListOf<TarjetaViva>()

    /** Nombre que cruza la pantalla entre dos mazos. */
    var relevo by mutableStateOf<Newsletter?>(null)
        private set
    var tiempoRelevo = 0f
        private set
    private var porRepartir = false

    var porDeshacer by mutableStateOf<PorDeshacer?>(null)
        private set

    val llavero = Llavero(inicial.newsletters, fondo)

    /** La noticia más nueva que ya se mostró. */
    private var ultimoId = inicial.ultimoId

    /** Se jaló la mesa para actualizar. */
    var alJalar: () -> Unit = {}
    private var desdeJalon = 0f
    private var pasoElJalon = false

    /** La tarjeta que se quedó en su lugar al regresar, hasta que su etiqueta la cubre. */
    private var cubierta: TarjetaViva? = null

    /** Mazo que se tocó mientras otro regresaba a la mesa: se abre al llegar. */
    private var pendiente: Newsletter? = null

    /** El último mazo abierto: sus colores siguen en las cuñas mientras se van. */
    var elegido by mutableStateOf<Newsletter?>(null)
        private set

    /** Cuánto ha entrado la cuña de cada decisión, de 0 a 1. */
    private val cunas = FloatArray(Decision.entries.size)
    private var pulso: Decision? = null
    private var quedaPulso = 0f

    private var tomada: TarjetaViva? = null
    private var pasoElPunto = false

    // Dónde estaba la tarjeta al atraparla: puede venir en vuelo
    private var tomadaX = 0f
    private var tomadaY = 0f
    private var turno = 0
    private var faltaReponer = 0f

    var quieto = quieto
        set(valor) {
            field = valor
            if (valor) aquieta()
        }

    init {
        cuentaPorVer()
        if (quieto) aquieta()
    }

    /** La tarjeta de enfrente existe desde que se toca su etiqueta, pero solo se ve cuando esta ya llegó a su lugar. */
    val tarjetaALaVista get() = llavero.avance >= CUBRE

    /** Las tarjetas y las etiquetas ocupan el mismo lugar en cualquier pantalla. */
    fun acomoda(medidas: Medidas) {
        llavero.medidas = medidas
        llavero.coloca()
    }

    private fun cuentaPorVer() = llavero.etiquetas.forEach { it.cuenta(revision.mazo(it.newsletter).size) }

    /** El link y la imagen de [noticia], que pueden llegar cuando su tarjeta ya se ve. */
    fun vista(noticia: Noticia) = vistas[noticia.id] ?: Vista(noticia.url, noticia.imagen)

    fun cuna(decision: Decision) = cunas[decision.ordinal]

    // --- El correo ---

    /** Nada a medias: la pantalla se puede volver a armar sin que se note. */
    val enReposo get() = llavero.enMesa && porDeshacer == null && llavero.enfocada == null && !fondo.jalando

    /** Llegaron noticias de los newsletters que ya están en la mesa: van al final de su mazo. */
    fun llega(leida: Revision) {
        revision = revision.conPosteriores(leida, ultimoId)
        ultimoId = maxOf(ultimoId, leida.ultimoId)
        cuentaPorVer()
        if (abierto != null) faltaReponer = ENTRE_TARJETAS
        asienta()
        repinta()
    }

    fun avisa(texto: String?) {
        if (fondo.aviso == texto) return
        fondo.aviso = texto
        repinta()
    }

    /** El dedo atrapa la cinta donde esté, aunque venga de regreso. */
    fun tomaJalon() {
        fondo.jalando = true
        desdeJalon = fondo.jalon.valor
        pasoElJalon = false
    }

    /** [dy]: cuánto ha bajado el dedo. La cinta se resiste. */
    fun jala(dy: Float) {
        fondo.jalon.fija((desdeJalon + max(0f, dy) * .35f).coerceAtMost(BAJA_LA_CINTA))
        val paso = dy > PUNTO
        if (paso && !pasoElJalon) vibra()
        pasoElJalon = paso
        repinta()
    }

    /** Solo actualiza si pasó el punto y el gesto no se canceló. */
    fun sueltaJalon(cancelado: Boolean = false) {
        fondo.jalando = false
        if (pasoElJalon && !cancelado) alJalar()
        pasoElJalon = false
        asienta()
    }

    // --- Cambiar de mazo ---

    /** Abre un mazo desde su etiqueta. También a medio regreso: si es otro, espera a que el primero llegue a la mesa. */
    fun abre(newsletter: Newsletter) {
        if (abierto != null || revision.mazo(newsletter).isEmpty()) return
        if (llavero.elegida != null && llavero.elegida?.newsletter != newsletter) {
            pendiente = newsletter
            return
        }
        pendiente = null
        llavero.abre(newsletter)
        val sigueAhi = cubierta
        cubierta = null
        entra(newsletter, ANCHO / 2, Globo.CENTRO_Y - Globo.RADIO + 26 + llavero.medidas.bajaFondo, espera = ESPERA_MUNDO)
        if (sigueAhi != null) salientes -= sigueAhi
        // Tras deshacer, la de enfrente ya es otra
        if (sigueAhi != null && sigueAhi.noticia == mano.first().noticia) {
            mano[0] = sigueAhi
        } else {
            mano.first().entrada = 0f
        }
        asienta()
    }

    /** [x], [y]: dónde se tocó, en las medidas del fondo: de ahí sale el círculo. */
    fun regresa(x: Float, y: Float) {
        if (abierto == null) return
        saltaRelevo()
        abierto = null
        tomada = null
        pasoElPunto = false
        cuentaPorVer()
        fondo.abre(MundoMesa, x, y, quieto)
        // La etiqueta vuelve a cubrir la tarjeta; si todavía no se veía, no hay qué cubrir
        mano.firstOrNull()?.takeIf { tarjetaALaVista }?.let {
            cubierta = it
            salientes += it
        }
        mano.clear()
        llavero.cierra()
        asienta()
    }

    /** El dedo pasa por las etiquetas: [vibracion] solo al cambiar de una a otra sin soltar. */
    fun enfoca(etiqueta: Etiqueta?, vibracion: Boolean = false) {
        if (etiqueta === llavero.enfocada) return
        llavero.enfoca(etiqueta)
        if (vibracion && etiqueta != null) vibra()
        asienta()
    }

    fun gira(recorrido: Float) {
        llavero.gira(recorrido)
        asienta()
    }

    fun sueltaGiro(velocidad: Float) {
        llavero.sueltaGiro(velocidad)
        asienta()
    }

    private fun entra(newsletter: Newsletter, x: Float, y: Float, espera: Float = 0f) {
        abierto = newsletter
        elegido = newsletter
        fondo.abre(newsletter.mundo, x, y, quieto, espera)
        mano.clear()
        completaMano(1)
        faltaReponer = ENTRE_TARJETAS
        mano.first().alzada.fija(1f)
    }

    private fun releva(newsletter: Newsletter, x: Float) {
        porRepartir = true
        entra(newsletter, x, 420f)
        llavero.fijaAbierto(newsletter)
        relevo = newsletter
        tiempoRelevo = 0f
    }

    /** Devuelve si había un relevo que saltar. */
    fun saltaRelevo(): Boolean {
        if (relevo == null) return false
        val reparte = porRepartir
        porRepartir = false
        relevo = null
        return reparte
    }

    /** La mano siempre es el principio del mazo: se completa en orden. */
    private fun completaMano(hasta: Int) {
        val mazo = revision.mazo(abierto ?: return)
        while (mano.size < min(hasta, mazo.size)) {
            val tarjeta = TarjetaViva(mazo[mano.size], turno++)
            if (porRepartir) {
                tarjeta.y = FUERA_ABAJO
                tarjeta.repartida = true
            }
            mano += tarjeta
        }
    }

    // --- Decidir ---

    fun decide(tarjeta: TarjetaViva, decision: Decision) {
        val newsletter = abierto ?: return
        if (tarjeta !== mano.firstOrNull() || porRepartir || !tarjetaALaVista) return
        val conDedo = tomada === tarjeta
        if (!pasoElPunto) vibra()
        tomada = null
        pasoElPunto = false
        revision = revision.decidir(tarjeta.noticia, decision)
        almacen?.decide(tarjeta.noticia, decision)
        porDeshacer = if (decision == Decision.Despues) null else PorDeshacer(tarjeta.noticia, decision)
        mano.removeAt(0)
        tarjeta.lanza(decision.salida)
        salientes += tarjeta
        fondo.empuja(decision.salida.x)
        // La cuña termina de entrar aunque la tarjeta haya salido por inercia o con un botón
        pulso = decision
        quedaPulso = if (conDedo) .1f else .18f
        if (revision.mazo(newsletter).isNotEmpty()) {
            completaMano(2)
            faltaReponer = .3f
            mano.first().alzada.velocidad = 2f
        } else {
            val siguiente = revision.relevo(newsletter)
            if (siguiente != null) {
                releva(siguiente, ANCHO / 2 * (1 + decision.salida.x))
            } else {
                // "Terminaste por hoy" es de #12
                regresa(Fondo.INICIO_X, Fondo.INICIO_Y)
            }
        }
        asienta()
    }

    /** La última noticia guardada o eliminada regresa al frente, aunque ya se vea otro mazo o la mesa. */
    fun deshace() {
        val (noticia, salida) = porDeshacer?.let { it.noticia to it.decision.salida } ?: return
        val suyo = noticia.newsletter
        porDeshacer = null
        saltaRelevo()
        tomada = null
        pasoElPunto = false
        revision = revision.deshacer(noticia)
        almacen?.deshace(noticia)
        // Con otro mazo a medio abrir, primero regresa ese a la mesa
        if (abierto != suyo && !llavero.abierto) regresa(Fondo.INICIO_X, Fondo.INICIO_Y)
        if (abierto == null) {
            cuentaPorVer()
            abre(suyo)
            return
        }
        // Si todavía va saliendo, regresa desde donde esté
        val tarjeta = salientes.firstOrNull { it.noticia == noticia }?.also { salientes -= it }
            ?: TarjetaViva(noticia, turno++).apply { x = salida.x * FUERA_AL_LADO }
        tarjeta.alzada.fija(1f)
        val deEnfrente = mano.first()
        if (abierto == suyo) {
            deEnfrente.abierta = false
            mano.add(0, tarjeta)
            if (mano.size > 3) mano.removeAt(3)
        } else {
            entra(suyo, ANCHO / 2 * (1 + salida.x), 420f)
            llavero.fijaAbierto(suyo)
            mano[0] = tarjeta
            // La del otro mazo deja su lugar en la misma dirección en que llega esta
            deEnfrente.lanza(if (salida.x > 0) Salida.Izquierda else Salida.Derecha)
            salientes += deEnfrente
        }
        asienta()
    }

    /** Pasó el tiempo para deshacer [accion]. */
    fun vence(accion: PorDeshacer) {
        if (porDeshacer === accion) porDeshacer = null
    }

    // --- El dedo ---

    /** Atrapa la tarjeta de enfrente, aunque venga en vuelo. */
    fun toma(): TarjetaViva? {
        if (porRepartir || !tarjetaALaVista) return null
        val frente = mano.firstOrNull() ?: return null
        frente.vx = 0f
        frente.vy = 0f
        frente.entrada = 9f
        pasoElPunto = false
        tomada = frente
        tomadaX = frente.x
        tomadaY = frente.y
        return frente
    }

    /** [dx], [dy]: cuánto se ha movido el dedo. Hacia abajo la tarjeta se resiste, porque ahí no hay decisión. */
    fun arrastra(dx: Float, dy: Float) {
        val tarjeta = tomada ?: return
        tarjeta.x = tomadaX + dx
        tarjeta.y = tomadaY + when {
            tarjeta.abierta -> 0f
            abs(tarjeta.x) > abs(dy) -> dy * .12f
            dy > 0 -> dy * .18f
            else -> dy
        }
        val paso = abs(tarjeta.x) > PUNTO || subida(tarjeta) > PUNTO
        if (paso && !pasoElPunto) vibra()
        pasoElPunto = paso
        if (quieto) {
            avanzaCunas(0f)
            cuadro++
        }
    }

    /** Lo que el dedo la ha subido: una tarjeta atrapada al entrar no cuenta su propio vuelo. */
    private fun subida(tarjeta: TarjetaViva) = tomadaY - tarjeta.y

    /** Suelta con la velocidad del dedo, en dp por segundo. */
    fun suelta(vx: Float, vy: Float) {
        val tarjeta = tomada ?: return
        tarjeta.vx = vx
        tarjeta.vy = if (tarjeta.abierta) 0f else vy
        val px = tarjeta.x + tarjeta.vx * .12f
        val py = -subida(tarjeta) + tarjeta.vy * .12f
        when {
            abs(px) > PUNTO && abs(px) > abs(py) && px * tarjeta.x > 0 ->
                decide(tarjeta, if (px > 0) Decision.Guardar else Decision.Eliminar)
            py < -PUNTO && subida(tarjeta) > 0 -> decide(tarjeta, Decision.Despues)
            else -> cancela()
        }
    }

    fun cancela() {
        tomada = null
        pasoElPunto = false
        asienta()
    }

    fun tocaGlobo(x: Float, y: Float) {
        if (!quieto) llavero.tocaGlobo(x, y)
    }

    // --- El tiempo ---

    /** Algo que no se mueve cambió: hace falta otro cuadro aunque las animaciones estén desactivadas. */
    fun repinta() {
        cuadro++
    }

    fun avanza(dt: Float) {
        repeat(2) { paso(dt / 2) }
        llavero.coloca()
        cuadro++
    }

    private fun paso(dt: Float) {
        if (relevo != null) {
            tiempoRelevo += dt
            if (tiempoRelevo >= ESPERA_REPARTO) porRepartir = false
            if (tiempoRelevo >= DURA_RELEVO) relevo = null
        }
        if (faltaReponer > 0) {
            faltaReponer -= dt
            // De una en una, para no preparar varias tarjetas en el mismo cuadro
            if (faltaReponer <= 0 && mano.size < 3) {
                completaMano(mano.size + 1)
                faltaReponer = ENTRE_TARJETAS
            }
        }
        val frente = mano.firstOrNull()
        for (i in mano.indices) {
            val tarjeta = mano[i]
            if (tarjetaALaVista) tarjeta.entrada += dt
            if (tarjeta !== tomada && !porRepartir) tarjeta.regresa(dt)
        }
        if (frente != null) {
            frente.alzada.avanza(1f, dt, .0004f)
            // Al apartar la de enfrente, la de atrás se acerca
            val lugar = if (frente.repartida && frente.y > 1) 0f else (max(abs(frente.x), -frente.y) / 170).coerceIn(0f, 1f)
            mano.getOrNull(1)?.alzada?.avanza(lugar, dt, .0004f)
        }
        cubierta?.regresa(dt)
        if (!tarjetaALaVista) cubierta = null
        salientes.removeAll { it !== cubierta && it.sale(dt) }
        avanzaCunas(dt)
        fondo.avanza(dt, frente?.x ?: 0f, enMesa = abierto == null)
        llavero.avanza(dt)
        if (llavero.enMesa) pendiente?.let(::abre)
    }

    private fun avanzaCunas(dt: Float) {
        val tarjeta = tomada
        quedaPulso -= dt
        if (quedaPulso <= 0) pulso = null
        for (decision in Decision.entries) {
            val i = decision.ordinal
            cunas[i] = when {
                tarjeta != null -> avanceDelDedo(tarjeta, decision)
                pulso == decision -> 1 - (1 - cunas[i]) * exp(-dt * 24)
                else -> cunas[i] * exp(-dt * 16)
            }
        }
    }

    private fun avanceDelDedo(tarjeta: TarjetaViva, decision: Decision) = when (decision) {
        Decision.Guardar -> tarjeta.x / PUNTO
        Decision.Eliminar -> -tarjeta.x / PUNTO
        Decision.Despues -> if (abs(tarjeta.x) < 50) subida(tarjeta) / PUNTO else 0f
    }.coerceIn(0f, 1f)

    // --- Animaciones de Android desactivadas ---

    private fun asienta() {
        if (quieto) aquieta()
    }

    private fun aquieta() {
        relevo = null
        porRepartir = false
        salientes.clear()
        completaMano(3)
        mano.forEachIndexed { i, tarjeta ->
            tarjeta.reposa()
            tarjeta.alzada.fija(if (i == 0) 1f else 0f)
        }
        cunas.fill(0f)
        pulso = null
        cubierta = null
        fondo.aquieta()
        llavero.aquieta()
        pendiente?.let(::abre)
        cuadro++
    }
}
