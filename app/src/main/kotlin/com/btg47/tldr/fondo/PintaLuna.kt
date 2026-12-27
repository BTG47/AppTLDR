package com.btg47.tldr.fondo

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.btg47.tldr.fondo.Fondo.Companion.ANCHO
import com.btg47.tldr.ui.Atmosfera
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoTerminado
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val VUELTA = (2 * PI).toFloat()
private const val R = 222f

/** Lado de la imagen de la luna y de la del halo, en unidades del diseño. */
private const val LADO_LUNA = R * 2 + 8
private const val LADO_HALO = (R + 48) * 2

/** Lo más que crece la luna, al abrir un mazo. */
private const val CRECE = 1.25f

private const val PASO_OLA = 6f
private const val PASO_MALLA = 25f
private const val ESTRELLAS = 170

/**
 * El espacio detrás de las etiquetas: estrellas, polvo y la luna gigante que se eclipsa y se llena con el océano
 * del mazo enfocado. En reposo la luna es una sola imagen; el océano y el halo solo se calculan con [Marea.nivel] sobre cero.
 */
class PintaLuna {
    private class Imagenes(val escala: Float, val luna: ImageBitmap, val halo: ImageBitmap)

    @Volatile
    private var imagenes: Imagenes? = null

    private val disco = Path().apply { addOval(Rect(Offset.Zero, R)) }
    private val sombra = Path()
    private val agua = Path()
    private val formaEstrella = puntas(10, .48f)
    private val formaDestello = puntas(8, .16f)
    private val oceanos = HashMap<Mundo, Oceano>()

    private val puntos = Paint().apply { color = android.graphics.Color.WHITE }
    private val hilos = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lejos = Array(3) { FloatArray((ESTRELLAS / 3 + 1) * 2) }
    private val alturas = FloatArray((2 * (R + PASO_OLA) / PASO_OLA).toInt() + 2)

    // Cada cuadro de la malla son dos hilos de cuatro coordenadas
    private val apagados = FloatArray(8 * 400)
    private val encendidos = FloatArray(8 * 400)

    /** Prepara las imágenes fijas; tarda unos cuadros, así que va fuera del hilo principal. [escala]: pixeles por unidad. */
    fun prepara(escala: Float) {
        if (imagenes?.escala != escala) imagenes = Imagenes(
            escala,
            imagen(LADO_LUNA, escala) { lunaQuieta() },
            imagen(LADO_HALO, min(escala, 2f)) { haloCompleto() },
        )
    }

