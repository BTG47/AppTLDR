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
import com.btg47.tldr.fondo.tramo
import com.btg47.tldr.revision.Decision
import com.btg47.tldr.revision.EnEspera
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.ui.LISTO
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoEnEspera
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

/** Lo que tardan las etiquetas en dejar su lugar a la pila de En espera, en segundos. */
private const val DEJA_LA_MESA = .26f

/** De donde salen los círculos cuando nadie tocó la pantalla: abajo de la tarjeta. */
private const val AL_PIE = 690f

/** Lo último que se guardó o eliminó, mientras se puede deshacer. [espera]: si salió de la pila de En espera. */
class PorDeshacer(val noticia: Noticia, val decision: Decision, val espera: EnEspera? = null)

/** [Fin] es "Terminaste por hoy". */
enum class Pantalla { Mesa, Mazo, EnEspera, Fin }

/**
 * Lo que pasa en Inicio: la mesa, el mazo abierto y sus tarjetas en movimiento, y la pila de En espera.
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
    var pantalla by mutableStateOf(if (inicial.terminada) Pantalla.Fin else Pantalla.Mesa)
        private set

    /** El newsletter del mazo, solo en [Pantalla.Mazo]. */
    var abierto by mutableStateOf<Newsletter?>(null)
        private set

    val pila = Pila()

    /** La noticia de la pila que se abrió como tarjeta. */
    var detalle by mutableStateOf<EnEspera?>(null)
        private set

    /** Cuánto se han ido las etiquetas para dejar su lugar a otra pantalla, de 0 a 1. */
    var fuera = if (inicial.terminada) 1f else 0f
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
        if (pantalla == Pantalla.Fin) {
            fondo.terminado = true
            fondo.abre(MundoEnEspera, Fondo.INICIO_X, Fondo.INICIO_Y, inmediato = true, letrero = LISTO, avisa = true)
        }
        if (quieto) aquieta()
    }

    /** La tarjeta de enfrente existe desde que se toca su etiqueta, pero solo se ve cuando esta ya llegó a su lugar. */
    private val tarjetaALaVista get() = llavero.avance >= CUBRE

    /** Una En espera no sale de una etiqueta: se ve desde que se abre. */
    fun seVe(tarjeta: TarjetaViva) = tarjeta.dias != null || tarjetaALaVista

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
    val enReposo get() = llavero.enMesa && seJala && porDeshacer == null && llavero.enfocada == null && !fondo.jalando

    /** Llegaron noticias de los newsletters que ya están en la mesa: van al final de su mazo, o a la pila si no son de hoy. */
    fun llega(leida: Revision) {
        revision = revision.conPosteriores(leida, ultimoId)
        ultimoId = maxOf(ultimoId, leida.ultimoId)
        cuentaPorVer()
        when (pantalla) {
            Pantalla.Mazo -> faltaReponer = ENTRE_TARJETAS
            Pantalla.EnEspera -> pila.acomoda(revision.enEspera)
            Pantalla.Fin -> if (!revision.terminada) aLaMesa(ANCHO / 2, AL_PIE)
            Pantalla.Mesa -> Unit
        }
        asienta()
        repinta()
    }

    fun avisa(texto: String?) {
        if (fondo.aviso == texto) return
        fondo.aviso = texto
        repinta()
    }

    /** Desde dónde se puede jalar para actualizar. */
    val seJala get() = pantalla == Pantalla.Mesa || pantalla == Pantalla.Fin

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
        if (pantalla != Pantalla.Mesa || revision.mazo(newsletter).isEmpty()) return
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

    /** A la mesa, o a "Terminaste por hoy" si no queda nada. [x], [y]: dónde se tocó, en las medidas del fondo: de ahí sale el círculo. */
    fun regresa(x: Float, y: Float) {
        if (seJala) return
        if (revision.terminada) return termina(MundoEnEspera, x, y)
        if (pantalla == Pantalla.EnEspera) return aLaMesa(x, y)
        saltaRelevo()
        abierto = null
        pantalla = Pantalla.Mesa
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

    // --- En espera y el final del día ---

    /** Lo que se ve deja su lugar a [otra]. El llavero regresa a la mesa sin que se note. */
    private fun deja(otra: Pantalla) {
        saltaRelevo()
        if (pantalla == Pantalla.Mazo) {
            llavero.cierra()
            fuera = 1f
        }
        mano.firstOrNull()?.takeIf(::seVe)?.let {
            it.lanza(Salida.Abajo)
            salientes += it
        }
        mano.clear()
        abierto = null
        detalle = null
        tomada = null
        pasoElPunto = false
        pendiente = null
        llavero.enfoca(null)
        cuentaPorVer()
        pantalla = otra
        fondo.terminado = otra == Pantalla.Fin
    }

    private fun aLaMesa(x: Float, y: Float) {
        deja(Pantalla.Mesa)
        fondo.abre(MundoMesa, x, y, quieto)
        asienta()
    }

    private fun termina(mundo: Mundo, x: Float, y: Float) {
        deja(Pantalla.Fin)
        fondo.abre(mundo, x, y, quieto, letrero = LISTO, avisa = true)
        asienta()
    }

    /** Abre la pila de En espera, con el círculo desde ([x], [y]). */
    fun abreEnEspera(x: Float, y: Float) {
        if (pantalla == Pantalla.EnEspera || revision.enEspera.isEmpty()) return
        deja(Pantalla.EnEspera)
        pila.abre(revision.enEspera)
        fondo.abre(MundoEnEspera, x, y, quieto, avisa = true)
        asienta()
    }

    private fun atiende(fila: FilaViva) = pantalla == Pantalla.EnEspera && detalle == null && !fila.saliendo

    /** La noticia de [fila] se abre como tarjeta, desde donde se tocó. */
    fun abreDetalle(fila: FilaViva, x: Float, y: Float) {
        if (!atiende(fila)) return
        val noticia = fila.espera.noticia
        detalle = fila.espera
        elegido = noticia.newsletter
        val medidas = llavero.medidas
        mano.clear()
        mano += TarjetaViva(noticia, turno++, fila.espera.dias).also {
            it.y = y * medidas.escala - (medidas.tarjetaArriba + medidas.tarjetaAlto / 2).value
            it.entrada = 0f
        }
        fondo.abre(noticia.newsletter.mundo, x, y, quieto, letrero = MundoEnEspera.nombre)
        asienta()
    }

    /** La tarjeta abierta baja y se vuelve a ver la pila. */
    fun cierraDetalle() {
        if (detalle == null) return
        mano.firstOrNull()?.let {
            it.lanza(Salida.Abajo)
            salientes += it
        }
        vuelveALaPila()
    }

    private fun vuelveALaPila() {
        mano.clear()
        detalle = null
        tomada = null
        pasoElPunto = false
        pila.acomoda(revision.enEspera)
        if (revision.enEspera.isEmpty()) return regresa(ANCHO / 2, AL_PIE)
        fondo.abre(MundoEnEspera, ANCHO / 2, AL_PIE, quieto, avisa = true)
        asienta()
    }

    /** El dedo toma una fila donde esté, aunque venga de regreso. Devuelve si se puede mover. */
    fun tomaFila(fila: FilaViva): Boolean {
        if (!atiende(fila)) return false
        fila.tomada = true
        fila.pasoElPunto = false
        fila.vx = 0f
        return true
    }

    fun arrastraFila(fila: FilaViva, x: Float) {
        fila.x = x
        val paso = abs(x) > PUNTO_FILA
        if (paso && !fila.pasoElPunto) vibra()
        fila.pasoElPunto = paso
        repinta()
    }

    /** Suelta con la velocidad del dedo, en dp por segundo. */
    fun sueltaFila(fila: FilaViva, vx: Float = 0f, cancelado: Boolean = false) {
        fila.tomada = false
        fila.vx = vx
        val px = fila.x + vx * .12f
        if (!cancelado && abs(px) > PUNTO_FILA && px * fila.x > 0) {
            decideFila(fila, if (px > 0) Decision.Guardar else Decision.Eliminar)
        }
        fila.pasoElPunto = false
        asienta()
    }

    fun decideFila(fila: FilaViva, decision: Decision) {
        if (!atiende(fila) || decision == Decision.Despues) return
        if (!fila.pasoElPunto) vibra()
        resuelve(fila.espera.noticia, decision, fila.espera)
        fila.lanza(decision.salida.x)
        asienta()
        siAcaboLaPila()
    }

    /** Espera a que salga la última, por si se deshace. */
    private fun siAcaboLaPila() {
        if (pantalla == Pantalla.EnEspera && detalle == null && pila.filas.isEmpty()) regresa(ANCHO / 2, AL_PIE)
    }

    private fun deshaceEnEspera(accion: PorDeshacer, espera: EnEspera) {
        revision = revision.deshacer(espera)
        almacen?.deshace(accion.noticia)
        val lado = accion.decision.salida.x
        // Con otra abierta, la que regresa quedaría escondida detrás
        cierraDetalle()
        if (pantalla != Pantalla.EnEspera) {
            abreEnEspera(ANCHO / 2 * (1 + lado), 420f)
            pila.filas.removeAll { it.espera == espera }
        }
        // Si se decidió como tarjeta y todavía va saliendo, la fila regresa desde ahí
        val tarjeta = salientes.firstOrNull { it.noticia == accion.noticia }?.also { salientes -= it }
        pila.regresa(espera, revision.enEspera, tarjeta?.x ?: (lado * FUERA_AL_LADO))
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
        pantalla = Pantalla.Mazo
        abierto = newsletter
        detalle = null
        fondo.terminado = false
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

    /** Lo que tiene en común decidir una tarjeta y una fila de la pila. */
    private fun resuelve(noticia: Noticia, decision: Decision, espera: EnEspera?) {
        revision = revision.decidir(noticia, decision)
        almacen?.decide(noticia, decision)
        porDeshacer = if (decision == Decision.Despues) null else PorDeshacer(noticia, decision, espera)
        fondo.empuja(decision.salida.x)
    }

    fun decide(tarjeta: TarjetaViva, decision: Decision) {
        if (tarjeta !== mano.firstOrNull() || porRepartir || !seVe(tarjeta)) return
        if (decision == Decision.Despues && tarjeta.dias != null) return
        val conDedo = tomada === tarjeta
        if (!pasoElPunto) vibra()
        tomada = null
        pasoElPunto = false
        resuelve(tarjeta.noticia, decision, detalle)
        mano.removeAt(0)
        tarjeta.lanza(decision.salida)
        salientes += tarjeta
        // La cuña termina de entrar aunque la tarjeta haya salido por inercia o con un botón
        pulso = decision
        quedaPulso = if (conDedo) .1f else .18f
        val newsletter = abierto ?: return vuelveALaPila()
        if (revision.mazo(newsletter).isNotEmpty()) {
            completaMano(2)
            faltaReponer = .3f
            mano.first().alzada.velocidad = 2f
        } else {
            val siguiente = revision.relevo(newsletter)
            val lado = ANCHO / 2 * (1 + decision.salida.x)
            when {
                siguiente != null -> releva(siguiente, lado)
                revision.enEspera.isNotEmpty() -> abreEnEspera(ANCHO / 2, AL_PIE)
                else -> termina(newsletter.mundo, lado, 420f)
            }
        }
        asienta()
    }

    /** La última noticia guardada o eliminada regresa al frente, o a la pila, aunque ya se vea otra pantalla. */
    fun deshace() {
        val accion = porDeshacer ?: return
        porDeshacer = null
        if (accion.espera != null) return deshaceEnEspera(accion, accion.espera)
        val noticia = accion.noticia
        val salida = accion.decision.salida
        val suyo = noticia.newsletter
        saltaRelevo()
        tomada = null
        pasoElPunto = false
        revision = revision.deshacer(noticia)
        almacen?.deshace(noticia)
        // Con otro mazo a medio abrir, primero regresa ese a la mesa
        if (pantalla == Pantalla.Mazo && abierto != suyo && !llavero.abierto) regresa(Fondo.INICIO_X, Fondo.INICIO_Y)
        if (pantalla == Pantalla.Mesa) {
            cuentaPorVer()
            abre(suyo)
            return
        }
        // Si todavía va saliendo, regresa desde donde esté
        val tarjeta = salientes.firstOrNull { it.noticia == noticia }?.also { salientes -= it }
            ?: TarjetaViva(noticia, turno++).apply { x = salida.x * FUERA_AL_LADO }
        tarjeta.alzada.fija(1f)
        val deEnfrente = mano.firstOrNull()
        if (abierto == suyo) {
            deEnfrente?.abierta = false
            mano.add(0, tarjeta)
            if (mano.size > 3) mano.removeAt(3)
        } else {
            entra(suyo, ANCHO / 2 * (1 + salida.x), 420f)
            llavero.fijaAbierto(suyo)
            mano[0] = tarjeta
            // La que se veía deja su lugar en la misma dirección en que llega esta
            if (deEnfrente != null) {
                deEnfrente.lanza(if (salida.x > 0) Salida.Izquierda else Salida.Derecha)
                salientes += deEnfrente
            }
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
        val frente = mano.firstOrNull() ?: return null
        if (porRepartir || !seVe(frente)) return null
        frente.vx = 0f
        frente.vy = 0f
        frente.entrada = 9f
        pasoElPunto = false
        tomada = frente
        tomadaX = frente.x
        tomadaY = frente.y
        return frente
    }

    /** [dx], [dy]: cuánto se ha movido el dedo. La tarjeta se resiste hacia donde no hace nada: abajo, o arriba si está En espera. */
    fun arrastra(dx: Float, dy: Float) {
        val tarjeta = tomada ?: return
        tarjeta.x = tomadaX + dx
        tarjeta.y = tomadaY + when {
            tarjeta.abierta -> 0f
            abs(tarjeta.x) > abs(dy) -> dy * .12f
            (dy > 0) == (tarjeta.dias == null) -> dy * .18f
            else -> dy
        }
        val vertical = if (tarjeta.dias == null) subida(tarjeta) else -subida(tarjeta)
        val paso = abs(tarjeta.x) > PUNTO || vertical > PUNTO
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
            tarjeta.dias == null && py < -PUNTO && subida(tarjeta) > 0 -> decide(tarjeta, Decision.Despues)
            tarjeta.dias != null && py > PUNTO && subida(tarjeta) < 0 -> cierraDetalle()
            else -> cancela()
        }
    }

    fun cancela() {
        tomada = null
        pasoElPunto = false
        asienta()
    }

    fun tocaGlobo(x: Float, y: Float) {
        if (!quieto && pantalla == Pantalla.Mesa) llavero.tocaGlobo(x, y)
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
            if (seVe(tarjeta)) tarjeta.entrada += dt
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
        fuera = tramo(fuera + (if (seVanLasEtiquetas) dt else -dt) / DEJA_LA_MESA, 0f, 1f)
        fondo.avanza(dt, frente?.x ?: 0f, enMesa = pantalla == Pantalla.Mesa)
        llavero.avanza(dt)
        if (llavero.enMesa) pendiente?.let(::abre)
        if (pantalla == Pantalla.EnEspera) {
            pila.avanza(dt, conDetalle = detalle != null)
            siAcaboLaPila()
        }
    }

    private val seVanLasEtiquetas get() = pantalla == Pantalla.EnEspera || pantalla == Pantalla.Fin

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
        Decision.Despues -> if (tarjeta.dias == null && abs(tarjeta.x) < 50) subida(tarjeta) / PUNTO else 0f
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
        fuera = if (seVanLasEtiquetas) 1f else 0f
        pila.aquieta(conDetalle = detalle != null)
        fondo.aquieta()
        llavero.aquieta()
        pendiente?.let(::abre)
        cuadro++
    }
}
