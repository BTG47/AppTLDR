package com.btg47.tldr.inicio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.fondo.Fondo
import com.btg47.tldr.fondo.Globo
import com.btg47.tldr.fondo.Marea
import com.btg47.tldr.fondo.Resorte
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.fondo.suaviza
import com.btg47.tldr.fondo.tramo
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.ui.LISTO
import com.btg47.tldr.ui.MundoTerminado
import com.btg47.tldr.ui.mundo
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/** Largo de una etiqueta en la mesa, en unidades del diseño. */
internal const val LARGO = 268f

/** De la etiqueta, lo que queda del lado del globo antes del punto donde se une. */
internal const val MARGEN = 16f

/** Desde este avance la etiqueta ya cubre el lugar de la tarjeta, que puede aparecer debajo. */
internal const val CUBRE = .62f

private const val DURA_ABRIR = .82f
private const val CABEN = 5
private const val GRADO = (PI / 180).toFloat()

/** Un mazo en la mesa. Sus medidas de dibujo se calculan en cada cuadro; [x], [y] es donde se une al globo. */
class Etiqueta(val newsletter: Newsletter, val indice: Int) {
    val mundo = newsletter.mundo
    val foco = Resorte(rigidez = 520f, amortiguacion = 25f)
    val marea = Marea(Resorte(rigidez = 70f, amortiguacion = 15f))
    val empuje = Resorte(rigidez = 380f, amortiguacion = 28f)
    val meneo = Resorte(rigidez = 80f, amortiguacion = 5f)

    /** Noticias por ver, y lo que dice su corte diagonal. */
    var porVer by mutableStateOf(0)
        private set
    var cuenta = ""
        private set

    /** Terminado, el mazo pierde su color. */
    val colores get() = if (porVer > 0) mundo else MundoTerminado

    fun cuenta(porVer: Int) {
        this.porVer = porVer
        cuenta = if (porVer > 0) "$porVer" else LISTO
    }

    var x = 0f
    var y = 0f
    var giro = 0f
    var escala = 1f
    var largo = LARGO
    var alto = 0f
    var alfa = 1f

    /** Ángulo sobre el globo y distancia a su borde. */
    var lugar = 0f
    var alza = 0f

    /** Al abrirse: cuánto ha crecido hasta el tamaño de la tarjeta y cuánto se ha recogido hacia su imagen. */
    var crece = 0f
    var tapa = 0f

    /** El nombre se endereza mientras crece. */
    var giroNombre = 0f

    /** Se oscurece mientras otra tiene el foco, de 0 a 1. */
    val apagon = Resorte(rigidez = 520f, amortiguacion = 45f)

    /** Orden de dibujo: 0 en reposo, 1 recién soltada, 2 con el foco o abriéndose. */
    var plano = 0
}

/**
 * El movimiento de la mesa: el globo es el aro y cada mazo, una etiqueta unida a su borde. Todo sale de [avance],
 * de 0 en la mesa a 1 con un mazo abierto, así que se puede regresar a medio camino sin saltos.
 */
class Llavero(newsletters: List<Newsletter>, private val fondo: Fondo) {
    val etiquetas = newsletters.mapIndexed { i, newsletter -> Etiqueta(newsletter, i) }
    var medidas = Medidas.DISENO

    var avance = 0f
        private set
    private var meta = 0f

    /** La que se abre o se cierra. */
    var elegida: Etiqueta? = null
        private set
    var enfocada: Etiqueta? = null
        private set
    private val camara = Resorte(rigidez = 46f, amortiguacion = 12f)

    /** Cuánto se ha girado el globo cuando no caben todas. Es estado para que el lector de pantalla las siga. */
    var rollo by mutableFloatStateOf(0f)
        private set
    private var impulso = 0f
    private var enDedo = false
    private var tomado = 0f

    val altoEtiqueta = when (etiquetas.size) { in 0..3 -> 116f; 4 -> 98f; else -> 80f }
    val separacion = when (etiquetas.size) { in 0..3 -> 146f; 4 -> 116f; else -> 92f }
    val tope = max(0, etiquetas.size - CABEN) * separacion

    val enMesa get() = avance == 0f && meta == 0f
    val abierto get() = avance == 1f

    init {
        fondo.mareas = etiquetas.map { it.marea }
        fondo.alChocar = ::sacude
        coloca()
    }

    fun etiqueta(newsletter: Newsletter) = etiquetas.first { it.newsletter == newsletter }

    fun abre(newsletter: Newsletter) {
        elegida = etiqueta(newsletter)
        meta = 1f
        enfocada = null
    }

    /** Un mazo se abrió sin pasar por la mesa: al regresar, la etiqueta que baja es la suya. */
    fun fijaAbierto(newsletter: Newsletter) {
        abre(newsletter)
        avance = 1f
        elegida?.let(::aLaVista)
        etiquetas.forEach {
            it.foco.fija(0f)
            it.empuje.fija(0f)
            it.apagon.fija(0f)
            it.marea.nivel.fija(if (it === elegida) 1f else 0f)
        }
    }

