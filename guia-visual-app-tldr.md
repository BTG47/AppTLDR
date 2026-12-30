# Guía visual: app de noticias TLDR

Dec 23, 2026 · @Brunote

La app toma el lenguaje visual de Persona 3 Reload y Persona 5 Royal y lo traduce a reglas medibles para Jetpack Compose. Es inspiración: no se usan logos, personajes, íconos ni fuentes de Atlus. Las imágenes de referencia están en `InspiraciónPersona/`, una carpeta local que no se sube a git.

**Estado:** todas las pantallas están aprobadas (2026-12-24, rondas I a M). La mesa se rediseñó como llavero y se aprobó el 2026-12-26. `prototipos/` es la referencia de movimiento; lo ajustado en el teléfono con la app en Kotlin está anotado aquí y manda sobre el prototipo.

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
- **Config:** cinta y filos en blanco #FFFFFF y botones en #F1F1F4, sobre negro y sin horizonte.

## Fondo

Todas las pantallas comparten un **horizonte**: un arco de radio 1200 dp que ocupa la parte baja, con un borde de luz de 1.6 dp y otro arco más tenue detrás. Encima va la atmósfera:

| | Atmósfera |
| --- | --- |
| AI | El borde ondula como agua; suben burbujas y hexágonos |
| Dev | Estrellas que flotan hacia arriba y giran, al 60 % de la velocidad del prototipo, con órbitas finas detrás. Las brillantes van por donde no hay texto |
| InfoSec | Malla metálica que ondea; un sonar circular la recorre e ilumina los eslabones |
| Neutro | Arcos concéntricos |
| Mesa | Espacio por capas: estrellas, polvo y una luna gigante que se eclipsa y se llena con el océano del mazo enfocado. Caen cartas en blanco y negro como estrellas fugaces; al chocar con el globo sueltan un destello, una onda y chispas, y sacuden las etiquetas. Una de cada tres pasa por delante. Medidas en “Mesa” |
| Guardado | Un listón por noticia guardada cuelga del horizonte, en el acento de su newsletter, hasta 12. Los lugares libres van en contorno |

**El entorno se puede tocar:** en la mesa, tocar el borde del globo hace caer una carta ahí; en Guardado, el dedo mece los listones; en Config, gira el engranaje.

La animación se detiene cuando la app no está visible y con las animaciones de Android desactivadas.

## Formas

