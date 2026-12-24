# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Stack

Kotlin, Jetpack Compose, Room, WorkManager, Glance, MSAL para Android y un parser de HTML como Jsoup. Mínimo Android 13.

## Users

Un solo usuario: Brunote, dueño de la app, en su Samsung Galaxy S24+. Recibe cada mañana TLDR AI, TLDR Dev y TLDR InfoSec en su Hotmail y quiere revisar las noticias una por una, decidir cuáles conservar y no tener que abrir ni borrar los correos.

## Product Purpose

Convierte los newsletters de TLDR en un mazo de tarjetas que se revisa con gestos y deja la bandeja limpia. Funciona si las noticias del día aparecen solas, correctas y completas, y si revisarlas toma menos esfuerzo que leer los correos.

## Positioning

No resume ni recomienda: presenta cada noticia que TLDR ya eligió y pide una decisión. Lo que no se decide caduca solo, así que nunca se acumula. El correo se mueve a Eliminados únicamente cuando su edición se extrajo completa.

## Operating Context

- Los correos llegan entre 6:30 y 9:00 AM, hora de Ciudad de México. Una notificación avisa cuando están listos, a más tardar cerca de las 10:00.
- El 2026-12-23 fueron 47 noticias y 6 patrocinios entre los tres newsletters.
- El widget muestra la siguiente noticia y cuántas faltan.
- Los artículos se abren en una pestaña del navegador dentro de la app.

## Capabilities and Constraints

- El detalle funcional está en `spec-app-tldr.md` y el vocabulario en `GLOSSARY.md`.
- Interfaz en español; noticias en inglés, sin traducir.
- Los datos viven en el teléfono. Solo hay llamadas a Microsoft y a los sitios de los artículos.
- Android puede retrasar la sincronización en segundo plano.
- El repositorio es público: no se suben correos reales ni imágenes de referencia.
- Pendiente: registrar la app en Microsoft Entra y comprobar el parser con correos de otros días.

## Brand Commitments

- Nombre visible: “TLDR”. Ícono propio, una carta inclinada blanca y negra.
- La identidad visual fijada por el usuario está en `guia-visual-app-tldr.md`: inspirada en Persona 3 Reload, Persona 4 y Persona 5 Royal, con una personalidad por newsletter.
- Sin logos, personajes, íconos ni fuentes de Atlus, y sin el logo de TLDR.

## Evidence on Hand

- `Wireframes0.png`: tarjeta y vista de lista.
- `InspiraciónPersona/` y `correos-reales/`: referencias y tres correos reales. Solo existen en local.
- No hay referencias de Persona 4.

## Product Principles

1. Una noticia, una decisión: guardar, eliminar o dejar para después.
2. Nada se acumula: lo que no se decide caduca a los 7 días.
3. Ante la duda, el correo se queda en la bandeja.
4. Toda acción accidental se puede deshacer.
5. La personalidad visual nunca impide leer el resumen.

## Accessibility & Inclusion

- Cada gesto tiene un botón equivalente.
- Guardar y Eliminar se distinguen por ícono y texto, no solo por color.
- Se respeta el ajuste de Android que desactiva las animaciones.
