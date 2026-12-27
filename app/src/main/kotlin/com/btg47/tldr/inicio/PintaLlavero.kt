package com.btg47.tldr.inicio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.fondo.Fondo
import com.btg47.tldr.fondo.PintaFondo
import com.btg47.tldr.fondo.mezcla
import com.btg47.tldr.fondo.tramo
import com.btg47.tldr.ui.Atmosfera
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoTerminado
import com.btg47.tldr.ui.titular
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val GRADOS = (180 / PI).toFloat()

/**
 * Dibuja las etiquetas y sus listones en las medidas del diseño. Todo va en un solo lienzo: moverlas no recompone
 * ni vuelve a medir nada. [ventanas]: una capa por etiqueta con su mundo, que se repinta por turnos.
 */
class PintaLlavero(private val letras: TextMeasurer, private val ventanas: List<GraphicsLayer>) {
    private val mundos = PintaFondo(letras)
    private val forma = Path()
    private val grupo = Paint()
    private val filos = Array(17) { Stroke(3.5f + it * .25f) }
    private val letreros = List(ventanas.size) { Letreros() }
    private val anchos = HashMap<String, Float>()
    private val pintados = arrayOfNulls<Mundo>(ventanas.size)
    private var vuelta = 0

    fun DrawScope.pinta(llavero: Llavero, fondo: Fondo, escala: Float) {
        val etiquetas = llavero.etiquetas
        for (plano in 0..2) for (i in etiquetas.indices) {
            val e = etiquetas[i]
            if (e.plano == plano && e.alfa > .01f && enPantalla(e)) etiqueta(e, llavero, fondo, escala)
        }
        for (plano in 0..2) for (i in etiquetas.indices) {
            val e = etiquetas[i]
            if (e.plano == plano) liston(e, llavero, fondo)
        }
        vuelta++
    }

    private fun enPantalla(e: Etiqueta) = e.y > -200 && e.y < Fondo.ALTO + 250 && e.x > -LARGO

    // --- Etiqueta ---

    private fun DrawScope.etiqueta(e: Etiqueta, llavero: Llavero, fondo: Fondo, escala: Float) = withTransform({
        translate(e.x, e.y)
        rotate(e.giro * GRADOS, Offset.Zero)
        scale(e.escala, e.escala, Offset.Zero)
        translate(-MARGEN, -e.alto / 2)
    }) {
        val lienzo = drawContext.canvas
        val junta = e.alfa < .99f
        if (junta) {
            grupo.alpha = e.alfa
            lienzo.saveLayer(Rect(-20f, -20f, e.largo + 30, e.alto + 40), grupo)
        }
        val abre = if (e.plano == 2) 1 - tramo(llavero.avance, .5f, CUBRE) else 1f
        if (abre > 0) detras(e, fondo.tiempo, abre)
        frente(e, llavero, fondo, escala)
        if (junta) lienzo.restore()
    }

    /** Con el foco, la sombra dura en el acento y su eco, que se deforma sin parar; sin él, una hoja gris. */
    private fun DrawScope.detras(e: Etiqueta, t: Float, alfa: Float) {
        val l = e.largo
        val b = e.alto
        val f = e.foco.valor.coerceIn(0f, 1.2f)
        val centro = Offset(l / 2, b / 2)
        val acento = e.colores.acento
        if (f > .01f) {
            withTransform({
                translate(15 * f, 25 * f)
                rotate(1.6f * f, centro)
            }) {
                cuadrilatero(
                    -14 + 2 * tiembla(t, 1.6f, 4, f), -8f, -4f, b + 9 + tiembla(t, 2.2f, 5, f),
                    l - 4 + 2 * tiembla(t, 1.8f, 6, f), b + 5, l + 9, -9 + tiembla(t, 2.5f, 7, f),
                )
                drawPath(forma, acento, alfa * (f * 2).coerceAtMost(1f) * .5f)
            }
            translate(11 * f, 14 * f) {
                cuadrilatero(
                    -2 + tiembla(t, 2.1f, 0, f), b * .02f, 4f, b + tiembla(t, 1.7f, 1, f),
                    l * .985f + tiembla(t, 2.3f, 2, f), b + 3, l + 3, -2 + tiembla(t, 1.9f, 3, f),
                )
                drawPath(forma, acento, alfa * (f * 3).coerceAtMost(1f))
            }
        }
        if (f < 1) withTransform({
            translate(4f, 5f)
            rotate(1.3f + sin(t * .4f + e.indice * 2) * .4f, centro)
        }) {
            contorno(e)
            drawPath(forma, Colores.Hoja, alfa * (1 - f))
        }
    }

