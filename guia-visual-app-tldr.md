# Guía visual: app de noticias TLDR

Dec 23, 2026 · @Brunote

La app toma el lenguaje visual de Persona 3 Reload, Persona 4 y Persona 5 Royal y lo traduce a reglas medibles para Jetpack Compose. Es inspiración: no se usan logos, personajes, íconos ni fuentes de Atlus. Las imágenes de referencia están en `InspiraciónPersona/`, una carpeta local que no se sube a git. Los colores de AI e InfoSec se midieron en esas capturas; los de Dev son provisionales hasta tener referencias de Persona 4.

## Principios

1. **Un color dueño por pantalla:** cada newsletter tiene su color y toda la interfaz cambia a él. En el mazo manda el newsletter de la tarjeta que está al frente: al pasar a una de otro newsletter, toda la pantalla cambia de color. Negro y blanco son la base; el color es el acento.
2. **Nada está derecho:** paneles girados, cortes en diagonal y barras inclinadas. Los textos largos sí van derechos para leerse bien.
3. **Sombras duras:** sombra desplazada, sin difuminar, en negro o en un segundo color de acento.
4. **Contornos gruesos:** paneles negros con borde blanco y paneles blancos con borde negro.
5. **Movimiento con rebote:** todo entra rápido y se pasa un poco antes de asentarse.

## Colores por newsletter

| Newsletter | Inspiración | Acento | Acento secundario | Fondo |
| --- | --- | --- | --- | --- |
| TLDR AI | Persona 3 Reload | Azul #1626FB | Cian #39C1F7 | Azul noche #020966 |
| TLDR Dev | Persona 4 | Amarillo #FFD400 | Naranja #FF9A1F | Negro azulado #10131C |
| TLDR InfoSec | Persona 5 Royal | Rojo #E80626 | Cian #17E4E7 | Negro #0A0A0A |
| Neutro | Ninguna | Blanco #FFFFFF | Gris #8A8A8A | Negro #0A0A0A |

Neutros comunes: negro #0A0A0A, blanco #FFFFFF, gris panel #3C3C3C, gris texto apagado #8A8A8A.

**Neutro** se usa en Config, en los newsletters nuevos y en Guardado con el chip “Todo”. En Guardado con otro chip, manda el color de ese newsletter; cada fila lleva siempre el color del suyo.

**Eliminar** es rojo #E80626 y **Guardar** es verde (provisional: #00C853) en toda la app, siempre con ícono y texto. En InfoSec, donde el rojo ya es el color de la pantalla, Eliminar va en negro con borde blanco y letras rojas.

## Formas

- **Panel inclinado:** rectángulo girado entre -3° y -8°, con esquinas cortadas en diagonal (clip con polígono, no esquinas redondas).
- **Barra de selección:** franja más ancha que el texto, inclinada unos -6°, que sobresale por los lados. Es la forma de marcar lo elegido en listas, chips y menús.
- **Sombra dura:** copia de la forma desplazada 6 dp a la derecha y 6 dp abajo, sin blur. En negro sobre fondos claros y en acento secundario sobre la barra de selección.
- **Borde:** 3 dp, blanco sobre negro o negro sobre blanco.
- **Pila de paneles:** varios paneles uno sobre otro, cada uno girado un poco distinto, como las ranuras de guardado de P5.

## Tipografía

- **Títulos de pantalla:** siguen la personalidad del newsletter. AI, Dev y neutro usan itálica gruesa y limpia. InfoSec usa recorte de revista: cada letra con tamaño, giro (entre -8° y 8°) y fondo invertido distinto, como “SAVE” o “SELECT THE DIFFICULTY”. Hacerlo como un componente propio que arma el título letra por letra.
- **Títulos de noticia:** condensada y gruesa, por ejemplo Anton o Bebas Neue (libres en Google Fonts).
- **Cuerpo:** sans legible y algo condensada, por ejemplo Barlow o Barlow Condensed, en blanco sobre negro.
- **Números grandes:** contadores en itálica gruesa y enorme, por ejemplo Barlow Condensed Black Italic (Anton y Bebas Neue no tienen itálica), como el dinero o los puntos en los menús.

## Movimiento

- **Entrada de panel:** desde un lado en 180 a 220 ms, con resorte (dampingRatio cerca de 0.6, rigidez media-alta) para que se pase un poco y regrese.
- **Cambio de selección:** la barra salta a la nueva fila con el mismo resorte; la fila anterior vuelve a blanco sin animación larga.
- **Pila:** al abrir una lista, cada panel entra con 30 a 50 ms de diferencia, en abanico.
- **Diálogo:** el fondo se oscurece a 30% y el diálogo entra girado desde abajo a la derecha, como el “¿Guardar?” y el “Yes/No” de P5.
- **Cambio de newsletter:** un corte diagonal de color cruza la pantalla y deja el nuevo color de fondo. Pasa al llegar a una tarjeta de otro newsletter en el mazo y al elegir un chip.
- **Barra viva:** la barra de selección se deforma de forma muy sutil y continua, como en el diálogo de guardado de P5. Solo en el elemento activo.
- **Vibración:** un toque corto al pasar el punto en que un gesto se confirma. Sin sonidos.
- **Animaciones desactivadas en Android:** todo cambia sin movimiento.

## Pantallas de la app

| Pantalla | Referencia | Cómo se ve |
| --- | --- | --- |
| Mazo de noticias | Panel de confidente P5 y Social Link P3R | Tarjeta como panel inclinado: imagen recortada en diagonal arriba, título condensado, resumen en panel negro con borde blanco. Detrás asoman los bordes de las siguientes, giradas y con el color de su newsletter, como una baraja. Al deslizar, se ladea más y deja ver el color de Guardar o Eliminar. Si el resumen no cabe, una señal clara de “Leer más”. |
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

- **Persona 5 (InfoSec):** recortes de revista, contornos dentados, rojo y negro, mucho ruido gráfico. Es el más agresivo.
- **Persona 3 Reload (AI):** más limpio. Bandas diagonales de azul sobre azul, tipografía itálica sin recortes, filas rectas con un solo corte diagonal, números grandes y delgados. Es el más elegante.
- **Persona 4 (Dev):** sin referencias todavía en la carpeta. Mientras tanto, usa la estructura de P3R con amarillo y negro.

Cada newsletter toma la personalidad de su juego, no solo su color: InfoSec más ruidoso, AI más limpio.

## Cómo se prototipa

1. Prototipos en HTML con las medidas del Galaxy S24+ y datos de prueba, revisados con capturas. Se descartan al terminar.
2. Primero la tarjeta del mazo en AI, Dev e InfoSec, con tres propuestas distintas para elegir.
3. Con la ganadora: lista, En espera, Guardado, Config y widget.
4. Solo con las capturas aprobadas se pasa a Compose, empezando por los tokens (colores, formas, sombras, tipografía y curvas de movimiento). El movimiento y los gestos finales se ajustan en el teléfono.
5. Las referencias en video (guardado y selección de dificultad de P5) muestran el ritmo de las transiciones; se pueden sacar fotogramas con ffmpeg.
