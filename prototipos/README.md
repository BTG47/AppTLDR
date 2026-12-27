# Prototipo del mazo

Abre `index.html` en un navegador. Se puede deslizar la tarjeta, usar sus botones y cambiar de newsletter. Es material desechable: sirve para decidir el diseño, no para copiar código.

Parámetros: `?n=neu|ai|dev|sec`, `&g=guardar|eliminar|despues` (gesto congelado), `&foto=0` (respaldo visual), `&vacio=1` (“Terminaste por hoy”), `&quieto=1` (sin animación). Otras pantallas: `?p=lista|guardado|espera|config`, con `&f=ai|dev|sec` (filtro) y `&abre=1` (primera noticia abierta). Casos: `?pat=1` (patrocinios), `?sesion=0` (Outlook desconectado), `?nl=4|5` (más newsletters). Primera vez: `?p=primera&paso=1..4`. El widget está en `widget.html`.

**La mesa aprobada es `?aro=1`** (`llavero.js`; captura en `mesa.png`). Sin ese parámetro se ve la anterior. Admite `&foco=ai|dev|sec` (etiqueta enfocada), `&nl=8` (muestra los controles del prototipo) y `&limpio=1` (los oculta).

Sin la carpeta local `img/`, se muestra el respaldo visual. Fuentes: Anton, Barlow y Barlow Condensed, con licencia SIL OFL, de Google Fonts.