    private fun tiembla(t: Float, ritmo: Float, fase: Int, f: Float) = sin(t * ritmo + fase) * 3 * f

    private fun DrawScope.frente(e: Etiqueta, llavero: Llavero, fondo: Fondo, escala: Float) {
        val l = e.largo
        val b = e.alto
        val mundo = e.colores
        recorte(e, llavero.medidas)
        clipPath(forma) {
            drawRect(Color.Black, size = Size(l, b))
            ventana(e, mundo, fondo)
            // Corte diagonal con el número
            val corte = b * .5f
            val corre = e.crece * 160
            val desde = l - corte - 18 + corre
            if (desde < l) {
                cuadrilatero(desde + b * .36f, 0f, l, 0f, l, b, desde, b)
                drawPath(forma, mundo.acento)
                val tamano = (if (e.porVer > 0) 46 else 26) * min(1f, llavero.altoEtiqueta / 92)
                letrero(letreros[e.indice].cuenta, e.cuenta, tamano, tamano, mundo.sobreAcento, l - corte / 2 - 2 + corre, b * .54f, -e.crece * e.giro, 1f, escala)
            }
            nombre(e, llavero.altoEtiqueta, escala)
            if (e.apagon.valor > 0) drawRect(Color.Black, size = Size(l, b), alpha = (.42f * e.apagon.valor).coerceIn(0f, 1f))
        }
    }

    /** El mundo del mazo siempre se ve derecho, aunque la etiqueta se incline. */
    private fun DrawScope.ventana(e: Etiqueta, mundo: Mundo, fondo: Fondo) {
        val capa = ventanas[e.indice]
        // En reposo se repinta por turnos: a su tamaño no se nota y ahorra casi todo su costo
        if (pintados[e.indice] !== mundo || e.plano == 2 || vuelta % ventanas.size == e.indice) {
            pintados[e.indice] = mundo
            capa.record(size = IntSize(Fondo.ANCHO.toInt(), Fondo.ALTO.toInt())) {
                with(mundos) { pintaVentana(mundo, fondo.tiempo + e.indice * 9) }
            }
        }
        withTransform({
            translate(e.largo / 2, e.alto / 2)
            rotate(-e.giro * GRADOS, Offset.Zero)
            translate(-Fondo.ANCHO / 2, -532 + mezcla(-165f, -30f, e.crece))
        }) { drawLayer(capa) }
    }

    private fun DrawScope.nombre(e: Etiqueta, alto: Float, escala: Float) {
        val alfa = 1 - e.tapa
        if (alfa <= 0) return
        val texto = e.newsletter.nombre
        // Cuánto mide de ancho por cada unidad de tamaño
        val ancho = anchos.getOrPut(texto) { letras.measure(texto, estilo(100f, Color.White), density = Density(1f, 1f)).size.width / 100f }
        val chico = min(alto * .84f, (LARGO - 76 - alto * .5f) / ancho)
        val grande = min(170f, 296 / ancho)
        val tamano = mezcla(chico, grande, e.crece)
        // Los nombres grandes se preparan al iniciar, uno por cuadro
        if (vuelta == e.indice + 2) letreros[e.indice].grande.escribe(texto, grande, Colores.Texto, escala)
        val enMesa = e.crece < .1f
        letrero(
            if (enMesa) letreros[e.indice].chico else letreros[e.indice].grande,
            texto, if (enMesa) chico * 1.17f else grande, tamano, Colores.Texto,
            mezcla(44 + ancho * chico / 2, e.largo / 2, e.crece), e.alto / 2, e.giroNombre,
            alfa * if (e.porVer > 0) 1f else .5f, escala,
        )
    }

