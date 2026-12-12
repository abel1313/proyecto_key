#!/bin/bash
# Corredor de frases del bot de WhatsApp (autorizado por el dueño el 2026-12-11; no es JUnit).
# Manda cada fila de scripts/frases-whatsapp.tsv al SIMULADOR de QA y compara la respuesta del último mensaje.
# Uso: scripts/probar-frases-whatsapp.sh [archivo.tsv] [filtro-de-id]      (ej.: ... "" C4-06)
# La clave (WHATSAPP_SIMULADOR_CLAVE) se lee del .env y NUNCA se imprime. Solo QA: nunca prod.
# Salida: ✅/❌ por frase, tokens del último turno y un resumen. Cada corrida usa números de simulador nuevos.
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
ARCHIVO="${1:-$RAIZ/scripts/frases-whatsapp.tsv}"; [ -z "$1" ] && ARCHIVO="$RAIZ/scripts/frases-whatsapp.tsv"
FILTRO="${2:-}"
URL="${URL_SIMULADOR_QA:-https://qa.backend.novedades-jade.com.mx/mis-productos/v1/whatsapp/simulador/mensaje}"
set -a; . "$RAIZ/.env"; set +a
[ -z "$WHATSAPP_SIMULADOR_CLAVE" ] && { echo "Falta WHATSAPP_SIMULADOR_CLAVE en .env"; exit 2; }
# El simulador solo acepta 5215500000NNN (3 dígitos libres). Ya hay números usados a mano en 6xx-9xx; el corredor usa 4 bloques de 80 entre 100 y 419
# (uno por corrida, rotando). Si repites un bloque, esos números traen el estado de la corrida anterior: usa BASE_TELEFONO=5215500000NNN para elegir otro.
# Los números del simulador guardan carrito y «¿Es este?» pendiente ~30 min: si hubo una corrida hace menos de 35 min, se usa el SIGUIENTE bloque
# (la corrida del 2026-12-11 repitió bloque y salieron 10 ❌ falsos por estado viejo). Se recuerda en un archivo temporal.
MARCA="${TMPDIR:-/tmp}/corredor-whatsapp-ultimo-bloque"; AHORA=$(date +%s); BLOQUE=$(( (AHORA / 60) % 4 ))
if [ -f "$MARCA" ]; then read -r ANTES BLOQUE_ANTES < "$MARCA"; [ $((AHORA - ANTES)) -lt 2100 ] && BLOQUE=$(( (BLOQUE_ANTES + 1) % 4 )); fi
BASE=${BASE_TELEFONO:-$((5215500000100 + BLOQUE * 80))}
[ -z "$BASE_TELEFONO" ] && echo "$AHORA $BLOQUE" > "$MARCA"
bien=0; mal=0; tokens_total=0; n=0
enviar() { curl -s -m 90 -X POST "$URL" -H "Content-Type: application/json" -H "X-Simulador-Key: $WHATSAPP_SIMULADOR_CLAVE" \
  --data "$(jq -n --arg t "$1" --arg x "$2" '{telefono:$t,texto:$x,nombre:"Cliente de prueba"}')"; }
while IFS=$'\t' read -r id mensajes esperado tokens prohibido; do
  case "$id" in ''|\#*) continue;; esac
  [ -n "$FILTRO" ] && [[ "$id" != *"$FILTRO"* ]] && continue
  n=$((n+1)); tel=$((BASE + n)); [ $n -gt 79 ] && { echo "Más de 79 frases: no caben en un bloque de teléfonos"; exit 2; }; respuesta=""; tok=0; ok=1; motivo=""
  IFS=$'\n' read -r -d '' -a pasos < <(printf '%s' "$mensajes" | sed 's/ ;; /\n/g'; printf '\0')
  for paso in "${pasos[@]}"; do
    json=$(enviar "$tel" "$paso")
    if ! echo "$json" | jq -e . >/dev/null 2>&1; then ok=0; motivo="sin JSON (¿QA caído?)"; respuesta="$(echo "$json" | head -c 80)"; break; fi
    respuesta=$(echo "$json" | jq -r '[.respuestas[]|(.tipo+": "+(.texto//""))]|join(" || ")|gsub("\n";" / ")')
    tok=$(echo "$json" | jq -r '.tokens.total // 0')
  done
  if [ $ok = 1 ]; then
    echo "$respuesta" | grep -E -i -q -- "$esperado" || { ok=0; motivo="no dice lo esperado"; }
    if [ "$prohibido" != "-" ] && echo "$respuesta" | grep -E -i -q -- "$prohibido"; then ok=0; motivo="dice lo prohibido"; fi
    if [ "$tokens" = "0" ] && [ "$tok" != "0" ]; then ok=0; motivo="${motivo:+$motivo; }usó IA ($tok tokens)"; fi
  fi
  tokens_total=$((tokens_total+tok))
  if [ $ok = 1 ]; then bien=$((bien+1)); printf '✅ %-8s tokens=%-6s %s\n' "$id" "$tok" "${mensajes: -45}"
  else mal=$((mal+1)); printf '❌ %-8s tokens=%-6s %s\n     → %s\n     respuesta: %s\n' "$id" "$tok" "${mensajes: -45}" "$motivo" "${respuesta:0:260}"; fi
done < "$ARCHIVO"
echo "=== $bien de $n bien, $mal mal; tokens del último turno sumados: $tokens_total (base de teléfonos $BASE)"
