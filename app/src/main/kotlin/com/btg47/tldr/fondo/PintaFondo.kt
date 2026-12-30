package com.btg47.tldr.fondo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.btg47.tldr.fondo.Fondo.Companion.ALTO
import com.btg47.tldr.fondo.Fondo.Companion.ANCHO
import com.btg47.tldr.ui.Atmosfera
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.titular
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val VUELTA = (2 * PI).toFloat()
private const val RADIO = Globo.RADIO
private const val CENTRO_X = Globo.CENTRO_X
private const val CENTRO_Y = Globo.CENTRO_Y

/** Centro de la cinta cuando avisa algo, en unidades del diseño. */
internal const val ALTURA_AVISO = 61f

/**
 * Dibuja el [Fondo] en las medidas del diseño: quien lo llama ya escaló el lienzo a 384 de ancho.
 * [baja] es lo que sobra o falta de alto respecto a los 832 del diseño; el horizonte sigue al borde de abajo.
 * [arriba] es lo que la barra de estado empuja a la cinta.
 */
class PintaFondo(private val letras: TextMeasurer, private val luna: PintaLuna? = null) {
    private val camino = Path()
    private val circulo = Path()
    private val chico = Path()
    private val cielos = HashMap<Mundo, Brush>()
    private val suelos = HashMap<Mundo, Brush>()
    private val textosOscuros = HashMap<String, TextLayoutResult>()
    private val textosClaros = HashMap<String, TextLayoutResult>()

    // Se definen en una unidad y se escalan al dibujar, para no crear un degradado por cuadro
    private val estela = Brush.horizontalGradient(
        0f to Color.White.copy(alpha = .95f), .25f to Color.White.copy(alpha = .4f), 1f to Color.Transparent,
        startX = 0f, endX = 1f,
    )
    private val destello = Brush.radialGradient(
        0f to Color.White.copy(alpha = .95f), .3f to Color.White.copy(alpha = .35f), 1f to Color.Transparent,
        center = Offset.Zero, radius = 1f,
    )
    private val formaEstela = Path().apply { moveTo(0f, -1f); lineTo(0f, 1f); lineTo(1f, 0f); close() }
    private val formaBarra = Path().apply { moveTo(-3f, 6f); lineTo(-.5f, -6f); lineTo(3f, -6f); lineTo(.5f, 6f); close() }
    private val borde = listOf(Stroke(14f) to .07f, Stroke(6f) to .13f, Stroke(1.6f) to .85f)
    private val bordeDelGlobo = listOf(Stroke(14f) to .07f, Stroke(6f) to .13f, Stroke(2.8f) to .85f)
    private val bordeDeEngranaje = listOf(Stroke(12f) to .06f, Stroke(5f) to .12f, Stroke(1.8f) to .95f)
    private val esfera = Brush.radialGradient(
        .786f to MundoMesa.horizonteAbajo, 1f to MundoMesa.horizonteArriba, center = Offset.Zero, radius = 1f,
    )
    private val fino = Stroke(1f)
    private val filo = Stroke(2f)

    private var par = 0f
    /** Cuánto está más arriba el horizonte: lo que se mece y, dentro de eso, [alza]. */
    private var mecida = 0f
    private var alza = 0f
    private var baja = 0f
    private var arriba = 0f

    /** Todos los mundos abiertos, del más viejo al que se está abriendo. */
    fun DrawScope.pinta(fondo: Fondo, baja: Float, arriba: Float) {
        this@PintaFondo.baja = baja
        this@PintaFondo.arriba = arriba
        par = fondo.paralaje
        mecida = fondo.mecidaY + fondo.alza
        alza = fondo.alza
        val alto = ALTO + baja
        for (i in fondo.capas.indices) {
            val capa = fondo.capas[i]
            if (capa.avance < 0) continue
            if (capa.avance >= 1) {
                escena(capa, fondo, alto)
                continue
            }
            val s = 1 - (1 - capa.avance).pow(3)
            val radio = s * (960 + abs(baja))
            val centro = Offset(capa.x, capa.y)
            circulo.rewind()
            circulo.addOval(Rect(centro, radio))
            clipPath(circulo) { escena(capa, fondo, alto) }
            drawCircle(capa.mundo.luz, radio, centro, alpha = 1 - s, style = Stroke(10f))
        }
    }