    private fun imagen(lado: Float, escala: Float, dibuja: DrawScope.() -> Unit): ImageBitmap {
        val px = ceil(lado * escala).toInt()
        val imagen = ImageBitmap(px, px)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(imagen), Size(px.toFloat(), px.toFloat())) {
            withTransform({
                translate(px / 2f, px / 2f)
                scale(px / lado, px / lado, Offset.Zero)
            }) { dibuja() }
        }
        imagen.prepareToDraw()
        return imagen
    }

    private fun DrawScope.lunaQuieta() = clipPath(disco) {
        drawCircle(LUNA, R, Offset.Zero)
        CRATERES.forEach { (x, y, r) -> drawCircle(CRATER, r, Offset(x, y)) }
        // Trama de puntos que crecen hacia la luz, arriba a la derecha
        for (i in -32..32) for (j in -32..32) {
            val x = (i + (j and 1) / 2f) * 9
            val y = j * 7.83f
            val lejania = hypot(x, y) / R
            if (lejania > 1.02f) continue
            var luz = (x * .74f - y * .67f) / R + .12f - (1 - lejania) * .1f
            for ((cx, cy, r) in CRATERES) {
                val q = hypot(x - cx, y - cy) / r
                if (q < 1) luz *= .5f else if (q < 1.18f && x - cx < y - cy) luz += .16f
            }
            if (luz > 0) drawCircle(TRAMA, min(5.4f, luz * 6.4f), Offset(x, y))
        }
        drawArc(Colores.Gris, -97.4f, 111.7f, false, Offset(1.5f - R, 1.5f - R), Size(2 * R - 3, 2 * R - 3), style = Stroke(3f))
    }

    /** Cuatro hileras de puntos blancos que se achican al alejarse; al dibujarlas se tiñen. */
    private fun DrawScope.haloCompleto() {
        for (hilera in 0 until 4) for (i in 0 until 96) {
            val a = (i + (hilera and 1) / 2f) * VUELTA / 96
            val lejos = R + 9 + hilera * 11
            val r = (4.4f - hilera * 1.05f) * (.75f + .25f * sin(i * 1.7f))
            drawCircle(Color.White, r, Offset(lejos * cos(a), lejos * sin(a)), .85f - hilera * .17f)
        }
    }

    // --- Estrellas y polvo ---

    /** Casi quietas, en tres profundidades. Cada dos segundos, más o menos, una destella. */
    fun DrawScope.espacio(fondo: Fondo, alto: Float) {
        val t = fondo.tiempo
        for (i in 0 until ESTRELLAS) {
            val capa = i % 3
            val x = resto(i * 97.3f - t * (.4f + capa * .5f), ANCHO + 20) - 10
            val y = resto(i * 173.9f + fondo.rollo * (.05f + capa * .06f), alto) - fondo.camara * (1.5f + capa * 1.8f)
            lejos[capa][i / 3 * 2] = x
            lejos[capa][i / 3 * 2 + 1] = y
            if (i % 12 != 0) continue
            val s = (t + i * 5.7f) % (22 + i % 5 * 4)
            if (s > 1.1f) continue
            val k = sin(s / 1.1f * VUELTA / 2)
            withTransform({
                translate(x, y)
                scale(2 + 5 * k, 2 + 5 * k, Offset.Zero)
            }) { drawPath(formaDestello, Color.White, .54f * k) }
        }
        for (capa in lejos.indices) {
            puntos.alpha = ((.1f + .08f * capa) * 255).toInt()
            puntos.strokeWidth = .9f + capa * .5f
            drawContext.canvas.nativeCanvas.drawPoints(lejos[capa], 0, (ESTRELLAS - capa + 2) / 3 * 2, puntos)
        }
        for (i in 0 until 13) {
            val v = 9f + i % 4 * 4
            val x = resto(i * 131.7f - t * v, ANCHO + 60) - 30
            val y = resto(i * 211.3f + t * v * .35f + fondo.rollo * .5f, alto + 40) - 20 - fondo.camara * 17
            drawCircle(POLVO, 1.4f + i % 3 * .9f, Offset(x, y), .13f + .05f * (i % 3))
        }
    }

    private fun resto(a: Float, b: Float) = (a % b + b) % b

    // --- La luna ---

    fun DrawScope.pinta(fondo: Fondo) {
        val fijas = imagenes ?: return
        val globo = fondo.globo
        val crece = mezcla(1f, CRECE, globo.avance)
        withTransform({
            translate(
                mezcla(280f, 300f, globo.avance) + fondo.paralaje * .2f,
                fondo.alturaLuna + mezcla(0f, -148f, globo.avance) - fondo.camara * 7,
            )
            scale(crece, crece, Offset.Zero)
        }) {
            val mareas = fondo.mareas
            var tapada = 0f
            for (i in mareas.indices) tapada += max(0f, mareas[i].nivel.valor)
            tapada = min(1f, tapada)
            if (tapada > SECO) for (i in mareas.indices) halo(fijas.halo, mareas[i])
            fija(fijas.luna, LADO_LUNA)
            if (tapada <= SECO) return@withTransform
            clipPath(disco) {
                val x = (1 - tapada) * R * 2.05f
                val y = -(1 - tapada) * R * .7f
                drawCircle(NOCHE, R * 1.01f, Offset(x, y))
                if (tapada > .995f) {
                    oceanos(mareas, fondo.tiempo)
                } else {
                    sombra.rewind()
                    sombra.addOval(Rect(Offset(x, y), R * 1.01f))
                    clipPath(sombra) { oceanos(mareas, fondo.tiempo) }
                }
            }
            for (i in mareas.indices) {
                val nivel = mareas[i].nivel.valor.coerceIn(0f, 1f)
                if (nivel > SECO) ORILLA.forEach { (trazo, alfa) -> drawCircle(encendido(mareas[i].mundo), R, Offset.Zero, nivel * alfa, trazo) }
            }
        }
    }

    private fun DrawScope.fija(imagen: ImageBitmap, lado: Float, alfa: Float = 1f, tinte: ColorFilter? = null) =
        scale(lado / imagen.width, Offset.Zero) {
            drawImage(imagen, Offset(-imagen.width / 2f, -imagen.height / 2f), alfa, colorFilter = tinte)
        }

    private fun DrawScope.halo(imagen: ImageBitmap, marea: Marea) {
        val nivel = marea.nivel.valor.coerceIn(0f, 1f)
        if (nivel <= SECO) return
        // Las hileras salen de detrás de la luna
        fija(imagen, LADO_HALO * mezcla(.9f, 1f, nivel), nivel, tintes.getOrPut(marea.mundo) { ColorFilter.tint(encendido(marea.mundo)) })
    }

    /** Un mazo terminado enciende la luna en gris claro: con el de su etiqueta casi no se vería. */
    private fun encendido(mundo: Mundo) = if (mundo === MundoTerminado) mundo.luz else mundo.acento

    private val tintes = HashMap<Mundo, ColorFilter>()

    /** Al pasar de una etiqueta a otra, el océano que sube cubre al que baja. */
    private fun DrawScope.oceanos(mareas: List<Marea>, t: Float) {
        var anterior = SECO
        while (true) {
            var sigue: Marea? = null
            for (i in mareas.indices) {
                val nivel = mareas[i].nivel.valor
                if (nivel > anterior && nivel < (sigue?.nivel?.valor ?: Float.MAX_VALUE)) sigue = mareas[i]
            }
            if (sigue == null) return
            anterior = sigue.nivel.valor
            oceano(sigue.mundo, min(anterior, 1.06f), t)
        }
    }

    // --- Océanos ---

    /** Altura del agua en [x]. [d] separa las capas de olas. */
    private fun ola(x: Float, d: Float, nivel: Float, t: Float) =
        nivel + d + sin(x * .026f + t * .95f + d) * 7 + sin(x * .055f - t * .7f + d * .5f) * 3.5f

    private fun superficie(x: Float): Float {
        val i = (x + R + PASO_OLA) / PASO_OLA
        val a = i.toInt().coerceIn(0, alturas.size - 2)
        return mezcla(alturas[a], alturas[a + 1], (i - a).coerceIn(0f, 1f))
    }

    private fun trazaOla(d: Float, nivel: Float, t: Float, cierra: Boolean, guarda: Boolean = false) {
        agua.rewind()
        for (i in alturas.indices) {
            val x = -R - PASO_OLA + i * PASO_OLA
            val y = ola(x, d, nivel, t)
            if (guarda) alturas[i] = y
            if (i == 0) agua.moveTo(x, y) else agua.lineTo(x, y)
        }
        if (cierra) {
            agua.lineTo(R + PASO_OLA, R + PASO_OLA)
            agua.lineTo(-R - PASO_OLA, R + PASO_OLA)
            agua.close()
        }
    }

    private fun DrawScope.oceano(mundo: Mundo, lleno: Float, t: Float) {
        val mar = oceanos.getOrPut(mundo) { oceanoDe(mundo) }
        val alfa = (lleno * 2.2f).coerceAtMost(1f)
        val nivel = R - lleno * R * 1.62f
        trazaOla(-15f, nivel, t, cierra = true)
        drawPath(agua, mar.ola, alfa)
        trazaOla(0f, nivel, t, cierra = true, guarda = true)
        drawPath(agua, mar.agua, alfa)
        when (mundo.atmosfera) {
            Atmosfera.Agua -> burbujas(mar, alfa, t)
            Atmosfera.Noche -> estrellas(mar, alfa, t)
            Atmosfera.Malla -> malla(mar, alfa, t)
            else -> for (i in 1 until 9) {
                trazaOla(i * 30f, nivel, t, cierra = false)
                drawPath(agua, mar.adorno, alfa * .6f, ONDA)
            }
        }
        trazaOla(0f, nivel, t, cierra = false)
        drawPath(agua, mar.cresta, alfa * .75f, CRESTA)
    }

    /** Lo que sube se encoge al llegar a la superficie: así no hace falta recortarlo con la ola. */
    private fun asoma(x: Float, y: Float, r: Float) = ((y - superficie(x)) / (r + 8)).coerceIn(0f, 1f)

    private fun DrawScope.burbujas(mar: Oceano, alfa: Float, t: Float) {
        for (i in 0 until 26) {
            val x = -R + i * 83.7f % (R * 2) + sin(t * .8f + i) * 7
            val y = R + 14 - (t * (13 + i % 5 * 5) + i * 67) % RECORRIDO
            val r = BURBUJAS[i % 7] * asoma(x, y, BURBUJAS[i % 7])
            if (r <= 0f || hypot(x, y) > R + r) continue
            drawCircle(mar.adorno, r, Offset(x, y), alfa * .75f)
            drawCircle(mar.dentro, r * .74f, Offset(x - r * .12f, y + r * .12f), alfa * .55f)
            drawCircle(mar.cresta, r * .17f + .4f, Offset(x + r * .38f, y - r * .42f), alfa * .7f)
        }
    }

    private fun DrawScope.estrellas(mar: Oceano, alfa: Float, t: Float) {
        for (i in 0 until 30) {
            val x = -R + i * 97.3f % (R * 2) + sin(t * .5f + i * 1.3f) * 10
            val y = R + 14 - (t * (9 + i % 5 * 3.4f) + i * 59) % RECORRIDO
            val r = ASTROS[i % 7] * asoma(x, y, ASTROS[i % 7])
            if (r <= 0f || hypot(x, y) > R + r) continue
            val apagada = i % 3 == 0
            withTransform({
                translate(x, y)
                rotate((t * (if (i % 2 == 1) .4f else -.32f) + i) * 360 / VUELTA, Offset.Zero)
                scale(r, r, Offset.Zero)
            }) { drawPath(formaEstrella, if (apagada) mar.dentro else mar.adorno, alfa * if (apagada) .5f else .85f) }
        }
    }

    /** Hilos cruzados que ondean. Van en dos grupos: apagados y los que enciende el destello que los recorre. */
    private fun DrawScope.malla(mar: Oceano, alfa: Float, t: Float) {
        val radio = t * 95 % (R * 2.6f)
        var sinLuz = 0
        var conLuz = 0
        var y = -R - PASO_MALLA
        while (y < R + PASO_MALLA) {
            var x = -R - PASO_MALLA
            while (x < R + PASO_MALLA) {
                val cx = x + PASO_MALLA / 2
                val cy = y + PASO_MALLA / 2
                if (hypot(cx, cy) < R + PASO_MALLA && cy + PASO_MALLA > superficie(cx)) {
                    if (abs(hypot(x - R * .55f, y - R * .7f) - radio) < 20) conLuz = cuadroDeMalla(encendidos, conLuz, x, y, t)
                    else sinLuz = cuadroDeMalla(apagados, sinLuz, x, y, t)
                }
                x += PASO_MALLA
            }
            y += PASO_MALLA
        }
        hilos(apagados, sinLuz, mar.adorno, 1.4f, alfa * .62f)
        hilos(encendidos, conLuz, mar.cresta, 2.2f, alfa * .75f)
    }

    private fun cuadroDeMalla(hilos: FloatArray, desde: Int, x: Float, y: Float, t: Float): Int {
        if (desde + 8 > hilos.size) return desde
        nudo(hilos, desde, x, y, t)
        nudo(hilos, desde + 2, x + PASO_MALLA, y + PASO_MALLA, t)
        nudo(hilos, desde + 4, x + PASO_MALLA, y, t)
        nudo(hilos, desde + 6, x, y + PASO_MALLA, t)
        return desde + 8
    }

    private fun nudo(hilos: FloatArray, en: Int, x: Float, y: Float, t: Float) {
        val nx = x + sin(y * .026f + t * 1.05f) * 9
        hilos[en] = nx
        // La malla cuelga de la superficie
        hilos[en + 1] = max(y + sin(x * .024f + t * .85f) * 10, superficie(nx))
    }

    private fun DrawScope.hilos(coordenadas: FloatArray, cuantas: Int, color: Color, grueso: Float, alfa: Float) {
        if (cuantas == 0) return
        hilos.color = color.toArgb()
        hilos.alpha = (alfa * 255).toInt()
        hilos.strokeWidth = grueso
        drawContext.canvas.nativeCanvas.drawLines(coordenadas, 0, cuantas, hilos)
    }

    /** [dentro]: segundo color del adorno, el interior de las burbujas o las estrellas apagadas. */
    private class Oceano(arriba: Color, abajo: Color, val ola: Color, val cresta: Color, val adorno: Color, val dentro: Color = adorno) {
        val agua = Brush.verticalGradient(listOf(arriba, abajo), startY = -.62f * R, endY = R)
    }

    private fun oceanoDe(mundo: Mundo) = when (mundo.atmosfera) {
        Atmosfera.Agua -> Oceano(
            arriba = Color(0xFF0B1C7A), abajo = Color(0xFF050A34), ola = Color(0xFF0A1458),
            cresta = mundo.luz, adorno = Color(0xFF2A4BE0), dentro = Color(0xFF0B1C7A),
        )
        Atmosfera.Noche -> Oceano(
            arriba = Color(0xFF0C3A44), abajo = mundo.horizonteAbajo, ola = Color(0xFF08272F),
            cresta = mundo.luz, adorno = Color(0xFFB08F14), dentro = Color(0xFF6B5708),
        )
        Atmosfera.Malla -> Oceano(
            arriba = Color(0xFF5A0412), abajo = mundo.horizonteAbajo, ola = Color(0xFF33030C),
            cresta = mundo.luz, adorno = Color(0xFFB30A24),
        )
        else -> Oceano(
            arriba = mundo.hondo, abajo = mundo.horizonteAbajo, ola = Color(0xFF1B1D24),
            cresta = Colores.Icono, adorno = Color(0xFF6A6D7B),
        )
    }

    private companion object {
        /** Con menos de esto el océano está vacío y no se dibuja. */
        const val SECO = .02f

        /** Lo que recorre un adorno antes de volver a salir del fondo. */
        const val RECORRIDO = R * 1.62f + 30

        val LUNA = Color(0xFF15171D)
        val CRATER = Color(0xFF0E0F14)
        val TRAMA = Color(0xFF4A4D59)
        val NOCHE = Color(0xFF030305)
        val POLVO = Color(0xFFC9D3FF)
        val ORILLA = listOf(Stroke(16f) to .16f, Stroke(8f) to .3f, Stroke(3f) to 1f)
        val ONDA = Stroke(1.4f)
        val CRESTA = Stroke(1.8f)
        val BURBUJAS = floatArrayOf(5f, 11f, 3.5f, 7f, 15f, 4f, 9f)
        val ASTROS = floatArrayOf(5f, 11f, 4f, 7f, 14f, 3.5f, 8f)

        /** x, y, radio. */
        val CRATERES = listOf(
            Triple(-70f, -90f, 46f), Triple(60f, -30f, 30f), Triple(96f, 86f, 52f), Triple(-40f, 60f, 62f), Triple(10f, -150f, 24f),
            Triple(-140f, 10f, 28f), Triple(40f, 160f, 26f), Triple(150f, -60f, 34f), Triple(-96f, 140f, 22f),
        )

        /** Estrella de radio 1: [vertices] alternan entre la punta y [hondo]. */
        fun puntas(vertices: Int, hondo: Float) = Path().apply {
            for (k in 0 until vertices) {
                val a = k * VUELTA / vertices - VUELTA / 4
                val r = if (k % 2 == 1) hondo else 1f
                if (k == 0) moveTo(r * cos(a), r * sin(a)) else lineTo(r * cos(a), r * sin(a))
            }
            close()
        }
    }
}
