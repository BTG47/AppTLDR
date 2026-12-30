package com.btg47.tldr.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.btg47.tldr.inicio.colorDePalabra
import com.btg47.tldr.inicio.dosTintas
import com.btg47.tldr.inicio.hondo
import com.btg47.tldr.inicio.miniatura
import com.btg47.tldr.inicio.palabra
import com.btg47.tldr.revision.Noticia
import com.btg47.tldr.ui.Colores
import com.btg47.tldr.ui.LISTO
import com.btg47.tldr.ui.Mundo
import com.btg47.tldr.ui.MundoEnEspera
import com.btg47.tldr.ui.MundoMesa
import com.btg47.tldr.ui.TRAZO_DE_LUNA
import com.btg47.tldr.ui.aire
import com.btg47.tldr.ui.cuerpo
import com.btg47.tldr.ui.mundo
import com.btg47.tldr.ui.poligono
import com.btg47.tldr.ui.titular
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** El diseño aprobado mide esto, en dp. Un widget más chico lo reduce entero; en uno más grande se separan sus orillas. */
private const val ANCHO = 372f
private const val ALTO = 186f

private const val MARGEN = 18f
private const val TITULO_ARRIBA = 49f
private const val FOTO = 142f

/** Lo que ocupan abajo el número y su aire. */
private const val PIE = 50f
private val CorteDeFoto = floatArrayOf(.24f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
private val CorteDeBoton = floatArrayOf(.05f, 0f, 1f, 0f, .95f, 1f, 0f, 1f)

/** Dibuja el widget como imagen, porque Android no deja usar en él letras propias ni formas inclinadas. Fuera del hilo principal. */
class PintaWidget(private val contexto: Context) {
    private val pixeles = contexto.resources.displayMetrics.density

    /** Los textos crecen con la letra del teléfono hasta donde caben. */
    private val densidad = Density(1f, contexto.resources.configuration.fontScale.coerceIn(1f, 1.2f))
    private val letras = TextMeasurer(createFontFamilyResolver(contexto), LocaleList("es"), densidad, LayoutDirection.Ltr)

    fun imagen(contenido: Contenido, tamano: DpSize): Bitmap {
        val ancho = tamano.width.value.coerceAtLeast(1f)
        val alto = tamano.height.value.coerceAtLeast(1f)
        val escala = min(1f, min(ancho / ANCHO, alto / ALTO))
        val imagen = ImageBitmap(ceil(ancho * pixeles).toInt(), ceil(alto * pixeles).toInt())
        val lienzo = Canvas(imagen)
        lienzo.scale(escala * pixeles, escala * pixeles)
        CanvasDrawScope().draw(densidad, LayoutDirection.Ltr, lienzo, Size(ancho / escala, alto / escala)) { pinta(contenido) }
        return imagen.asAndroidBitmap()
    }

    private fun DrawScope.pinta(contenido: Contenido) {
        drawRect(Colores.Fondo)
        when (contenido) {
            is Contenido.Nueva -> {
                val noticia = contenido.noticia
                val mundo = noticia.newsletter.mundo
                horizonte(mundo, 68f)
                foto(noticia)
                cinta(mundo, mundo.nombre)
                titulo(noticia.titulo, hasta = FOTO + 18)
                cuantas(contenido.porVer, "por ver")
            }
            is Contenido.Esperando -> {
                val noticia = contenido.espera.noticia
                val mundo = noticia.newsletter.mundo
                horizonte(mundo, 68f)
                cinta(mundo, MundoEnEspera.nombre)
                titulo(noticia.titulo, hasta = 114f)
                cuantas(contenido.cuantas, "en espera")
                dias(contenido.espera.dias)
            }
            Contenido.Terminado -> {
                horizonte(MundoMesa, 46f)
                cinta(MundoMesa, LISTO)
                escribe("Terminaste\npor hoy", titular(fija(46f), .88f), 20f, 52f)
                translate(size.width - 76, 62f) {
                    drawPath(Luna, Colores.Texto, style = Stroke(2.2f * 50 / 24, cap = StrokeCap.Square))
                }
            }
            Contenido.Desconectado -> {
                horizonte(MundoMesa, 46f)
                cinta(MundoMesa, MundoMesa.nombre)
                escribe("Outlook se desconectó", titular(27.sp, 1.02f), MARGEN, TITULO_ARRIBA)
                boton("Volver a conectar")
            }
        }
    }

    /** [sube]: a qué distancia del borde de abajo queda lo más alto del arco. */
    private fun DrawScope.horizonte(mundo: Mundo, sube: Float) {
        val arriba = size.height - sube
        val centro = Offset(size.width * .59f, arriba + 1100)
        drawCircle(mundo.luz, 1106f, centro, alpha = .14f)
        drawCircle(mundo.luz, 1101.6f, centro)
        drawCircle(Brush.verticalGradient(listOf(mundo.horizonteArriba, mundo.horizonteAbajo), arriba, arriba + 90), 1100f, centro)
    }

    /** La imagen a dos tintas o, sin ella, el nombre de la sección recortado. */
    private fun DrawScope.foto(noticia: Noticia) {
        val marco = Rect(size.width - FOTO, 0f, size.width, size.height)
        val corte = Path().apply { poligono(marco, CorteDeFoto) }
        val imagen = noticia.imagen?.let { miniatura(contexto, it) }
        clipPath(corte) {
            if (imagen == null) {
                drawRect(noticia.hondo, marco.topLeft, marco.size)
                escribe(noticia.palabra, titular(fija(92f), .8f).copy(color = noticia.colorDePalabra, letterSpacing = (-.03).em), marco.left + 22, size.height / 2 - 26)
            } else {
                val escala = max(marco.width / imagen.width, marco.height / imagen.height)
                val lado = Size(marco.width / escala, marco.height / escala)
                drawImage(
                    imagen,
                    IntOffset(((imagen.width - lado.width) / 2).toInt(), ((imagen.height - lado.height) / 2).toInt()),
                    IntSize(lado.width.toInt(), lado.height.toInt()),
                    IntOffset(marco.left.toInt(), 0),
                    IntSize(ceil(marco.width).toInt() + 1, ceil(marco.height).toInt()),
                    colorFilter = dosTintas(noticia.newsletter.mundo.tinte),
                )
            }
        }
    }

    private fun DrawScope.cinta(mundo: Mundo, dice: String) {
        // De lado a lado, aunque se incline
        val largo = size.width + 28
        val medio = size.width / 2
        rotate(1.8f, Offset(medio, 24.5f)) { drawRect(mundo.horizonteArriba, Offset(-14f, 15f), Size(largo, 19f)) }
        rotate(-2.4f, Offset(medio, 24.5f)) {
            drawRect(mundo.cinta, Offset(-14f, 12f), Size(largo, 25f))
            val estilo = titular(fija(17f)).copy(color = mundo.sobreAcento)
            val uno = "$dice  ///  "
            val veces = (largo / letras.measure(uno, estilo).size.width).toInt() + 2
            val texto = letras.measure(uno.repeat(veces), estilo, softWrap = false, maxLines = 1)
            drawText(texto, topLeft = Offset(-26f, 24.5f - texto.size.height / 2f))
        }
    }

    /** En tres líneas, o en más si el widget es más alto. [hasta]: lo que se deja libre a la derecha. */
    private fun DrawScope.titulo(titulo: String, hasta: Float) {
        val estilo = titular(23.sp).copy(lineBreak = LineBreak.Heading)
        val linea = 23 * densidad.fontScale
        val lineas = ((size.height - PIE - TITULO_ARRIBA) / linea).toInt().coerceAtLeast(3)
        escribe(titulo, estilo, MARGEN, TITULO_ARRIBA, size.width - MARGEN - hasta, lineas)
    }

    private fun DrawScope.cuantas(numero: Int, que: String) {
        val base = size.height - 14
        val ancho = escribeEnBase("$numero", titular(fija(38f)), MARGEN, base)
        escribeEnBase(que, cuerpo(13.5.sp), MARGEN + ancho + 6, base)
    }

    private fun DrawScope.dias(dias: Int) {
        val palabra = letras.measure(if (dias == 1) "día" else "días", cuerpo(13.5.sp))
        val numero = letras.measure("$dias", titular(fija(104f)))
        val medio = size.width - 22 - max(palabra.size.width, numero.size.width) / 2f
        drawText(palabra, topLeft = Offset(medio - palabra.size.width / 2f, size.height - 17 - palabra.firstBaseline))
        drawText(numero, topLeft = Offset(medio - numero.size.width / 2f, size.height - 35 - numero.firstBaseline))
    }

    private fun DrawScope.boton(dice: String) {
        val texto = letras.measure(dice, titular(fija(19f)).copy(color = Colores.Tinta))
        val lado = Size(texto.size.width + 48f, 38f)
        withTransform({ translate(MARGEN, size.height - 14 - lado.height) }) {
            drawPath(Path().apply { poligono(Rect(Offset.Zero, lado), CorteDeBoton) }, Colores.Texto)
            drawText(texto, topLeft = Offset(24f, (lado.height - texto.size.height) / 2))
        }
    }

    private fun DrawScope.escribe(texto: String, estilo: TextStyle, x: Float, y: Float, ancho: Float? = null, lineas: Int = Int.MAX_VALUE) {
        val limites = if (ancho == null) Constraints() else Constraints(maxWidth = ancho.roundToInt().coerceAtLeast(1))
        val sobra = if (ancho == null) TextOverflow.Clip else TextOverflow.Ellipsis
        val medido = letras.measure(texto, estilo, sobra, softWrap = ancho != null, maxLines = lineas, constraints = limites)
        drawText(medido, topLeft = Offset(x, y - estilo.aire(densidad) / 2))
    }

    /** Devuelve su ancho. */
    private fun DrawScope.escribeEnBase(texto: String, estilo: TextStyle, x: Float, base: Float): Int {
        val medido = letras.measure(texto, estilo)
        drawText(medido, topLeft = Offset(x, base - medido.firstBaseline))
        return medido.size.width
    }

    /** Para palabras que son dibujo: no crecen con la letra del teléfono. */
    private fun fija(tamano: Float) = (tamano / densidad.fontScale).sp

    private companion object {
        val Luna: Path = addPathNodes(TRAZO_DE_LUNA).toPath().apply {
            transform(Matrix().apply { scale(50f / 24, 50f / 24) })
        }
    }
}

/** Lo que el lector de pantalla dice del widget. */
val Contenido.descripcion get() = when (this) {
    is Contenido.Nueva -> "${noticia.titulo}, ${noticia.newsletter.nombre}. $porVer por ver"
    is Contenido.Esperando -> "${espera.noticia.titulo}, ${espera.noticia.newsletter.nombre}. Caduca en ${espera.dias} ${if (espera.dias == 1) "día" else "días"}. $cuantas en espera"
    Contenido.Terminado -> "Terminaste por hoy"
    Contenido.Desconectado -> "Outlook se desconectó. Volver a conectar"
}
