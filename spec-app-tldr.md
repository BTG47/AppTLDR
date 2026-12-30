# Spec v1: app de noticias TLDR

Dec 23, 2026 · @Brunote

El vocabulario está en `GLOSSARY.md` y la identidad visual en `guia-visual-app-tldr.md`.

## Objetivo

App personal de Android que lee los newsletters de TLDR que llegan a mi Hotmail, convierte cada noticia en una tarjeta dentro de la app y deja la bandeja limpia sin que yo tenga que abrir ni borrar los correos.

## Alcance

**Entra en v1:** lectura del correo, extracción de noticias, mazo de tarjetas con gestos, vista de lista, En espera, Guardado, widget, filtros, notificación diaria y Config.

**Fuera de v1:** guardar el artículo completo para leer sin internet, newsletters que no sean de TLDR, iPhone o web, búsqueda de imágenes en la web, buscador en Guardado, traducción de noticias, unir noticias repetidas y sonidos.

**Idea para después:** un calendario para revisar las En espera.

## Plataforma

- Mi teléfono es un Samsung Galaxy S24+. Versión mínima: Android 13.
- Se instala directo, sin Play Store. Identificador: `com.btg47.tldr`. Nombre visible: “TLDR”, con ícono propio (una carta inclinada blanca y negra).
- Interfaz en español. Las noticias se quedan en inglés.

## Fuente de datos

- Cuenta personal de Outlook.com (Hotmail). Outlook.com ya no acepta IMAP con contraseña de aplicación, así que se usa Microsoft Graph con OAuth.
- Registro de la app en Microsoft Entra solo para cuentas personales, inicio de sesión con MSAL para Android, permiso delegado `Mail.ReadWrite` más `offline_access`. Sin secreto de cliente. Registrar la app requiere tener un directorio (tenant).
- Correos a leer: los de la bandeja de entrada con remitente `dan@tldrnewsletter.com`. El **nombre del remitente** da el newsletter: “TLDR AI”, “TLDR Dev” o “TLDR InfoSec”. No se usa la línea de edición para esto, porque ahí InfoSec aparece como “TLDR Information Security”.
- Cualquier otro nombre de TLDR se acepta como newsletter nuevo: encendido, con el tema neutro y visible en Config para apagarlo.
- Llegan una vez al día cada uno, aproximadamente entre 6:30 y 9:00 AM hora de Ciudad de México.
- Volumen real del 2026-12-23: 47 noticias (AI 16, Dev 16, InfoSec 15) y 6 patrocinios (2, 3 y 1).

## Sincronización

- WorkManager: cada 30 minutos de 6:00 a 10:00 AM, cada 3 horas el resto del día. Si no se pudo leer la bandeja, se reintenta a los 30 minutos.
- Siempre al abrir la app y al jalar hacia abajo para actualizar.
- Cada correo procesado se registra por su `internetMessageId` para no extraerlo dos veces.
- **Primera sincronización:** solo se procesan las ediciones de ese día en adelante. Las anteriores no se leen ni se borran.
- **Newsletter apagado:** sus correos no se leen ni se mueven. Al encenderlo llegan los de los últimos 3 días; los anteriores se quedan en la bandeja, porque sus noticias ya habrían caducado.
- **Batería:** Samsung puede dormir la app, así que se pide quitarle la restricción de batería. Aun así, Android decide el momento exacto de cada sincronización.

## Extracción de noticias

- Leer el cuerpo HTML del correo y sacar cada noticia: título, etiqueta (por ejemplo “5 minute read”), resumen y link.
- Se buscan los títulos de noticia y se ignora lo que no se conoce, porque TLDR cambia seguido lo que hay alrededor. Que falten la sección, el emoji o el pie no afecta a las noticias.
- Sección: el apartado con emoji bajo el que aparece la noticia.
- Patrocinios: las noticias marcadas como “(Sponsor)” se extraen siempre y se guardan con esa marca.
- Imagen: abrir la URL final y tomar su imagen de vista previa (`og:image`, luego `twitter:image`). Si no hay, la tarjeta usa el respaldo visual de su newsletter y sección. Se descargan con cualquier conexión, reducidas al tamaño de pantalla, y se borran junto con su noticia.
- El parser se prueba con correos reales. Los originales viven en `correos-reales/`, que git ignora; al repo solo van copias sin datos personales ni links de rastreo.

### Links

