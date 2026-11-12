#!/usr/bin/env python3
"""Einräum-Plan aus dem Kisten-Gedächtnis: jedes Item kommt in die Kiste, in der es schon liegt,
sonst in die Kiste, deren Schild zur Zuordnung passt. Ergebnis ist ein Bauplan für POST /plan.

  tools/mc.sh GET /status > status.json
  python3 -I tools/einlagern_auto.py status.json [--stand x,y,z] [--alles] > plan.json
  tools/mc.sh POST /plan plan.json

Liest config/mcguide-kisten.json und config/mcguide-zuordnung.json aus der Prism-Instanz 26.3
(oder MCGUIDE_CONFIG). Bleibt im Inventar (Regeln des Nutzers): Schnellleiste, Rüstung, Zweithand und
Pfeile. Mit --alles wandert auch die Schnellleiste mit, außer Werkzeug/Waffen, Essen und Fackeln.
Was nirgends hinpasst, steht auf stderr – das dem Nutzer melden, nicht raten.
"""
import json, os, re, sys, collections

args = [a for a in sys.argv[1:] if not a.startswith("--")]
opts = {a.split("=")[0]: (a.split("=", 1)[1] if "=" in a else True) for a in sys.argv[1:] if a.startswith("--")}
if "--stand" in sys.argv:
    i = sys.argv.index("--stand"); opts["--stand"] = sys.argv[i + 1]
    if sys.argv[i + 1] in args: args.remove(sys.argv[i + 1])
if not args: sys.exit(__doc__)

cands = [os.environ.get("MCGUIDE_CONFIG", ""),
         os.path.expanduser("~/Library/Application Support/PrismLauncher/instances/26.3/minecraft/config"),
         os.path.join(os.environ.get("APPDATA", ""), "PrismLauncher/instances/26.3/minecraft/config")]
CFG = next(c for c in cands if c and os.path.isdir(c))
status = json.load(open(args[0], encoding="utf-8"))
kisten = json.load(open(os.path.join(CFG, "mcguide-kisten.json"), encoding="utf-8"))
zpath = os.path.join(CFG, "mcguide-zuordnung.json")
zuord = json.load(open(zpath, encoding="utf-8")) if os.path.exists(zpath) else {}

# Server = der mit den meisten Kisten, falls nicht eindeutig (status kennt den Server nicht)
dim = status.get("dimension", "minecraft:overworld").split(":")[-1]
server = opts.get("--server") or max(kisten, key=lambda k: len(kisten[k]))
boxes = [b for b in kisten[server].values() if b.get("dim") == dim and b.get("kind") != "ender"]

# Inventar: "12: cobblestone x64 (..)" -> slot, id, count
KEEP_BAR = re.compile(r"(sword|pickaxe|_axe$|shovel|_hoe$|bow$|crossbow|shield|trident|mace|shears|flint_and_steel|fishing_rod|bucket|torch$|elytra|totem)")
FOOD = re.compile(r"(bread|cooked_|steak|baked_potato|golden_carrot|golden_apple|apple$|carrot$|melon_slice|pie$|stew|soup|cookie|beef$|porkchop$|chicken$|mutton$|cod$|salmon$|berries)")
inv = []
for line in status.get("inventar", []):
    m = re.match(r"(\d+): ([a-z0-9_]+) x(\d+)", line)
    if not m: continue
    slot, iid, n = int(m[1]), "minecraft:" + m[2], int(m[3])
    if slot >= 36 or "arrow" in iid: continue
    if slot < 9 and (not opts.get("--alles") or KEEP_BAR.search(iid) or FOOD.search(iid)): continue
    inv.append((slot, iid, n))

def norm(s): return re.sub(r"[^a-z0-9]", "", (s or "").lower().replace("ä", "a").replace("ö", "o").replace("ü", "u").replace("ß", "ss"))
def pos(b): return [b["x"], b["y"], b["z"]]

ziel = {}; rest = []
for slot, iid, n in inv:
    have = [(b["items"].get(iid, 0), b) for b in boxes if b["items"].get(iid, 0) > 0]
    if have:
        ziel.setdefault(tuple(pos(max(have, key=lambda t: t[0])[1])), set()).add(iid); continue
    cat = zuord.get(iid)
    lab = [b for b in boxes if cat and b.get("label") and (norm(cat) in norm(b["label"]) or norm(b["label"]) in norm(cat))]
    if lab:
        ziel.setdefault(tuple(pos(lab[0])), set()).add(iid); continue
    rest.append(f"{n}x {iid.split(':')[1]}" + (f" (Kategorie {cat})" if cat else ""))

steps = []
if opts.get("--stand"): steps.append({"action": "lauf", "pos": [int(v) for v in str(opts["--stand"]).split(",")]})
for p, items in ziel.items():
    for i in sorted(items): steps.append({"action": "ablegen", "pos": list(p), "item": i, "grid": []})
steps.append({"action": "inhalt"})
print(json.dumps({"steps": steps}, ensure_ascii=False))
print(f"{len(ziel)} Kisten, {sum(len(v) for v in ziel.values())} Sorten eingeplant (Server {server}).", file=sys.stderr)
if rest: print("Kein Platz bekannt für: " + ", ".join(rest), file=sys.stderr)
