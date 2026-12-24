# AppTLDR

App personal de Android (Kotlin, Compose) que convierte los newsletters de TLDR en un mazo de noticias. Responde y documenta en español.

## Antes de trabajar

- `spec-app-tldr.md`: comportamiento. `GLOSSARY.md`: vocabulario. `PRODUCT.md`: producto.
- `guia-visual-app-tldr.md` y `prototipos/index.html`: diseño. Oscuro, minimalista y con un solo gesto gráfico por pantalla.
- Una pantalla no se construye en Android hasta que su prototipo esté aprobado.

## Datos que no se suben

El repositorio es público. `correos-reales/`, `InspiraciónPersona/`, `prototipos/img/` y `prototipos/capturas/` existen solo en local y git los ignora. Las pruebas usan copias de correos sin datos personales, tokens ni links de rastreo.

## Agent skills

### Issue tracker

Issues are tracked in GitHub Issues at `BTG47/AppTLDR`, via the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

The five default labels: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
