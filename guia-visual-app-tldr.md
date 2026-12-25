# Guía visual: app de noticias TLDR

Dec 23, 2026 · @Brunote

La app toma el lenguaje visual de Persona 3 Reload y Persona 5 Royal y lo traduce a reglas medibles para Jetpack Compose. Es inspiración: no se usan logos, personajes, íconos ni fuentes de Atlus. Las imágenes de referencia están en `InspiraciónPersona/`, una carpeta local que no se sube a git.

**Estado:** todas las pantallas están aprobadas (2026-12-24, rondas I a M). `prototipos/` es la referencia de movimiento; lo ajustado en el teléfono con la app en Kotlin está anotado aquí y manda sobre el prototipo.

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
- **Neutro:** la mesa, Lista y Guardado sin filtro, y los newsletters nuevos. Su cinta es #E9E9ED.
- **Config:** blanco #FFFFFF sobre negro, sin horizonte.

## Fondo

Todas las pantallas comparten un **horizonte**: un arco de radio 1200 dp que ocupa la parte baja, con un borde de luz de 1.6 dp y otro arco más tenue detrás. Encima va la atmósfera:

| | Atmósfera |
| --- | --- |
| AI | El borde ondula como agua; suben burbujas y hexágonos |
| Dev | Estrellas que flotan hacia arriba y giran, al 60 % de la velocidad del prototipo, con órbitas finas detrás. Las brillantes van por donde no hay texto |
| InfoSec | Malla metálica que ondea; un sonar circular la recorre e ilumina los eslabones |
| Neutro | Arcos concéntricos |
| Mesa | Lluvia de cartas en blanco y negro que caen como estrellas fugaces. Al chocar con el horizonte sueltan un destello, una onda y chispas. Una de cada tres pasa por delante de los mazos |
| Guardado | Un listón por noticia guardada cuelga del horizonte, en el acento de su newsletter, hasta 12. Los lugares libres van en contorno |

**El entorno se puede tocar:** en la mesa, tocar el horizonte hace caer una carta ahí; en Guardado, el dedo mece los listones; en Config, gira el engranaje.

La animación se detiene cuando la app no está visible y con las animaciones de Android desactivadas.

## Formas