    /** La ventana de una etiqueta a su mundo: el horizonte quieto, sin cinta ni ondas. */
    fun DrawScope.pintaVentana(mundo: Mundo, tiempo: Float) {
        baja = 0f
        par = 0f
        mecida = 0f
        alza = 0f
        cieloYHorizonte(mundo, tiempo, ALTO)
    }

    /** Las cartas que pasan por delante de las etiquetas. */
    fun DrawScope.pintaDelante(fondo: Fondo, baja: Float) {
        this@PintaFondo.baja = baja
        par = fondo.paralaje
        mecida = fondo.mecidaY
        for (i in fondo.lluvia.indices) if (fondo.lluvia[i].cerca) meteoro(fondo.lluvia[i], fondo)
    }

    private fun DrawScope.escena(capa: Capa, fondo: Fondo, alto: Float) {
        val mundo = capa.mundo
        when (mundo.atmosfera) {
            Atmosfera.Meteoros -> mesa(mundo, fondo, alto)
            Atmosfera.Engranes -> engranes(mundo, fondo.engranaje.angulo, alto)
            else -> cieloYHorizonte(mundo, fondo.tiempo, alto)
        }
        if (mundo.atmosfera == Atmosfera.Listones) listones(mundo, fondo)
        for (i in fondo.ondas.indices) {
            val o = fondo.ondas[i]
            val s = 1 - (1 - o.avance).pow(3)
            drawCircle(
                mundo.luz, s * 560, Offset(o.x, o.y + baja),
                alpha = .5f * (1 - o.avance), style = Stroke(26 * (1 - o.avance)),
            )
        }
        cinta(capa, fondo)
    }

    private fun DrawScope.cielo(mundo: Mundo, alto: Float) {
        val cielo = cielos.getOrPut(mundo) {
            Brush.verticalGradient(0f to Color.Black, .45f to Color.Black, 1f to mundo.horizonteAbajo, startY = 0f, endY = ALTO)
        }
        drawRect(cielo, size = Size(ANCHO, alto))
    }

    private fun DrawScope.cieloYHorizonte(mundo: Mundo, t: Float, alto: Float) {
        cielo(mundo, alto)
        when (mundo.atmosfera) {
            Atmosfera.Noche -> estrellasLejanas(mundo, t)
            Atmosfera.Malla -> malla(mundo, t, cerca = false)
            else -> Unit
        }
        val sube = sin(t * .23f) * 5
        horizonte(mundo, t * .8f + 2, -34 - sube, alto) { forma -> forma.rellena(mundo.horizonteArriba, .32f) }
        val suelo = suelos.getOrPut(mundo) {
            Brush.verticalGradient(listOf(mundo.horizonteArriba, mundo.horizonteAbajo), startY = 655f, endY = ALTO)
        }
        horizonte(mundo, t, sube * .5f, alto) { forma ->
            forma.rellena(suelo)
            borde.forEach { (trazo, alfa) -> forma.traza(mundo.luz, alfa, trazo) }
        }
        when (mundo.atmosfera) {
            Atmosfera.Agua -> agua(mundo, t)
            Atmosfera.Noche -> estrellas(mundo, t)
            Atmosfera.Malla -> malla(mundo, t, cerca = true)
            Atmosfera.Caratula -> caratula(mundo, t)
            // Los pinta quien sí conoce lo guardado
            Atmosfera.Listones -> Unit
            else -> arcos(mundo, t)
        }
    }

    // --- Horizonte: un círculo enorme; solo en AI el borde ondula y hace falta un trazado ---

    private interface Forma {
        fun rellena(color: Color, alfa: Float)
        fun rellena(degradado: Brush)
        fun traza(color: Color, alfa: Float, trazo: Stroke)
    }