- Los links llegan como `https://tracking.tldrnewsletter.com/CL0/<URL codificada>/…`. La URL de destino viene dentro del propio link, así que se decodifica sin abrirlo.
- A veces el destino es otro acortador, como `links.tldrnewsletter.com`. En ese caso sí hay que seguir el redirect.
- Se quitan los parámetros `utm_*`. Los demás se conservan, porque algunos dan acceso al artículo.
- Si el redirect falla, se guarda el link que haya y se reintenta después.

### Estructura de un correo TLDR

Confirmada con un correo real de cada newsletter del 2026-12-22 y del 2026-12-23.

1. Encabezado: texto de vista previa oculto, links Sign Up, Advertise y View Online, logo TLDR, “Together With” y el logo del patrocinador del día. Se ignora.
2. Línea de edición: “TLDR AI 2026-12-23”. Da la fecha de la edición; si no se entiende, se usa la de llegada del correo.
3. Patrocinio principal: una noticia con “(Sponsor)” antes de cualquier sección. Su resumen puede tener varios párrafos, listas y links internos. Va sin sección.
4. Secciones: un emoji grande y un título debajo. Cambian entre newsletters, así que se leen del correo, no se fijan en el código.
   - AI: 🚀 Headlines & Launches, 🧠 Deep Dives & Analysis, 🧑‍💻 Engineering & Research, 🎁 Miscellaneous, ⚡ Quick Links.
   - Dev: 🧑‍💻 Articles & Tutorials, 🧠 Opinions & Advice, 🚀 Launches & Tools, 🎁 Miscellaneous, ⚡ Quick Links.
   - InfoSec: 🔓 Attacks & Vulnerabilities, 🧠 Strategies & Tactics, 🧑‍💻 Launches & Tools, 🎁 Miscellaneous, ⚡ Quick Links.
5. Noticia: un título en negrita que es el link al artículo, terminado en una etiqueta entre paréntesis, seguido de uno o más párrafos de resumen. Los links dentro del resumen no son la noticia.
6. Etiquetas vistas: “(N minute read)”, “(N hour read)”, “(GitHub Repo)”, “(Website)”, “(TLDR Survey)” y “(Sponsor)”. Una etiqueta desconocida se acepta y se muestra tal cual.
7. Pie: desde “Love TLDR? Tell your friends” en adelante. Se ignora.

Una sección puede traer patrocinios mezclados con noticias normales.

A veces hay una encuesta a los lectores (`id="reader-survey"`, vista en AI el 2026-12-28, tras la línea de edición). El bloque “Love TLDR?” puede faltar, como en AI el 2026-12-29. Nada de eso es una noticia y se ignora.

## Correos: borrado y errores

- Cuando todas las noticias de un correo se extrajeron bien, el correo se mueve a Elementos eliminados (`move` a `deleteditems` en Graph). No se borra de forma permanente. Primero se guardan las noticias; si no se puede mover, se intenta en la siguiente sincronización.
- Si regreso a la bandeja un correo ya movido, se queda ahí.
- **Es error:** no encontrar ninguna noticia. El correo se queda en la bandeja y se reintenta en cada sincronización durante 3 días, contando el del primer intento; después se deja de intentar y de avisar en la cinta.
- **Es duda:** que haya podido faltar una noticia. Se muestran las que sí se entendieron, el correo se queda en la bandeja y la cinta de la mesa lo avisa mientras siga ahí, hasta por 3 días. No se vuelve a extraer. Solo hay duda si:
  - un título no trae etiqueta, dentro de una sección;
  - a una noticia le falta el resumen o el link;
  - una sección trae links y ninguna noticia;
  - no aparece nada del final del correo, señal de que llegó cortado.
- **No es error ni duda:** que falle la imagen o el redirect, un patrocinio incompleto, una encuesta o cualquier otra cosa que no sea una noticia.
- Config muestra los correos con error que siguen en la bandeja, con su newsletter, la fecha en que llegaron y un botón de Reintentar, que los vuelve a leer aunque ya hayan pasado los 3 días. No aparecen los de un newsletter apagado ni los de hace más de 3 días. Los que tienen dudas solo los avisa la cinta, porque volver a extraerlos duplicaría sus noticias.

## Modelo de datos

**Noticia:** id, título, resumen, URL final, archivo de su imagen, si ya se buscaron su link e imagen, etiqueta, newsletter, sección (texto y emoji), es patrocinio, fecha de la edición, estado, fecha de cambio de estado, cuándo se guardó, id del correo de origen, posición en el mazo.

**Correo procesado:** `internetMessageId`, estado (extraído, movido a eliminados, con error, con dudas), día del primer error o de la duda y, si tiene error, su newsletter y la fecha en que llegó.

**Newsletter:** nombre, encendido o apagado, posición en mi orden.

