# Guía visual: app de noticias TLDR

Dec 23, 2026 · @Brunote

La app toma el lenguaje visual de Persona 3 Reload y Persona 5 Royal y lo traduce a reglas medibles para Jetpack Compose. Es inspiración: no se usan logos, personajes, íconos ni fuentes de Atlus. Las imágenes de referencia están en `InspiraciónPersona/`, una carpeta local que no se sube a git.

**Estado:** la mesa, el mazo, el relevo y “Terminaste por hoy” están aprobados (2026-12-24, ronda I). `prototipos/index.html` es la referencia de movimiento. Las demás pantallas siguen pendientes.

## Principios

1. **Persona 3 al leer, Persona 5 al actuar.** En reposo, la pantalla es limpia y con aire. La expresividad aparece al deslizar, decidir o cambiar de mazo.
2. **Una sola base.** Todos los newsletters comparten tarjeta, tipografía, botones, espacios y movimiento. Solo cambian el color, la atmósfera del fondo y los adornos.
3. **Siempre oscuro.** Negro puro arriba, color hondo abajo. No hay tema claro.
4. **Siempre algo en movimiento, muy poco.** El fondo, la cinta y los bordes se mueven despacio; el texto de lectura nunca.
5. **Las transiciones son círculos** que se abren desde donde se tocó, rápidos e interrumpibles.
6. **Los textos largos van derechos.** Solo se inclinan formas, títulos cortos y cintas.

## Colores

| Token | AI | Dev | InfoSec | Neutro | Uso |
| --- | --- | --- | --- | --- | --- |
| Acento | #1F35FF | #FFD21F | #E80626 | #F1F1F4 | Botón principal, cinta, borde de la tarjeta |
| Sobre acento | #FFFFFF | #0A0A0A | #FFFFFF | #0A0A0A | Texto e íconos sobre el acento |
| Texto de acento | #6FCBF7 | #FFD21F | #FF7083 | #F1F1F4 | “Leer más”, línea de Deshacer |
| Tinte de imagen | #4C6BFF | #E0B81A | #E8354B | #A9ABB5 | Imagen a dos tintas |
| Hondo | #0A1268 | #0B3A44 | #4A0410 | #2A2C34 | Fondo de la tarjeta sin imagen |
| Horizonte, arriba y abajo | #1322A6, #060A38 | #0E4652, #03141A | #6E0314, #1A0207 | #363842, #0B0C0F | Degradado del horizonte |
| Luz | #59C8FF | #CFF5C4 | #FF4A5E | #F1F1F4 | Borde del horizonte, ondas y círculos |

- **Comunes:** fondo #000000, tarjeta #15161C, texto #F4F4F6, resumen #DEDFE5, secundario #B4B5BF.
- **Neutro:** la mesa, Config y los newsletters nuevos. Su cinta es #E9E9ED.

## Fondo

Todas las pantallas comparten un **horizonte**: un arco de radio 1200 dp que ocupa la parte baja, con un borde de luz de 1.6 dp y otro arco más tenue detrás. Encima va la atmósfera:

| | Atmósfera |
| --- | --- |
| AI | El borde ondula como agua; suben burbujas y hexágonos |
| Dev | Estrellas que flotan hacia arriba y giran, con órbitas finas detrás. Las brillantes van por donde no hay texto |
| InfoSec | Malla metálica que ondea; un sonar circular la recorre e ilumina los eslabones |
| Neutro | Arcos concéntricos |

La animación se detiene cuando la app no está visible y con las animaciones de Android desactivadas.

## Formas