    private inline fun DrawScope.horizonte(mundo: Mundo, t: Float, d: Float, alto: Float, usa: (Forma) -> Unit) {
        val escala = this
        val centro = Offset(CENTRO_X + par * .6f, CENTRO_Y - mecida + d)
        if (mundo.atmosfera != Atmosfera.Agua) {
            translate(top = baja) {
                usa(object : Forma {
                    override fun rellena(color: Color, alfa: Float) = escala.drawCircle(color, RADIO, centro, alfa)
                    override fun rellena(degradado: Brush) = escala.drawCircle(degradado, RADIO, centro)
                    override fun traza(color: Color, alfa: Float, trazo: Stroke) =
                        escala.drawCircle(color, RADIO, centro, alfa, trazo)
                })
            }
            return
        }
        translate(top = baja) {
            camino.rewind()
            var x = -8f
            while (x <= ANCHO + 8) {
                val y = altura(x, mundo, t, d)
                if (x == -8f) camino.moveTo(x, y) else camino.lineTo(x, y)
                x += 6
            }
            // Cierra por fuera de la pantalla para que el borde de luz solo se vea arriba
            camino.lineTo(ANCHO + 40, ALTO + 40)
            camino.lineTo(-40f, ALTO + 40)
            camino.close()
            usa(object : Forma {
                override fun rellena(color: Color, alfa: Float) = escala.drawPath(camino, color, alfa)
                override fun rellena(degradado: Brush) = escala.drawPath(camino, degradado)
                override fun traza(color: Color, alfa: Float, trazo: Stroke) =
                    escala.drawPath(camino, color, alfa, trazo)
            })
        }
    }

    private fun altura(x: Float, mundo: Mundo, t: Float, d: Float = 0f): Float {
        val cx = CENTRO_X + par * .6f
        val ola = if (mundo.atmosfera == Atmosfera.Agua) sin(x * .021f + t * .8f + d) * 4 + sin(x * .047f - t * .55f) * 2 else 0f
        return CENTRO_Y - mecida + d - sqrt(RADIO * RADIO - (x - cx) * (x - cx)) + ola
    }

    // --- Cinta ---

    private fun DrawScope.cinta(capa: Capa, fondo: Fondo) {
        val mundo = capa.mundo
        val t = fondo.tiempo
        val mecida = fondo.mecidaX
        val jalon = if (capa.avisa) fondo.jalon.valor else 0f
        val aviso = if (capa.avisa) fondo.aviso else null
        franja(62f + jalon, .034f - sin(t * .4f) * .012f - mecida * .0005f) {
            drawRect(mundo.horizonteArriba, Offset(-230f, -13f), Size(460f, 26f))
        }
        val dice = aviso ?: capa.letrero
        val tinta = if (aviso == null && mundo.cinta == mundo.acento) mundo.sobreAcento else Colores.Tinta
        val texto = (if (tinta == Color.White) textosClaros else textosOscuros).getOrPut(dice) {
            val uno = "$dice  ///  "
            val estilo = titular(if (aviso == null) 23.sp else 28.sp).copy(color = tinta)
            val veces = (560 / letras.measure(uno, estilo, density = UNIDAD).size.width) + 2
            letras.measure(uno.repeat(veces), estilo, softWrap = false, maxLines = 1, density = UNIDAD)
        }
        val periodo = texto.getHorizontalPosition(dice.length + 7, true)
        val alto = if (aviso == null) 34f else 46f
        franja((if (aviso == null) 60f else ALTURA_AVISO) + jalon, -.056f + sin(t * .5f) * .006f + mecida * .0007f) {
            drawRect(if (aviso == null) mundo.cinta else Color.White, Offset(-230f, -alto / 2), Size(460f, alto))
            drawText(texto, topLeft = Offset(fondo.cinta % periodo - periodo - 230, -texto.size.height / 2f))
        }
    }

    private inline fun DrawScope.franja(y: Float, giro: Float, crossinline dibuja: DrawScope.() -> Unit) =
        withTransform({
            translate(ANCHO / 2, y + arriba)
            rotate(giro * 360 / VUELTA, Offset.Zero)
        }) { dibuja() }

    // --- AI: burbujas y hexágonos que suben ---

