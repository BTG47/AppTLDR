package com.btg47.tldr.inicio

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.fondo.Fondo
import com.btg47.tldr.fondo.Fondo.Companion.ANCHO
import com.btg47.tldr.fondo.Resorte
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.mundo
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Al proyectar más de esto, en dp, la tarjeta se decide. */
const val PUNTO = 110f

private const val ESPERA_REPARTO = .78f
private const val ENTRE_TARJETAS = .04f
private const val DURA_RELEVO = 1.35f
internal const val FUERA_ABAJO = 760f

/** Un mazo de la mesa al abrirse otro ([fuera]: sale por un lado) o él mismo ([acerca]: crece y se desvanece). */
class MazoVivo {
    val fuera = Resorte(rigidez = 330f, amortiguacion = 34f)
    val acerca = Resorte(rigidez = 330f, amortiguacion = 34f)
    val presencia get() = ((1 - fuera.valor) * (1 - acerca.valor)).coerceIn(0f, 1f)
}

/**
 * Lo que pasa en Inicio: la mesa, el mazo abierto y sus tarjetas en movimiento.
 *
 * La física vive en variables normales y [cuadro] avisa que cambió: quien dibuja lo lee y se repinta,
 * sin recomponer. Solo lo que cambia la estructura de la pantalla es estado de Compose.
 */
@Stable
class EstadoInicio(private val inicial: Revision, val fondo: Fondo, quieto: Boolean, private val vibra: () -> Unit) {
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

    val mazos = inicial.newsletters.associateWith { MazoVivo() }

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

    fun cuna(decision: Decision) = cunas[decision.ordinal]

    // --- Cambiar de mazo ---

    /** [x], [y]: dónde se tocó, en las medidas del diseño. [desde]: altura del mazo respecto a la tarjeta en reposo. */
    fun abre(newsletter: Newsletter, x: Float, y: Float, desde: Float) {
        if (abierto != null || revision.mazo(newsletter).isEmpty()) return
        entra(newsletter, x, y)
        mano.first().run {
            this.y = desde
            alzada.fija(0f)
            entrada = 0f
        }
        asienta()
    }

    fun regresa(x: Float, y: Float) {
        if (abierto == null) return
        saltaRelevo()
        abierto = null
        tomada = null
        pasoElPunto = false
        fondo.abre(MundoMesa, x, y, quieto)
        mano.take(2).asReversed().forEach {
            it.vx = 0f
            it.lanza(Salida.Abajo)
            salientes += it
        }
        mano.clear()
        asienta()
    }

    private fun entra(newsletter: Newsletter, x: Float, y: Float) {
        abierto = newsletter
        elegido = newsletter
        fondo.abre(newsletter.mundo, x, y, quieto)
        mano.clear()
        completaMano(1)
        faltaReponer = ENTRE_TARJETAS
        mano.first().alzada.fija(1f)
    }

    private fun releva(newsletter: Newsletter, x: Float) {
        porRepartir = true
        entra(newsletter, x, 420f)
        // Sin la mesa a la vista, los mazos cambian de lugar sin moverse
        mazos.forEach { (suyo, mazo) ->
            mazo.fuera.fija(if (suyo == newsletter) 0f else 1f)
            mazo.acerca.fija(if (suyo == newsletter) 1f else 0f)
        }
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
        if (tarjeta !== mano.firstOrNull() || porRepartir) return
        val conDedo = tomada === tarjeta
        if (!pasoElPunto) vibra()
        tomada = null
        pasoElPunto = false
        revision = revision.decidir(tarjeta.noticia, decision)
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
                // Son noticias de prueba: al acabarlas todas, la mesa vuelve a empezar. "Terminaste por hoy" es de #12
                revision = inicial
                regresa(Fondo.INICIO_X, Fondo.INICIO_Y)
            }
        }
        asienta()
    }

    // --- El dedo ---

    /** Atrapa la tarjeta de enfrente, aunque venga en vuelo. */
    fun toma(): TarjetaViva? {
        if (porRepartir) return null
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

    fun tocaHorizonte(x: Float) {
        if (abierto == null && !quieto) fondo.cae(x)
    }

    // --- El tiempo ---

    fun avanza(dt: Float) {
        repeat(2) { paso(dt / 2) }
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
            tarjeta.entrada += dt
            if (tarjeta !== tomada && !porRepartir) tarjeta.regresa(dt)
        }
        if (frente != null) {
            frente.alzada.avanza(1f, dt, .0004f)
            // Al apartar la de enfrente, la de atrás se acerca
            val lugar = if (frente.repartida && frente.y > 1) 0f else (max(abs(frente.x), -frente.y) / 170).coerceIn(0f, 1f)
            mano.getOrNull(1)?.alzada?.avanza(lugar, dt, .0004f)
        }
        salientes.removeAll { it.sale(dt) }
        avanzaCunas(dt)
        mazos.forEach { (newsletter, mazo) ->
            mazo.fuera.avanza(if (abierto == null || newsletter == abierto) 0f else 1f, dt, .001f)
            mazo.acerca.avanza(if (newsletter == abierto) 1f else 0f, dt, .001f)
        }
        fondo.avanza(dt, frente?.x ?: 0f, enMesa = abierto == null)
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
        mazos.forEach { (newsletter, mazo) ->
            mazo.fuera.fija(if (abierto == null || newsletter == abierto) 0f else 1f)
            mazo.acerca.fija(if (newsletter == abierto) 1f else 0f)
        }
        fondo.aquieta()
        cuadro++
    }
}