Base local con Room. Nada sale del teléfono salvo las llamadas a Microsoft y a los sitios de los artículos.

## Estados de una noticia

- **Nueva:** su edición es de hoy y no he decidido.
- **En espera:** su edición es de un día anterior y no he decidido. Se borra sola a los 3 días.
- **Guardada:** la guardé. Se queda hasta que yo la borre.
- **Eliminada:** la eliminé. No hay papelera en la app.

Reglas:

- El día termina a medianoche, hora del teléfono, y los 3 días cuentan desde esa medianoche: al día siguiente de su edición le quedan 3 días y el último dice 1.
- Si la medianoche llega con un mazo, la pila o la Lista a la vista, lo que se está revisando sigue ahí hasta regresar a la mesa. La Lista se pone al día también al volver a la app. Al volver a la app otro día se empieza en la última vista usada, la mesa o la Lista.
- Si al cambiar de zona horaria vuelve a ser el día anterior, sus noticias vuelven a ser Nuevas.
- Manda la fecha de la edición: una edición del lunes procesada el martes entra directo a En espera.
- **Después** no cambia el estado: manda la Nueva al final de las de su newsletter.
- Al apagar un newsletter, sus Nuevas y En espera se ocultan, pero siguen caducando. Sus Guardadas siguen visibles.
- **Deshacer:** 5 segundos después de Guardar o Eliminar. Solo cubre la última acción y la tarjeta regresa al frente, aunque ya se haya pasado al mazo siguiente; si se decidió en la Lista o es lo que se ve, regresa a su lugar en ella. Una En espera decidida como tarjeta regresa abierta. Una eliminada en Guardado regresa a su lugar ahí. Si cierro la app o abro Config antes, la acción queda firme. Si Android vuelve a crear la pantalla, por ejemplo al cambiar el tamaño de letra, sigue por el tiempo que le quedaba.

## Pantallas

Navegación inferior: Inicio y Guardado. Config, arriba a la derecha de la mesa y de “Terminaste por hoy”. El wireframe es `Wireframes0.png`.

### Primera vez

Cuatro cartas que se deslizan: a la derecha se acepta y a la izquierda se deja para después. El paso 1 no se puede saltar. En los pasos 1 a 3 el botón solo pide lo que falta: la tarjeta espera y, cuando ya se hizo, lo dice y la paso yo. Deslizar a la derecha sin el permiso también lo pide, y la tarjeta regresa.

1. Conectar Outlook (obligatorio).
2. Permitir notificaciones.
3. Quitar la restricción de batería.
4. Ordenar los newsletters: AI, Dev e InfoSec, aunque todavía no llegue ninguno.

Si se cierra la app a la mitad, sigue en el mismo paso.

### Inicio

- **Mesa:** Inicio abre con un mazo por newsletter encendido, según mi orden en Config, con cuántas noticias le faltan. Los mazos son etiquetas de un llavero, colgadas de un globo a la izquierda. Al presionar una crece y al soltarla se abre; soltar fuera cancela. Si no caben todas, se gira el globo. Aquí están también los botones de Lista y Config, y el de En espera con cuántas hay.
- **Lista:** su botón cambia de vista y la app recuerda la última usada.
- **Mazo:** contiene un solo newsletter, en el orden del correo. Su nombre va en la cinta de arriba.
- **Cambiar de newsletter:** el botón Inicio regresa a la mesa. Al volver a un mazo, sigo donde me quedé.
- **Al acabar un mazo** sigue directo el siguiente que tenga noticias, con una transición de relevo que se salta con un toque.
- Si en un mazo solo quedan noticias mandadas a Después, vuelven a salir hasta que decida o regrese a la mesa.
- **En espera:** se abre desde la mesa y también sola al acabarse las Nuevas. Es una pila con las que caducan antes hasta arriba y los días que le quedan a cada una. Deslizar a los lados guarda o elimina; al tocar una se abre como tarjeta normal, sin “Después”, que se cierra con “Cerrar” o deslizando hacia abajo. Al decidirla se abre la siguiente de la pila; después de la última siguen las que quedaron arriba. El botón Inicio regresa a la mesa, aunque no queden Nuevas.
- Sin nada por revisar: “Terminaste por hoy”, con un ícono al final. Reemplaza a la mesa hasta que llegue algo, y también se jala para actualizar. Si hoy no llegó nada, se queda la mesa y lo dice.

### Tarjeta