    private fun DrawScope.agua(mundo: Mundo, t: Float) = translate(top = baja) {
        for (i in 0 until 9) {
            val r = BURBUJA_R[i]
            val v = (t * (5 + i % 4 * 2.2f) + i * 61) % 250
            val x = BURBUJA_X[i] + sin(t * .5f + i) * 6 + par * (.4f + r / 20)
            val y = ALTO + 30 - v
            val alfa = ((y - altura(x, mundo, t) - 22 - r) / 50).coerceIn(0f, 1f) * .9f
            if (alfa == 0f) continue
            if (i % 3 == 2) {
                camino.rewind()
                for (k in 0 until 6) {
                    val a = k * VUELTA / 6 + t * .12f + i
                    if (k == 0) camino.moveTo(x + r * cos(a), y + r * sin(a)) else camino.lineTo(x + r * cos(a), y + r * sin(a))
                }
                camino.close()
                drawPath(camino, mundo.adorno, alfa)
            } else {
                drawCircle(mundo.adorno, r, Offset(x, y), alfa)
            }
            drawCircle(mundo.adornoHondo, r * .5f, Offset(x + r * .16f, y - r * .14f), alfa * .7f)
        }
    }

    // --- Dev: órbitas finas y estrellas ---

    private fun DrawScope.estrella(x: Float, y: Float, r: Float, giro: Float, color: Color, alfa: Float = 1f) {
        camino.rewind()
        for (k in 0 until 10) {
            val a = giro + k * VUELTA / 10 - VUELTA / 4
            val s = if (k % 2 == 1) r * .48f else r
            if (k == 0) camino.moveTo(x + s * cos(a), y + s * sin(a)) else camino.lineTo(x + s * cos(a), y + s * sin(a))
        }
        camino.close()
        drawPath(camino, color, alfa)
    }

    private fun DrawScope.estrellasLejanas(mundo: Mundo, t: Float) {
        for (i in 0 until 46) {
            val alfa = .25f + .3f * sin(t * 1.1f + i * 2)
            if (alfa <= 0) continue
            val z = if (i % 7 != 0) 1.2f else 2f
            drawRect(ESTRELLA_LEJANA, Offset((i * 83.7f + t * 1.2f) % ANCHO, i * 137.3f % 700), Size(z, z), alfa)
        }
        for (i in 0 until 3) {
            val rx = 430f + i * 58
            val ry = 300f + i * 62
            val centro = Offset(CENTRO_X + par, 900f + baja)
            rotate((-.22f + sin(t * .12f + i) * .035f) * 360 / VUELTA, centro) {
                drawOval(mundo.luz, centro - Offset(rx, ry), Size(rx * 2, ry * 2), .26f - i * .06f, fino)
            }
        }
    }

    private fun DrawScope.estrellas(mundo: Mundo, tiempo: Float) {
        val t = tiempo * CALMA_ESTRELLAS
        translate(top = baja) {
            for (i in ESTRELLAS.indices) {
                val (x0, r, b) = ESTRELLAS[i]
                val brilla = b == 1f
                val v = (t * (7 + i % 4 * 2.6f) + i * 47) % 230
                val x = x0 + sin(t * .45f + i * 1.3f) * (if (brilla) 5 else 12) + par * (.4f + r / 20)
                val y = ALTO + 26 - v
                // Las del centro solo se ven debajo del texto
                val carril = if (brilla && x0 > 150 && x0 < 250) ((y - 752) / 22).coerceIn(0f, 1f) else 1f
                val alfa = ((y - altura(x, mundo, t) - 22 - r) / 40).coerceIn(0f, 1f) * carril
                if (alfa == 0f) continue
                val giro = t * (if (i % 2 == 1) .35f else -.28f) + i
                estrella(x, y, r * (1 + .08f * sin(t * 1.6f + i)), giro, if (brilla) mundo.adorno else ESTRELLA_APAGADA, alfa * (if (brilla) .95f else .55f))
            }
        }
        for (i in ARRIBA.indices) {
            val (x, y, r, b) = ARRIBA[i]
            estrella(
                x + par * .5f + sin(t * .5f + i * 2) * 7, y + sin(t * .7f + i) * 5, r,
                t * (if (i % 2 == 1) -.4f else .3f) + i, if (b == 1f) mundo.adorno else mundo.adornoHondo,
            )
        }
    }

    // --- InfoSec: malla metálica; un sonar la recorre e ilumina los eslabones ---

