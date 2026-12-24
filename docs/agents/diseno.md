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

## Rondas descartadas

- **A, B y C:** cargadas; la decoración competía con la noticia.
- **D y E:** más limpias, pero con fondo de color sólido y brillante.
- **F** (`prototipos/index.html`): buena base, sin aprobar. Le faltan referencias en algunas secciones.

## Herramienta

```bash
cd prototipos && npm install && npm run revisar
```

Genera las capturas y `prototipo-interactivo.html` en `prototipos/capturas/`, y prueba los gestos. Requiere ImageMagick.
