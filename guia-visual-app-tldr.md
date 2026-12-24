# Guía visual: app de noticias TLDR

Dec 23, 2026 · @Brunote

La app toma el lenguaje visual de Persona 3 Reload, Persona 4 y Persona 5 Royal y lo traduce a reglas medibles para Jetpack Compose. Es inspiración: no se usan logos, personajes, íconos ni fuentes de Atlus. Las imágenes de referencia están en `InspiraciónPersona/`, una carpeta local que no se sube a git. Los colores de AI e InfoSec se midieron en esas capturas; los de Dev son provisionales hasta tener referencias de Persona 4.

## Principios

1. **La noticia manda.** Un solo gesto gráfico domina cada pantalla y lo demás descansa. De Persona se toman los colores, los cortes diagonales y la tipografía, no el ruido.
2. **Siempre oscuro.** El fondo es casi negro y de tonos opacos. No hay tema claro ni superficies blancas grandes.
3. **El color es del newsletter y se usa poco:** en el nombre activo, el borde de la tarjeta que asoma, la imagen y el botón principal.
4. **Los textos largos van derechos.** Solo se inclinan formas, títulos cortos y barras.
5. **Movimiento con rebote al tocar, lento en el fondo.**

**Estado: base sin aprobar.** Esta guía y `prototipos/index.html` son el punto de partida; la identidad gráfica se define en el issue #19 y puede cambiar cualquier valor de aquí.

## Colores

| Token | AI (P3R) | Dev (P4) | InfoSec (P5R) | Uso |
| --- | --- | --- | --- | --- |
| Acento | #1626FB | #FFD400 | #E80626 | Nombre activo, tarjeta que asoma, botón principal |
| Sobre acento | #FFFFFF | #0A0A0A | #FFFFFF | Texto e íconos sobre el acento |
| Texto de acento | #6FCBF7 | #FFD400 | #FF7083 | “Leer más” |
| Tinte de imagen | #5A7BFF | #E3BE12 | #EE3A50 | Imagen a dos tintas |
| Fondo mate | #090B14 | #0C0B08 | #0D0909 | Fondo |
| Banda 1 y 2 | #0E1226, #121938 | #16140C, #211D0D | #1A0D0F, #280E13 | Decoración del fondo |
| Puntos | #26357A | #51460F | #651622 | Decoración del fondo |
| Tarjeta | #191C2A | #1F1D17 | #211819 | Superficie de la tarjeta |

- **Fondo AMOLED:** alternativa con #000000 en lugar del fondo mate.
- **Textos:** principal #F4F4F6, resumen #E3E3E8, secundario #B4B5BF.
- **Neutro** (Config, newsletters nuevos y Guardado con “Todo”): la misma estructura en grises, con blanco solo en acentos pequeños. Falta definirlo en prototipo.
- **Guardar** #00B84C y **Eliminar** #E80626 aparecen únicamente mientras se desliza, siempre con ícono y texto. En InfoSec, Eliminar va en negro con un filo blanco y letras #FF4A5E.
- Los colores de Dev son provisionales hasta tener referencias de Persona 4.

## Fondo

- Dos bandas diagonales grandes y una zona de puntos en la parte baja, en tonos apenas más claros que el fondo.
- Las bandas suben y bajan muy lento (19 y 26 s) y los puntos se desplazan de forma continua. No deben notarse mientras se lee.
- La animación se detiene cuando la app no está visible y con las animaciones de Android desactivadas.

## Formas

- **Tarjeta:** rectángulo con los bordes superior e inferior ligeramente inclinados, sin contorno ni esquinas redondas.
- **Tarjeta siguiente:** asoma detrás, girada unos 2°, en el acento de su newsletter. Hace de sombra dura.
- **Barra de selección:** franja inclinada en el acento, detrás del nombre activo.
- **Botón principal:** paralelogramo en el acento. Solo uno por pantalla.

## Tipografía

- **Títulos de noticia:** Barlow Condensed Black Italic en AI, Dev y neutro; Anton en InfoSec.
- **Recorte de revista:** solo en InfoSec y solo en palabras cortas, como el nombre del newsletter.
- **Cuerpo:** Barlow, 15.5 sp con interlineado de 1.5.
- **Números:** Barlow Condensed Black Italic, sin tamaños gigantes en el mazo.

## Movimiento