- **Cinta:** franja de 34 dp en el acento, inclinada unos 3°, que cruza arriba de lado a lado con el nombre del mazo repetido (“AI /// AI ///”). Detrás, otra más oscura cruza en sentido contrario. En la mesa dice “TLDR” y al terminar todo, “Listo”.
- **Tarjeta:** rectángulo con los bordes superior e inferior ligeramente inclinados, un filo del acento abajo a la derecha y sombra suave. La siguiente asoma detrás, girada unos 2.6°.
- **Mazo en la mesa:** carta horizontal sobre dos hojas ladeadas, con el nombre en grande, el número por ver y su atmósfera en vivo.
- **Botón principal:** paralelogramo en el acento. Solo uno por pantalla.
- **Cuñas:** Guardar es blanca con filo del acento y entra por la izquierda; Eliminar es negra con filo blanco y entra por la derecha. Siempre con ícono y texto.
- **Íconos:** trazo de 2.2, esquinas rectas, pequeños.

## Tipografía

- **Titulares, nombres y números:** Barlow Condensed Black Italic en todos los newsletters. Título de noticia de 33 sp, o 28 sp si pasa de 58 caracteres.
- **Cuerpo:** Barlow, 15.5 sp con interlineado de 1.5.

## Movimiento

- **Tarjeta:** sigue al dedo 1 a 1 y se puede atrapar a medio camino. Cuenta la inercia: se decide al proyectar más de 110 dp. Si no, regresa con resorte (rigidez 330, amortiguación 26).
- **Al decidir:** la tarjeta sale con su velocidad, la siguiente ya es utilizable y una onda circular nace del lado por donde salió (0.6 s). La cinta acelera y los adornos se mecen en la misma dirección.
- **Abrir un mazo:** su mundo se abre en círculo desde el toque (0.55 s), los otros dos mazos salen por los lados y el contenido entra escalonado cada 40 ms.
- **Relevo al acabar un mazo:** el mundo siguiente se abre en círculo, su nombre cruza en grande con lo que falta por ver y las cartas se reparten desde abajo. Dura 1.35 s y un toque lo salta.
- **Regresar a la mesa:** las cartas caen y el círculo sale del botón Inicio.
- **Vibración:** un toque corto al pasar el punto de confirmación. Sin sonidos.
- **Animaciones desactivadas en Android:** todo cambia sin movimiento.

## Casos especiales

- **Noticia sin imagen:** la primera parte del nombre de su sección, a 132 sp en el acento, recortada por el borde y con deriva lenta.
- **Terminaste por hoy:** título a 76 sp, cuándo llegan las siguientes y una luna. El horizonte sube.

## Pantallas de la app

Las aprobadas están descritas arriba. Estas filas son la intención original y deben adaptarse a ese lenguaje antes de aprobarse.

| Pantalla | Referencia | Cómo se ve |
| --- | --- | --- |
| Lista de noticias | Buzón “Today’s New Message” P3R | Filas grises con miniatura cortada en diagonal a la izquierda, fuente arriba y título abajo; la elegida en blanco con borde del color del newsletter. Un “!” marca las Nuevas. |
| En espera | Ranuras de guardado P5 | Pila de paneles grises inclinados con número y título corto y los días que le quedan; la que tocas se pone en el color del newsletter y se agranda. |
| Guardado | Tiendas de P5 y lista de items P3R | Filas con ícono de sección, título y tiempo de lectura; la elegida lleva la barra de selección con sombra en acento secundario. |
| Pestañas Inicio y Guardado | Pestañas de tutoriales P5 | Bloques negros con borde blanco, la activa en el color del newsletter y cortada en diagonal. |
| Filtros de Lista y Guardado | Selector de dificultad P5 | Palabras sueltas, la activa sobre una barra del acento. |
| Config | Menú System de P5 y P3R | Opciones en letras grandes que se acomodan en diagonal, la activa resaltada; interruptores como barras inclinadas. |
| Contador del día | Calendario P3R y dinero P5 | Número enorme en itálica con el día, como el “8” del calendario. |
| Widget | Panel de dinero P5 | Panel negro inclinado con borde, la noticia siguiente y el contador en número grande e itálico. Glance no permite girar ni cortar paneles, así que se dibuja como imagen. |

## Cómo se prototipa

El proceso está en `docs/agents/diseno.md`. Siguen lista, En espera, Guardado, Config y widget. Con las capturas aprobadas se pasa a Compose, empezando por los tokens. El movimiento final se ajusta en el teléfono.
