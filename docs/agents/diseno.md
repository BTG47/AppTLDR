# Trabajo de diseño

El diseño se decide **con** Brunote. Cada pantalla sigue este orden y cada paso termina con su respuesta:

1. **Referencias.** Abre las de esa pantalla en `InspiraciónPersona/` (empieza por su `INDICE.md`). Si faltan, pídelas.
2. **Qué tomar de cada una.** Pregunta qué le gusta: color, forma, espacio o movimiento. Termina cuando cada referencia tiene una respuesta suya.
3. **Una pantalla.** Prototipa solo esa, con noticias reales, y entrega capturas y la versión interactiva.
4. **Aprobación explícita.** "No está mal" es una ronda más. Con el sí, actualiza `guia-visual-app-tldr.md`.
5. **Las demás pantallas**, con el lenguaje ya aprobado.

Una pantalla se construye en Android cuando su prototipo está aprobado.

## Criterio ya acordado

- Siempre oscuro: negro mate o AMOLED.
- La noticia manda: espacio alrededor y un solo gesto gráfico dominante.
- Fondo opaco con decoración discreta (bandas, puntos) y movimiento lento.
- Los colores y figuras notables de Persona, sin su ruido.
- Eliminar y Guardar como íconos pequeños e integrados, con leyenda y dirección del gesto. "Abrir artículo" es el botón principal.
- Izquierda elimina, derecha guarda, arriba es Después.

- La calma de Persona 3 es la base; la expresividad de Persona 5 aparece al actuar.
- Los newsletters comparten tarjeta, tipografía, botones y movimiento. Solo cambian el color, el fondo y los adornos secundarios.
- Algo se mueve siempre, muy poco. Las transiciones son rápidas, suaves e interrumpibles.
- Se elige newsletter solo en la mesa. Dentro de un mazo, Inicio regresa a ella; al acabarlo sigue directo el siguiente.
- El entorno se puede manipular cuando ayuda o da vida, como el engranaje que elige la hora.
- Las transiciones abren en círculo desde donde se tocó.
- InfoSec no lleva letra propia ni recorte de revista.
- Dev no necesita referencias de Persona 4: sale de las escenas de estrellas de P5R.

## Rondas

- **A, B y C:** cargadas; la decoración competía con la noticia.
- **D y E:** más limpias, pero con fondo de color sólido y brillante.
- **F:** buena base, pero estática y con los newsletters demasiado distintos entre sí.

- **G:** gustó mucho: el horizonte curvo común, la atmósfera de cada newsletter, "Terminaste por hoy" y sobre todo las transiciones en círculo.

- **H:** gustaron la mesa con tres mazos, la onda al mover una noticia, el sonar y las estrellas. Sobraban los botones de arriba, porque la mesa ya sirve para elegir.

**Aprobada: I** (`prototipos/index.html`, 2026-12-24). Mesa, mazo, relevo y “Terminaste por hoy”. Los valores están en `guia-visual-app-tldr.md`; las pantallas que faltan parten de ahí.

**Aprobada: J** (2026-12-24). Lista, Guardado y Config (`prototipos/pantallas.js`), con la hora del aviso que se elige girando el engranaje. Referencias acordadas: buzón (2), items (3) e items con estrellas (36) para las filas. Config lleva un engranaje girando, en blanco y negro, en lugar del horizonte.

**Aprobada: K** (2026-12-24). En espera: cartas apiladas por urgencia sobre la carátula de un reloj, y un acceso desde la mesa.

**Aprobada: L** (2026-12-24). Adornos que se manipulan en la mesa (lluvia de cartas como estrellas fugaces; el abanico de cartas se descartó) y en Guardado (un listón por noticia), acceso a En espera como botón, primera vez con cartas (`prototipos/primera.js`) y widget (`prototipos/widget.html`).

**Aprobada: M** (2026-12-24). Lo que faltaba según la spec: marca de patrocinio (siempre en gris neutro), la cinta como aviso de Outlook desconectado y la mesa con más de tres newsletters. Demostración en `prototipos/capturas/ronda-m.html`.

## Herramienta

```bash
cd prototipos && npm install && npm run revisar
```

Genera las capturas y `prototipo-interactivo.html` en `prototipos/capturas/`, y prueba los gestos. Requiere ImageMagick.