    private fun mallaX(x: Float, y: Float, t: Float) = x + sin(y * .018f + t * .9f) * 7 + par * 1.1f
    private fun mallaY(x: Float, y: Float, t: Float) = y + sin(x * .02f + t * .7f) * 8

    private fun DrawScope.malla(mundo: Mundo, t: Float, cerca: Boolean) = translate(top = if (cerca) baja else 0f) {
        val p = 30f
        val ox = if (cerca) 292f else ANCHO
        val oy = if (cerca) ALTO - 34 else 0f
        val radio = t * 105 % 430
        val apaga = ((430 - radio) / 160).coerceIn(0f, 1f)
        val hasta = if (cerca) ALTO + p else 140f
        var y = if (cerca) floor((660 - alza) / p) * p else -p
        while (y < hasta) {
            var x = -p
            while (x < ANCHO + p) {
                val mx = x + p / 2
                val my = y + p / 2
                val fuerza = if (cerca) ((my - altura(mx, mundo, t) - 20) / 110).coerceIn(0f, 1f) * .36f
                else ((130 - my) / 130).coerceIn(0f, 1f) * ((mx - 150) / 200).coerceIn(0f, 1f) * .3f
                if (fuerza > .01f) {
                    val lejos = (hypot(mx - ox, my - oy) - radio) / 30
                    val luz = exp(-lejos * lejos) * apaga
                    val diagonal = ((x / p).roundToInt() + (y / p).roundToInt()) % 2 == 0
                    val ax = if (diagonal) x else x + p
                    val bx = if (diagonal) x + p else x
                    val a = Offset(mallaX(ax, y, t), mallaY(ax, y, t))
                    val b = Offset(mallaX(bx, y + p, t), mallaY(bx, y + p, t))
                    drawLine(
                        if (luz > .12f) mundo.luz else mundo.adorno, a, b,
                        strokeWidth = 1.5f + luz * 1.3f, alpha = (fuerza * (1 + luz * 2.2f)).coerceAtMost(1f),
                    )
                    if (luz > .35f) drawCircle(ESLABON, 2.4f, a, (fuerza * luz * 2).coerceAtMost(1f))
                }
                x += p
            }
            y += p
        }
    }

    // --- Neutro: arcos concéntricos ---

    private fun DrawScope.arcos(mundo: Mundo, t: Float) = translate(top = baja) {
        for (i in 1 until 5) {
            val centro = Offset(CENTRO_X + par * .6f, CENTRO_Y - mecida + 16 + i * 32 + sin(t * .4f + i) * 5)
            drawCircle(mundo.adorno, RADIO, centro, .6f - i * .1f, ARCO)
        }
    }

    // --- En espera: el horizonte es la carátula de un reloj; la manecilla la recorre y enciende las marcas a su paso ---

    private fun DrawScope.caratula(mundo: Mundo, t: Float) = translate(top = baja) {
        val cx = CENTRO_X + par * .6f
        val cy = CENTRO_Y - mecida
        val manecilla = t * .022f % .42f - .24f
        for (i in -22..14) {
            val angulo = i * .0125f
            val larga = i % 5 == 0
            val lejos = (angulo - manecilla) / .022f
            val luz = exp(-lejos * lejos)
            marca(
                cx, cy, angulo, RADIO - 14, RADIO - 14 - if (larga) 24 else 13,
                if (luz > .15f) Color.White else mundo.adorno,
                (if (larga) .6f else .34f) + luz * .4f, (if (larga) 3f else 1.6f) + luz * 1.4f,
            )
        }
        marca(cx, cy, manecilla, RADIO - 8, RADIO - 54, Color.White, .9f, 2.4f)
    }

    /** Una raya hacia el centro de la carátula, entre los radios [desde] y [hasta]. */
    private fun DrawScope.marca(cx: Float, cy: Float, angulo: Float, desde: Float, hasta: Float, color: Color, alfa: Float, grueso: Float) {
        val s = sin(angulo)
        val c = -cos(angulo)
        drawLine(color, Offset(cx + desde * s, cy + desde * c), Offset(cx + hasta * s, cy + hasta * c), grueso, alpha = alfa.coerceAtMost(1f))
    }

    // --- Guardado: un listón por noticia guardada cuelga del horizonte; los lugares libres van en contorno ---

