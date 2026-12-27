# Privacidad y archivos locales

El repositorio es público. Estas carpetas existen solo en la carpeta principal de Brunote y git las ignora:

| Carpeta | Contenido |
| --- | --- |
| `correos-reales/` | Correos de TLDR en `.eml`, con sus tokens personales |
| `InspiraciónPersona/` | Capturas de referencia y su `INDICE.md` |
| `prototipos/img/` | Imágenes de artículos usadas en el prototipo |
| `prototipos/capturas/` | Capturas y versión interactiva generadas |
| `prototipos/rondas-anteriores/` | Código de las rondas descartadas |

Un worktree o un clon no las trae: léelas desde la carpeta principal, que es la primera que muestra `git worktree list`.

## Correos de prueba

Las pruebas usan copias `.html` con la misma estructura y datos ficticios: identificadores de envío, de suscripción y de referidos y códigos de `links.tldrnewsletter.com` en ceros, y direcciones `@example.com`. `herramientas/anonimiza.py correos-reales/*.eml` las genera en `app/src/test/resources/correos/`; revisa el resultado antes del commit.

`.githooks/privacidad.sh` lo revisa antes de cada commit y en cada PR. En un clon nuevo se activa con `git config core.hooksPath .githooks`. Si detecta algo, corrige el dato.
