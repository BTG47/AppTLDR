# Trabajo de diseño

El diseño se decide **con** Brunote. Lo aprobado, con sus medidas, está en `guia-visual-app-tldr.md`; el movimiento se ve en `prototipos/`.

## Pantalla o estado nuevo

1. **Inventario.** Lista cada pantalla y cada estado que pide `spec-app-tldr.md` para lo que se va a diseñar: vacío, con error, sin conexión, apagado, con más elementos de los previstos. Termina cuando cada uno está marcado como aprobado o pendiente en la guía visual.
2. **Referencias.** Abre las de esa pantalla en `InspiraciónPersona/` (empieza por su `INDICE.md`; `hojas/` las trae numeradas) y pregunta qué tomar de cada una: color, forma, espacio o movimiento. Si no hay, propón desde el lenguaje aprobado.
3. **Prototipo.** Con noticias reales. Entrega capturas y la versión interactiva: el movimiento solo se juzga ahí. Si la petición tiene dos lecturas, el prototipo trae las dos, con botones para cambiar.
4. **Aprobación explícita.** "No está mal" es una ronda más. Tras dos rondas sin convencer con la misma idea, la siguiente trae **tres ideas distintas** en un solo prototipo, con botones para cambiar: así la unión de las etiquetas se resolvió en una ronda, y el fondo de listones, pulido cinco veces, se descartó. Con el sí, actualiza la guía y la spec, y pon al día los issues (ver "Cuando cambia una decisión" en `issue-tracker.md`).

El diseño está completo cuando todo el inventario está aprobado. Una pantalla se construye en Android cuando su prototipo lo está.

## Ajuste en el teléfono

Lo que Brunote apruebe o cambie al probar la app se anota en la guía visual con su medida, en el mismo PR. El PR está completo cuando ninguna medida del código contradice la guía.

## Criterio de Brunote

- La calma de Persona 3 al leer; la expresividad de Persona 5 al actuar.
- La noticia manda: un solo gesto gráfico dominante y espacio alrededor.
- Una base común. Entre newsletters solo cambian el color, el fondo y los adornos.
- Algo se mueve siempre, muy poco. Las transiciones son círculos rápidos, suaves e interrumpibles.
- El entorno se puede manipular cuando ayuda o da vida, como el engranaje que elige la hora.
- Un solo camino para cada acción: los controles repetidos se quitan.

## Ya descartado

Decoración que compite con la noticia, fondos de color sólido y brillante, letra propia o recorte de revista en InfoSec, botones de newsletter sobre el mazo y el abanico de cartas en la mesa (el llavero aprobado no lo es: cada etiqueta se lee completa).

Para la mesa: el aro suelto, la cadena, la argolla, la cuña y el diente como unión; los listones de fondo en todas sus versiones; y las órbitas con planetas, que gustaron pero perdieron contra la luna.

## Herramienta

```bash
cd prototipos && npm install && npm run revisar
```

Genera las capturas y las versiones interactivas en `prototipos/capturas/`, y prueba los gestos. `node revisar.mjs mazo`, `pantallas` o `llavero` repite solo esas capturas. `node revisar.mjs viaje dev` arma la tira de cuadros de la mesa a un mazo y de regreso; `node revisar.mjs costo` compara cuánto tarda en dibujarse el fondo en cada estado. Requiere ImageMagick.
