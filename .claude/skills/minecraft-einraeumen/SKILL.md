---
name: minecraft-einraeumen
description: Inventar des Spielers in die passenden Kisten räumen und Kisten sortieren – über die lokale mcguide-Schnittstelle im laufenden Minecraft-Client. Verwenden bei "räum mein Inventar ein", "Inventar ausräumen", "sortier meine Kisten", "alles in die Kisten", "wo ist mein X", "Lager aufräumen".
---

# Inventar einräumen und Kisten sortieren

Läuft **im Client** über die mcguide-Mod (Branch `feature/lager-bauplaene-kistensuche`), nicht über einen Server.
Die Spielfigur klickt selbst – das geht auf jedem Server, auch ohne Rechte dort.

## Voraussetzungen prüfen
1. Minecraft läuft mit dieser Mod-Version (in `mods/` liegt das Jar aus `build/libs/`).
2. `tools/mc.sh GET /status` antwortet. Fehlt `config/mcguide-api.json`, läuft die Mod nicht → Nutzer fragen.
3. `"imSpiel": true` und `"fenster": null` (kein Menü offen). Steht der Spieler im Pausenmenü: `POST /weiter`.
4. Regeln aus `CLAUDE.md` gelten: Schnellleiste mit Essen + Fackeln bleibt, Pfeile bleiben im Inventar, nichts kaputt machen,
   bei „stop“ sofort `tools/mc.sh POST /stop`.

## Ablauf
1. **Kisten-Gedächtnis füllen** (nur nötig, wenn `config/mcguide-kisten.json` fehlt oder alt ist):
   Nutzer im Spiel `/kisten übernehmen 16` eingeben lassen, oder als Plan-Schritt `{"action":"inhalt"}` vor den Kisten.
   Die Mod öffnet dabei jede Kiste im Umkreis einmal und merkt sich Inhalt und Schild.
2. **Plan bauen:**
   ```sh
   tools/mc.sh GET /status > /tmp/status.json
   python3 -I tools/einlagern_auto.py /tmp/status.json [--stand x,y,z] [--alles] > /tmp/plan.json
   ```
   Jedes Item geht in die Kiste, in der es schon am meisten liegt, sonst in die Kiste, deren Schild zur Kategorie
   aus `config/mcguide-zuordnung.json` passt. Was nirgends hinpasst, steht auf stderr – **dem Nutzer melden und fragen**,
   nicht irgendwo hineinstopfen. `--stand` nur, wenn der Spieler nicht schon vor den Kisten steht (Weg per `lauf`).
3. **Dem Nutzer kurz zeigen**, was wohin geht (Kiste → Sorten), dann `tools/mc.sh POST /plan /tmp/plan.json`.
4. **Beobachten:** alle paar Sekunden `GET /status` → `bauplan` (Fortschritt) und `meldungen`.
   „ließ sich nicht öffnen“ = Kiste außer Reichweite → mit `--stand` näher heranlaufen.
5. **Nachprüfen:** `GET /status` → Inventar. Essen + Fackeln in der Schnellleiste? Pfeile da? Sonst nachlegen.

## Ganzes Lager neu ordnen
`/sortieren` im Spiel (oder Plan-Schritt `{"action":"sortieren"}`): ordnet alle Kisten in Reichweite nach Kategorien
neu, Hauptinventar dient als Zwischenspeicher. Vorher fragen – das dauert und verschiebt viel.
`/sortieren vergessen` löscht gemerkte Zuordnungen, wenn etwas falsch einsortiert wurde.
Feste Zuordnungen ändern: `config/mcguide-zuordnung.json` bearbeiten oder `POST /zuordnung` (komplette Map).

## Suchen
„Wo ist mein Redstone?“ → `config/mcguide-kisten.json` lesen (pro Server → `dim:x,y,z` → `items`), oder im Spiel Taste K / `/kisten redstone`.