    private fun DrawScope.listones(mundo: Mundo, fondo: Fondo) {
        val t = fondo.tiempo
        for (i in fondo.listones.indices) {
            val liston = fondo.listones[i]
            val color = fondo.guardadas.getOrNull(i)
            val largo = if (color != null) LARGO_LISTON[i % LARGO_LISTON.size] else 22f
            val curva = sin(t * 1.3f + i) * 1.6f
            camino.rewind()
            camino.moveTo(-MEDIO_LISTON, 0f)
            camino.lineTo(MEDIO_LISTON, 0f)
            camino.quadraticTo(MEDIO_LISTON + curva, largo / 2, MEDIO_LISTON, largo)
            camino.lineTo(0f, largo - 8)
            camino.lineTo(-MEDIO_LISTON, largo)
            camino.quadraticTo(-MEDIO_LISTON + curva, largo / 2, -MEDIO_LISTON, 0f)
            camino.close()
            withTransform({
                translate(liston.x, altura(liston.x, mundo, t) + 1 + baja)
                rotate((liston.giro.valor + sin(t * .9f + i * .8f) * .05f) * 360 / VUELTA, Offset.Zero)
            }) {
                if (color != null) {
                    drawPath(camino, color)
                    drawRect(Color.Black, Offset(-MEDIO_LISTON, 0f), Size(MEDIO_LISTON * 2, 5f), .28f)
                } else {
                    drawPath(camino, Colores.Tenue, .55f, ORILLA_LIBRE)
                }
            }
        }
    }

    // --- Config: un engranaje mueve a otro. Los dientes coinciden porque los dos tienen el mismo radio por diente ---

    /** Los dientes de un engranaje, desde el número [desde]. */
    private fun dientes(forma: Path, x: Float, y: Float, radio: Float, total: Int, giro: Float, desde: Int, cuantos: Int) {
        forma.rewind()
        for (i in desde until desde + cuantos) for (k in LADO_DEL_DIENTE.indices) {
            val a = giro + (i + LADO_DEL_DIENTE[k]) * VUELTA / total
            val r = radio + if (k == 1 || k == 2) MEDIO_DIENTE else -MEDIO_DIENTE
            if (i == desde && k == 0) forma.moveTo(x + r * cos(a), y + r * sin(a)) else forma.lineTo(x + r * cos(a), y + r * sin(a))
        }
        forma.close()
    }

    private fun DrawScope.engranes(mundo: Mundo, giro: Float, alto: Float) {
        drawRect(Color.Black, size = Size(ANCHO, alto))
        val x = Engranaje.CENTRO_X + par
        val y = Engranaje.CENTRO_Y - mecida
        val radio = Engranaje.RADIO
        val total = Engranaje.DIENTES
        val metal = suelos.getOrPut(mundo) {
            Brush.verticalGradient(listOf(mundo.adorno, mundo.adornoHondo), startY = Engranaje.CENTRO_Y - radio, endY = ALTO)
        }
        translate(top = baja) {
            // Solo la mitad de arriba: la otra nunca se ve
            dientes(camino, x, y, radio, total, giro, floor((-VUELTA / 2 - giro) * total / VUELTA).toInt(), total / 2 + 1)
            drawPath(camino, metal)
            bordeDeEngranaje.forEach { (trazo, alfa) -> drawPath(camino, mundo.luz, alfa, trazo) }
            drawCircle(mundo.luz, radio - 34, Offset(x, y), .35f, ORILLA_DE_HOYO)
            for (i in 0 until HOYOS) {
                val a = giro + i * VUELTA / HOYOS
                if (sin(a) > 0) continue
                val centro = Offset(x + (radio - 82) * cos(a), y + (radio - 82) * sin(a))
                drawCircle(Color.Black, 30f, centro, .75f)
                drawCircle(mundo.luz, 30f, centro, .3f, ORILLA_DE_HOYO)
            }
            // El chico se acomoda para que sus dientes entren en los del grande
            val lugar = (CONTACTO - giro) * total / VUELTA
            val giroChico = CONTACTO + VUELTA / 2 - (.5f - lugar) * VUELTA / DIENTES_DEL_CHICO
            val cx = x + (radio + RADIO_DEL_CHICO + 3) * cos(CONTACTO)
            val cy = y + (radio + RADIO_DEL_CHICO + 3) * sin(CONTACTO)
            dientes(chico, cx, cy, RADIO_DEL_CHICO, DIENTES_DEL_CHICO, giroChico, 0, DIENTES_DEL_CHICO)
            val centro = Offset(cx, cy)
            drawPath(chico, Colores.Texto)
            drawCircle(Color.Black, 30f, centro)
            drawCircle(Colores.Texto, 18f, centro)
            for (i in 0 until 3) {
                val a = giroChico + i * VUELTA / 3
                drawCircle(Color.Black, 3.4f, Offset(cx + 10 * cos(a), cy + 10 * sin(a)))
            }
        }
    }

