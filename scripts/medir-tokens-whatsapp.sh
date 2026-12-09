#!/usr/bin/env bash
# Mide los tokens que gasta cada turno del bot de WhatsApp en el SIMULADOR (QA).
# Una conversación a la vez (el contador es global del pod). Solo lee; no cambia nada.
# Uso: scripts/medir-tokens-whatsapp.sh [URL_BASE] [ETIQUETA]
#   URL_BASE  por defecto https://qa.backend.novedades-jade.com.mx/mis-productos
#   ETIQUETA  nombre de la corrida (ej. linea-base, con-O2); sale en la tabla.
# Salida: tabla en Markdown (stdout) y JSON crudo en $SALIDA (por defecto /tmp/medicion-<etiqueta>.jsonl).
set -u
BASE="${1:-https://qa.backend.novedades-jade.com.mx/mis-productos}"
ETIQ="${2:-corrida}"
SALIDA="${SALIDA:-/tmp/medicion-$ETIQ.jsonl}"
: > "$SALIDA"
# Teléfonos ficticios 5215500000NNN; cada guion usa uno nuevo (conversación nueva).
N=$(( (RANDOM % 80) + 100 ))

enviar() { # tel texto
  curl -s -m 120 -X POST "$BASE/v1/whatsapp/simulador/mensaje" -H 'Content-Type: application/json' \
    -d "$(python3 -c 'import json,sys;print(json.dumps({"telefono":sys.argv[1],"texto":sys.argv[2]}))' "$1" "$2")"
}
fila() { # guion paso texto json
  python3 - "$1" "$2" "$3" "$4" "$SALIDA" <<'PY'
import json,sys
guion,paso,texto,crudo,salida=sys.argv[1:6]
try: j=json.loads(crudo)
except Exception: print(f"| {guion} | {paso} | {texto} | (sin respuesta) | | | | | |"); sys.exit()
t=j.get("tokens",{})
prompt=next((x[7:] for x in j.get("traza",[]) if x.startswith("PROMPT:")),"")
open(salida,"a").write(json.dumps({"guion":guion,"paso":paso,"texto":texto,"quien":j.get("quien"),"tokens":t,"prompt":prompt})+"\n")
print(f"| {guion} | {paso} | {texto} | {j.get('quien','?')} | {t.get('llamadasIa','?')} | {t.get('entrada','?')} | {t.get('salida','?')} | {t.get('total','?')} | {t.get('enMemoria','n/d')} |")
PY
}
guion() { # nombre mensaje1 mensaje2 ...
  local nombre="$1"; shift; N=$((N+1)); local tel="5215500000$N" i=0
  for m in "$@"; do i=$((i+1)); fila "$nombre" "$i" "$m" "$(enviar "$tel" "$m")"; done
}
echo "### Medición «$ETIQ» ($(date +%F)) — $BASE"
echo
echo "| Guion | Paso | Mensaje | Quién respondió | Llamadas IA | Entrada | Salida | Total | En memoria |"
echo "|---|---|---|---|---|---|---|---|---|"
guion "saludo"        "Hola"
guion "sin-sentido"   "asdfgh" "asdfgh"
guion "repetido"      "quiero juguetes" "quiero juguetes"
guion "compra"        "quiero una cecy" "sí" "es todo"
echo
echo "Datos y «sí acepto»: seguir a mano en el simulador tras «es todo» y pegar el JSON; el guion automático llega hasta el cierre."
echo "JSON crudo: $SALIDA"
