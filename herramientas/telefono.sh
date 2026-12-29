#!/usr/bin/env bash
# Mide la fluidez y captura la app en el teléfono conectado. Uso:
#   herramientas/telefono.sh mide               cuadros por fase; en el emulador no dice nada de la fluidez real
#   herramientas/telefono.sh deshacer           lo mismo, solo de Deshacer
#   herramientas/telefono.sh espera             lo mismo, solo de la pila de En espera
#   herramientas/telefono.sh lista              lo mismo, solo de la Lista
#   herramientas/telefono.sh guardado           lo mismo, solo de Guardado
#   herramientas/telefono.sh config             lo mismo, solo de Config
#   herramientas/telefono.sh primera            lo mismo, solo de la primera vez, sin pedir permisos
#   herramientas/telefono.sh capturas [neutro]  hoja en build/capturas/; "neutro" cambia InfoSec por un newsletter nuevo
#   herramientas/telefono.sh muchos             abre la app con ocho newsletters, para girar el globo
# Con varios dispositivos, elige con ANDROID_SERIAL. Las coordenadas son del S24+ (1080x2340).
set -euo pipefail
cd "$(dirname "$0")/.."
adb() { "${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb" "$@"; }
app=com.btg47.tldr
salida=build/capturas
etiquetas=(730 1130 1540) # altura de AI, Dev e InfoSec
fuera=1960               # soltar aquí cancela

abre() {
  if adb shell dumpsys window | grep -q 'mDreamingLockscreen=true'; then
    echo "El teléfono está bloqueado: desbloquéalo y deja la pantalla encendida" >&2
    exit 1
  fi
  adb shell am start -S -W -n $app/.MainActivity --ez prueba true "$@" | grep TotalTime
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
  local i=0 nombres=(AI Dev InfoSec)
  for y in "${etiquetas[@]}"; do
    fase "enfocar ${nombres[i]}" "input motionevent DOWN 500 $y; sleep 2.5; input motionevent MOVE 500 $fuera; input motionevent UP 500 $fuera; sleep .8"
    i=$((i + 1))
  done
  local pasa=""
  for y in 1130 1540 1130 730 1130 1540 1130 730; do pasa+="input motionevent MOVE 500 $y; sleep .35; "; done
  fase "pasar de una a otra x8" "input motionevent DOWN 500 730; sleep .3; $pasa input motionevent MOVE 500 $fuera; input motionevent UP 500 $fuera; sleep .8"
  for y in "${etiquetas[@]}"; do
    fase "abrir y regresar $y x3" "for i in 1 2 3; do input tap 500 $y; sleep 1; input keyevent 4; sleep 1; done"
  done
  fase "interrumpir x4" "for i in 1 2 3 4; do input tap 500 1130; sleep .2; input keyevent 4; sleep .2; done; sleep 1"
  adb shell "input tap 500 730; sleep 1.5"
  fase "leer" "sleep 3"
  fase "arrastrar y soltar x4" "for i in 1 2 3 4; do input swipe 540 1300 640 1200 700; input swipe 540 1300 440 1300 600; done"
  fase "decidir x2" "input swipe 400 1300 900 1300 180; sleep .7; input swipe 700 1300 200 1300 180; sleep .7"
  fase "relevo" "input swipe 400 1300 900 1300 180; sleep 1.8"
}

deshacer() {
  abre
  adb shell "input tap 500 730; sleep 1.5"
  local boton="input tap 540 1988"
  fase "deshacer x4" "for i in 1 2 3 4; do input swipe 400 1300 900 1300 180; sleep .5; $boton; sleep .8; done"
  fase "deshacer en vuelo x4" "for i in 1 2 3 4; do input swipe 400 1300 900 1300 180; $boton; sleep .8; done"
  adb shell "for i in 1 2 3; do input swipe 400 1300 900 1300 180; sleep .7; done; sleep 1.3"
  fase "deshacer desde otro mazo" "$boton; sleep 1.5"
}

espera() {
  abre
  local placa="input tap 835 1988" cerrar="input keyevent 4"
  fase "abrir la pila y regresar x3" "for i in 1 2 3; do $placa; sleep 1.2; $cerrar; sleep 1; done"
  adb shell "$placa; sleep 1.5"
  fase "pila quieta" "sleep 3"
  fase "deslizar y soltar x4" "for i in 1 2 3 4; do input swipe 540 520 640 520 500; sleep .4; done"
  fase "abrir una y cerrar x3" "for i in 1 2 3; do input tap 540 520; sleep 1; $cerrar; sleep .8; done"
  fase "decidir una fila x2" "for i in 1 2; do input swipe 400 520 900 520 180; sleep .9; done"
}