    // --- Mesa: estrellas, la luna y el globo a la izquierda, donde chocan las cartas ---

    private fun DrawScope.mesa(mundo: Mundo, fondo: Fondo, alto: Float) {
        val t = fondo.tiempo
        val globo = fondo.globo
        cielo(mundo, alto)
        luna?.run { espacio(fondo, alto) }
        for (i in fondo.lluvia.indices) {
            val carta = fondo.lluvia[i]
            if (!carta.cerca || !fondo.enMesa) meteoro(carta, fondo)
        }
        luna?.run { pinta(fondo) }
        val centro = Offset(globo.x, globo.y)
        drawCircle(mundo.horizonteArriba, globo.radio + 34 + sin(t * .23f) * 5, centro, .32f)
        withTransform({
            translate(globo.x, globo.y)
            scale(globo.radio, globo.radio, Offset.Zero)
        }) { drawCircle(esfera, 1f, Offset.Zero) }
        bordeDelGlobo.forEach { (trazo, alfa) -> drawCircle(mundo.luz, globo.radio, centro, alfa, trazo) }
        val paso = mezcla(13f, 32f, globo.avance)
        for (i in 1 until 5) {
            val radio = globo.radio - paso * (i - .5f) - sin(t * .4f + i) * mezcla(1.5f, 5f, globo.avance)
            drawCircle(mundo.adorno, radio, centro, .6f - i * .1f, ARCO)
        }
        for (i in fondo.golpes.indices) golpe(fondo.golpes[i], globo)
    }

    private fun DrawScope.meteoro(m: Meteoro, fondo: Fondo) {
        val globo = fondo.globo
        val t = fondo.tiempo / CALMA_CARTAS
        val d = globo.lugar(m.x)
        // Con el globo a la izquierda vienen más de lado
        val dx = m.dx + (1 - globo.avance) * 210
        val k = m.avance.pow(1.7f)
        val x = globo.bordeX(d) + dx * (1 - k) + par
        val y = globo.bordeY(d) - CAIDA * (1 - k)
        val largo = (40 + 150 * m.avance) * m.tamano
        withTransform({
            translate(x, y)
            rotate(-atan2(CAIDA, dx) * 360 / VUELTA, Offset.Zero)
            scale(largo, 5.5f * m.tamano, Offset.Zero)
        }) { drawPath(formaEstela, estela, (m.avance * 5).coerceAtMost(1f)) }
        withTransform({
            translate(x, y)
            rotate((-.24f + sin(t * 3 + m.giro) * .35f) * 360 / VUELTA, Offset.Zero)
            scale(m.tamano * (.35f + .65f * abs(cos(t * 5 + m.giro))), m.tamano, Offset.Zero)
        }) {
            drawRect(NAIPE, Offset(-8f, -11.5f), Size(16f, 23f))
            drawRect(Color.White, Offset(-8f, -11.5f), Size(16f, 23f), style = filo)
            drawPath(formaBarra, Color.White)
        }
    }

