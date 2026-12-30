package com.btg47.tldr.inicio

import android.Manifest
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.btg47.tldr.articulos.Vista
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.datos.Almacen
import com.btg47.tldr.fondo.Fondo
import com.btg47.tldr.fondo.PintaFondo
import com.btg47.tldr.fondo.PintaLuna
import com.btg47.tldr.revision.Revision
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.LetraContenida
import com.btg47.tldr.ui.mundo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun Inicio(
    alAbrir: Revision,
    almacen: Almacen? = null,
    sincronizador: Sincronizador? = null,
    vistas: Map<Int, Vista> = emptyMap(),
    /** Recuerda si la última vista fue la Lista. */
    preferencias: SharedPreferences? = null,
    /** Lo elegido en Config. Sin ellos no se guarda, y la primera vez ya pasó. */
    ajustes: Ajustes = remember { Ajustes().apply { pasos = Paso.entries.size } },
    /** Vive fuera para que Deshacer siga si Android vuelve a crear la pantalla: ver [Retenido]. */
    porDeshacer: MutableState<PorDeshacer?> = remember { mutableStateOf(null) },
    /** El id de la noticia que se tocó en el widget, hasta que se abre. */
    pedida: Int? = null,
    alAbrirPedida: () -> Unit = {},
    alConectar: () -> Unit = {},
) {
    var inicial by remember(alAbrir) { mutableStateOf(alAbrir) }
    val quieto = animacionesDesactivadas()
    val haptica by rememberUpdatedState(LocalHapticFeedback.current)
    // Al rearmar, lo leído puede ser igual a lo que había al abrir
    var armada by remember { mutableIntStateOf(0) }
    fun rearma(leida: Revision) {
        // Puede ser otro día, y lo que era Nueva ya no lo sería
        porDeshacer.value = null
        inicial = leida
        armada++
    }
    val filtrosDeLista = rememberSaveable { mutableStateOf(Filtros()) }
    val filtrosDeGuardado = rememberSaveable { mutableStateOf(Filtros()) }
    val estado = remember(inicial, armada) {
        EstadoInicio(
            inicial, Fondo(), quieto, almacen, vistas,
            enLista = preferencias?.getBoolean(EN_LISTA, false) == true,
            recuerda = { preferencias?.edit { putBoolean(EN_LISTA, it) } },
            filtrosDeLista = filtrosDeLista,
            filtrosDeGuardado = filtrosDeGuardado,
            loPorDeshacer = porDeshacer,
            pasos = ajustes.pasos,
        ) { haptica.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) }
    }
    val hoy = remember(estado) { sincronizador?.hoy?.invoke() ?: LocalDate.now() }
    LaunchedEffect(estado, quieto) { estado.quieto = quieto }
    if (!quieto) Reloj(estado)
    if (almacen != null && sincronizador != null) {
        Recibe(estado, almacen, sincronizador, ::rearma)
    }
    if (almacen != null && pedida != null) {
        LaunchedEffect(estado, pedida) {
            // Se espera a que la pantalla tenga sus medidas
            withFrameNanos {}
            val dia = sincronizador?.hoy?.invoke() ?: LocalDate.now()
            if (dia == hoy && estado.abreNoticia(pedida)) return@LaunchedEffect alAbrirPedida()
            // Llegó o cambió de estado después de lo que se ve
            val leida = almacen.lee(dia)
            if (!leida.faltaDecidir(pedida)) return@LaunchedEffect alAbrirPedida()
            rearma(leida)
        }
    }
    // La pila y la Lista solo ceden su cinta para volver a conectar; los demás avisos se resuelven donde se puede jalar
    val aviso = sincronizador?.aviso?.takeIf { estado.seJala || it.conecta || it == Aviso.Conectando }
    // Sin sincronizador son noticias de prueba
    val conectado = sincronizador?.conectado ?: true
    val avisoDeOutlook = sincronizador?.aviso
    val contexto = LocalContext.current
    var avisosPermitidos by remember { mutableStateOf(contexto.puedeAvisar()) }
    var sinLimite by remember { mutableStateOf(contexto.sinLimiteDeBateria()) }
    var avisosNegados by remember { mutableStateOf(false) }
    val pideAvisos = rememberLauncherForActivityResult(RequestPermission()) {
        ajustes.aviso = it
        avisosPermitidos = it
        avisosNegados = !it
    }
    // Al volver de preguntarlos, o de los ajustes de Android, donde también se pueden quitar
    LifecycleResumeEffect(contexto) {
        avisosPermitidos = contexto.puedeAvisar()
        sinLimite = contexto.sinLimiteDeBateria()
        onPauseOrDispose {}
    }
    // Se lee al componer para que un cambio llegue a la tarjeta
    val permitidos = setOfNotNull(Paso.Avisos.takeIf { avisosPermitidos }, Paso.Bateria.takeIf { sinLimite })
    SideEffect {
        estado.avisa(aviso?.texto)
        estado.sabeDeOutlook(conectado, avisoDeOutlook)
        estado.alConectar = alConectar
        estado.alEncender = { sincronizador?.actualizaDespues() }
        estado.alCambiarHora = { ajustes.hora = it }
        estado.alContestar = { paso, si ->
            ajustes.pasos = paso.ordinal + 1
            if (paso == Paso.Avisos) ajustes.aviso = si
        }
        estado.sabeDePermisos(permitidos, avisosNegados)
        estado.alPedir = {
            if (it == Paso.Avisos) pideAvisos.launch(Manifest.permission.POST_NOTIFICATIONS) else contexto.pideQuitarElLimiteDeBateria()
        }
        estado.alJalar = { sincronizador?.actualiza(aMano = true) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Colores.Fondo)) {
        val densidad = LocalDensity.current
        val barras = WindowInsets.systemBars
        val barraArriba = with(densidad) { barras.getTop(this).toDp() }
        val barraAbajo = with(densidad) { barras.getBottom(this).toDp() }
        val medidas = remember(estado, maxWidth, maxHeight, barraArriba, barraAbajo, densidad.fontScale) {
            Medidas(maxWidth, maxHeight, barraArriba, barraAbajo, densidad.fontScale).also(estado::acomoda)
        }
        val toque = remember { Toque() }
        BackHandler(enabled = !estado.enInicio && estado.pantalla != Pantalla.PrimeraVez) {
            if (estado.eligiendoHora) estado.dejaHora() else if (estado.detalle != null) estado.cierraDetalle() else estado.regresa(Fondo.INICIO_X, Fondo.INICIO_Y)
        }

        Box(Modifier.fillMaxSize().anotaToques(estado, toque, medidas).meceListones(estado, medidas)) {
            Escenario(estado, medidas)
            LetraContenida {
                val vacia = vacia(estado.revision, aviso, buscando = sincronizador?.let { it.buscando || it.vueltas == 0 } == true)
                Mesa(estado, medidas, vacia, toque)
                Lista(estado, medidas, vacia, toque, quieto)
                Fin(estado, medidas, aviso, hoy, toque)
                Config(estado, medidas, ajustes, sincronizador, quieto, avisosPermitidos, avisosNegados) { pideAvisos.launch(Manifest.permission.POST_NOTIFICATIONS) }
                PilaEnEspera(estado, medidas, toque, quieto)
                val sinAviso = estado.abierto != null || estado.detalle != null || estado.pantalla == Pantalla.Guardado || estado.sinMesa
                if (aviso != null && !sinAviso) CintaDeAviso(aviso, medidas, alConectar)
            }
            estado.relevo?.let { NombreQueCruza(it.mundo, estado.revision.mazo(it).size, estado, medidas) }
            Tablero(estado, medidas)
            Etiquetas(estado, medidas)
            Delante(estado, medidas)
            Cunas(estado, medidas)
            LetraContenida { Pie(estado, medidas, toque) }
        }
    }
}

