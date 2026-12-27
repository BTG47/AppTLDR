#!/usr/bin/env bash
# Bloquea datos personales de los correos de TLDR. Sin argumentos revisa lo preparado para commit; con --todo, lo versionado.
set -u
cd "$(git rev-parse --show-toplevel)" || exit 2
if [ "${1:-}" = "--todo" ]; then
  archivos=$(git ls-files); buscar() { git grep -nIiP "$1" -- . ':!.githooks/privacidad.sh'; }
else
  archivos=$(git diff --cached --name-only --diff-filter=ACMR); buscar() { git diff --cached --name-only -z --diff-filter=ACMR | grep -zvx '.githooks/privacidad.sh' | xargs -0r git grep --cached -nIiP "$1" --; }
fi
falla=0
reporta() { [ -n "$2" ] && { printf '✗ %s\n%s\n\n' "$1" "$(head -5 <<<"$2" | cut -c1-160)"; falla=1; }; }
reporta "Archivo que solo debe existir en local" "$(grep -iE '\.eml"?$|^"?(correos-reales|Inspiraci[^/]*Persona)/|^prototipos/(img|capturas|rondas-anteriores)/' <<<"$archivos")"
reporta "Dirección de correo personal (usa @example.com)" "$(buscar '[\w.+-]+(@|%40)(?!example\.|tldrnewsletter\.com|tldr\.tech|anthropic\.com|users\.noreply)[\w-]+\.(com|net|org|mx|es)\b')"
reporta "Identificador real de envío (usa ceros)" "$(buscar '\b0100[0-9a-f]{12}-[0-9a-f]{8}-')"
reporta "Link personal de baja o de cuenta" "$(buscar 'tldrnewsletter\.com/(unsubscribe|manage|web-version)(\?|%3F)\S*(=|%3D)(?!0{8})[0-9a-f]{8}-')"
reporta "Identificador de suscriptor (usa ceros)" "$(buscar '(em-tldr(=|%3D)|sparklp\.co(/|%2F)sub_)(?!0{8})[0-9a-f]{8}')"
reporta "Link personal de referidos" "$(buscar 'refer\.tldr\.tech(/|%2F)(?!0{8})[0-9a-f]{8}')"
reporta "Link corto de TLDR, quizá personal (usa ceros)" "$(buscar 'links\.tldrnewsletter\.com(/|%2F)(?!0{6}(?![\w-]))[\w-]')"
reporta "Token de acceso" "$(buscar 'eyJ[\w-]{15,}\.[\w-]{10,}')"
[ $falla = 0 ] && echo "Privacidad: sin hallazgos"
exit $falla
