# Reglas de revisión

- **Interrupciones.** Cada gesto o transición tiene pruebas en las que se interrumpe, se cancela y se repite a medio camino, además del caso completo.
- **Estado observable.** Lo que una función `@Composable` lee al componer es estado de Compose. La física vive en variables normales y solo se lee al dibujar o en `graphicsLayer`, después de leer `cuadro`.
- **Colores.** Los que usa más de un archivo salen de `Colores` o de `Mundo`. Los propios de un solo dibujo se quedan en su archivo, con nombre.
- **Medidas.** Las que fija `guia-visual-app-tldr.md` coinciden con la guía.