private const val EN_LISTA = "enLista"

/** Con la hora a la vista también sirve si cambia la zona horaria. */
private const val REVISA_EL_DIA_MS = 5_000L

/** Lleva a la pantalla lo que dejó cada sincronización, y el cambio de día. */
@Composable
private fun Recibe(estado: EstadoInicio, almacen: Almacen, sincronizador: Sincronizador, rearma: (Revision) -> Unit) {
    val dia = remember(estado) { sincronizador.hoy() }
    suspend fun otraVez() {
        almacen.borraCaducadas(sincronizador.hoy())
        rearma(almacen.lee(sincronizador.hoy()))
    }
    val dueno = LocalLifecycleOwner.current
    LaunchedEffect(estado, dueno) {
        // El último día que se vio con la app a la vista
        var visto = dia
        dueno.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Al volver a la app otro día se empieza de nuevo. Si el día termina con ella a la vista, lo que se
            // esté revisando sigue ahí hasta regresar a la mesa, aunque se salga un momento a leer un artículo
            // En la Lista no hay nada a medias: también se empieza de nuevo si el día terminó antes de salir
            val listaDeAyer = sincronizador.hoy() != dia && estado.pantalla == Pantalla.Lista && estado.detalle == null
            if (sincronizador.hoy() == visto && !listaDeAyer) {
                while (sincronizador.hoy() == dia) delay(REVISA_EL_DIA_MS)
                visto = sincronizador.hoy()
                snapshotFlow { estado.cuadro; estado.enReposo }.first { it }
            }
            otraVez()
        }
    }
    LaunchedEffect(estado, sincronizador.vueltas) {
        val leida = almacen.lee(sincronizador.hoy())
        if (estado.sinMesa || dia == sincronizador.hoy() && leida.newsletters == estado.revision.newsletters) {
            estado.llega(leida)
        } else {
            // Cambian las etiquetas o ya es otro día: la mesa se arma de nuevo, sin interrumpir lo que se esté haciendo
            do {
                snapshotFlow { estado.cuadro; estado.enReposo }.first { it }
                almacen.borraCaducadas(sincronizador.hoy())
                val otra = almacen.lee(sincronizador.hoy())
                // Mientras se leía se pudo abrir un mazo
                val sigueEnReposo = estado.enReposo
                if (sigueEnReposo) rearma(otra)
            } while (!sigueEnReposo)
        }
    }
}

