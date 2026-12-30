package com.btg47.tldr.inicio

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.btg47.tldr.articulos.Vista
import com.btg47.tldr.correo.Aviso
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
import com.btg47.tldr.revision.de
import com.btg47.tldr.revision.secciones
import com.btg47.tldr.ui.LISTO
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoConfig
import com.btg47.tldr.ui.MundoEnEspera
import com.btg47.tldr.ui.MundoGuardado
import com.btg47.tldr.ui.MundoLista
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.mundo
import java.io.Serializable
import java.time.LocalDate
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

/** Cuánto sigue al dedo una Guardada hacia la derecha, donde no hace nada. */
private const val SE_RESISTE = .15f

/** Desde dónde regresa a los lados una tarjeta que ya había salido. */
private const val FUERA_AL_LADO = 420f

private const val MINUTOS_POR_DIENTE = 15
private const val MINUTOS_DEL_DIA = 24 * 60

/** Lo que tardan las etiquetas en dejar su lugar a la pila de En espera, en segundos. */
private const val DEJA_LA_MESA = .26f

/** De donde salen los círculos cuando nadie tocó la pantalla: abajo de la tarjeta. */
private const val AL_PIE = 690f

const val DURA_DESHACER = 5000

/**
 * Lo último que se guardó o eliminó, mientras se puede deshacer. [espera]: si salió de la pila de En espera.
 * [lugar]: el que tenía entre las Nuevas o las Guardadas. [donde]: la pantalla en que se decidió. [abierta]: era una tarjeta y no una fila. [dia]: el de lo que se revisaba.
 */
class PorDeshacer(val noticia: Noticia, val decision: Decision, val espera: EnEspera?, val lugar: Int, val donde: Pantalla, val abierta: Boolean, val dia: LocalDate) {
    /** Los milisegundos que faltan para que quede firme. */
    var queda = DURA_DESHACER
}

/** Lo que se eligió ver en la Lista o en Guardado: el id de un newsletter y una de sus secciones. */
data class Filtros(val newsletter: String? = null, val seccion: String? = null) : Serializable

/** [Fin] es "Terminaste por hoy". */
enum class Pantalla { Mesa, Lista, Mazo, EnEspera, Fin, Guardado, Config, PrimeraVez }

/**
 * Lo que pasa en Inicio: la mesa, la Lista, el mazo abierto y sus tarjetas en movimiento, la pila de En espera y Guardado.
 *
 * La física vive en variables normales y [cuadro] avisa que cambió: quien dibuja lo lee y se repinta,
 * sin recomponer. Solo lo que cambia la estructura de la pantalla es estado de Compose.
 */
