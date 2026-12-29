package com.btg47.tldr.inicio

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.correo.Aviso
import com.btg47.tldr.correo.Sincronizador
import com.btg47.tldr.datos.Ajustes
import com.btg47.tldr.fondo.Engranaje
import com.btg47.tldr.revision.CorreoConError
import com.btg47.tldr.revision.Newsletter
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.FormaBoton
import com.btg47.tldr.ui.Icono
import com.btg47.tldr.ui.Iconos
import com.btg47.tldr.ui.MundoConfig
import com.btg47.tldr.ui.Poligono
import com.btg47.tldr.ui.Resumen
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.fijo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.sinAire
import com.btg47.tldr.ui.titular
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FormaInterruptor = Poligono(.12f, 0f, 1f, 0f, .88f, 1f, 0f, 1f)
private val FormaPalanca = Poligono(.22f, 0f, 1f, 0f, .78f, 1f, 0f, 1f)
private val FormaFalla = Poligono(.01f, 0f, 1f, .05f, .98f, 1f, 0f, .94f)
private val FormaReintentar = Poligono(.12f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
private val FormaReconectar = Poligono(.06f, 0f, 1f, 0f, .94f, 1f, 0f, 1f)
private val FormaPaso = Poligono(.14f, 0f, 1f, 0f, .86f, 1f, 0f, 1f)
private val Flecha = Poligono(0f, 0f, 1f, 0f, .5f, 1f)
private val Subrayado = Color(0xFF7C7E8A)

/** Se pasa un poco de su lugar y regresa. */
private val Rebota = CubicBezierEasing(.2f, 1.3f, .35f, 1f)
private val DiaYMes = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

/** La zona del engranaje que se arrastra para elegir la hora. */
internal const val ENGRANAJE = "engranaje"

/** Los ajustes y, al tocar la hora del aviso, el engranaje que la elige. [avisosNegados]: Android no dejó encenderlos. */
@Composable
internal fun Config(
    estado: EstadoInicio, medidas: Medidas, ajustes: Ajustes, sincronizador: Sincronizador?, quieto: Boolean,
    avisosPermitidos: Boolean, avisosNegados: Boolean, alPedirAvisos: () -> Unit,
) {
    if (estado.pantalla != Pantalla.Config) return
    if (estado.eligiendoHora) {
        Hora(estado, medidas, quieto)
        return
    }
    Column(
        Modifier.offset(y = 92.dp + medidas.arriba).fillMaxWidth().height(medidas.linea - 166.dp - medidas.arriba)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.desvaneceOrillas()
            .verticalScroll(rememberScrollState())
            .entra(quieto).padding(start = 22.dp, end = 24.dp, top = 12.dp, bottom = 40.dp),
    ) {
        Cuenta(sincronizador, estado)
        Newsletters(estado, quieto)
        Ajuste("Patrocinios", if (ajustes.patrocinios) "Se muestran con su marca" else "Ocultos") {
            Interruptor("Mostrar patrocinios", ajustes.patrocinios, MundoConfig.acento, MundoConfig.sobreAcento) {
                ajustes.patrocinios = it
                estado.muestraPatrocinios(it)
            }
        }
        val conAviso = ajustes.aviso && avisosPermitidos
        val explica = when {
            conAviso -> "Toca la hora para cambiarla"
            avisosNegados -> "Android no lo permite. Cámbialo en sus ajustes"
            else -> "Apagado"
        }
        Ajuste("Aviso diario", explica) {
            if (conAviso) HoraDelAviso(ajustes.hora) { estado.eligeHora(ajustes.hora) }
            Interruptor("Aviso diario", conAviso, MundoConfig.acento, MundoConfig.sobreAcento) {
                if (it) alPedirAvisos() else ajustes.aviso = false
                estado.apura(if (it) 260f else -260f)
            }
        }
        for (falla in estado.revision.conError) key(falla.id) { Falla(falla, sincronizador, estado) }
    }
}

/** Llega desde la derecha al aparecer. */
@Composable
private fun Modifier.entra(quieto: Boolean): Modifier {
    val p = remember { Animatable(if (quieto) 1f else 0f) }
    LaunchedEffect(Unit) { p.animateTo(1f, tween(400) { Suave(it) }) }
    return graphicsLayer {
        translationX = (1 - p.value) * 26 * density
        alpha = p.value
    }
}

@Composable
private fun Ajuste(titulo: String, explica: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            BasicText(titulo, style = titular(24.sp), maxLines = 1)
            BasicText(explica, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, cuerpo(13.5.sp, 1.3f).copy(color = Colores.Secundario))
        }
        control()
    }
}