/** El último lugar tocado, en las medidas del fondo: de ahí se abren los círculos. */
class Toque {
    var x = Fondo.INICIO_X
    var y = Fondo.INICIO_Y
}

/** Mueve todo mientras la app está visible. Al ocultarla se detiene y al volver sigue donde iba. */
@Composable
private fun Reloj(estado: EstadoInicio) {
    val dueno = LocalLifecycleOwner.current
    LaunchedEffect(estado, dueno) {
        dueno.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var antes = withFrameNanos { it }
            while (true) withFrameNanos { ahora ->
                estado.avanza(((ahora - antes) / 1e9f).coerceIn(0f, .032f))
                antes = ahora
            }
        }
    }
}

/** Ve cada toque antes que nadie: guarda dónde fue y salta el relevo. */
private fun Modifier.anotaToques(estado: EstadoInicio, toque: Toque, medidas: Medidas) = pointerInput(estado, medidas) {
    val unidad = medidas.escala * density
    awaitEachGesture {
        val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        toque.x = abajo.position.x / unidad
        toque.y = abajo.position.y / unidad
        // El toque que salta el relevo no hace nada más, salvo en la navegación
        if (estado.saltaRelevo() && abajo.position.y / density < medidas.linea.value) abajo.consume()
    }
}

/** Dónde se tocan los listones de Guardado, en las medidas del fondo. Termina antes de la línea de Deshacer. */
private val ZonaDeListones = 610f..702f

/**
 * A los lados, el dedo mece los listones; arriba y abajo, el gesto es de la lista. Va antes que las filas porque
 * ahí ya casi no se ven, y jugar con los listones no debe eliminar una.
 */