lista() {
  abre
  local boton="input tap 838 326" cerrar="input keyevent 4"
  fase "abrir la Lista y volver x3" "for i in 1 2 3; do $boton; sleep 1.2; $cerrar; sleep 1; done"
  adb shell "$boton; sleep 1.5"
  fase "Lista quieta" "sleep 3"
  fase "recorrer la Lista x4" "for i in 1 2 3 4; do input swipe 540 1500 540 700 200; sleep .5; input swipe 540 700 540 1500 200; sleep .5; done"
  fase "cambiar de filtro x6" "for i in 1 2 3; do input tap 262 326; sleep .5; input tap 389 326; sleep .5; done"
  adb shell "input tap 115 326; sleep .8"
  fase "abrir una fila y cerrar x3" "for i in 1 2 3; do input tap 700 520; sleep 1; $cerrar; sleep .8; done"
  fase "decidir una fila x2" "for i in 1 2; do input swipe 400 520 900 520 180; sleep .9; done"
}

guardado() {
  abre
  local boton="input tap 745 2070" cerrar="input keyevent 4"
  fase "abrir Guardado y volver x3" "for i in 1 2 3; do $boton; sleep 1.2; $cerrar; sleep 1; done"
  adb shell "$boton; sleep 1.5"
  fase "Guardado quieto" "sleep 3"
  fase "mecer los listones x4" "for i in 1 2 3 4; do input swipe 300 1850 1000 1850 400; input swipe 1000 1850 300 1850 400; done"
  fase "abrir una y cerrar x3" "for i in 1 2 3; do input tap 700 520; sleep 1; $cerrar; sleep .8; done"
  fase "eliminar una x2" "for i in 1 2; do input swipe 800 520 300 520 180; sleep .9; done"
}

config() {
  abre
  local boton="input tap 990 326" cerrar="input keyevent 4"
  fase "abrir Config y volver x3" "for i in 1 2 3; do $boton; sleep 1.2; $cerrar; sleep 1; done"
  adb shell "$boton; sleep 1.5"
  fase "Config quieta" "sleep 3"
  fase "apagar y encender Dev x3" "for i in 1 2 3 4 5 6; do input tap 926 721; sleep .5; done"
  fase "subir Dev x4" "for i in 1 2 3 4; do input tap 768 721; sleep .5; done"
  adb shell "input tap 722 1250; sleep 1"
  fase "girar el engranaje x4" "for i in 1 2 3 4; do input swipe 300 1880 800 1880 400; input swipe 800 1880 300 1880 200; sleep .5; done"
}

primera() {
  abre --ez primera true
  fase "paso quieto" "sleep 3"
  # Solo el primero se acepta: los demás pedirían permisos
  fase "contestar tres pasos" "input swipe 400 1300 900 1300 180; sleep 1; input swipe 700 1300 200 1300 180; sleep 1; input swipe 700 1300 200 1300 180; sleep 1"
}

foto() { adb exec-out screencap -p > "$salida/$1.png"; }

capturas() {
  mkdir -p $salida
  if [ "${1:-}" = neutro ]; then abre --ez neutro true; else abre; fi
  foto 1-mesa
  local i=2
  for y in "${etiquetas[@]}"; do
    adb shell "input motionevent DOWN 500 $y; sleep 1"
    foto $i-foco
    adb shell "input motionevent UP 500 $y; sleep 1.5"
    foto $i-mazo
    adb shell "input keyevent 4; sleep 1.2"
    i=$((i + 1))
  done
  magick montage $salida/1-mesa.png $salida/[2-4]-foco.png $salida/[2-4]-mazo.png -tile 7x1 -resize 37.8% -geometry +12+12 -background '#5a5a5a' "$salida/hoja${1:+-$1}.png"
  echo "$salida/hoja${1:+-$1}.png"
}

case "${1:-}" in
  mide) mide; deshacer; espera; lista; guardado; config; primera ;;
  config) config ;;
  primera) primera ;;
  lista) lista ;;
  guardado) guardado ;;
  espera) espera ;;
  deshacer) deshacer ;;
  capturas) capturas "${2:-}" ;;
  muchos) abre --ez muchos true ;;
  *) sed -n '2,12s/^# \{0,1\}//p' "$0"; exit 2 ;;
esac
