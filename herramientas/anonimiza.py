#!/usr/bin/env python3
"""Convierte correos .eml de TLDR en copias .html para las pruebas, sin identificadores personales.

Uso: herramientas/anonimiza.py correos-reales/*.eml
"""
import email
import re
import sys
from email import policy
from pathlib import Path

DESTINO = Path(__file__).parent.parent / "app/src/test/resources/correos"

REGLAS = [
    # Identificador de envío y firma de cada link de rastreo
    (r"\b0100[0-9a-f]{12}-[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}-\d{6}/[\w-]+=\d+",
     "0000000000000000-00000000-0000-0000-0000-000000000000-000000/0=0"),
    # Referidos
    (r"(refer\.tldr\.tech(?:/|%2F))[0-9a-f]+", r"\g<1>00000000"),
    (r"(sparklp\.co(?:/|%2F)sub_)[0-9a-f]+", r"\g<1>00000000"),
    # Links cortos de TLDR: la edición pública no los trae, así que no se sabe si son personales
    (r"(links\.tldrnewsletter\.com(?:/|%2F))[\w-]+", r"\g<1>000000"),
    # Direcciones de correo, menos las de TLDR
    (r"(?<![\w%.+-])[\w.+-]+(@|%40)(?!tldr\.tech|tldrnewsletter\.com)[\w-]+(?:\.[\w-]+)*\.[a-z]{2,}", r"alguien\1example.com"),
    # Parámetros de los links: cualquiera puede identificar al suscriptor, menos los utm_*
    (r"((?:%3F|%26|\?|&amp;)(?!utm_)[\w.-]+(?:=|%3D))(?:(?!%26|%23)[^\"&#/\s<])+", r"\g<1>00000000"),
]


def anonimiza(html):
    for patron, reemplazo in REGLAS:
        html = re.sub(patron, reemplazo, html)
    return html


for ruta in sys.argv[1:]:
    correo = email.message_from_bytes(Path(ruta).read_bytes(), policy=policy.default)
    html = anonimiza(correo.get_body(("html",)).get_content())
    newsletter = correo["From"].addresses[0].display_name.removeprefix("TLDR ").replace(" ", "-").lower()
    fecha = re.search(r'id="date">([\d-]+)<', html).group(1)
    DESTINO.mkdir(parents=True, exist_ok=True)
    copia = DESTINO / f"{newsletter}-{fecha}.html"
    copia.write_text(html)
    print(copia)
