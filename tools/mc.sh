#!/bin/sh
# mc.sh METHOD PATH [BODYFILE]  – ruft die lokale mcguide-Schnittstelle auf (Mac und Windows/Git Bash)
for A in "$MCGUIDE_API" \
         "$HOME/Library/Application Support/PrismLauncher/instances/26.3/minecraft/config/mcguide-api.json" \
         "$APPDATA/PrismLauncher/instances/26.3/minecraft/config/mcguide-api.json"; do
  [ -n "$A" ] && [ -f "$A" ] && break
done
[ -f "$A" ] || { echo "mcguide-api.json nicht gefunden - läuft Minecraft mit der Mod?" >&2; exit 1; }
PY=$(command -v python3 || command -v python)
T=$("$PY" -c 'import json,sys;print(json.load(open(sys.argv[1]))["token"])' "$A")
U=$("$PY" -c 'import json,sys;print(json.load(open(sys.argv[1]))["url"])' "$A")
if [ -n "$3" ]; then curl -s -m 20 -X "$1" -H "X-Token: $T" --data-binary @"$3" "$U$2"; else curl -s -m 20 -X "$1" -H "X-Token: $T" "$U$2"; fi