@Stable
class EstadoInicio(
    inicial: Revision,
    val fondo: Fondo,
    quieto: Boolean,
    /** El día de [inicial]. */
    private val dia: LocalDate,
    private val almacen: Almacen? = null,
    private val vistas: Map<Int, Vista> = emptyMap(),
    /** La última vista usada fue la Lista, y no la mesa. */
    private var enLista: Boolean = false,
    /** Recibe [enLista] cuando cambia, para la próxima vez que se abra la app. */
    private val recuerda: (Boolean) -> Unit = {},
    /** Viven fuera para que duren hasta cerrar la app, aunque la pantalla se vuelva a armar. */
    private val filtrosDeLista: MutableState<Filtros> = mutableStateOf(Filtros()),
    private val filtrosDeGuardado: MutableState<Filtros> = mutableStateOf(Filtros()),
    /** Vive fuera para que siga si Android vuelve a crear la pantalla. */
    loPorDeshacer: MutableState<PorDeshacer?> = mutableStateOf(null),
    /** Cuántos pasos de la primera vez ya se contestaron. */
    pasos: Int = Paso.entries.size,
    private val vibra: () -> Unit,
) {
    var cuadro by mutableIntStateOf(0)
        private set
    private val actual = mutableStateOf(inicial)
    var revision
        get() = actual.value
        private set(valor) {
            actual.value = valor
            cuelgaGuardadas()
        }
    var pantalla by mutableStateOf(
        when {
            pasos < Paso.entries.size -> Pantalla.PrimeraVez
            inicial.terminada -> Pantalla.Fin
            enLista -> Pantalla.Lista
            else -> Pantalla.Mesa
        },
    )
        private set

    /** El newsletter del mazo, solo en [Pantalla.Mazo]. */
    var abierto by mutableStateOf<Newsletter?>(null)
        private set

    /** Las filas de la pila de En espera, la Lista o Guardado: solo se ve una de las tres. */
    val pila = Pila()

    /** La fila que se abrió como tarjeta. */
    var detalle by mutableStateOf<FilaViva?>(null)
        private set

    /** La Lista y Guardado comparten filas y filtros, y cada una recuerda los suyos. */
    val conFiltros get() = pantalla == Pantalla.Lista || pantalla == Pantalla.Guardado
    private val filtros get() = if (pantalla == Pantalla.Guardado) filtrosDeGuardado else filtrosDeLista
    private val sinFiltrar get() = if (pantalla == Pantalla.Guardado) revision.guardadas else revision.lista()
    val filtrables get() = if (pantalla == Pantalla.Guardado) revision.newslettersConGuardadas else revision.newsletters

    /** El newsletter y la sección que se eligieron ver. */
    val filtro get() = filtrables.firstOrNull { it.id == filtros.value.newsletter }
    val seccion get() = filtros.value.seccion.takeIf { filtro != null }
    val filtradas get() = sinFiltrar.de(filtro, seccion)

    /** Las secciones entre las que se puede elegir. */
    val secciones get() = filtro?.let { sinFiltrar.de(it, null).secciones() }.orEmpty()

    /** Cuánto se han ido las etiquetas para dejar su lugar a otra pantalla, de 0 a 1. */
    var fuera = if (pantalla == Pantalla.Mesa) 0f else 1f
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

    var porDeshacer by loPorDeshacer
        private set

    init {
        // En otro día, lo que era Nueva ya está En espera
        if (porDeshacer?.dia != dia) porDeshacer = null
    }

    /** Cambia cuando en Config se enciende, apaga u ordena un newsletter. */
    var llavero by mutableStateOf(Llavero(inicial.newsletters, fondo))
        private set

    /** La noticia más nueva que ya se mostró, aunque se acabe de decidir: al deshacerla no debe llegar otra vez. */
    private var ultimoId = max(inicial.ultimoId, porDeshacer?.noticia?.id ?: 0)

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
        cuelgaGuardadas()
        if (pantalla == Pantalla.Fin) {
            fondo.terminado = true
            fondo.abre(MundoEnEspera, Fondo.INICIO_X, Fondo.INICIO_Y, inmediato = true, letrero = LISTO, avisa = true)
        }
        if (pantalla == Pantalla.Lista) {
            sueltaSeccionAcabada()
            pila.abre(filas())
            fondo.abre(mundoConFiltros, Fondo.INICIO_X, Fondo.INICIO_Y, inmediato = true, letrero = MundoLista.nombre, avisa = true)
        }
        if (pantalla == Pantalla.PrimeraVez) {
            val paso = Paso.entries[pasos]
            reparteDesde(paso)
            mano.first().alzada.fija(1f)
            fondo.abre(paso.noticia.newsletter.mundo, Fondo.INICIO_X, Fondo.INICIO_Y, inmediato = true, letrero = paso.letrero)
        }
        if (quieto) aquieta()
    }

    /** La tarjeta de enfrente existe desde que se toca su etiqueta, pero solo se ve cuando esta ya llegó a su lugar. */
    private val tarjetaALaVista get() = llavero.avance >= CUBRE

    /** La de una fila no sale de una etiqueta: se ve desde que se abre. */
    fun seVe(tarjeta: TarjetaViva) = tarjeta.deFila || tarjeta.paso != null || tarjetaALaVista

    /** Las tarjetas y las etiquetas ocupan el mismo lugar en cualquier pantalla. */
    fun acomoda(medidas: Medidas) {
        llavero.medidas = medidas
        llavero.coloca()
    }

    private fun cuentaPorVer() = llavero.etiquetas.forEach { it.cuenta(revision.mazo(it.newsletter).size) }

    private fun cuelgaGuardadas() {
        fondo.guardadas = revision.guardadas.take(Fondo.LISTONES).map { it.newsletter.mundo.acento }
    }

    /** Cuántas se han guardado: con cada una salta el ícono de Guardado. */
    var saltos by mutableIntStateOf(0)
        private set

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
            Pantalla.EnEspera -> pila.acomoda(filas())
            Pantalla.Lista -> if (pila.filas.isEmpty()) pila.abre(filas()) else pila.acomoda(filas())
            Pantalla.Fin -> if (!revision.terminada) aSuVista()
            Pantalla.Config, Pantalla.PrimeraVez -> if (llavero.etiquetas.map { it.newsletter } != revision.newsletters) armaMesa()
            Pantalla.Mesa, Pantalla.Guardado -> Unit
        }
        asienta()
        repinta()
    }

    fun avisa(texto: String?) {
        if (fondo.aviso == texto) return
        fondo.aviso = texto
        repinta()
    }

    /** Las etiquetas no se ven: se pueden cambiar sin interrumpir nada. */
    val sinMesa get() = pantalla == Pantalla.Config || pantalla == Pantalla.PrimeraVez

    /** Otras etiquetas, con el tamaño y la separación que les toca según cuántas son. */
    private fun armaMesa() {
        val medidas = llavero.medidas
        llavero = Llavero(revision.newsletters, fondo).also { it.medidas = medidas }
        cuentaPorVer()
    }

    /** Donde Inicio ya no lleva a otro lado. */
    val enInicio get() = pantalla == Pantalla.Mesa || pantalla == Pantalla.Fin

    /** Desde dónde se puede jalar para actualizar. La Lista, solo si no hay nada que recorrer. */
    val seJala get() = enInicio || pantalla == Pantalla.Lista && revision.porVer == 0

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

    /**
     * Se tocó en el widget: abre el mazo de la noticia, que la trae al frente, o su tarjeta si está En espera. Devuelve si estaba
     * por revisar. En la primera vez no interrumpe.
     */
    fun abreNoticia(id: Int): Boolean {
        if (pantalla == Pantalla.PrimeraVez) return true
        val nueva = revision.lista().firstOrNull { it.id == id }
        val espera = revision.enEspera.firstOrNull { it.noticia.id == id }
        when {
            nueva != null -> if (pantalla == Pantalla.Mesa) abre(nueva.newsletter) else if (abierto != nueva.newsletter) abreSinMesa(nueva.newsletter)
            espera != null -> if (detalle?.noticia?.id != id) {
                cierraDetalle()
                abreEnEspera(ANCHO / 2, AL_PIE)
                pila.filas.firstOrNull { it.noticia.id == id }?.let { abreDetalle(it, ANCHO / 2, AL_PIE) }
            }
            else -> return false
        }
        return true
    }

    /** Desde otra pantalla no hay etiqueta que se vuelva tarjeta: el mundo se abre en círculo, desde abajo. */
    private fun abreSinMesa(newsletter: Newsletter) {
        deja(Pantalla.Mazo)
        entra(newsletter, ANCHO / 2, AL_PIE)
        llavero.fijaAbierto(newsletter)
        asienta()
    }

    /** A la mesa, o a "Terminaste por hoy" si no queda nada. [x], [y]: dónde se tocó, en las medidas del fondo: de ahí sale el círculo. */
    fun regresa(x: Float, y: Float) {
        if (enInicio) return
        if (revision.terminada) return termina(MundoEnEspera, x, y)
        if (pantalla != Pantalla.Mazo) return aLaMesa(x, y)
        saltaRelevo()
        abierto = null
        pantalla = Pantalla.Mesa
        // Desde el widget se llega a un mazo sin pasar por la mesa
        cambiaDeVista(aLista = false)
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

    // --- Config ---

    /** Se encendió algo cuyos correos o imágenes faltan por traer. */
    var alEncender: () -> Unit = {}

    /** Se está eligiendo la hora del aviso, que es [hora], en minutos desde la medianoche. */
    var eligiendoHora by mutableStateOf(false)
        private set
    var hora by mutableIntStateOf(0)
        private set
    private var horaInicial = 0
    var alCambiarHora: (Int) -> Unit = {}

    /** Abre Config, con el círculo desde ([x], [y]). Lo último que se decidió queda firme: aquí no hay dónde deshacerlo. */
    fun abreConfig(x: Float, y: Float) {
        if (pantalla == Pantalla.Config) return
        deja(Pantalla.Config)
        porDeshacer = null
        fondo.abre(MundoConfig, x, y, quieto)
        asienta()
    }

    fun enciende(newsletter: Newsletter, si: Boolean) {
        revision = revision.enciende(newsletter, si)
        almacen?.enciende(newsletter, si)
        cambioEnConfig(if (si) 260f else -260f)
        if (si) alEncender()
    }

    fun sube(newsletter: Newsletter) {
        revision = revision.sube(newsletter)
        almacen?.ordena(revision.todos)
        cambioEnConfig(300f)
    }

    fun muestraPatrocinios(si: Boolean) {
        revision = revision.copy(conPatrocinios = si)
        cambioEnConfig(if (si) 260f else -260f)
        if (si) alEncender()
    }

    private fun cambioEnConfig(prisa: Float) {
        armaMesa()
        apura(prisa)
    }

    /** El engranaje y la cinta responden a lo que se tocó. */
    fun apura(prisa: Float) {
        fondo.apura(prisa)
        asienta()
        repinta()
    }

    fun eligeHora(desde: Int) {
        horaInicial = desde
        hora = desde
        eligiendoHora = true
        fondo.engranaje.elige()
        asienta()
    }

    fun dejaHora() {
        eligiendoHora = false
        fondo.engranaje.deja()
    }

    fun tomaEngranaje() = fondo.engranaje.toma()

    fun giraEngranaje(recorrido: Float) {
        fondo.engranaje.gira(recorrido)
        leeHora()
        repinta()
    }

    fun sueltaEngranaje(velocidad: Float) {
        fondo.engranaje.suelta(velocidad)
        asienta()
    }

    fun pasaDiente(cuantos: Int) {
        fondo.engranaje.pasa(cuantos)
        leeHora()
        asienta()
    }

    /** Cada diente son 15 minutos; después de las 23:45 siguen las 0:00. */
    private fun leeHora() {
        val leida = (horaInicial + fondo.engranaje.dientes * MINUTOS_POR_DIENTE).mod(MINUTOS_DEL_DIA)
        if (!eligiendoHora || leida == hora) return
        hora = leida
        vibra()
        alCambiarHora(leida)
    }

    // --- La primera vez ---

    var alConectar: () -> Unit = {}

    /** Se contestó un paso: se aceptó o fue "Ahora no". */
    var alContestar: (Paso, Boolean) -> Unit = { _, _ -> }

    /** Hay sesión en Outlook: sin ella no se pasa del primer paso. [avisoDeOutlook]: por qué no se pudo, si se intentó. */
    var conectado by mutableStateOf(false)
        private set
    var avisoDeOutlook by mutableStateOf<Aviso?>(null)
        private set

    /** Pide a Android lo que le falta a un paso. */
    var alPedir: (Paso) -> Unit = {}
    private var permitidos by mutableStateOf(emptySet<Paso>())
    var avisosNegados by mutableStateOf(false)
        private set

    /** [permitidos]: los pasos cuyo permiso ya se dio. [avisosNegados]: se pidió el de los avisos y Android no lo dio. */
    fun sabeDePermisos(permitidos: Set<Paso>, avisosNegados: Boolean) {
        this.permitidos = permitidos
        this.avisosNegados = avisosNegados
    }

    /** Lo que pide [paso] ya se hizo: solo falta deslizar la tarjeta. */
    fun listo(paso: Paso) = when (paso) {
        Paso.Outlook -> conectado
        Paso.Avisos, Paso.Bateria -> paso in permitidos
        Paso.Orden -> true
    }

    /** La tarjeta se asoma hacia donde hay que deslizarla, y regresa. */
    fun asoma(tarjeta: TarjetaViva) {
        if (!quieto && tomada == null && tarjeta === mano.firstOrNull()) tarjeta.vx = 620f
    }

    /** Las cuñas dicen lo que hace este paso, y no Guardar y Eliminar. */
    var pasoEnCunas by mutableStateOf<Paso?>(null)
        private set

    fun sabeDeOutlook(conectado: Boolean, aviso: Aviso?) {
        avisoDeOutlook = aviso
        if (conectado == this.conectado) return
        this.conectado = conectado
        val frente = mano.firstOrNull() ?: return
        if (!conectado || frente.paso != Paso.Outlook) return
        if (!quieto && tomada == null) {
            frente.entrada = 0f
            asoma(frente)
            fondo.empuja(0)
        }
        repinta()
    }

    private fun reparteDesde(paso: Paso) {
        val yaEstan = mano.map { it.paso }
        mano += Paso.entries.drop(paso.ordinal).take(3).filter { it !in yaEstan }.map { TarjetaViva(it.noticia, turno++, paso = it) }
    }

    private fun contesta(tarjeta: TarjetaViva, paso: Paso, decision: Decision) {
        if (!pasoElPunto) vibra()
        tomada = null
        pasoElPunto = false
        pasoEnCunas = paso
        elegido = tarjeta.noticia.newsletter
        pulso = decision
        quedaPulso = .18f
        mano.removeAt(0)
        tarjeta.lanza(decision.salida)
        salientes += tarjeta
        fondo.empuja(decision.salida.x)
        alContestar(paso, decision == Decision.Guardar)
        val lado = ANCHO / 2 * (1 + decision.salida.x)
        val siguiente = Paso.entries.getOrNull(paso.ordinal + 1)
        if (siguiente == null) {
            if (revision.terminada) termina(MundoEnEspera, lado, 420f) else aLaMesa(lado, 420f)
            return
        }
        reparteDesde(siguiente)
        mano.first().alzada.velocidad = 2f
        fondo.abre(siguiente.noticia.newsletter.mundo, lado, 420f, quieto, letrero = siguiente.letrero)
        asienta()
    }

    /** Si [tarjeta] se puede ir por ahí. */
    private fun admite(tarjeta: TarjetaViva, decision: Decision) = when (decision) {
        Decision.Guardar -> !tarjeta.guardada && (tarjeta.paso != Paso.Outlook || conectado)
        Decision.Eliminar -> tarjeta.paso?.seSalta != false
        Decision.Despues -> !tarjeta.deFila && tarjeta.paso == null
    }

    // --- La Lista, En espera, Guardado y el final del día ---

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
        dejaHora()
        llavero.enfoca(null)
        cuentaPorVer()
        pantalla = otra
        fondo.terminado = otra == Pantalla.Fin
    }

    private fun aLaMesa(x: Float, y: Float) {
        deja(Pantalla.Mesa)
        cambiaDeVista(aLista = false)
        fondo.abre(MundoMesa, x, y, quieto)
        asienta()
    }

    private fun termina(mundo: Mundo, x: Float, y: Float) {
        deja(Pantalla.Fin)
        fondo.abre(mundo, x, y, quieto, letrero = LISTO, avisa = true)
        asienta()
    }

    private fun cambiaDeVista(aLista: Boolean) {
        if (enLista == aLista) return
        enLista = aLista
        recuerda(aLista)
    }

    /** Lo que va en las filas de la pantalla que se ve. */
    private fun filas() =
        if (pantalla == Pantalla.EnEspera) revision.enEspera.map(::FilaViva) else filtradas.map { FilaViva(it) }

    /** El de la pantalla con filas que se ve, sin filtrar. */
    private val suMundo
        get() = when (pantalla) {
            Pantalla.Lista -> MundoLista
            Pantalla.Guardado -> MundoGuardado
            else -> MundoEnEspera
        }

    /** El de la Lista o Guardado, según su filtro. */
    val mundoConFiltros get() = filtro?.mundo ?: suMundo

    /** El mundo de la pantalla con filas que se ve. */
    private fun abreSuMundo(x: Float, y: Float) {
        fondo.abre(if (conFiltros) mundoConFiltros else suMundo, x, y, quieto, letrero = suMundo.nombre, avisa = pantalla != Pantalla.Guardado)
    }

    /** Cambia la mesa por la Lista, con el círculo desde ([x], [y]). */
    fun abreLista(x: Float, y: Float) {
        if (pantalla == Pantalla.Lista) return
        cambiaDeVista(aLista = true)
        abreConFiltros(Pantalla.Lista, x, y)
    }

    /** Abre Guardado, con el círculo desde ([x], [y]). Si ya se ve, cierra la noticia abierta. */
    fun abreGuardado(x: Float, y: Float) {
        if (pantalla == Pantalla.Guardado) return cierraDetalle()
        abreConFiltros(Pantalla.Guardado, x, y)
    }

    private fun abreConFiltros(otra: Pantalla, x: Float, y: Float) {
        deja(otra)
        sueltaSeccionAcabada()
        pila.abre(filas())
        abreSuMundo(x, y)
        asienta()
    }

    /** Pudo acabarse en su mazo, o al cambiar el día. */
    private fun sueltaSeccionAcabada() {
        if (filtradas.isEmpty()) filtros.value = Filtros(filtro?.id)
    }

    /** Deja en la Lista o en Guardado solo las de [newsletter] y [seccion]; sin ellos, todas. */
    fun filtra(newsletter: Newsletter?, seccion: String? = null, x: Float = ANCHO / 2, y: Float = AL_PIE) {
        val elegidos = Filtros(newsletter?.id, seccion)
        if (!conFiltros || detalle != null || elegidos == filtros.value) return
        filtros.value = elegidos
        val ibanSaliendo = pila.filas.isNotEmpty()
        pila.abre(filas())
        abreSuMundo(x, y)
        asienta()
        // La última podía ir todavía de salida
        if (ibanSaliendo) siSalioLaUltima()
    }

    /** Abre la pila de En espera, con el círculo desde ([x], [y]). */
    fun abreEnEspera(x: Float, y: Float) {
        if (pantalla == Pantalla.EnEspera || revision.enEspera.isEmpty()) return
        deja(Pantalla.EnEspera)
        pila.abre(filas())
        abreSuMundo(x, y)
        asienta()
    }

    private fun atiende(fila: FilaViva) = conFilas && detalle == null && !fila.saliendo

    private val conFilas get() = pantalla == Pantalla.EnEspera || conFiltros

    /** Lo guardado no se puede volver a guardar. */
    val soloElimina get() = pantalla == Pantalla.Guardado

    /** La noticia de [fila] se abre como tarjeta, desde donde se tocó. */
    fun abreDetalle(fila: FilaViva, x: Float, y: Float) {
        if (!atiende(fila)) return
        val noticia = fila.noticia
        detalle = fila
        elegido = noticia.newsletter
        val medidas = llavero.medidas
        mano.clear()
        mano += TarjetaViva(noticia, turno++, deFila = true, dias = fila.espera?.dias, guardada = soloElimina).also {
            it.seExpande = conFiltros
            it.y = y * medidas.escala - (medidas.tarjetaArriba + medidas.tarjetaAlto / 2).value
            it.entrada = 0f
        }
        fondo.abre(noticia.newsletter.mundo, x, y, quieto, letrero = suMundo.nombre)
        asienta()
    }

    /** La tarjeta abierta baja y se vuelven a ver las filas. */
    fun cierraDetalle() {
        if (detalle == null) return
        mano.firstOrNull()?.let {
            it.lanza(Salida.Abajo)
            salientes += it
        }
        vuelveALasFilas()
    }

    /** Se decidió la tarjeta que estaba en [lugar] de la pila: se abre la que lo ocupa ahora o, si era la última, la de arriba. */
    private fun sigueEnLaPila(lugar: Int) {
        val siguiente = revision.enEspera.getOrNull(lugar) ?: revision.enEspera.firstOrNull() ?: return vuelveALasFilas()
        detalle = null
        pila.acomoda(filas())
        abreDetalle(pila.filas.first { it.espera == siguiente }, ANCHO / 2, AL_PIE)
    }

    private fun vuelveALasFilas() {
        mano.clear()
        detalle = null
        tomada = null
        pasoElPunto = false
        pila.acomoda(filas())
        if (seAcabaron) return sigue()
        abreSuMundo(ANCHO / 2, AL_PIE)
        asienta()
        siSalioLaUltima()
    }

    /** El dedo toma una fila donde esté, aunque venga de regreso. Devuelve si se puede mover. */
    fun tomaFila(fila: FilaViva): Boolean {
        if (!atiende(fila)) return false
        fila.tomada = true
        fila.tomadaX = fila.x
        fila.pasoElPunto = false
        fila.vx = 0f
        return true
    }

    fun arrastraFila(fila: FilaViva, x: Float) {
        fila.x = if (soloElimina) resiste(x, fila.tomadaX) else x
        val paso = abs(fila.x) > PUNTO_FILA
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
        if (!atiende(fila) || decision == Decision.Despues || soloElimina && decision == Decision.Guardar) return
        if (!fila.pasoElPunto) vibra()
        resuelve(fila.noticia, decision, fila.espera)
        fila.lanza(decision.salida.x)
        asienta()
        siSalioLaUltima()
    }

    /** Ya no queda nada por revisar en la pantalla con filas que se ve, sin contar los filtros. En Guardado no hay nada que siga. */
    private val seAcabaron
        get() = when (pantalla) {
            Pantalla.EnEspera -> revision.enEspera.isEmpty()
            Pantalla.Guardado -> false
            else -> revision.porVer == 0
        }

    /** Se espera a que salga la última, por si se deshace. */
    private fun siSalioLaUltima() {
        if (!conFilas || detalle != null || pila.filas.isNotEmpty()) return
        if (seAcabaron) sigue() else filtra(filtro)
    }

    /** Al acabarse las Nuevas de la Lista sigue la pila de En espera, igual que con los mazos. */
    private fun sigue() = when {
        pantalla == Pantalla.Lista && revision.enEspera.isNotEmpty() -> abreEnEspera(ANCHO / 2, AL_PIE)
        revision.terminada -> termina(MundoEnEspera, ANCHO / 2, AL_PIE)
        else -> aSuVista()
    }

    /** A la mesa o a la Lista: la última que se usó. */
    private fun aSuVista() = if (enLista) abreLista(ANCHO / 2, AL_PIE) else aLaMesa(ANCHO / 2, AL_PIE)

    /** Una En espera que se decidió abierta vuelve al frente, por donde salió, y no a su fila. */
    private fun deshaceEnTarjeta(espera: EnEspera, lado: Int) {
        revision = revision.deshacer(espera)
        almacen?.deshace(espera.noticia)
        val saliente = salientes.firstOrNull { it.noticia == espera.noticia }?.also { salientes -= it }
        if (pantalla == Pantalla.EnEspera) {
            // La que se veía deja su lugar en la misma dirección en que llega esta
            mano.firstOrNull()?.let {
                it.lanza(if (lado > 0) Salida.Izquierda else Salida.Derecha)
                salientes += it
            }
            detalle = null
            tomada = null
            pasoElPunto = false
            pila.acomoda(filas())
        } else {
            deja(Pantalla.EnEspera)
            pila.abre(filas())
        }
        abreDetalle(pila.filas.first { it.espera == espera }, ANCHO / 2 * (1 + lado), 420f)
        mano[0] = saliente ?: mano[0].apply {
            x = lado * FUERA_AL_LADO
            y = 0f
        }
        mano[0].alzada.fija(1f)
        asienta()
    }

    /** La noticia vuelve a su fila, en la pila, en la Lista o en Guardado. */
    private fun deshaceEnFila(accion: PorDeshacer) {
        val noticia = accion.noticia
        val suya = when {
            accion.espera != null -> Pantalla.EnEspera
            accion.donde == Pantalla.Guardado -> Pantalla.Guardado
            else -> Pantalla.Lista
        }
        revision = when {
            accion.espera != null -> revision.deshacer(accion.espera)
            suya == Pantalla.Guardado -> revision.deshacerGuardada(noticia, accion.lugar)
            else -> revision.deshacer(noticia, accion.lugar)
        }
        almacen?.deshace(noticia)
        val lado = accion.decision.salida.x
        val x = ANCHO / 2 * (1 + lado)
        val seguiaAhi = pila.filas.any { it.noticia == noticia }
        // Con otra abierta, la que regresa quedaría escondida detrás
        cierraDetalle()
        val estaba = pantalla == suya
        when (suya) {
            Pantalla.EnEspera -> abreEnEspera(x, 420f)
            Pantalla.Guardado -> abreGuardado(x, 420f)
            else -> abreLista(x, 420f)
        }
        // Los filtros no deben esconderla
        val cabe = suya == Pantalla.EnEspera || noticia in filtradas
        if (!cabe) filtra(filtro?.takeIf { it == noticia.newsletter }, x = x, y = 420f)
        if (!estaba || !cabe || !seguiaAhi) pila.filas.removeAll { it.noticia == noticia }
        // Si se decidió como tarjeta y todavía va saliendo, la fila regresa desde ahí
        val tarjeta = salientes.firstOrNull { it.noticia == noticia }?.also { salientes -= it }
        pila.regresa(noticia, filas(), tarjeta?.x ?: (lado * FUERA_AL_LADO))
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

    /** Lo que tiene en común decidir una tarjeta y una fila. */
    private fun resuelve(noticia: Noticia, decision: Decision, espera: EnEspera?) {
        val lugar = revision.lugar(noticia)
        revision = revision.decidir(noticia, decision)
        almacen?.decide(noticia, decision)
        if (decision == Decision.Guardar) saltos++
        porDeshacer = if (decision == Decision.Despues) null else PorDeshacer(noticia, decision, espera, lugar, pantalla, abierta = detalle != null, dia)
        fondo.empuja(decision.salida.x)
    }

    fun decide(tarjeta: TarjetaViva, decision: Decision) {
        if (tarjeta !== mano.firstOrNull() || porRepartir || !seVe(tarjeta)) return
        if (!admite(tarjeta, decision)) return
        if (tarjeta.paso != null) {
            if (decision == Decision.Eliminar || listo(tarjeta.paso)) return contesta(tarjeta, tarjeta.paso, decision)
            // La tarjeta regresa y espera a que se dé el permiso
            cancela()
            return alPedir(tarjeta.paso)
        }
        val conDedo = tomada === tarjeta
        val enLaPila = revision.enEspera.indexOf(detalle?.espera)
        if (!pasoElPunto) vibra()
        tomada = null
        pasoElPunto = false
        resuelve(tarjeta.noticia, decision, detalle?.espera)
        mano.removeAt(0)
        tarjeta.lanza(decision.salida)
        salientes += tarjeta
        // La cuña termina de entrar aunque la tarjeta haya salido por inercia o con un botón
        pulso = decision
        quedaPulso = if (conDedo) .1f else .18f
        val newsletter = abierto ?: return if (pantalla == Pantalla.EnEspera) sigueEnLaPila(enLaPila) else vuelveALasFilas()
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

    /** La última noticia guardada o eliminada regresa al frente, o a su fila, aunque ya se vea otra pantalla. */
    fun deshace() {
        val accion = porDeshacer ?: return
        porDeshacer = null
        if (accion.abierta && accion.espera != null) return deshaceEnTarjeta(accion.espera, accion.decision.salida.x)
        val enFila = accion.espera != null || accion.donde == Pantalla.Lista || accion.donde == Pantalla.Guardado
        if (enFila || pantalla == Pantalla.Lista) return deshaceEnFila(accion)
        val noticia = accion.noticia
        val salida = accion.decision.salida
        val suyo = noticia.newsletter
        saltaRelevo()
        tomada = null
        pasoElPunto = false
        revision = revision.deshacer(noticia, accion.lugar)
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
        pasoEnCunas = frente.paso
        elegido = frente.noticia.newsletter
        tomadaX = frente.x
        tomadaY = frente.y
        return frente
    }

    /** [dx], [dy]: cuánto se ha movido el dedo. La tarjeta se resiste hacia donde no hace nada: abajo, o arriba si se abrió desde una fila; a la derecha si ya está guardada, y a donde no se pueda contestar un paso. */
    fun arrastra(dx: Float, dy: Float) {
        val tarjeta = tomada ?: return
        val x = tomadaX + dx
        tarjeta.x = when {
            x > 0 && !admite(tarjeta, Decision.Guardar) -> resiste(x, tomadaX)
            x < 0 && !admite(tarjeta, Decision.Eliminar) -> -resiste(-x, -tomadaX)
            else -> x
        }
        tarjeta.y = tomadaY + when {
            tarjeta.soloALosLados -> 0f
            abs(tarjeta.x) > abs(dy) -> dy * .12f
            (dy > 0) != tarjeta.deFila -> dy * .18f
            else -> dy
        }
        val vertical = if (tarjeta.deFila) -subida(tarjeta) else subida(tarjeta)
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
        tarjeta.vy = if (tarjeta.soloALosLados) 0f else vy
        val px = tarjeta.x + tarjeta.vx * .12f
        val py = -subida(tarjeta) + tarjeta.vy * .12f
        val haciaDonde = if (px > 0) Decision.Guardar else Decision.Eliminar
        when {
            abs(px) > PUNTO && abs(px) > abs(py) && px * tarjeta.x > 0 && admite(tarjeta, haciaDonde) -> decide(tarjeta, haciaDonde)
            !tarjeta.deFila && py < -PUNTO && subida(tarjeta) > 0 -> decide(tarjeta, Decision.Despues)
            tarjeta.deFila && py > PUNTO && subida(tarjeta) < 0 -> cierraDetalle()
            else -> cancela()
        }
    }

    /** Hacia donde no hace nada, apenas pasa de su lugar, o de donde se atrapó: así no brinca si venía de regreso. */
    private fun resiste(x: Float, tomadaEn: Float): Float {
        val tope = max(0f, tomadaEn)
        return if (x > tope) tope + (x - tope) * SE_RESISTE else x
    }

    fun cancela() {
        tomada = null
        pasoElPunto = false
        asienta()
    }

    fun tocaGlobo(x: Float, y: Float) {
        if (!quieto && pantalla == Pantalla.Mesa) llavero.tocaGlobo(x, y)
    }

    /** Los listones se ven y se pueden mecer. */
    val conListones get() = pantalla == Pantalla.Guardado && filtro == null && detalle == null && !quieto

    fun mece(desde: Float, hasta: Float) = fondo.mece(desde, hasta)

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
        if (eligiendoHora) leeHora()
        if (conFilas && pila.avanza(dt, conDetalle = detalle != null)) siSalioLaUltima()
    }

    private val seVanLasEtiquetas get() = pantalla != Pantalla.Mesa && pantalla != Pantalla.Mazo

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

    private fun avanceDelDedo(tarjeta: TarjetaViva, decision: Decision) = when {
        !admite(tarjeta, decision) -> 0f
        decision == Decision.Guardar -> tarjeta.x / PUNTO
        decision == Decision.Eliminar -> -tarjeta.x / PUNTO
        else -> if (abs(tarjeta.x) < 50) subida(tarjeta) / PUNTO else 0f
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