- **Tarjeta:** sigue al dedo y se ladea; si no pasa el punto de confirmación, regresa con rebote. Al salir, la siguiente entra con un rebote corto (unos 260 ms).
- **Deslizar:** el color de la decisión entra por el lado contrario al movimiento con su ícono y texto.
- **Cambio de selección:** la barra salta con resorte (dampingRatio cerca de 0.6, rigidez media-alta).
- **Listas:** cada fila entra con 30 a 50 ms de diferencia.
- **Cambio de newsletter:** un corte diagonal cruza la pantalla y deja los tonos nuevos.
- **Barra viva:** la barra de selección se deforma de forma muy sutil y continua. Solo en el elemento activo.
- **Vibración:** un toque corto al pasar el punto de confirmación. Sin sonidos.
- **Animaciones desactivadas en Android:** todo cambia sin movimiento.

## Pantallas de la app

Solo el mazo está prototipado. Las demás filas son la intención original y deben adaptarse a los principios de arriba: oscuras, con un solo gesto gráfico y sin contornos en cada elemento.

| Pantalla | Referencia | Cómo se ve |
| --- | --- | --- |
| Mazo de noticias | Panel de confidente P5 y Social Link P3R | Tarjeta oscura con imagen a dos tintas y corte diagonal, sección y tiempo en gris, título y resumen. Al pie, en una sola fila: ícono de Eliminar, “Abrir artículo” e ícono de Guardar, con leyenda y flecha del gesto. Bajo la tarjeta, el contador y “Después”. Sin imagen, franjas diagonales en el acento. |
| Lista de noticias | Buzón “Today’s New Message” P3R | Filas grises con miniatura cortada en diagonal a la izquierda, fuente arriba y título abajo; la elegida en blanco con borde del color del newsletter. Un “!” marca las Nuevas. |
| En espera | Ranuras de guardado P5 | Pila de paneles grises inclinados con número y título corto y los días que le quedan; la que tocas se pone en el color del newsletter y se agranda. |
| Guardado | Tiendas de P5 y lista de items P3R | Filas con ícono de sección, título y tiempo de lectura; la elegida lleva la barra de selección con sombra en acento secundario. |
| Pestañas Inicio y Guardado | Pestañas de tutoriales P5 | Bloques negros con borde blanco, la activa en el color del newsletter y cortada en diagonal. |
| Chips de filtro | Selector de dificultad P5 | Palabras sueltas (en recorte solo en InfoSec), la activa en barra de color con sombra cian. |
| Deshacer | Aviso “!” con OK de P5 y “UP!” de P3R | Banda inclinada abajo con borde del color, un “!” grande a la izquierda y Deshacer como botón. |
| Config | Menú System de P5 y P3R | Opciones en letras grandes que se acomodan en diagonal, la activa resaltada; interruptores como barras inclinadas. |
| Contador del día | Calendario P3R y dinero P5 | Número enorme en itálica con el día, como el “8” del calendario. |
| Widget | Panel de dinero P5 | Panel negro inclinado con borde, la noticia siguiente y el contador en número grande e itálico. Glance no permite girar ni cortar paneles, así que se dibuja como imagen. |
| Terminaste por hoy | “UP!” de P3R | Mensaje grande con un ícono al final. |

## Diferencias entre los tres estilos

- **InfoSec (Persona 5):** Anton y recorte en palabras cortas. Es el más agresivo.
- **AI (Persona 3 Reload):** itálica limpia, sin recortes. Es el más elegante.
- **Dev (Persona 4):** la estructura de AI en amarillo, sin referencias todavía.

## Cómo se prototipa

1. Prototipos en HTML con las medidas del Galaxy S24+ y datos de prueba, revisados con capturas. Se descartan al terminar.
2. La tarjeta del mazo ya pasó por tres rondas. Las primeras se descartaron por cargadas y por el fondo de color sólido.
3. Siguen lista, En espera, Guardado, Config y widget, con el mismo lenguaje.
4. Solo con las capturas aprobadas se pasa a Compose, empezando por los tokens (colores, formas, sombras, tipografía y curvas de movimiento). El movimiento y los gestos finales se ajustan en el teléfono.
5. Las referencias en video (guardado y selección de dificultad de P5) muestran el ritmo de las transiciones; se pueden sacar fotogramas con ffmpeg.
