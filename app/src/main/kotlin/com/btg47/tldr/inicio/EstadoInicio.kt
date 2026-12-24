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
private const val DURA_RELEVO = 1.35f
private const val FUERA_ABAJO = 760f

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

    /** Por mazo de la mesa: 0 en su lugar, 1 fuera. */
    val fuera = inicial.newsletters.associateWith { Resorte(rigidez = 330f, amortiguacion = 34f) }
    var elegido by mutableStateOf<Newsletter?>(null)
        private set

    /** Cuánto ha entrado la cuña de cada decisión, de 0 a 1. */
    private val cunas = FloatArray(Decision.entries.size)
    private var pulso: Decision? = null
    private var quedaPulso = 0f

    private var tomada: TarjetaViva? = null
    private var pasoElPunto = false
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
        elegido = newsletter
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
        elegido = abierto
        abierto = null
        tomada = null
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
        fondo.abre(newsletter.mundo, x, y, quieto)
        mano.clear()
        completaMano(3)
        mano.first().alzada.fija(1f)
    }

    private fun releva(newsletter: Newsletter, x: Float) {
        elegido = newsletter
        entra(newsletter, x, 420f)
        mano.forEach {
            it.y = FUERA_ABAJO
            it.repartida = true
        }
        relevo = newsletter
        tiempoRelevo = 0f
        porRepartir = true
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
        while (mano.size < min(hasta, mazo.size)) mano += TarjetaViva(mazo[mano.size], turno++)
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
        if (!conDedo) {
            pulso = decision
            quedaPulso = .18f
        }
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
                regresa(ANCHO / 2, 690f)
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
        return frente
    }

    /** [x], [y]: a dónde la lleva el dedo. Hacia abajo se resiste, porque ahí no hay decisión. */
    fun arrastra(x: Float, y: Float) {
        val tarjeta = tomada ?: return
        tarjeta.x = x
        tarjeta.y = when {
            tarjeta.abierta -> 0f
            abs(x) > abs(y) -> y * .12f
            y > 0 -> y * .18f
            else -> y
        }
        val paso = abs(tarjeta.x) > PUNTO || tarjeta.y < -PUNTO
        if (paso && !pasoElPunto) vibra()
        pasoElPunto = paso
        if (quieto) {
            avanzaCunas(0f)
            cuadro++
        }
    }

    /** Suelta con la velocidad del dedo, en dp por segundo. */
    fun suelta(vx: Float, vy: Float) {
        val tarjeta = tomada ?: return
        tarjeta.vx = vx
        tarjeta.vy = if (tarjeta.abierta) 0f else vy
        val px = tarjeta.x + tarjeta.vx * .12f
        val py = tarjeta.y + tarjeta.vy * .12f
        when {
            abs(px) > PUNTO && abs(px) > abs(py) && px * tarjeta.x > 0 ->
                decide(tarjeta, if (px > 0) Decision.Guardar else Decision.Eliminar)
            py < -PUNTO && tarjeta.y < 0 -> decide(tarjeta, Decision.Despues)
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
            if (faltaReponer <= 0) completaMano(3)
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
        fuera.forEach { (newsletter, resorte) ->
            resorte.avanza(if (abierto == null) 0f else 1f, dt, .001f)
            if (abierto != null && relevo != null && newsletter == elegido) resorte.fija(1f)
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
        Decision.Despues -> if (abs(tarjeta.x) < 50) -tarjeta.y / PUNTO else 0f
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
        fuera.values.forEach { it.fija(if (abierto == null) 0f else 1f) }
        fondo.aquieta()
        cuadro++
    }
}
