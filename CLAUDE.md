# AppTLDR

App personal de Android (Kotlin, Compose) que convierte los newsletters de TLDR en un mazo de noticias. Responde y documenta en español.

- `spec-app-tldr.md`: comportamiento de la app.
- `GLOSSARY.md`: vocabulario; úsalo en código, issues y textos.
- `guia-visual-app-tldr.md`: diseño aprobado, con medidas; léela antes de construir cualquier cosa visual.
- `prototipos/`: referencia de movimiento de ese diseño, no código para copiar.
- `docs/agents/diseno.md`: léelo antes de diseñar una pantalla o un estado nuevo.
- `docs/agents/privacidad.md`: léelo antes de usar correos reales, crear datos de prueba o trabajar en un worktree. El repositorio es público.
- `./gradlew testDebugUnitTest`: todas las pruebas, sin teléfono ni emulador; también corren en cada PR, con `lintDebug` y `revisaKotlin`.
- `./gradlew installRelease`: instala la app en el teléfono. La fluidez se mide con esta versión, no con la de depuración.
- `herramientas/telefono.sh`: mide los cuadros por fase y captura la app en el teléfono. Úsalo antes de entregar un cambio visual o de movimiento.
- `CODING_STANDARDS.md`: reglas para revisar código.
- `adb` está en `~/Android/Sdk/platform-tools/`, fuera del PATH.

## Agent skills

### Issue tracker

GitHub Issues en `BTG47/AppTLDR`, con `gh`. Lee `docs/agents/issue-tracker.md` antes de leer, crear o editar issues.

### Triage labels

See `docs/agents/triage-labels.md`.

### Domain docs

Single-context. See `docs/agents/domain.md`.