    /**
     * Las palabras se dibujan una vez como imagen, al tamaño [nitido], y después solo se mueven: Android vuelve a
     * preparar cada letra cuando gira o cambia de tamaño.
     */
    private fun DrawScope.letrero(
        letrero: Letrero, texto: String, nitido: Float, tamano: Float, color: Color, x: Float, y: Float, giro: Float, alfa: Float, escala: Float,
    ) {
        val imagen = letrero.escribe(texto, nitido, color, escala)
        val mide = tamano / nitido / escala
        withTransform({
            translate(x, y)
            rotate(giro * GRADOS, Offset.Zero)
            scale(mide, mide, Offset.Zero)
        }) { drawImage(imagen, Offset(-imagen.width / 2f, -imagen.height / 2f), alfa) }
    }

    private fun estilo(tamano: Float, color: Color) = titular(tamano.sp).copy(color = color, letterSpacing = (-.02).em)

    private fun imagenDe(texto: String, tamano: Float, color: Color, escala: Float): ImageBitmap {
        val medido = letras.measure(texto, estilo(tamano, color), softWrap = false, maxLines = 1, density = Density(escala, 1f))
        // La cursiva se sale un poco de su ancho
        val aire = ceil(tamano * escala * .1f)
        val lado = Size(medido.size.width + aire * 2, medido.size.height + aire * 2)
        val imagen = ImageBitmap(lado.width.toInt(), lado.height.toInt())
        CanvasDrawScope().draw(Density(escala, 1f), LayoutDirection.Ltr, Canvas(imagen), lado) { drawText(medido, topLeft = Offset(aire, aire)) }
        imagen.prepareToDraw()
        return imagen
    }

    /** La imagen de la palabra; solo la vuelve a dibujar si algo cambió. */
    private fun Letrero.escribe(texto: String, nitido: Float, color: Color, escala: Float): ImageBitmap {
        imagen?.let { if (this.texto == texto && this.nitido == nitido && this.escala == escala) return it }
        this.texto = texto
        this.nitido = nitido
        this.escala = escala
        return imagenDe(texto, nitido, color, escala).also { imagen = it }
    }

    // --- Formas ---

    private fun cuadrilatero(x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float) {
        forma.rewind()
        forma.moveTo(x0, y0)
        forma.lineTo(x1, y1)
        forma.lineTo(x2, y2)
        forma.lineTo(x3, y3)
        forma.close()
    }

    private fun contorno(e: Etiqueta) =
        cuadrilatero(0f, e.alto * .05f, e.largo * .006f, e.alto * .97f, e.largo * .975f, e.alto, e.largo, 0f)

    /** De la forma de la etiqueta a la de la tarjeta, y de ahí a solo su imagen, que descubre la noticia. */
    private fun recorte(e: Etiqueta, medidas: Medidas) {
        val l = e.largo
        val b = e.alto
        val c = e.crece
        val k = e.tapa
        val imagen = medidas.altoImagen
        cuadrilatero(
            mezcla(0f, l - imagen, k), mezcla(b * .05f * (1 - c), 0f, k),
            mezcla(l * mezcla(.006f, .022f, c), l - imagen * .82f, k), b * mezcla(.97f, 1f, c),
            l * mezcla(.975f, 1f, c), b,
            l * mezcla(1f, .976f, c), 0f,
        )
    }

    // --- Listón ---