    fun cierra() {
        meta = 0f
    }

    // --- El dedo ---

    /** La etiqueta que está bajo el dedo, o null. */
    fun bajo(px: Float, py: Float): Etiqueta? {
        if (tope > 0 && (py < medidas.centroMesa - 262 || py > medidas.centroMesa + 258)) return null
        for (plano in 2 downTo 0) for (i in etiquetas.indices.reversed()) {
            val e = etiquetas[i]
            if (e.plano != plano || e.alfa < .3f) continue
            val dx = px - e.x
            val dy = py - e.y
            val largo = (dx * cos(e.giro) + dy * sin(e.giro)) / e.escala + MARGEN
            val ancho = (dy * cos(e.giro) - dx * sin(e.giro)) / e.escala + e.alto / 2
            if (largo in 0f..e.largo && ancho in 0f..e.alto) return e
        }
        return null
    }

    fun enfoca(etiqueta: Etiqueta?) {
        enfocada = etiqueta
    }

    /** El dedo detiene el globo donde esté, aunque venga girando o de regreso. */
    fun tomaGiro() {
        enDedo = true
        impulso = 0f
        val limite = rollo.coerceIn(-tope, 0f)
        tomado = limite + (rollo - limite) / RESISTE
    }

    /** [recorrido]: cuánto se ha movido el dedo desde que lo tomó. Pasado el límite, el globo se resiste. */
    fun gira(recorrido: Float) {
        val hasta = tomado + recorrido
        val limite = hasta.coerceIn(-tope, 0f)
        rollo = limite + (hasta - limite) * RESISTE
    }

    fun sueltaGiro(velocidad: Float) {
        enDedo = false
        impulso = velocidad
    }

    fun aLaVista(etiqueta: Etiqueta) {
        val i = etiqueta.indice
        rollo = rollo.coerceIn(-i * separacion, 0f).coerceAtMost(-max(0, i - CABEN + 1) * separacion)
        impulso = 0f
    }

    /** Tocar el borde del globo hace caer una carta ahí. */
    fun tocaGlobo(px: Float, py: Float) {
        val globo = fondo.globo
        if (!enMesa || py !in 150f..690f) return
        val dx = px - globo.x
        val dy = py - globo.y
        if (hypot(dx, dy) < globo.radio + 14) {
            fondo.cae(((atan2(dy, dx) / Globo.ALCANCE + .5f) * 340 + 24).coerceIn(0f, Fondo.ANCHO), avance = .4f)
        }
    }

    // --- El tiempo ---

    /** Una carta que choca mece las etiquetas; más a las de abajo. */
    private fun sacude(tamano: Float) = etiquetas.forEach {
        it.meneo.velocidad += (if (it.indice % 2 == 0) 1 else -1) * .42f * (it.indice + 1) / etiquetas.size * tamano
    }

    fun avanza(dt: Float) {
        if (abierto && meta == 1f) return
        avance = (avance + (if (meta == 1f) dt else -dt) / DURA_ABRIR).coerceIn(0f, 1f)
        if (enMesa) elegida = null
        if (!enDedo) {
            val limite = rollo.coerceIn(-tope, 0f)
            if (limite != rollo) {
                impulso += ((limite - rollo) * 190 - impulso * 24) * dt
                rollo += impulso * dt
                if (abs(limite - rollo) < .1f && abs(impulso) < 1) { rollo = limite; impulso = 0f }
            } else if (impulso != 0f) {
                rollo += impulso * dt
                impulso *= exp(-dt * 3.6f)
                if (abs(impulso) < 1) impulso = 0f
            }
        }
        camara.avanza(mira(), dt, .001f)
        for (i in etiquetas.indices) {
            val e = etiquetas[i]
            val conFoco = e === enfocada
            if (conFoco) e.foco.avanza(1f, dt, .001f) else e.foco.avanza(0f, dt, .001f, 330f, 30f)
            // El océano rebota al llenarse con el dedo; al abrir sigue lleno
            val lleno = conFoco || e === elegida && meta == 1f
            e.marea.nivel.avanza(if (lleno) 1f else 0f, dt, .002f, amortiguacion = if (conFoco) 12f else 15f)
            e.empuje.avanza(aparte(e), dt, .01f)
            e.apagon.avanza(if (enfocada == null || conFoco) 0f else 1f, dt, .001f)
            e.meneo.velocidad += sin(fondo.tiempo * .9f + i * 1.7f) * .5f * dt
            e.meneo.avanza(0f, dt, 0f)
            e.meneo.valor = e.meneo.valor.coerceIn(-.3f, .3f)
        }
    }