    /** Destello, onda sobre el globo y chispas, en la dirección en que mira el borde. */
    private fun DrawScope.golpe(g: Golpe, globo: Globo) {
        val lugar = globo.lugar(g.x)
        val f = 1 - g.avance
        val s = 1 - f.pow(3)
        withTransform({
            translate(globo.bordeX(lugar), globo.bordeY(lugar))
            rotate((globo.giro + lugar) * 360 / VUELTA + 90, Offset.Zero)
        }) {
            val radio = (26 + 70 * s) * g.tamano
            scale(radio, Offset.Zero) { drawCircle(destello, 1f, Offset.Zero, f * f) }
            val d = 1 - g.avance * 2.6f
            if (d > 0) {
                val l = (30 + 34 * (1 - d)) * g.tamano
                camino.rewind()
                for (i in 0 until 8) {
                    val q = if (i % 2 == 1) 3f else if (i % 4 != 0) l else l * .62f
                    val a = i * VUELTA / 8
                    if (i == 0) camino.moveTo(q * cos(a), q * sin(a)) else camino.lineTo(q * cos(a), q * sin(a))
                }
                camino.close()
                drawPath(camino, Color.White, d)
            }
            val rx = 104 * s * g.tamano
            val ry = 17 * s * g.tamano
            drawOval(Color.White, Offset(-rx, 3 - ry), Size(rx * 2, ry * 2), f * .75f, Stroke(.6f + 2.4f * f))
            for (i in 0 until 7) {
                val a = -VUELTA / 4 + (i - 3) * .36f + sin(g.giro + i) * .15f
                val v = (46 + 18 * sin(i * 2 + g.giro)) * s * g.tamano
                val z = 2.6f * f
                drawRect(Color.White, Offset(v * cos(a) - z / 2, v * sin(a) + 34 * g.avance * g.avance - z / 2), Size(z, z), f)
            }
        }
    }

    private companion object {
        /** La cinta es parte del dibujo: se mide en unidades del diseño y no crece con la letra del teléfono. */
        val UNIDAD = Density(1f, 1f)
        const val CAIDA = 640f

        /** Cuánto más despacio giran las cartas que en el prototipo original: caen igual de lento. */
        const val CALMA_CARTAS = 1.9f

        /** Las estrellas de Dev van más lento que en el prototipo: así se sienten bien en el teléfono. */
        const val CALMA_ESTRELLAS = .6f
        val ARCO = Stroke(1.2f)
        const val MEDIO_LISTON = 8.5f
        val LARGO_LISTON = floatArrayOf(46f, 36f, 52f, 40f, 48f, 34f)
        val ORILLA_LIBRE = Stroke(1.1f)
        const val MEDIO_DIENTE = 7.15f
        const val HOYOS = 14
        const val RADIO_DEL_CHICO = 56f
        const val DIENTES_DEL_CHICO = 8

        /** En qué dirección toca el engranaje chico al grande, en radianes. */
        const val CONTACTO = -2.06f

        /** De dónde a dónde va un diente, en partes de su lugar: base, punta, punta y base. */
        val LADO_DEL_DIENTE = floatArrayOf(.2f, .34f, .66f, .8f)
        val ORILLA_DE_HOYO = Stroke(1.4f)
        val NAIPE = Color(0xFF0B0C0F)
        val ESLABON = Color(0xFFFFD5DA)
        val ESTRELLA_LEJANA = Color(0xFFBFE9EE)
        val ESTRELLA_APAGADA = Color(0xFF7A5C10)
        val BURBUJA_R = floatArrayOf(13f, 6f, 21f, 8f, 16f, 5f, 10f, 26f, 7f)
        val BURBUJA_X = floatArrayOf(36f, 96f, 176f, 226f, 262f, 140f, 330f, 372f, 204f)

        /** x, radio, brillante. Las brillantes van por carriles donde no hay texto. */
        val ESTRELLAS = listOf(
            Triple(8f, 15f, 1f), Triple(182f, 8f, 1f), Triple(376f, 20f, 1f), Triple(204f, 12f, 1f),
            Triple(120f, 16f, 0f), Triple(268f, 22f, 0f), Triple(60f, 10f, 0f), Triple(336f, 12f, 0f),
            Triple(194f, 5f, 1f), Triple(372f, 8f, 1f), Triple(12f, 7f, 1f),
        )

        /** x, y, radio, brillante. */
        val ARRIBA = listOf(
            floatArrayOf(300f, 20f, 9f, 1f), floatArrayOf(330f, 32f, 5f, 0f), floatArrayOf(372f, 14f, 15f, 0f),
        )
    }
}