@Composable
private fun Cuenta(sincronizador: Sincronizador?, estado: EstadoInicio) {
    val direccion = sincronizador?.direccion
    val aviso = estado.avisoDeOutlook
    val explica = when {
        estado.conectado -> direccion?.let { "Conectado como $it" } ?: "Conectado"
        aviso == Aviso.Conectando -> "Termina de iniciar sesión en la página de Microsoft"
        aviso == Aviso.NoConecto -> "No se pudo conectar. Vuelve a intentarlo"
        aviso == Aviso.ConectarSinInternet -> "Sin internet. Conéctate y vuelve a intentarlo"
        aviso == Aviso.Desconectado -> "Se desconectó. Lo que ya tienes sigue aquí"
        aviso == Aviso.SinConectar -> "Sin conectar"
        aviso == null || aviso == Aviso.Actualizando -> "Revisando…"
        else -> "No se pudo revisar"
    }
    Ajuste("Outlook", explica) {
        if (aviso?.conecta == true || aviso == Aviso.Conectando) {
            val conectando = aviso == Aviso.Conectando
            Box(
                Modifier.padding(start = 10.dp).boton(null, { estado.alConectar(); estado.apura(900f) }, activo = !conectando)
                    .height(48.dp).background(Colores.Texto, FormaReconectar).padding(horizontal = 20.dp),
                Alignment.Center,
            ) {
                val texto = if (conectando) "Conectando…" else if (aviso == Aviso.SinConectar) "Conectar" else "Volver a conectar"
                BasicText(texto, style = titular(18.sp).copy(color = Colores.Tinta), maxLines = 1)
            }
        }
    }
}

/** Los nombres van en escalera. Con más de tres se hacen más chicos. */
@Composable
private fun Newsletters(estado: EstadoInicio, quieto: Boolean) {
    val todos = estado.revision.todos
    val muchos = todos.size > 3
    CambianDeLugar(quieto, Modifier.padding(top = 4.dp, bottom = 6.dp), todos) { i, newsletter, modifier ->
        val encendido = newsletter !in estado.revision.apagados
        val alfa by animateFloatAsState(if (encendido) 1f else .35f, tween(if (quieto) 0 else 200), label = "apagado")
        Row(
            modifier.fillMaxWidth().padding(start = (10 * i.coerceAtMost(2)).dp).heightIn(min = if (muchos) 48.dp else 58.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                newsletter.nombre, Modifier.weight(1f),
                titular(if (muchos) 34.sp else 46.sp).copy(color = Color.White.copy(alpha = alfa), letterSpacing = (-.01).em), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (i > 0) Sube(newsletter, estado)
            Interruptor(newsletter.nombre, encendido, newsletter.mundo.acento, newsletter.mundo.sobreAcento) { estado.enciende(newsletter, it) }
        }
    }
}

@Composable
internal fun Sube(newsletter: Newsletter, estado: EstadoInicio) {
    Box(Modifier.size(44.dp, 48.dp).boton("Subir ${newsletter.nombre}", { estado.sube(newsletter) }), Alignment.Center) {
        Icono(Iconos.Despues, Colores.Icono, 20.dp)
    }
}

/** Una columna de newsletters: al subir uno, los dos viajan a su nuevo lugar. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun CambianDeLugar(
    quieto: Boolean, modifier: Modifier, newsletters: List<Newsletter>, fila: @Composable (Int, Newsletter, Modifier) -> Unit,
) = LookaheadScope {
    Column(modifier) {
        newsletters.forEachIndexed { i, newsletter ->
            key(newsletter.id) {
                val viaja = if (quieto) Modifier else Modifier.animateBounds(this@LookaheadScope, boundsTransform = { _, _ -> tween(340, easing = Rebota) })
                fila(i, newsletter, viaja)
            }
        }
    }
}

@Composable
private fun Interruptor(nombre: String, encendido: Boolean, acento: Color, sobreAcento: Color, alCambiar: (Boolean) -> Unit) {
    val p by animateFloatAsState(if (encendido) 1f else 0f, tween(300, easing = Rebota), label = "interruptor")
    Box(
        Modifier.size(62.dp, 48.dp)
            .toggleable(encendido, remember { MutableInteractionSource() }, indication = null, role = Role.Switch, onValueChange = alCambiar)
            .semantics { contentDescription = nombre },
    ) {
        Box(Modifier.offset(y = 11.dp).size(62.dp, 26.dp).background(if (encendido) acento else Colores.Hoja, FormaInterruptor))
        Box(
            Modifier.offset(5.dp, 14.dp).size(26.dp, 20.dp).graphicsLayer { translationX = 26.dp.toPx() * p }
                .background(if (encendido) sobreAcento else Colores.Gris, FormaPalanca),
        )
    }
}

internal fun horaTexto(minutos: Int) = "%d:%02d".format(Locale.ROOT, minutos / 60, minutos % 60)

@Composable
private fun HoraDelAviso(hora: Int, alTocar: () -> Unit) {
    Box(
        Modifier.boton("Cambiar la hora del aviso, ${horaTexto(hora)}", alTocar).height(48.dp).padding(horizontal = 12.dp).drawBehind {
            drawRect(Subrayado, Offset(0f, size.height - 7.dp.toPx()), Size(size.width, 3.dp.toPx()))
        },
        Alignment.Center,
    ) { BasicText(horaTexto(hora), style = titular(30.sp), maxLines = 1) }
}

/** Un correo que no se pudo leer. Si se reintenta y se entiende, se va. */
@Composable
private fun Falla(falla: CorreoConError, sincronizador: Sincronizador?, estado: EstadoInicio) {
    val leyendo = sincronizador?.reintentando == falla.id
    val aviso = sincronizador?.aviso
    val explica = when {
        leyendo -> "No se pudo leer el correo"
        aviso?.conecta == true -> "Vuelve a conectar Outlook para reintentar"
        aviso == Aviso.SinInternet -> "Sin internet para reintentar"
        else -> "No se pudo leer el correo"
    }
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().height(62.dp).background(Colores.Texto, FormaFalla).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
            BasicText(
                "${falla.newsletter.nombre}, ${falla.fecha.format(DiaYMes)}", style = titular(20.sp).copy(color = Colores.Tinta),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                explica, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, cuerpo(13.5.sp, 1.3f).copy(color = Colores.Hoja),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.height(62.dp).background(Color.Black, FormaReintentar)
                .boton(
                    "Reintentar ${falla.newsletter.nombre}, ${falla.fecha.format(DiaYMes)}",
                    {
                        sincronizador?.reintenta(falla.id)
                        estado.apura(700f)
                    },
                    activo = sincronizador?.reintentando == null,
                )
                .padding(start = 20.dp, end = 24.dp),
            Alignment.Center,
        ) { BasicText(if (leyendo) "Leyendo…" else "Reintentar", style = titular(18.sp), maxLines = 1) }
    }
}

