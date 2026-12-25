#!/usr/bin/env bash
# Mide la fluidez y captura la app en el teléfono conectado. Uso:
#   herramientas/telefono.sh mide               cuadros por fase; en el emulador no dice nada de la fluidez real
#   herramientas/telefono.sh capturas [neutro]  hoja en build/capturas/; "neutro" cambia InfoSec por un newsletter nuevo
# Con varios dispositivos, elige con ANDROID_SERIAL. Las coordenadas son del S24+ (1080x2340).
set -euo pipefail
cd "$(dirname "$0")/.."
adb() { "${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb" "$@"; }
app=com.btg47.tldr
salida=build/capturas

abre() {
  adb shell am start -S -W -n $app/.MainActivity "$@" | grep TotalTime
  sleep 2
}

# fase <nombre> <comandos en el teléfono>
fase() {
  adb shell dumpsys gfxinfo $app reset >/dev/null
  adb shell "$2"
  adb shell dumpsys gfxinfo $app | awk -v n="$1" '
    /^Total frames/ && !t {t = $4}  /^Janky frames:/ && !j {j = $4}
    /^50th percentile/ && !a {a = $3}  /^99th percentile/ && !b {b = $3}
    /^Number Missed Vsync/ && !m {m = $4}
    END {printf "%-24s %5d cuadros  tardíos %-8s p50 %-5s p99 %-5s vsync perdidos %s\n", n, t, j, a, b, m}'
}

mide() {
  abre
  fase "mesa" "sleep 4"
  fase "abrir y regresar x4" "for i in 1 2 3 4; do input tap 540 640; sleep 1; input keyevent 4; sleep 1; done"
  adb shell "input tap 540 640; sleep 1.5"
  fase "leer" "sleep 3"
  fase "arrastrar y soltar x4" "for i in 1 2 3 4; do input swipe 540 1300 640 1200 700; input swipe 540 1300 440 1300 600; done"
  fase "decidir x2" "input swipe 400 1300 900 1300 180; sleep .7; input swipe 700 1300 200 1300 180; sleep .7"
  fase "relevo" "input swipe 400 1300 900 1300 180; sleep 1.8"
}

foto() { adb exec-out screencap -p > "$salida/$1.png"; }

capturas() {
  mkdir -p $salida
  if [ "${1:-}" = neutro ]; then abre --ez neutro true; else abre; fi
  foto 1-mesa
  local i=2
  for y in 640 1060 1480; do
    adb shell "input tap 540 $y; sleep 1.5"
    foto $i-mazo
    adb shell "input keyevent 4; sleep 1.2"
    i=$((i + 1))
  done
  magick montage $salida/[1-4]-*.png -tile 4x1 -resize 37.8% -geometry +12+12 -background '#5a5a5a' "$salida/hoja${1:+-$1}.png"
  echo "$salida/hoja${1:+-$1}.png"
}

case "${1:-}" in
  mide) mide ;;
  capturas) capturas "${2:-}" ;;
  *) sed -n '2,5s/^# \{0,1\}//p' "$0"; exit 2 ;;
esac