- De arriba a abajo: imagen, sección y etiqueta, título y resumen. Al pie, en una sola fila: ícono de Eliminar a la izquierda, botón “Abrir artículo” al centro e ícono de Guardar a la derecha, cada ícono con leyenda y la flecha de su gesto.
- Bajo la tarjeta: cuántas noticias faltan y un botón discreto de Después.
- Detrás asoma la tarjeta siguiente, con el color de su newsletter.
- **Gestos:** derecha guarda, izquierda elimina, arriba es Después. Vibra una vez al pasar el punto en que la acción se confirma.
- **Resumen largo:** la tarjeta cerrada corta el texto y muestra “Leer más” solo si el texto no cabe. Al tocarla se expande: arriba y abajo hacen scroll, y los gestos laterales y los botones siguen funcionando.
- **Artículo:** se abre en una pestaña del navegador dentro de la app (Custom Tab). No cambia el estado de la noticia.
- Los patrocinios llevan la etiqueta “Patrocinio”, también en las filas de las listas.

### Lista

Las Nuevas de todos los newsletters, en el orden de la mesa. Una fila de chips filtra por newsletter y, al elegir uno, otra por sus secciones de hoy. Los filtros se quitan al cerrar la app. Deslizar a los lados guarda o elimina, y tocar una fila la abre como tarjeta expandida. Sin “Después”. Al acabar una sección se quita su filtro, y al acabar un newsletter lo dice; al acabar todas las Nuevas sigue En espera o “Terminaste por hoy”. Si se abre sin Nuevas, dice lo mismo que la mesa y también se jala para actualizar.

### Guardado

La última que guardé primero, con los mismos filtros, aparte de los de la Lista. También están las de un newsletter apagado, y se puede filtrar por él mientras tenga alguna. Deslizar a la izquierda elimina; a la derecha no hace nada. Al tocar una se expande con el resumen, el botón al artículo y Eliminar, con Deshacer.

### Config

- Cuenta de Outlook conectada.
- Orden de los newsletters, y encender o apagar cada uno. Con todos apagados, la mesa lo dice.
- Mostrar patrocinios: apagado por defecto. Ocultos no cuentan en los contadores ni en la notificación. Los que ya guardé siguen en Guardado.
- Notificación diaria encendida o apagada, y su hora en pasos de 15 minutos. Por defecto, 10:00. Encenderla pide el permiso de Android si falta.
- Correos con error, con Reintentar.

### Sesión caducada

Una sola notificación, que no se repite hasta que vuelva a conectar, y la cinta de Inicio cambia a “Volver a conectar” y se puede tocar. También se reconecta desde Config. Lo que ya estaba en la app sigue disponible.

## Widget

- Con Glance: la siguiente noticia del mazo (imagen, título, newsletter) y un contador de las que faltan hoy. Al tocarlo abre la app en esa tarjeta. Sin botones.
- Sin Nuevas muestra el conteo de En espera; sin nada, “Terminaste por hoy”. Con la sesión caducada muestra “Volver a conectar”, aunque queden noticias, y al tocarlo inicia sesión.
- La siguiente es la primera del primer mazo de la mesa con Nuevas; en En espera, la que caduca antes.
- Se actualiza con cada sincronización, cada decisión y a medianoche.

## Notificación

Una al día, a la hora elegida en Config (10:00 si no se cambia), con las Nuevas que haya por ver en ese momento: lo que ya revisé no cuenta. Si todavía no hay ninguna, sale en cuanto lleguen las primeras; si ese día no llegan, no sale. Lo que llegue después no genera otra. Ejemplo: “47 noticias nuevas: 16 AI, 16 Dev, 15 InfoSec”. Android puede retrasarla unos minutos. Al tocarla se abre la app.

## Stack

Kotlin, Jetpack Compose, Room, WorkManager, Glance, MSAL para Android, cliente HTTP para Graph y para resolver links e imágenes, y un parser de HTML como Jsoup.

## Plan

El trabajo se divide en issues de GitHub, con sus dependencias. Una pantalla no se construye en Android hasta que su prototipo esté aprobado.

## Criterios de aceptación

- Al llegar los TLDR del día, sus noticias aparecen como tarjetas con el newsletter, la sección y el link correctos. Objetivo: en menos de una hora, sin garantía si Android retrasa la sincronización; al abrir la app se actualiza en el momento.
- Cada correo extraído sin errores termina en Elementos eliminados, y uno con errores o dudas se queda en la bandeja.
- Ningún correo se extrae dos veces y ningún reintento duplica noticias.
- La primera sincronización no toca correos de días anteriores.
- Las noticias que no toco pasan a En espera al día siguiente y desaparecen a los 3 días.
- Guardar y Eliminar se pueden deshacer durante 5 segundos.
- El parser tiene pruebas con correos reales anonimizados de los tres newsletters.