/** La hora en grande. Se gira el engranaje, o se usan los botones. */
@Composable
private fun Hora(estado: EstadoInicio, medidas: Medidas, quieto: Boolean) {
    Column(Modifier.offset(y = 92.dp + medidas.arriba).fillMaxWidth().entra(quieto).padding(start = 28.dp, end = 28.dp, top = 42.dp)) {
        BasicText("Aviso diario", style = titular(27.sp))
        val numero = titular(LocalDensity.current.fijo(142f), .9f).copy(letterSpacing = (-.03).em, fontFeatureSettings = "tnum")
        BasicText(
            horaTexto(estado.hora),
            Modifier.offset(x = (-6).dp).padding(top = 14.dp, bottom = 6.dp).sinAire(numero).semantics { liveRegion = LiveRegionMode.Polite },
            numero, softWrap = false, maxLines = 1,
        )
        BasicText("Gira el engranaje", style = Resumen)
        Row(Modifier.padding(top = 26.dp), Arrangement.spacedBy(10.dp)) {
            Quince("−", "15 minutos antes") { estado.pasaDiente(-1) }
            Box(Modifier.boton(null, estado::dejaHora).size(150.dp, 52.dp).background(MundoConfig.acento, FormaBoton), Alignment.Center) {
                BasicText("Listo", style = titular(22.sp).copy(color = MundoConfig.sobreAcento))
            }
            Quince("+", "15 minutos después") { estado.pasaDiente(1) }
        }
    }
    val baja = (medidas.bajaFondo * medidas.escala).dp
    Box(
        Modifier.offset(y = 610.dp * medidas.escala + baja).fillMaxWidth().height(140.dp * medidas.escala).testTag(ENGRANAJE).giraEngranaje(estado, medidas),
    ) {
        Box(Modifier.offset(((Engranaje.CENTRO_X - 10) * medidas.escala).dp, 26.dp * medidas.escala).size(20.dp, 16.dp).background(Color.White, Flecha))
    }
}

@Composable
private fun Quince(signo: String, descripcion: String, alTocar: () -> Unit) {
    Box(Modifier.boton(descripcion, alTocar).size(56.dp, 52.dp).background(MundoConfig.hondo, FormaPaso), Alignment.Center) {
        BasicText(signo, style = titular(38.sp).copy(color = Color.White))
    }
}

private fun Modifier.giraEngranaje(estado: EstadoInicio, medidas: Medidas) = pointerInput(estado, medidas) {
    val unidad = medidas.escala * density
    awaitEachGesture {
        val inicio = awaitFirstDown()
        val velocidad = Velocidad()
        var suelto = false
        estado.tomaEngranaje()
        velocidad.anota(inicio.uptimeMillis, 0f, 0f)
        try {
            while (true) {
                val cambio = awaitPointerEvent().changes.firstOrNull { it.id == inicio.id }
                if (cambio == null || cambio.isConsumed) return@awaitEachGesture
                if (cambio.changedToUp()) {
                    velocidad.cierra(cambio.uptimeMillis)
                    suelto = true
                    return@awaitEachGesture
                }
                val recorrido = (cambio.position.x - inicio.position.x) / unidad
                cambio.consume()
                estado.giraEngranaje(recorrido)
                velocidad.anota(cambio.uptimeMillis, recorrido, 0f)
            }
        } finally {
            // Si Android cancela el gesto, descansa en el diente más cercano
            estado.sueltaEngranaje(if (suelto) velocidad.x else 0f)
        }
    }
}