private fun Modifier.meceListones(estado: EstadoInicio, medidas: Medidas) = pointerInput(estado, medidas) {
    val unidad = medidas.escala * density
    awaitEachGesture {
        val inicio = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (!estado.conListones || inicio.position.y / unidad - medidas.bajaFondo !in ZonaDeListones) return@awaitEachGesture
        var x = inicio.position.x
        var mece = false
        while (true) {
            val cambio = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == inicio.id }
            if (cambio == null || !cambio.pressed) return@awaitEachGesture
            val recorrido = cambio.position - inicio.position
            // Se decide antes de que una fila lo tome como suyo
            if (!mece && recorrido.getDistance() > viewConfiguration.touchSlop / 2) {
                if (abs(recorrido.y) > abs(recorrido.x)) return@awaitEachGesture
                mece = true
            }
            if (!mece) continue
            cambio.consume()
            estado.mece(x / unidad, cambio.position.x / unidad)
            x = cambio.position.x
        }
    }
}

@Composable
private fun Escenario(estado: EstadoInicio, medidas: Medidas) {
    val letras = rememberTextMeasurer()
    val luna = remember { PintaLuna() }
    val pinta = remember(letras) { PintaFondo(letras, luna) }
    val pixeles = medidas.escala * LocalDensity.current.density
    LaunchedEffect(luna, pixeles) {
        withContext(Dispatchers.Default) { luna.prepara(pixeles) }
        estado.repinta()
    }
    Canvas(Modifier.fillMaxSize()) {
        estado.cuadro
        enUnidades(medidas) { with(pinta) { pinta(estado.fondo, medidas.bajaFondo, medidas.arriba.value / medidas.escala) } }
    }
}

/** Cartas que pasan por delante de las etiquetas. */
@Composable
private fun Delante(estado: EstadoInicio, medidas: Medidas) {
    if (estado.pantalla != Pantalla.Mesa) return
    val letras = rememberTextMeasurer()
    val pinta = remember(letras) { PintaFondo(letras) }
    Canvas(Modifier.fillMaxSize()) {
        estado.cuadro
        enUnidades(medidas) { with(pinta) { pintaDelante(estado.fondo, medidas.bajaFondo) } }
    }
}

internal inline fun DrawScope.enUnidades(medidas: Medidas, crossinline dibuja: DrawScope.() -> Unit) =
    scale(medidas.escala * density, Offset.Zero) { dibuja() }

private const val ENSAYO_MS = 900L

/**
 * La primera tarjeta cuesta unos 30 ms: carga las letras y mide los textos. Se arma una al iniciar, sin que se vea,
 * para que ese costo no caiga a media transición la primera vez que se abre un mazo.
 */
@Composable
private fun Ensayo(estado: EstadoInicio, medidas: Medidas) {
    var pendiente by remember(estado) { mutableStateOf(true) }
    if (!pendiente || estado.pantalla != Pantalla.Mesa) return
    val muestra = remember(estado) {
        val revision = estado.revision
        (revision.newsletters.firstNotNullOfOrNull { revision.mazo(it).firstOrNull() } ?: revision.enEspera.firstOrNull()?.noticia)?.let { TarjetaViva(it, turno = -1) }
    }
    LaunchedEffect(estado) {
        delay(ENSAYO_MS)
        pendiente = false
    }
    if (muestra != null) Tarjeta(muestra, estado, medidas, ENSAYO)
}

/** Las tarjetas del mazo abierto, o la de una fila, y las que van saliendo, de atrás hacia adelante. */
@Composable
private fun Tablero(estado: EstadoInicio, medidas: Medidas) {
    val frente = estado.mano.firstOrNull()
    Box(
        Modifier
            .offset(20.dp, medidas.tarjetaArriba)
            .size(medidas.tarjetaAncho, medidas.tarjetaAlto)
            .then(if (frente != null) Modifier.gestoDeTarjeta(estado) else Modifier),
    ) {
        Ensayo(estado, medidas)
        for (i in estado.mano.indices.reversed()) {
            val tarjeta = estado.mano[i]
            key(tarjeta.turno) { Tarjeta(tarjeta, estado, medidas, lugar = i) }
        }
        estado.salientes.forEach { key(it.turno) { Tarjeta(it, estado, medidas, lugar = -1) } }
    }
}