    /** Sin animaciones, todo queda en su meta. */
    fun aquieta() {
        avance = meta
        if (enMesa) elegida = null
        rollo = rollo.coerceIn(-tope, 0f)
        impulso = 0f
        camara.fija(mira())
        etiquetas.forEach {
            it.foco.fija(if (it === enfocada) 1f else 0f)
            it.marea.nivel.fija(if (it === enfocada || it === elegida) 1f else 0f)
            it.empuje.fija(aparte(it))
            it.apagon.fija(if (enfocada == null || it === enfocada) 0f else 1f)
            it.meneo.fija(0f)
        }
        coloca()
    }

    private fun centrada(indice: Int) = indice - (min(etiquetas.size, CABEN) - 1) / 2f
    private fun mira() = enfocada?.let { centrada(it.indice) } ?: 0f

    /** Las vecinas de la enfocada se hacen a un lado. */
    private fun aparte(e: Etiqueta): Float {
        val pasos = e.indice - (enfocada?.indice ?: return 0f)
        return sign(pasos.toFloat()) * altoEtiqueta * if (abs(pasos) == 1) .1f else .05f
    }

    /** Centro de una etiqueta en reposo, para el lector de pantalla. */
    fun reposoX(e: Etiqueta) = angulo(e).let { Globo.BORDE_MESA - Globo.RADIO_MESA + (Globo.RADIO_MESA + 23) * cos(it) + (LARGO / 2 - MARGEN) * cos(it * CAIDA) }
    fun reposoY(e: Etiqueta) = angulo(e).let { medidas.centroMesa + (Globo.RADIO_MESA + 23) * sin(it) + (LARGO / 2 - MARGEN) * sin(it * CAIDA) }
    private fun angulo(e: Etiqueta) = (centrada(e.indice) * separacion + rollo) / Globo.RADIO_MESA

    /** Acomoda el globo y cada etiqueta. Una vez por cuadro, después de avanzar. */
    fun coloca() {
        val t = fondo.tiempo
        val viaje = suaviza(tramo(avance, 0f, .56f))
        val globo = fondo.globo
        globo.coloca(viaje, medidas.centroMesa, medidas.bajaFondo, fondo.paralaje, fondo.mecidaY)
        fondo.alturaLuna = medidas.centroMesa - 4
        fondo.camara = camara.valor
        fondo.rollo = rollo
        if (abierto) return
        val crece = suaviza(tramo(avance, .12f, CUBRE))
        val tapa = 1 - (1 - tramo(avance, .64f, .9f)).pow(3)
        // Dónde se une la elegida al llegar al lugar de la tarjeta
        val dx = Fondo.ANCHO / 2 - Globo.CENTRO_X
        val dy = medidas.cartaAbajo - MARGEN - Globo.CENTRO_Y - medidas.bajaFondo
        val alzaFinal = hypot(dx, dy) - Globo.RADIO
        val lugarFinal = atan2(dy, dx) + Globo.CUARTO
        for (i in etiquetas.indices) {
            val e = etiquetas[i]
            val esElegida = e === elegida
            val sube = if (esElegida) viaje else 0f
            val f = e.foco.valor
            e.crece = if (esElegida) crece else 0f
            e.tapa = if (esElegida) tapa else 0f
            e.plano = if (esElegida || e === enfocada) 2 else if (f > .05f) 1 else 0

            val enReposo = angulo(e) + (e.empuje.valor + sin(t * .8f + i) * 1.2f) / Globo.RADIO_MESA
            val seAparta = elegida?.let { sign((i - it.indice).toFloat()) * viaje * .6f } ?: 0f
            e.lugar = mezcla(enReposo + seAparta, lugarFinal, sube)
            e.alza = mezcla(23 + f * 4, alzaFinal, sube)
            e.x = globo.bordeX(e.lugar, e.alza)
            e.y = globo.bordeY(e.lugar, e.alza)

            val nivel = enReposo * CAIDA + e.meneo.valor
            val tuerce = nivel + (if (i % 2 == 0) -.9f else .9f) * GRADO - f * 2.6f * GRADO
            e.giro = mezcla(globo.giro + tuerce + seAparta, -Globo.CUARTO, sube)
            e.giroNombre = if (esElegida) tuerce * (1 - crece) - e.giro else 0f
            e.escala = mezcla(1 + .17f * f - .05f * e.apagon.valor, 1f, sube)
            e.largo = mezcla(LARGO, medidas.cartaAlto, e.crece)
            e.alto = mezcla(altoEtiqueta, medidas.cartaAncho, e.crece)
            e.alfa = when {
                esElegida -> 1 - tramo(avance, .9f, 1f)
                elegida != null -> 1 - tramo(avance, .3f, .5f)
                else -> 1f
            }
            e.marea.mundo = e.colores
        }
    }

    private companion object {
        /** Cuánto se inclina una etiqueta según su lugar en el globo. */
        const val CAIDA = .32f

        /** Lo que avanza el globo por cada unidad del dedo, pasado el límite. */
        const val RESISTE = .3f
    }
}
