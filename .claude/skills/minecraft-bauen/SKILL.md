---
name: minecraft-bauen
description: Im laufenden Minecraft-Client etwas bauen lassen (Dach, Raum, Fenster, Türen, Farm, Holz fällen) über Baupläne der mcguide-Schnittstelle. Verwenden bei "bau mir ein Dach", "bau X", "mach eine Farm", "fäll Holz", "steuer meine Figur".
---

# Bauen über die mcguide-Schnittstelle

Die Spielfigur baut selbst mit Material aus den Kisten – kein Server-Zugriff nötig.
Erst `docs/HANDOFF.md` und `docs/gelaende.md` lesen (Burg, Wege, Türen, was schon steht).

## Grundsätze (vom Nutzer, siehe `claude/memory/`)
- **Erst fragen:** Form, Ort, Blocktyp und Ausrichtung kurz abstimmen, bevor gebaut wird. Varianten vorschlagen
  (Beispiel: `docs/bauplaene/dach-vorschlaege.md`), Nutzer wählt.
- Material nur aus den Kisten. Fehlendes als Farm-/Sammelliste melden. Fenster nie zubauen. Nichts kaputt machen.
- Nutzblöcke aus Fichte, nie Kirschholz. Wege mit `lauf`, nicht `goto`. Nie durchs Südtor (Eisentür z1066).
- Neue Abläufe erst beaufsichtigt in kleinen Stücken testen. Bei „stop“ sofort `tools/mc.sh POST /stop`.

## Ablauf
1. **Lage erfassen:** `tools/mc.sh GET /status` (Position, Inventar), `GET /bereich?von=x,y,z&bis=x,y,z` (Blöcke, max. 100k),
   bei Bedarf `POST /screenshot` und das Bild ansehen.
2. **Plan schreiben:** Bauplan-Generator in Python unter `tools/generatoren/<name>_gen.py` anlegen
   (Vorlagen: `dachstube_gen.py`, `fenster2_gen.py`, `tueren_gen.py`, `hobbit_gen.py`). Schritte siehe `record Step` in
   `src/main/java/de/shoxi/mcguide/Blueprint.java`: `lauf`, `holen`, `place`, `break`, `ablegen`, `craft`, `ofen`, `saege`,
   `essen`, `schlafen`, `baum`, `wachsen` …
3. **Material holen:** Plan beginnt mit `holen`-Schritten an den Kisten (Kisten-Gedächtnis `config/mcguide-kisten.json` sagt, wo was liegt).
4. **Klein testen**, dann ganz: `tools/mc.sh POST /plan plan.json`, Fortschritt über `GET /status` → `bauplan`, `meldungen`.
5. Ergebnis per Screenshot prüfen, Plan in `docs/bauplaene/` dokumentieren, `docs/HANDOFF.md` „Was gebaut ist“ ergänzen.