- **Cinta:** franja de 34 dp en el acento, inclinada unos 3°, que cruza arriba de lado a lado con el nombre del mazo repetido (“AI /// AI ///”). Detrás, otra más oscura cruza en sentido contrario. En la mesa dice “TLDR” y al terminar todo, “Listo”.
- **Tarjeta:** rectángulo con los bordes superior e inferior ligeramente inclinados, un filo del acento abajo a la derecha y sombra suave. Mide 540 dp de alto en el S24+ con gestos y 516 dp con los tres botones de navegación. La siguiente asoma detrás, girada unos 2.6°.
- **Mazo en la mesa:** carta horizontal sobre dos hojas ladeadas, con el nombre en grande, el número por ver y su atmósfera en vivo.
- **Acceso a En espera en la mesa:** placa blanca con cuántas hay y cuántas caducan en 1 día, con filo en el acento de la más urgente.
- **Botón principal:** paralelogramo en el acento. Solo uno por pantalla.
- **Cuñas:** Guardar es blanca con filo del acento y entra por la izquierda; Eliminar es negra con filo blanco y entra por la derecha. Siempre con ícono y texto.
- **Íconos:** trazo de 2.2, esquinas rectas, pequeños.

## Tipografía

- **Titulares, nombres y números:** Barlow Condensed Black Italic en todos los newsletters. Título de noticia de 33 sp, o 28 sp si pasa de 58 caracteres.
- **Cuerpo:** Barlow, 15.5 sp con interlineado de 1.5. Entre el resumen y los botones quedan al menos 8 dp.
- **Letra grande de Android:** título y resumen crecen sin límite y la imagen de la tarjeta cede altura; botones y rótulos crecen hasta 1.2 veces. Las palabras que son dibujo (cinta, mazos, relevo, cuñas, sección sin imagen) no crecen.

## Movimiento

- **Tarjeta:** sigue al dedo 1 a 1 y se puede atrapar a medio camino. Cuenta la inercia: se decide al proyectar más de 110 dp. Si no, regresa con resorte (rigidez 330, amortiguación 26).
- **Al decidir:** la tarjeta sale con su velocidad, la siguiente ya es utilizable y una onda circular nace del lado por donde salió (0.6 s). La cinta acelera y los adornos se mecen en la misma dirección.
- **Abrir un mazo:** su mundo se abre en círculo desde el toque (0.55 s), los otros dos mazos salen por los lados y el contenido entra escalonado cada 40 ms.
- **Relevo al acabar un mazo:** el mundo siguiente se abre en círculo, su nombre cruza en grande con lo que falta por ver y las cartas se reparten desde abajo. Dura 1.35 s y un toque lo salta.
- **Regresar a la mesa:** las cartas caen y el círculo sale del botón Inicio.
- **Vibración:** un toque corto al pasar el punto de confirmación. Sin sonidos.
- **Animaciones desactivadas en Android:** todo cambia sin movimiento.

## Lista y Guardado

- **Cinta:** dice “Lista” o “Guardado”. El color y el fondo cambian al del newsletter filtrado.
- **Filtros:** palabras sueltas bajo la cinta; una sola barra del acento viaja con resorte entre ellas y su eco se deforma despacio. Al elegir un newsletter aparecen sus secciones debajo.
- **Fila:** 86 dp, sin caja. Miniatura a dos tintas pegada a la orilla y cortada en diagonal; newsletter en su color, sección y tiempo; título de 19.5 sp en dos líneas. Sin imagen, la miniatura es el nombre de la sección recortado.
- **Curva:** las filas se corren hasta unos 16 dp siguiendo el horizonte y se desvanecen al llegar a él.
- **Fila tocada:** franja blanca con texto negro y eco del acento.
- **Deslizar:** las cuñas del mazo en pequeño. En Guardado solo hacia la izquierda.
- **Abrir:** la fila se vuelve tarjeta y el mundo de su newsletter se abre en círculo desde el toque. Se cierra con “Cerrar” o deslizando hacia abajo.

## En espera

- **Pila:** cartas inclinadas, unas sobre otras, con los días que les quedan en grande. La que caduca antes va arriba y al frente.
- **Urgencia:** con 1 día, carta más grande y rellena con el acento de su newsletter, número de 118 sp; con 2 o 3, gris con el número en el texto de acento; con más, gris oscuro.
- **Fondo:** el horizonte es la carátula de un reloj. Una manecilla lo recorre y enciende las marcas a su paso.
- **Uso:** igual que las filas de la Lista. La tarjeta abierta dice “Caduca en N días” en lugar del tiempo de lectura.

## Config

- **Fondo:** un engranaje de 48 dientes, oscuro y con filo blanco, en el lugar del horizonte. Mueve a otro de 8 dientes, blanco sólido. Giran despacio y se aceleran al cambiar un ajuste.
- **Newsletters:** nombres a 46 sp en escalera, con flecha para subir y un interruptor inclinado en su acento.
- **Hora del aviso:** al tocarla, los ajustes salen y la hora queda a 142 sp. Se gira el engranaje con el dedo: un diente son 15 minutos, hacia la derecha es más tarde y siempre descansa en un diente, con una vibración corta. Los botones − y + hacen lo mismo.
- **Correo con error:** franja blanca con Reintentar en negro.

## Casos especiales

- **Patrocinio:** etiqueta blanca inclinada con texto negro, antes de la sección, en tarjetas y filas. Sin imagen, su bloque va en gris (#2A2C34 con #5E616E) y no en el acento.
- **Outlook desconectado:** la cinta de la mesa, En espera y “Terminaste por hoy” crece a 46 dp y dice “Outlook se desconectó /// Volver a conectar”. Al tocarla reconecta. Config ofrece lo mismo; dentro de un mazo la cinta no cambia.
- **Más de tres newsletters:** con cuatro, los mazos de la mesa bajan de 132 a 98 dp; desde el quinto miden 88 dp, la mesa se desplaza y el siguiente asoma. Los newsletters nuevos usan el tema neutro.
- **Noticia sin imagen:** la primera parte del nombre de su sección, a 132 sp en el acento, recortada por el borde y con deriva lenta.
- **Terminaste por hoy:** título a 76 sp, cuándo llegan las siguientes y una luna. El horizonte sube.

## Primera vez

- **Cuatro cartas** con los gestos del mazo, cada una en un mundo: Outlook (AI), avisos (Dev), batería (InfoSec) y orden (neutro). La cinta dice “Paso 1 de 4” y la imagen es una palabra enorme.
- **Derecha acepta, izquierda es “Ahora no”.** Cada carta tiene botones equivalentes. Outlook no avanza hasta conectar; ya conectada, la carta enseña a deslizar.
- **Orden:** los newsletters a 42 sp, numerados, con flecha para subir.

## Widget

- **Tamaño 4x2**, dibujado como imagen y sin animación: negro, con la cinta arriba y el horizonte abajo.
- **Con Nuevas:** cinta del newsletter, título en tres líneas, imagen a dos tintas cortada en diagonal y cuántas faltan en grande.
- **Solo En espera:** la que caduca antes, con sus días en grande y el color de su newsletter.
- **Nada por revisar:** “Terminaste por hoy” y la luna. **Sesión caducada:** “Outlook se desconectó” y “Volver a conectar”.

## Cómo se construye

El proceso de diseño está en `docs/agents/diseno.md`. En Compose se empieza por los tokens (colores, formas, tipografía y curvas de movimiento). El movimiento final se ajusta en el teléfono.