- **Cinta:** franja de 34 dp en el acento, inclinada unos 3°, que cruza arriba de lado a lado con el nombre del mazo repetido (“AI /// AI ///”). Detrás, otra más oscura cruza en sentido contrario. En la mesa dice “TLDR” y al terminar todo, “Listo”.
- **Tarjeta:** rectángulo con los bordes superior e inferior ligeramente inclinados, un filo del acento abajo a la derecha y sombra suave. Mide 540 dp de alto en el S24+ con gestos y 516 dp con los tres botones de navegación. La siguiente asoma detrás, girada unos 2.6°.
- **Etiqueta:** la forma de un mazo en la mesa. Ver “Mesa”.
- **Acceso a En espera en la mesa:** placa blanca con cuántas hay y cuántas caducan en 1 día, con filo en el acento de la más urgente.
- **Botón principal:** paralelogramo en el acento. Solo uno por pantalla.
- **Cuñas:** Guardar es blanca con filo del acento y entra por la izquierda; Eliminar es negra con filo blanco y entra por la derecha. Siempre con ícono y texto.
- **Deshacer:** ícono y palabra a 18 sp, al centro de la línea del contador, con una línea de 3 dp en el texto de acento que se agota en 5 s. En la mesa, y en la Lista sin Nuevas, se corre 46 dp a la izquierda para no tocar la placa de En espera.
- **Íconos:** trazo de 2.2, esquinas rectas, pequeños.

## Mesa

El globo es la argolla de un llavero y los mazos son sus etiquetas. Posiciones sobre una pantalla de 384 × 832 dp.

- **Globo:** el mismo del horizonte, asomado por la izquierda. Radio de 560 dp y su borde llega a x = 42 dp, a la altura y = 402 dp.
- **Etiqueta:** horizontal, de 268 dp de largo, inclinada según su lugar en el globo. Lleva el nombre en grande, su atmósfera en vivo y el número por ver sobre un corte diagonal en el acento. Detrás, una hoja gris.

| Newsletters | Alto | Separación entre centros |
| --- | --- | --- |
| 1 a 3 | 116 dp | 146 dp |
| 4 | 98 dp | 116 dp |
| 5 o más | 80 dp | 92 dp |

- **Unión:** un listón plano en el acento sale por una ranura de la etiqueta y rodea el globo. Debajo, una sombra de 5 dp, 7 al enfocar, en un tono más oscuro: #101C96, #8F7208, #7C0415 y #8C8E9A en neutro. El borde del globo se enciende ahí.
- **Mazo terminado:** etiqueta, listón y océano en gris, y “Listo” en lugar del número.
- **Enfocar:** al presionar, o al pasar el ratón, la etiqueta crece 17 % con rebote (rigidez 520, amortiguación 25). Saca una sombra dura en el acento, a 11 y 14 dp, y un eco a media tinta. Las demás se oscurecen y se hacen a un lado.
- **Elegir:** un toque abre. Con el dedo presionado se puede pasar a otra etiqueta; se abre al soltar, y soltar fuera cancela. Con más de cinco, mover el dedo antes de 180 ms gira el globo. Pasar de una etiqueta a otra sin soltar da una vibración corta.
- **Abrir:** el globo rueda 90° hasta el horizonte (radio de 560 a 1200 dp) y se lleva las demás etiquetas. La elegida sube con él, crece hasta 344 × 540 dp y se abre para mostrar la noticia. Su mundo espera 0.34 s, para que se vea rodar el globo con la luna llena, y se abre en círculo desde la base.
- **Interrumpir:** Inicio regresa a medio camino. Tocar la etiqueta que va de regreso la vuelve a abrir; si se toca otra, se abre en cuanto la primera llega a su lugar.
- **Luna:** gigante, detrás de las etiquetas, con centro en (280, 398) y radio de 222 dp. En reposo es una imagen fija: gris oscuro, con cráteres y trama de puntos que crecen hacia la luz, arriba a la derecha.
- **Eclipse:** al enfocar, un disco negro la cubre desde la derecha, su orilla se enciende en el acento y alrededor queda un halo de cuatro hileras de puntos. Al soltar, regresa.
- **Océano:** sube dentro de la luna hasta el 81 % de su altura, con dos capas de olas y una cresta de 1.8 dp. Al pasar a otra etiqueta, un océano cubre al anterior. Al abrir el mazo sigue lleno, y así lleva a su mundo.

| | Agua, arriba y abajo | Ola de atrás | Cresta | Adorno |
| --- | --- | --- | --- | --- |
| AI | #0B1C7A, #050A34 | #0A1458 | #59C8FF | 26 burbujas que suben, #2A4BE0 |
| Dev | #0C3A44, #03141A | #08272F | #CFF5C4 | 30 estrellas que suben y giran, #B08F14 |
| InfoSec | #5A0412, #1A0207 | #33030C | #FF4A5E | Malla de 25 dp que ondea, #B30A24, con un destello circular que la recorre |
| Neutro | #2A2C34, #0B0C0F | #1B1D24 | #D5D6DD | Ondas, #6A6D7B |

- **Estrellas:** 170, muy tenues y casi quietas, en tres profundidades. Hay un destello de 1.1 s cada dos segundos, más o menos.
- **Cartas que caen:** tardan de 2 a 2.9 s.

### Que sea ligera

La luna no puede costar fluidez: 120 cuadros por segundo en el S24+, es decir, menos de 8.3 ms por cuadro. Se mide con `herramientas/telefono.sh mide` en reposo, enfocando cada etiqueta, pasando de una a otra y abriendo un mazo.

- **En reposo casi no se dibuja nada nuevo.** La luna es una sola imagen y las estrellas quietas, una llamada de puntos por profundidad; cada cuadro solo las mueve y pinta los destellos.
- **El océano, el eclipse y el halo solo existen con una etiqueta enfocada** o al abrir un mazo. Cuando se vacía, dejan de calcularse.
- **Un recorte y un solo océano.** Todo se dibuja dentro de un único recorte circular; lo que sube se encoge al llegar a la superficie, en lugar de recortarse con la ola. Solo durante el cambio entre etiquetas hay dos.
- **Agrupar.** La malla va en dos llamadas de líneas (apagada y encendida), y el halo es una imagen que se tiñe. La burbuja y la estrella son formas hechas una vez que se mueven y escalan.
- **Las etiquetas van en un solo lienzo**, sin recomponer ni medir: su nombre y su número son imágenes, y su mundo se repinta por turnos.
- **Sin crear objetos por cuadro:** trazados, pinceles y degradados se reutilizan, como en `PintaFondo.kt`.
- **La primera apertura se ensaya al iniciar:** se arma una tarjeta sin que se vea y se dibujan los nombres grandes, para que ese costo no caiga a media transición.
- **Con la luna tapada se apaga:** dentro de un mazo o en otra pantalla no se calcula.
- **Si aun así no alcanza**, se recorta en este orden, sin cambiar el diseño: malla de 25 a 32 dp, halo de cuatro a dos hileras, y olas calculadas cada 12 dp en lugar de 6.

## Tipografía

- **Titulares, nombres y números:** Barlow Condensed Black Italic en todos los newsletters. Título de noticia de 33 sp, o 28 sp si pasa de 58 caracteres.
- **Cuerpo:** Barlow, 15.5 sp con interlineado de 1.5. Entre el resumen y los botones quedan al menos 8 dp.
- **Letra grande de Android:** título y resumen crecen sin límite y la imagen de la tarjeta cede altura; botones y rótulos crecen hasta 1.2 veces. Las palabras que son dibujo (cinta, mazos, relevo, cuñas, sección sin imagen) no crecen.

## Movimiento

- **Tarjeta:** sigue al dedo 1 a 1 y se puede atrapar a medio camino. Cuenta la inercia: se decide al proyectar más de 110 dp. Si no, regresa con resorte (rigidez 330, amortiguación 26).
- **Al decidir:** la tarjeta sale con su velocidad, la siguiente ya es utilizable y una onda circular nace del lado por donde salió (0.6 s). La cinta acelera y los adornos se mecen en la misma dirección. Al guardar, el ícono de Guardado salta: sube 7 dp y crece 25 %, con rebote (0.42 s).
- **Abrir un mazo:** el globo rueda hasta su lugar de siempre y lleva la etiqueta, que se vuelve la tarjeta (0.82 s). Ver “Mesa”.
- **Deshacer:** la tarjeta regresa por el lado por donde salió; si todavía va saliendo, desde donde esté. Desde otro mazo, su mundo se abre en círculo desde ese lado; desde la mesa, se abre su etiqueta.
- **Relevo al acabar un mazo:** el mundo siguiente se abre en círculo, su nombre cruza en grande con lo que falta por ver y las cartas se reparten desde abajo. Dura 1.35 s y un toque lo salta.
- **Regresar a la mesa:** lo mismo al revés, y se puede cambiar de idea a medio camino. El círculo sale del botón Inicio.
- **Vibración:** un toque corto al pasar el punto de confirmación y al cambiar de etiqueta con el dedo presionado. Sin sonidos.
- **Animaciones desactivadas en Android:** todo cambia sin movimiento.

## Lista y Guardado

- **Cinta:** dice “Lista” o “Guardado”. El color y el fondo cambian al del newsletter filtrado.
- **Filtros:** palabras sueltas bajo la cinta; una sola barra del acento viaja con resorte entre ellas y su eco se deforma despacio. Al elegir un newsletter aparecen sus secciones debajo.
- **Fila:** 86 dp, sin caja. Miniatura a dos tintas pegada a la orilla y cortada en diagonal; newsletter en su color, sección y tiempo; título de 19.5 sp en dos líneas. Sin imagen, la miniatura es el nombre de la sección recortado.
- **Curva:** las filas se corren hasta unos 16 dp siguiendo el horizonte y se desvanecen al llegar a él.
- **Fila tocada:** franja blanca con texto negro y eco del acento.
- **Deslizar:** las cuñas del mazo en pequeño. En Guardado solo hacia la izquierda; a la derecha, la fila y la tarjeta apenas ceden (15 %).
- **Abrir:** la fila se vuelve tarjeta y el mundo de su newsletter se abre en círculo desde el toque. Se cierra con “Cerrar” o deslizando hacia abajo; expandida, desde el principio del texto.
- **Listones de Guardado:** de 17 dp de ancho, a cada 21.5 dp desde x = 132; miden de 34 a 52 dp y los lugares libres, 22. Se mecen al pasar el dedo a los lados sobre el horizonte; hacia arriba y abajo se recorre la lista.
- **Tarjeta de una Guardada:** sin Guardar; “Abrir artículo” ocupa su lugar.
- **Guardado sin filas:** “Nada guardado” a 72 sp, cómo guardar y el ícono de Guardar.
- **Lista sin filas:** título a 72 sp y explicación. Con un newsletter acabado, “Terminaste AI”, cuántas quedan en los otros y la luna; sin ninguna Nueva, lo que dice la mesa, y la placa de En espera si hay.

## En espera

- **Pila:** cartas inclinadas, unas sobre otras, con los días que les quedan en grande. La que caduca antes va arriba y al frente.
- **Urgencia:** con 1 día, carta más grande y rellena con el acento de su newsletter, número de 118 sp; con 2, gris con el número en el texto de acento; con 3, gris oscuro.
- **Fondo:** el horizonte es la carátula de un reloj. Una manecilla lo recorre y enciende las marcas a su paso.
- **Uso:** igual que las filas de la Lista. Se decide al proyectar más de 90 dp. La tarjeta abierta dice “Caduca en N días” en lugar del tiempo de lectura. Al decidirla, la siguiente sube desde abajo como al abrir una fila.

## Config

- **Fondo:** un engranaje de 48 dientes, oscuro y con filo blanco, en el lugar del horizonte. Mueve a otro de 8 dientes, blanco sólido. Giran despacio y se aceleran al cambiar un ajuste.
- **Newsletters:** nombres a 46 sp en escalera, con flecha para subir y un interruptor inclinado en su acento.
- **Hora del aviso:** al tocarla, los ajustes salen y la hora queda a 142 sp. Se gira el engranaje con el dedo: un diente son 15 minutos, hacia la derecha es más tarde y siempre descansa en un diente, con una vibración corta. Los botones − y + hacen lo mismo.
- **Con más de tres newsletters:** nombres a 34 sp. Los ajustes se recorren y se desvanecen al llegar al engranaje.
- **Newsletter apagado:** su nombre queda al 35 % y su interruptor, gris.
- **Correo con error:** franja blanca con Reintentar en negro, que dice “Leyendo…” mientras tanto.

## Casos especiales

- **Patrocinio:** etiqueta blanca inclinada con texto negro, antes de la sección, en tarjetas y filas. Sin imagen, su bloque va en gris (#2A2C34 con #5E616E) y no en el acento.
- **Outlook desconectado:** la cinta de la mesa, la Lista, En espera y “Terminaste por hoy” crece a 46 dp y dice “Outlook se desconectó /// Volver a conectar”. Al tocarla reconecta. Config ofrece lo mismo; dentro de un mazo la cinta no cambia.
- **La cinta de la mesa avisa:** con la misma forma de 46 dp, blanca y con texto negro de 28 sp, dice “Conectar Outlook” la primera vez, “Conectando con Outlook…”, “Actualizando…” al jalar, “Sin internet /// Jala para reintentar”, “No se pudo revisar tu correo /// Jala para reintentar”, “No se pudo leer un correo de TLDR /// Sigue en tu bandeja”, “Puede faltar una noticia de TLDR /// Revisa tu bandeja”, “No se pudo conectar Outlook /// Toca para reintentar” o “Sin internet para conectar Outlook /// Toca para reintentar”. Se toca solo cuando pide conectar. Al abrir la app se actualiza sin avisar.
- **Jalar para actualizar:** hacia abajo desde cualquier lugar de la mesa que no sea una etiqueta ni la cinta cuando pide conectar, y desde la Lista si no hay Nuevas. La cinta y el encabezado bajan con el dedo, hasta 46 dp y con resistencia (35 %). Vibra al pasar 110 dp y actualiza al soltar; si no, regresa con resorte.
- **Mesa sin newsletters:** el encabezado dice “Buscando noticias…”, “Hoy no han llegado noticias” o, si algo falta o falló, “Aún no hay noticias”. Debajo, a 15.5 sp, qué hacer. El título se encoge si no cabe.
- **Mesa con todo apagado:** “Todo está apagado” y “Enciende un newsletter en Config para ver sus noticias.”
- **Mesa sin nada por ver:** con noticias En espera, el encabezado dice “No hay noticias por ver”; si hoy no llegó nada, lo mismo que la mesa sin newsletters.
- **Más de tres newsletters:** en la mesa caben cinco etiquetas; desde la sexta se gira el globo y la siguiente asoma. Los newsletters nuevos usan el tema neutro.
- **Noticia sin imagen:** la primera parte del nombre de su sección, a 132 sp en el acento, recortada por el borde y con deriva lenta. Si la imagen llega con la tarjeta ya a la vista, aparece sobre la palabra en 0.34 s.
- **Terminaste por hoy:** título a 76 sp, cuándo llegan las siguientes y una luna. El ícono de Config sigue donde está en la mesa. El horizonte sube 120 dp. Se queda en el mundo del último mazo; si se acabó la pila o la app se abre así, en la carátula de En espera.

## Primera vez

- **Cuatro cartas** con los gestos del mazo, cada una en un mundo: Outlook (AI), avisos (Dev), batería (InfoSec) y orden (neutro). La cinta dice “Paso 1 de 4” y la imagen es una palabra enorme.
- **Derecha acepta, izquierda es “Ahora no”.** Cada carta tiene botones equivalentes. Outlook no avanza hasta conectar; ya conectada, la carta enseña a deslizar. Avisos y batería igual: el botón pide el permiso, la tarjeta espera y al tenerlo dice “Listo, desliza”; tocarlo solo la asoma a la derecha. “Seguir →” es el botón equivalente al gesto.
- **Si no se pudo conectar:** el texto de la tarjeta dice por qué y el botón vuelve a intentarlo.
- **Texto:** título de 42 sp, 38 en Orden, y cuerpo de 17 sp.
- **Orden:** los newsletters a 42 sp, numerados, con flecha para subir.

## Widget

- **Tamaño 4x2**, dibujado como imagen y sin animación: negro, con la cinta arriba y el horizonte abajo.
- **Otros tamaños:** nunca más chico que 250 × 140 dp. Por debajo de 372 × 186 dp, lo que mide el diseño, se reduce entero; si es más grande, cinta y horizonte siguen en las orillas y el título usa más líneas.
- **Letra grande de Android:** el título y los rótulos crecen hasta 1.2 veces.
- **Con Nuevas:** cinta del newsletter, título en tres líneas, imagen a dos tintas cortada en diagonal y cuántas faltan en grande. Sin imagen, el nombre de la sección a 92 dp, recortado.
- **Solo En espera:** la que caduca antes, con sus días en grande y el color de su newsletter.
- **Nada por revisar:** “Terminaste por hoy” y la luna. **Sesión caducada:** “Outlook se desconectó” y “Volver a conectar”.

## Cómo se construye

El proceso de diseño está en `docs/agents/diseno.md`. En Compose se empieza por los tokens (colores, formas, tipografía y curvas de movimiento). El movimiento final se ajusta en el teléfono.