    /** Sale por la ranura de la etiqueta y rodea el globo, en un color plano. Su sombra siempre cae hacia abajo. */
    private fun DrawScope.liston(e: Etiqueta, llavero: Llavero, fondo: Fondo) {
        val alfa = e.alfa * if (e.crece > 0) 1 - tramo(e.crece, .93f, 1f) else 1f
        if (alfa <= .01f) return
        val f = e.foco.valor.coerceIn(0f, 1.2f)
        val apaga = .42f * e.apagon.valor.coerceIn(0f, 1f)
        val mundo = e.colores
        val color = lerp(mundo.acento, Color.Black, apaga)
        val medio = min(e.alto, llavero.altoEtiqueta * 1.25f) / 2
        // El borde del globo se enciende donde está cada etiqueta
        val globo = fondo.globo
        val abarca = medio * (.42f + .4f * f) / globo.radio * GRADOS
        drawArc(
            mundo.acento, (globo.giro + e.lugar) * GRADOS - abarca, abarca * 2, false,
            Offset(globo.x - globo.radio, globo.y - globo.radio), Size(globo.radio * 2, globo.radio * 2),
            alfa, filos[(f * 16).toInt().coerceIn(0, 16)],
        )
        withTransform({
            translate(e.x, e.y)
            rotate(e.giro * GRADOS, Offset.Zero)
            scale(e.escala, e.escala, Offset.Zero)
        }) {
            val y = medio * .36f
            cuadrilatero(-3f, -y - 6, 11f, -y - 6, 8f, y + 6, -6f, y + 6)
            drawPath(forma, lerp(Colores.Texto, Color.Black, apaga), alfa)
            cuadrilatero(0f, -y - 3, 8f, -y - 3, 5f, y + 3, -3f, y + 3)
            drawPath(forma, Color.Black, alfa)
            cinta(y, -e.alza / e.escala, sin(e.lugar * 40 + fondo.cinta * .02f) * 2)
            val baja = 5 + 2 * f
            translate(sin(e.giro) * baja, cos(e.giro) * baja) {
                drawPath(forma, lerp(sombraDelListon(mundo), Color.Black, apaga), alfa)
            }
            drawPath(forma, color, alfa)
        }
    }

    /** [borde]: dónde queda el borde del globo, visto desde la etiqueta. */
    private fun cinta(y: Float, borde: Float, ondea: Float) {
        val fin = borde - 62
        forma.rewind()
        forma.moveTo(3f, -y)
        forma.lineTo(0f, y)
        forma.lineTo(borde - 4, y + 1)
        forma.lineTo(fin, y + 3 + ondea)
        forma.lineTo(fin + 13, ondea + 1)
        forma.lineTo(fin, -y + 1 + ondea)
        forma.lineTo(borde - 4, -y - 1)
        forma.close()
    }

    private fun sombraDelListon(mundo: Mundo) = when {
        mundo === MundoTerminado -> SOMBRA_TERMINADO
        mundo.atmosfera == Atmosfera.Agua -> SOMBRA_AI
        mundo.atmosfera == Atmosfera.Noche -> SOMBRA_DEV
        mundo.atmosfera == Atmosfera.Malla -> SOMBRA_INFOSEC
        else -> SOMBRA_NEUTRA
    }

    /** Una palabra ya dibujada y con qué se dibujó. */
    private class Letrero {
        var imagen: ImageBitmap? = null
        var texto = ""
        var nitido = 0f
        var escala = 0f
    }

    /** Lo que lleva escrito una etiqueta: su nombre en la mesa y al abrirse, y cuántas faltan. */
    private class Letreros {
        val chico = Letrero()
        val grande = Letrero()
        val cuenta = Letrero()
    }

    private companion object {
        val SOMBRA_AI = Color(0xFF101C96)
        val SOMBRA_DEV = Color(0xFF8F7208)
        val SOMBRA_INFOSEC = Color(0xFF7C0415)
        val SOMBRA_NEUTRA = Colores.Gris
        val SOMBRA_TERMINADO = Color(0xFF33353E)
    }
}
